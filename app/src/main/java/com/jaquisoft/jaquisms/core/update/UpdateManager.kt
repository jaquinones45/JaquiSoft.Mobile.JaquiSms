package com.jaquisoft.jaquisms.core.update

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.utils.AppClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: UpdateManifestClient,
    private val clock: AppClock,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val downloadManager = context.getSystemService(DownloadManager::class.java)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Release APK installs only make sense for the prod package. */
    val enabled: Boolean = BuildConfig.FLAVOR == "prod"

    private var available: UpdateManifest? = null
    private var checkJob: Job? = null
    private var pollJob: Job? = null

    init {
        if (enabled) scope.launch { resumePendingDownload() }
    }

    fun checkForUpdate(force: Boolean) {
        if (!enabled) return
        when (_state.value) {
            is UpdateState.Available,
            is UpdateState.Downloading,
            is UpdateState.Ready,
            UpdateState.Checking,
            -> return
            else -> Unit
        }
        if (checkJob?.isActive == true) return
        if (!UpdatePolicy.shouldCheck(clock.now(), prefs.getLong(KEY_LAST_CHECK, 0L), force)) return

        checkJob = scope.launch {
            _state.value = UpdateState.Checking
            val manifest = client.fetch()
            prefs.edit().putLong(KEY_LAST_CHECK, clock.now()).apply()
            when {
                manifest == null ->
                    _state.value =
                        if (force) UpdateState.Failed(UpdateError.NETWORK, UpdateRetry.CHECK)
                        else UpdateState.Idle

                manifest.isNewerThan(BuildConfig.VERSION_CODE) -> {
                    available = manifest
                    _state.value = UpdateState.Available(
                        version = manifest.version,
                        sizeBytes = manifest.sizeBytes,
                        notesEs = manifest.releaseNotes?.es.orEmpty(),
                        notesEn = manifest.releaseNotes?.en.orEmpty(),
                    )
                }

                else -> _state.value = UpdateState.UpToDate
            }
        }
    }

    fun startDownload() {
        val manifest = available ?: run {
            checkForUpdate(force = true)
            return
        }
        val manager = downloadManager ?: run {
            _state.value = UpdateState.Failed(UpdateError.DOWNLOAD, UpdateRetry.DOWNLOAD)
            return
        }
        if (!UpdatePolicy.isTrustedUrl(manifest.downloadUrl) || !UpdatePolicy.isSha256(manifest.sha256)) {
            _state.value = UpdateState.Failed(UpdateError.CHECKSUM, UpdateRetry.CHECK)
            return
        }

        scope.launch {
            val directory = updatesDirectory()
            val target = apkFile(manifest.version)
            if (directory == null || target == null) {
                _state.value = UpdateState.Failed(UpdateError.DOWNLOAD, UpdateRetry.DOWNLOAD)
                return@launch
            }
            directory.listFiles()?.forEach { it.delete() }
            _state.value = UpdateState.Downloading(manifest.version, -1f)

            val request = DownloadManager.Request(Uri.parse(manifest.downloadUrl))
                .setTitle(context.getString(R.string.app_name))
                .setDescription(context.getString(R.string.update_notification, manifest.version))
                .setMimeType(APK_MIME)
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                )
                .setDestinationInExternalFilesDir(
                    context,
                    Environment.DIRECTORY_DOWNLOADS,
                    "updates/${target.name}",
                )
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)

            val id = manager.enqueue(request)
            prefs.edit()
                .putLong(KEY_DOWNLOAD_ID, id)
                .putString(KEY_DOWNLOAD_VERSION, manifest.version)
                .putInt(KEY_DOWNLOAD_VERSION_CODE, manifest.versionCode)
                .putString(KEY_DOWNLOAD_SHA, manifest.sha256)
                .apply()
            pollDownload(id, manifest.version, manifest.versionCode, manifest.sha256)
        }
    }

    fun install() {
        val ready = _state.value as? UpdateState.Ready ?: return
        val file = apkFile(ready.version)
        if (file == null || !file.isFile) {
            clearReadyState()
            available = null
            _state.value = UpdateState.Failed(UpdateError.DOWNLOAD, UpdateRetry.CHECK)
            return
        }
        if (!canInstallPackages()) {
            _state.value = ready.copy(needsPermission = true)
            openInstallPermissionSettings()
            return
        }
        launchInstaller(file)
    }

    fun retry() {
        when ((_state.value as? UpdateState.Failed)?.retry) {
            UpdateRetry.CHECK -> checkForUpdate(force = true)
            UpdateRetry.DOWNLOAD -> startDownload()
            UpdateRetry.INSTALL -> install()
            null -> Unit
        }
    }

    fun dismiss() {
        when (val current = _state.value) {
            is UpdateState.Available -> {
                available = null
                _state.value = UpdateState.Idle
            }

            is UpdateState.Ready -> {
                apkFile(current.version)?.delete()
                clearReadyState()
                _state.value = UpdateState.Idle
            }

            is UpdateState.Failed -> _state.value = UpdateState.Idle

            else -> Unit
        }
    }

    private fun pollDownload(id: Long, version: String, versionCode: Int, sha256: String) {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val info = queryDownload(id)
                if (info == null) {
                    clearDownloadState()
                    _state.value = UpdateState.Failed(UpdateError.DOWNLOAD, UpdateRetry.DOWNLOAD)
                    return@launch
                }
                when (info.status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        clearDownloadState()
                        finishDownload(version, versionCode, sha256)
                        return@launch
                    }

                    DownloadManager.STATUS_FAILED -> {
                        clearDownloadState()
                        apkFile(version)?.delete()
                        _state.value = UpdateState.Failed(UpdateError.DOWNLOAD, UpdateRetry.DOWNLOAD)
                        return@launch
                    }

                    else -> {
                        val progress =
                            if (info.totalBytes > 0) {
                                info.bytesDownloaded.toFloat() / info.totalBytes.toFloat()
                            } else {
                                -1f
                            }
                        _state.value = UpdateState.Downloading(version, progress.coerceIn(-1f, 1f))
                        delay(POLL_INTERVAL_MS)
                    }
                }
            }
        }
    }

    private fun finishDownload(version: String, versionCode: Int, sha256: String) {
        val file = apkFile(version)
        if (file == null || !UpdatePolicy.verifySha256(file, sha256)) {
            file?.delete()
            _state.value = UpdateState.Failed(UpdateError.CHECKSUM, UpdateRetry.DOWNLOAD)
            return
        }
        prefs.edit()
            .putString(KEY_READY_VERSION, version)
            .putInt(KEY_READY_VERSION_CODE, versionCode)
            .apply()
        _state.value = UpdateState.Ready(version, needsPermission = !canInstallPackages())
        if (canInstallPackages()) launchInstaller(file)
    }

    private suspend fun resumePendingDownload() {
        val readyVersion = prefs.getString(KEY_READY_VERSION, null)
        if (readyVersion != null) {
            val readyVersionCode = prefs.getInt(KEY_READY_VERSION_CODE, 0)
            val file = apkFile(readyVersion)
            if (file != null &&
                file.isFile &&
                readyVersionCode > BuildConfig.VERSION_CODE
            ) {
                _state.value = UpdateState.Ready(
                    readyVersion,
                    needsPermission = !canInstallPackages(),
                )
                return
            }
            // Already installed or no longer valid: drop the stale APK.
            file?.delete()
            clearReadyState()
        }

        val id = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (id <= 0L) return
        val version = prefs.getString(KEY_DOWNLOAD_VERSION, null)
        val versionCode = prefs.getInt(KEY_DOWNLOAD_VERSION_CODE, 0)
        val sha256 = prefs.getString(KEY_DOWNLOAD_SHA, null)
        val info = queryDownload(id)
        if (version == null || sha256 == null || info == null) {
            clearDownloadState()
            if (info != null) apkFile(version.orEmpty())?.delete()
            return
        }
        when (info.status) {
            DownloadManager.STATUS_SUCCESSFUL -> {
                clearDownloadState()
                finishDownload(version, versionCode, sha256)
            }

            DownloadManager.STATUS_FAILED -> {
                clearDownloadState()
                apkFile(version)?.delete()
            }

            else -> {
                _state.value = UpdateState.Downloading(version, -1f)
                pollDownload(id, version, versionCode, sha256)
            }
        }
    }

    private data class DownloadInfo(
        val status: Int,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    )

    private fun queryDownload(id: Long): DownloadInfo? {
        val manager = downloadManager ?: return null
        return runCatching {
            manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                DownloadInfo(
                    status = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS),
                    ),
                    bytesDownloaded = cursor.getLong(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
                    ),
                    totalBytes = cursor.getLong(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
                    ),
                )
            }
        }.getOrNull()
    }

    private fun launchInstaller(file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.updates",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure { error ->
            if (error is ActivityNotFoundException) {
                _state.value = UpdateState.Failed(UpdateError.INSTALLER, UpdateRetry.INSTALL)
            }
        }
    }

    private fun canInstallPackages(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    private fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun updatesDirectory(): File? {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        return File(base, "updates").apply { mkdirs() }
    }

    private fun apkFile(version: String): File? {
        val directory = updatesDirectory() ?: return null
        return File(directory, "JaquiSMS-$version.apk")
    }

    private fun clearDownloadState() {
        prefs.edit()
            .remove(KEY_DOWNLOAD_ID)
            .remove(KEY_DOWNLOAD_VERSION)
            .remove(KEY_DOWNLOAD_VERSION_CODE)
            .remove(KEY_DOWNLOAD_SHA)
            .apply()
    }

    private fun clearReadyState() {
        prefs.edit()
            .remove(KEY_READY_VERSION)
            .remove(KEY_READY_VERSION_CODE)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "jaquisms_updates"
        const val KEY_LAST_CHECK = "last_check_at"
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_DOWNLOAD_VERSION = "download_version"
        const val KEY_DOWNLOAD_VERSION_CODE = "download_version_code"
        const val KEY_DOWNLOAD_SHA = "download_sha256"
        const val KEY_READY_VERSION = "ready_version"
        const val KEY_READY_VERSION_CODE = "ready_version_code"
        const val APK_MIME = "application/vnd.android.package-archive"
        const val POLL_INTERVAL_MS = 500L
    }
}

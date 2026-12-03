package com.jaquisoft.jaquisms.core.security

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import android.view.WindowManager

/** Clipboard helper that marks secrets as sensitive and clears them automatically. */
object SecureClipboard {
    private const val DEFAULT_CLEAR_MS = 60_000L
    private val handler = Handler(Looper.getMainLooper())

    fun copy(
        context: Context,
        label: String,
        value: String,
        sensitive: Boolean,
        clearAfterMillis: Long = DEFAULT_CLEAR_MS,
    ) {
        val manager = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(label, value)
        if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        manager.setPrimaryClip(clip)
        if (sensitive) {
            val appContext = context.applicationContext
            handler.postDelayed({ clearIfMatches(appContext, value) }, clearAfterMillis)
        }
    }

    /** Clears the clipboard only when it still holds the given value. */
    fun clearIfMatches(context: Context, value: String) {
        val manager = context.getSystemService(ClipboardManager::class.java) ?: return
        val current = manager.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.text?.toString()
        if (current == value) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.clearPrimaryClip()
            } else {
                manager.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        }
    }
}

/** Blocks screenshots and recent-apps previews while the content is on screen. */
@Composable
fun SecureWindowEffect() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}
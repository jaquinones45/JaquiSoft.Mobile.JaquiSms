package com.jaquisoft.jaquisms.features.connect

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.EmptyState
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SecondaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.Executors
import javax.inject.Inject

@HiltViewModel
class ConnectScannerViewModel @Inject constructor(
    private val flowStore: ConnectFlowStore,
) : ViewModel() {
    /** Accepts only a valid Connect URL or raw `jqc_` token; stores it in memory. */
    fun acceptScanned(raw: String): Boolean {
        val token = ConnectLinkParser.extractIdentifier(raw) ?: return false
        flowStore.put(ConnectIdentifier.Token(token))
        return true
    }

    fun prepareManual() = flowStore.clear()
}

@Composable
fun ConnectScannerScreen(
    onBack: () -> Unit,
    onTokenScanned: () -> Unit,
    onManualFallback: () -> Unit,
    viewModel: ConnectScannerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf(false) }
    var invalidQr by remember { mutableStateOf(false) }
    var handled by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionGranted = granted
        permissionRequested = true
    }

    // Camera permission is requested only when this screen opens.
    LaunchedEffect(Unit) {
        if (!permissionGranted) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DetailScaffold(
        title = stringResource(R.string.connect_scanner_title),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(Spacing.xl),
        ) {
            when {
                !permissionGranted -> {
                    if (permissionRequested) {
                        EmptyState(
                            icon = Icons.Default.PhotoCamera,
                            title = stringResource(R.string.connect_scanner_permission_title),
                            body = stringResource(R.string.connect_scanner_denied),
                        )
                    } else {
                        EmptyState(
                            icon = Icons.Default.PhotoCamera,
                            title = stringResource(R.string.connect_scanner_permission_title),
                            body = stringResource(R.string.connect_scanner_permission_body),
                        )
                    }
                    Spacer(Modifier.height(Spacing.md))
                    PrimaryActionButton(
                        text = stringResource(R.string.connect_scanner_grant),
                        onClick = {
                            permissionRequested = true
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SecondaryActionButton(
                        text = stringResource(R.string.connect_scanner_manual_fallback),
                        onClick = {
                            viewModel.prepareManual()
                            onManualFallback()
                        },
                    )
                }

                cameraError -> {
                    EmptyState(
                        icon = Icons.Default.VideocamOff,
                        title = stringResource(R.string.connect_scanner_title),
                        body = stringResource(R.string.connect_scanner_unavailable),
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SecondaryActionButton(
                        text = stringResource(R.string.connect_scanner_manual_fallback),
                        onClick = {
                            viewModel.prepareManual()
                            onManualFallback()
                        },
                    )
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(Spacing.lg)),
                    ) {
                        QrScannerView(
                            onQrDetected = { raw ->
                                if (!handled) {
                                    if (viewModel.acceptScanned(raw)) {
                                        handled = true
                                        onTokenScanned()
                                    } else {
                                        invalidQr = true
                                    }
                                }
                            },
                            onError = { cameraError = true },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(Spacing.md))
                    if (invalidQr) {
                        Text(
                            text = stringResource(R.string.connect_scanner_invalid_qr),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                    }
                    Text(
                        text = stringResource(R.string.connect_scanner_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SecondaryActionButton(
                        text = stringResource(R.string.connect_scanner_manual_fallback),
                        onClick = {
                            viewModel.prepareManual()
                            onManualFallback()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QrScannerView(
    onQrDetected: (String) -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            analysisExecutor.shutdown()
            runCatching {
                val future = ProcessCameraProvider.getInstance(context)
                if (future.isDone) future.get().unbindAll()
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener(
                {
                    try {
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(
                            analysisExecutor,
                            QrCodeAnalyzer { text ->
                                mainHandler.post { onQrDetected(text) }
                            },
                        )
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                    } catch (_: Exception) {
                        onError()
                    }
                },
                mainExecutor,
            )
            previewView
        },
    )
}

/**
 * Decodes QR codes from CameraX frames with ZXing. Frames never leave memory;
 * the decoded payload is validated by the caller before anything is stored.
 */
private class QrCodeAnalyzer(
    private val onResult: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true,
            ),
        )
    }
    private var lastEmitted: String? = null
    private var lastEmittedAt = 0L

    override fun analyze(image: ImageProxy) {
        try {
            val bitmap = image.toBitmap()
            val width = bitmap.width
            val height = bitmap.height
            if (width <= 0 || height <= 0) return
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            val text = reader.decodeWithState(binary).text
            if (!text.isNullOrBlank()) {
                val now = System.currentTimeMillis()
                if (text != lastEmitted || now - lastEmittedAt > EMIT_INTERVAL_MS) {
                    lastEmitted = text
                    lastEmittedAt = now
                    onResult(text)
                }
            }
        } catch (_: ReaderException) {
            // No QR code in this frame.
        } catch (_: Exception) {
            // Ignore undecodable frames.
        } finally {
            reader.reset()
            image.close()
        }
    }

    private companion object {
        const val EMIT_INTERVAL_MS = 1200L
    }
}

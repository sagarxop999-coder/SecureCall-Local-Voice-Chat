package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.localization.AppStrings
import com.example.model.ActiveCallState
import com.example.model.CallPhase
import com.example.network.QrCodeUtils
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EncryptedEmerald
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import java.util.concurrent.Executors

@Composable
fun IncomingCallOverlay(
    callState: ActiveCallState,
    nickname: String?,
    strings: AppStrings,
    lowBatteryMode: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    BackHandler { onReject() }

    val displayName = nickname?.takeIf { it.isNotBlank() } ?: callState.peerName
    val pulse = if (!lowBatteryMode) {
        val t = rememberInfiniteTransition(label = "incoming_ring")
        val v by t.animateFloat(
            initialValue = 1f,
            targetValue = 1.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ring_scale"
        )
        v
    } else 1f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(DeepSpace, ObsidianBlack, ObsidianBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("incoming_call_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(24.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EncryptedEmerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EncryptedEmerald.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = EncryptedEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = strings.encryptedLocalVoice,
                            style = MaterialTheme.typography.labelMedium,
                            color = EncryptedEmerald
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = strings.incomingCallTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanPulse
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(160.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size((126 * pulse).dp)
                            .clip(CircleShape)
                            .background(ElectricBlue.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(ElectricBlue, NeonPurple))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                            style = MaterialTheme.typography.displayLarge,
                            color = PureWhite
                        )
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.displayLarge,
                    color = PureWhite
                )
                if (!nickname.isNullOrBlank() && nickname != callState.peerName) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = callState.peerName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MutedSilver
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onReject,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = DangerCrimson,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("reject_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = strings.rejectCall,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(strings.rejectCall, style = MaterialTheme.typography.labelLarge, color = MutedSilver)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onAccept,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = EncryptedEmerald,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("accept_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = strings.acceptCall,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(strings.acceptCall, style = MaterialTheme.typography.labelLarge, color = PureWhite)
                }
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    callState: ActiveCallState,
    nickname: String?,
    strings: AppStrings,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: () -> Unit
) {
    BackHandler { onEndCall() }

    val displayName = nickname?.takeIf { it.isNotBlank() } ?: callState.peerName
    val mins = callState.durationSeconds / 60
    val secs = callState.durationSeconds % 60
    val timerText = "%02d:%02d".format(mins, secs)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(DeepSpace, ObsidianBlack, ObsidianBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("active_call_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EncryptedEmerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EncryptedEmerald.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = EncryptedEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (callState.phase == CallPhase.ACTIVE) {
                                strings.hdVoiceActive
                            } else {
                                strings.outgoingRinging
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = EncryptedEmerald
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.displayLarge,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (callState.phase == CallPhase.ACTIVE) timerText else strings.outgoingRinging,
                    style = MaterialTheme.typography.headlineMedium,
                    color = CyanPulse,
                    modifier = Modifier.testTag("call_duration_text")
                )
            }

            // Live Audio Waveform Visualizer
            VoiceLevelVisualizer(
                localLevel = callState.localAudioLevel,
                remoteLevel = callState.remoteAudioLevel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
            )

            // Call Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onToggleMute,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (callState.isMuted) NeonPurple else ElevatedSlate,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .size(60.dp)
                            .testTag("mute_call_button")
                    ) {
                        Icon(
                            imageVector = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (callState.isMuted) strings.unmuteLabel else strings.muteLabel
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (callState.isMuted) strings.unmuteLabel else strings.muteLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MutedSilver
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onEndCall,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = DangerCrimson,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("end_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = strings.endCallLabel,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.endCallLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = PureWhite
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onToggleSpeaker,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (callState.isSpeakerOn) ElectricBlue else ElevatedSlate,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .size(60.dp)
                            .testTag("speaker_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = strings.speakerLabel
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.speakerLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MutedSilver
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceLevelVisualizer(
    localLevel: Float,
    remoteLevel: Float,
    modifier: Modifier = Modifier
) {
    val combined = ((localLevel + remoteLevel) * 0.7f).coerceIn(0.08f, 1f)
    Canvas(modifier = modifier) {
        val barCount = 15
        val spacing = size.width / (barCount * 2f)
        val barWidth = spacing
        val brush = Brush.horizontalGradient(listOf(CyanPulse, ElectricBlue, NeonPurple))
        for (i in 0 until barCount) {
            val centerFactor = 1f - (kotlin.math.abs(i - barCount / 2) / (barCount / 2f)) * 0.6f
            val h = (size.height * (0.14f + combined * 0.82f * centerFactor))
                .coerceIn(10f, size.height)
            val x = spacing / 2f + i * (barWidth + spacing)
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun QrScannerOverlay(
    strings: AppStrings,
    onQrDetected: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("qr_scanner_overlay")
    ) {
        if (hasCameraPermission) {
            val executor = remember { Executors.newSingleThreadExecutor() }
            var alreadyDetected by remember { mutableStateOf(false) }

            DisposableEffect(Unit) {
                onDispose { executor.shutdown() }
            }

            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { analyzer ->
                                analyzer.setAnalyzer(executor) { imageProxy ->
                                    if (!alreadyDetected) {
                                        val plane = imageProxy.planes.firstOrNull()
                                        if (plane != null) {
                                            val buffer = plane.buffer
                                            val bytes = ByteArray(buffer.remaining())
                                            buffer.get(bytes)
                                            val text = QrCodeUtils.decodeLuminanceFrame(
                                                yBytes = bytes,
                                                width = imageProxy.width,
                                                height = imageProxy.height
                                            )
                                            if (!text.isNullOrBlank()) {
                                                alreadyDetected = true
                                                previewView.post {
                                                    onQrDetected(text)
                                                }
                                            }
                                        }
                                    }
                                    imageProxy.close()
                                }
                            }
                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        } catch (_: Exception) {
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.cameraPermissionRequired,
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { launcher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text(strings.grantPermission)
                }
            }
        }

        // Top & Bottom Scanner Chrome
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBlack.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, BorderSlate)
            ) {
                Text(
                    text = strings.qrScannerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            FilledIconButton(
                onClick = onClose,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = CardSlate.copy(alpha = 0.9f),
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("close_qr_scanner_button")
            ) {
                Icon(imageVector = Icons.Rounded.Close, contentDescription = strings.closeScanner)
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianBlack.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.5f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp)
        ) {
            Text(
                text = strings.qrScannerHint,
                style = MaterialTheme.typography.bodyMedium,
                color = PureWhite,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

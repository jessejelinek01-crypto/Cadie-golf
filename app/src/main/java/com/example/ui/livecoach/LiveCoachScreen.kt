package com.example.ui.livecoach

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.LiveSessionStatus
import com.example.ai.LiveTalkMode
import com.example.ui.swinglab.CameraViewAngle
import com.example.ui.swinglab.CaptureAlignmentGuideOverlay
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceHighlight
import com.example.ui.theme.SurfacePanel
import com.example.ui.theme.TelemetryCyan
import java.util.concurrent.Executors

private const val TAG = "LiveCoachScreen"

@Composable
fun LiveCoachScreen(
    viewModel: LiveCoachViewModel,
    modifier: Modifier = Modifier
) {
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val profile by viewModel.golferProfile.collectAsStateWithLifecycle()
    val cueSaved by viewModel.cueSavedConfirmed.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var useFrontCamera by remember { mutableStateOf(true) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasCameraPermission = perms[Manifest.permission.CAMERA] == true || hasCameraPermission
        hasMicPermission = perms[Manifest.permission.RECORD_AUDIO] == true || hasMicPermission
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.disconnectIfActive()
        }
    }

    val isConnected = liveState.status == LiveSessionStatus.LISTENING ||
        liveState.status == LiveSessionStatus.COACH_SPEAKING

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
    ) {
        // Status & Mode Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (statusLabel, statusColor) = when (liveState.status) {
                    LiveSessionStatus.DISCONNECTED -> "OFFLINE" to MutedSilver
                    LiveSessionStatus.CONNECTING -> "CONNECTING..." to AlertAmber
                    LiveSessionStatus.LISTENING -> "LIVE • LISTENING" to NeonGreen
                    LiveSessionStatus.COACH_SPEAKING -> "COACH SPEAKING" to TelemetryCyan
                    LiveSessionStatus.ERROR -> "SESSION ERROR" to AlertRed
                }

                Surface(
                    color = SurfacePanel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = statusColor)
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                LiveTalkMode.entries.forEach { mode ->
                    val selected = liveState.talkMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setTalkMode(mode) },
                        label = {
                            Text(
                                text = if (mode == LiveTalkMode.HANDS_FREE) "Hands-Free" else "PTT",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonGreen,
                            selectedLabelColor = PureBlack,
                            containerColor = SurfacePanel,
                            labelColor = CrispWhite
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        // Camera Viewport with Live 1-FPS Frame Streaming
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfacePanel)
                    .border(
                        width = 2.dp,
                        color = when (liveState.status) {
                            LiveSessionStatus.COACH_SPEAKING -> TelemetryCyan
                            LiveSessionStatus.LISTENING -> NeonGreen
                            else -> SurfaceBorder
                        },
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                if (hasCameraPermission && hasMicPermission) {
                    val previewView = remember {
                        PreviewView(context).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        }
                    }
                    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

                    DisposableEffect(lifecycleOwner, useFrontCamera) {
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                        val mainExecutor = ContextCompat.getMainExecutor(context)
                        var boundProvider: ProcessCameraProvider? = null

                        cameraProviderFuture.addListener({
                            try {
                                val provider = cameraProviderFuture.get()
                                boundProvider = provider
                                val selector = if (useFrontCamera) {
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                } else {
                                    CameraSelector.DEFAULT_BACK_CAMERA
                                }
                                provider.unbindAll()

                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }

                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    try {
                                        if (liveState.status == LiveSessionStatus.LISTENING ||
                                            liveState.status == LiveSessionStatus.COACH_SPEAKING
                                        ) {
                                            val rawBmp = imageProxy.toBitmap()
                                            val rot = imageProxy.imageInfo.rotationDegrees
                                            val rotated = if (rot != 0) {
                                                val matrix = Matrix().apply { postRotate(rot.toFloat()) }
                                                android.graphics.Bitmap.createBitmap(
                                                    rawBmp,
                                                    0,
                                                    0,
                                                    rawBmp.width,
                                                    rawBmp.height,
                                                    matrix,
                                                    true
                                                )
                                            } else rawBmp
                                            viewModel.processCameraBitmap(rotated)
                                        }
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Frame analyze warning: ${e.message}")
                                    } finally {
                                        imageProxy.close()
                                    }
                                }

                                provider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
                            } catch (e: Exception) {
                                Log.e(TAG, "Live Coach camera bind error", e)
                            }
                        }, mainExecutor)

                        onDispose {
                            boundProvider?.unbindAll()
                        }
                    }

                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

                    CaptureAlignmentGuideOverlay(
                        handedness = profile.handedness,
                        cameraViewAngle = CameraViewAngle.FACE_ON
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = PureBlack.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TelemetryCyan)
                        ) {
                            Text(
                                text = "${profile.handedness.shortCode} • 1 FPS LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }

                        IconButton(
                            onClick = { useFrontCamera = !useFrontCamera },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(PureBlack.copy(alpha = 0.75f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cameraswitch,
                                contentDescription = "Switch camera",
                                tint = CrispWhite
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = NeonGreen,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Real-Time Gemini Live Coach",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrispWhite
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Grant Camera and Microphone permissions to stream live setup video and two-way voice coaching on your tripod.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("grant_live_permissions_button")
                        ) {
                            Text("Enable Camera & Voice", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Mic level visualizer + Connect / PTT Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LinearProgressIndicator(
                    progress = { liveState.micLevel },
                    color = if (liveState.status == LiveSessionStatus.COACH_SPEAKING) TelemetryCyan else NeonGreen,
                    trackColor = SurfacePanel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (!hasCameraPermission || !hasMicPermission) {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            } else {
                                viewModel.toggleConnection()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isConnected) AlertRed else NeonGreen,
                            contentColor = if (isConnected) CrispWhite else PureBlack
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("live_coach_connect_button")
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Default.CallEnd else Icons.Default.Call,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isConnected) "END LIVE SESSION" else "START LIVE COACH",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (isConnected && liveState.talkMode == LiveTalkMode.PUSH_TO_TALK) {
                        Surface(
                            color = if (liveState.isPttPressed) NeonGreen else SurfaceHighlight,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, NeonGreen),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("live_ptt_button")
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            viewModel.onPttPress()
                                            tryAwaitRelease()
                                            viewModel.onPttRelease()
                                        }
                                    )
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Hold to talk",
                                    tint = if (liveState.isPttPressed) PureBlack else NeonGreen
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (liveState.isPttPressed) "SPEAKING..." else "HOLD TO TALK",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (liveState.isPttPressed) PureBlack else NeonGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Tripod Prompts
        if (isConnected) {
            item {
                val quickPrompts = listOf(
                    "Check my posture and shoulder alignment",
                    "Is my ball position right for a 7 iron?",
                    "Why did I pull-hook that last shot?"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickPrompts) { prompt ->
                        OutlinedButton(
                            onClick = { viewModel.sendQuickQuestion(prompt) },
                            border = BorderStroke(1.dp, SurfaceBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrispWhite),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(prompt, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Error Banner
        liveState.errorMessage?.let { err ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                    border = BorderStroke(1.5.dp, AlertRed)
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlertRed,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Save Last Cue to Active Swing Thought
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                border = BorderStroke(1.dp, if (liveState.lastCoachCue.isNotBlank()) NeonGreen else SurfaceBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "LATEST COACH CUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetryCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = liveState.lastCoachCue.ifBlank {
                            "Start a live session and ask about your setup or miss pattern."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = CrispWhite
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.saveLastCueToActiveThought() },
                        enabled = liveState.lastCoachCue.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_live_cue_button")
                    ) {
                        Icon(
                            imageVector = if (cueSaved) Icons.Default.CheckCircle else Icons.Default.BookmarkAdded,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (cueSaved) "SAVED AS ACTIVE SWING THOUGHT" else "SAVE LAST CUE TO ACTIVE SWING THOUGHT",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        // Live Transcript Feed
        if (liveState.transcript.isNotEmpty()) {
            item {
                Text(
                    text = "LIVE COACHING TRANSCRIPT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSilver
                )
            }
            items(liveState.transcript.reversed(), key = { it.id }) { entry ->
                val isCoach = entry.speaker == "COACH"
                Surface(
                    color = if (isCoach) NeonGreenDim.copy(alpha = 0.35f) else SurfacePanel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isCoach) NeonGreen.copy(alpha = 0.6f) else SurfaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = entry.speaker,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCoach) NeonGreen else TelemetryCyan
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrispWhite
                        )
                    }
                }
            }
        }
    }
}

package com.example.ui.swinglab

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.util.Log
import android.util.Range
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.ExperimentalSessionConfig
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.ExperimentalHighSpeedVideo
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.HighSpeedVideoSessionConfig
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.ai.SwingAnalysisResult
import com.example.data.GolfClubEntity
import com.example.data.GolferProfile
import com.example.data.SwingClipEntity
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
import kotlinx.coroutines.delay

private const val TAG = "SwingLabScreen"

@Composable
fun SwingLabScreen(
    viewModel: SwingLabViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val profile by viewModel.golferProfile.collectAsStateWithLifecycle()
    val savedClips by viewModel.savedClips.collectAsStateWithLifecycle()
    val clubs by viewModel.clubs.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.ttsHelper.isSpeaking.collectAsStateWithLifecycle()

    val context = LocalContext.current

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onVideoImported(uri)
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true || hasCameraPermission
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true || hasAudioPermission
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .padding(horizontal = 16.dp)
    ) {
        // Sub-tab switcher: Capture vs Review & Analyze
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfacePanel)
                .border(1.dp, SurfaceBorder, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SwingLabTab.entries.forEach { tab ->
                val selected = uiState.activeSubTab == tab
                val label = if (tab == SwingLabTab.CAPTURE) "Capture Swing" else "Review & Analyze"
                Surface(
                    onClick = { viewModel.setSubTab(tab) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("swing_subtab_${tab.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) NeonGreen else Color.Transparent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) PureBlack else CrispWhite
                        )
                    }
                }
            }
        }

        if (uiState.activeSubTab == SwingLabTab.CAPTURE) {
            CaptureSubScreen(
                uiState = uiState,
                profile = profile,
                clubs = clubs,
                savedClips = savedClips,
                hasCameraPermission = hasCameraPermission,
                hasAudioPermission = hasAudioPermission,
                onRequestPermissions = {
                    permissionsLauncher.launch(
                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                    )
                },
                onImportVideo = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                onSetCameraAngle = viewModel::setCameraAngle,
                onSelectClub = viewModel::setSelectedClub,
                onDetectedFps = viewModel::setDetectedFps,
                onRecordingStateChanged = viewModel::setRecordingState,
                createOutputFile = viewModel::createSwingOutputFile,
                onVideoRecorded = viewModel::onVideoRecorded,
                onSelectSavedClip = { viewModel.loadClipIntoReview(it, switchTab = true) }
            )
        } else {
            ReviewAndAnalyzeSubScreen(
                uiState = uiState,
                profile = profile,
                savedClips = savedClips,
                isSpeaking = isSpeaking,
                onImportVideo = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                onSelectClip = { viewModel.loadClipIntoReview(it, switchTab = false) },
                onDeleteClip = viewModel::deleteClip,
                onSpeedSelected = viewModel::setPlaybackSpeed,
                onAnalyzeClick = viewModel::analyzeActiveSwing,
                onSpeakCue = viewModel::speakCue,
                onSaveActiveCue = viewModel::saveCueAsActiveHudThought
            )
        }
    }
}

@OptIn(
    ExperimentalCamera2Interop::class,
    ExperimentalHighSpeedVideo::class,
    ExperimentalSessionConfig::class
)
@Composable
private fun CaptureSubScreen(
    uiState: SwingLabUiState,
    profile: GolferProfile,
    clubs: List<GolfClubEntity>,
    savedClips: List<SwingClipEntity>,
    hasCameraPermission: Boolean,
    hasAudioPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onImportVideo: () -> Unit,
    onSetCameraAngle: (CameraViewAngle) -> Unit,
    onSelectClub: (String) -> Unit,
    onDetectedFps: (Int) -> Unit,
    onRecordingStateChanged: (Boolean, Int) -> Unit,
    createOutputFile: () -> java.io.File,
    onVideoRecorded: (Uri) -> Unit,
    onSelectSavedClip: (SwingClipEntity) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var useFrontCamera by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(true) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    LaunchedEffect(uiState.isRecording) {
        if (uiState.isRecording) {
            var seconds = 0
            while (true) {
                delay(1000L)
                seconds++
                onRecordingStateChanged(true, seconds)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            activeRecording = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Club & View Angle Selector Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraViewAngle.entries.forEach { angle ->
                    FilterChip(
                        selected = uiState.cameraAngle == angle,
                        onClick = { onSetCameraAngle(angle) },
                        label = {
                            Text(angle.label, style = MaterialTheme.typography.labelMedium)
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
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    color = NeonGreenDim,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NeonGreen)
                ) {
                    Text(
                        text = "${uiState.detectedCameraFps} FPS",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Quick Club Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(clubs.take(10), key = { it.id }) { club ->
                    val selected = club.name == uiState.selectedClubName
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectClub(club.name) },
                        label = { Text(club.shortCode, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TelemetryCyan,
                            selectedLabelColor = PureBlack,
                            containerColor = SurfacePanel,
                            labelColor = MutedSilver
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        // CameraX Viewport + Alignment Overlay
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfacePanel)
                    .border(2.dp, if (uiState.isRecording) AlertRed else SurfaceBorder, RoundedCornerShape(20.dp))
            ) {
                if (hasCameraPermission) {
                    val previewView = remember {
                        PreviewView(context).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        }
                    }

                    DisposableEffect(lifecycleOwner, useFrontCamera) {
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                        val executor = ContextCompat.getMainExecutor(context)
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

                                val cameraInfo = provider.getCameraInfo(selector)
                                val highSpeedCaps = Recorder.getHighSpeedVideoCapabilities(cameraInfo)
                                var boundHighSpeed = false

                                if (highSpeedCaps != null) {
                                    val qualities = highSpeedCaps.getSupportedQualities(DynamicRange.SDR)
                                    val preferredQuality = qualities.firstOrNull {
                                        it == Quality.FHD || it == Quality.HD
                                    } ?: qualities.firstOrNull()

                                    if (preferredQuality != null) {
                                        val hsPreview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val hsRecorder = Recorder.Builder()
                                            .setQualitySelector(QualitySelector.from(preferredQuality))
                                            .build()
                                        val hsVideoCapture = VideoCapture.withOutput(hsRecorder)
                                        val configBuilder = HighSpeedVideoSessionConfig.Builder(hsVideoCapture)
                                            .setPreview(hsPreview)
                                            .setSlowMotionEnabled(false)

                                        val ranges = cameraInfo.getSupportedFrameRateRanges(configBuilder.build())
                                        val bestRange = ranges.maxByOrNull { it.upper }
                                        if (bestRange != null) {
                                            configBuilder.setFrameRateRange(bestRange)
                                            provider.bindToLifecycle(lifecycleOwner, selector, configBuilder.build())
                                            videoCapture = hsVideoCapture
                                            onDetectedFps(bestRange.upper)
                                            boundHighSpeed = true
                                        }
                                    }
                                }

                                if (!boundHighSpeed) {
                                    val cam2Info = Camera2CameraInfo.from(cameraInfo)
                                    val aeRanges = cam2Info.getCameraCharacteristic(
                                        android.hardware.camera2.CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES
                                    )
                                    val bestStandardRange: Range<Int>? = aeRanges?.maxByOrNull { it.upper }

                                    val previewBuilder = Preview.Builder()
                                    if (bestStandardRange != null) {
                                        Camera2Interop.Extender(previewBuilder).setCaptureRequestOption(
                                            CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                                            bestStandardRange
                                        )
                                        onDetectedFps(bestStandardRange.upper)
                                    } else {
                                        onDetectedFps(30)
                                    }

                                    val preview = previewBuilder.build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val recorder = Recorder.Builder()
                                        .setQualitySelector(QualitySelector.from(Quality.HD))
                                        .build()
                                    val vc = VideoCapture.withOutput(recorder)
                                    provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                                    videoCapture = vc
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "CameraX binding failed", e)
                            }
                        }, executor)

                        onDispose {
                            boundProvider?.unbindAll()
                        }
                    }

                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (showGuide) {
                        CaptureAlignmentGuideOverlay(
                            handedness = profile.handedness,
                            cameraViewAngle = uiState.cameraAngle
                        )
                    }

                    // Top camera overlay controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = PureBlack.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = "${profile.handedness.shortCode} • ${uiState.cameraAngle.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { showGuide = !showGuide },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(PureBlack.copy(alpha = 0.75f))
                            ) {
                                Icon(
                                    imageVector = if (showGuide) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle alignment overlay",
                                    tint = CrispWhite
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
                                    contentDescription = "Switch front or back camera",
                                    tint = CrispWhite
                                )
                            }
                        }
                    }

                    if (uiState.isRecording) {
                        Surface(
                            color = AlertRed,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp)
                        ) {
                            Text(
                                text = "REC 00:%02d".format(uiState.recordingElapsedSec),
                                style = MaterialTheme.typography.labelLarge,
                                color = CrispWhite,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else {
                    // Permission explanation card
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = NeonGreen,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "High-Speed Swing Capture",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrispWhite
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Camera and Microphone permissions let CaddieLab record up to 120/240 FPS swing clips with mirrored alignment guides.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onRequestPermissions,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("grant_swing_camera_button")
                        ) {
                            Text("Enable Camera & Mic", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Record & Import Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (!hasCameraPermission) {
                            onRequestPermissions()
                            return@Button
                        }
                        if (uiState.isRecording) {
                            activeRecording?.stop()
                            activeRecording = null
                            onRecordingStateChanged(false, 0)
                        } else {
                            val vc = videoCapture ?: return@Button
                            val outputFile = createOutputFile()
                            val outputOptions = FileOutputOptions.Builder(outputFile).build()
                            var prep = vc.output.prepareRecording(context, outputOptions)
                            if (hasAudioPermission) {
                                prep = prep.withAudioEnabled()
                            }
                            activeRecording = prep.start(ContextCompat.getMainExecutor(context)) { event ->
                                when (event) {
                                    is VideoRecordEvent.Start -> onRecordingStateChanged(true, 0)
                                    is VideoRecordEvent.Finalize -> {
                                        onRecordingStateChanged(false, 0)
                                        if (!event.hasError()) {
                                            onVideoRecorded(Uri.fromFile(outputFile))
                                        } else {
                                            Log.e(TAG, "Recording finalize error: ${event.error}")
                                        }
                                    }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isRecording) AlertRed else NeonGreen,
                        contentColor = if (uiState.isRecording) CrispWhite else PureBlack
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(56.dp)
                        .testTag("record_swing_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.isRecording) "STOP REC" else "RECORD SWING",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onImportVideo,
                    border = BorderStroke(1.5.dp, TelemetryCyan),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TelemetryCyan),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("import_video_button")
                ) {
                    Icon(Icons.Default.VideoFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("IMPORT", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Saved Offline Clips Strip
        if (savedClips.isNotEmpty()) {
            item {
                Text(
                    text = "LOCAL SWING VAULT (${savedClips.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSilver
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(savedClips, key = { it.id }) { clip ->
                        Card(
                            onClick = { onSelectSavedClip(clip) },
                            colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                            border = BorderStroke(
                                1.dp,
                                if (clip.aiPriorityFix != null) NeonGreen.copy(alpha = 0.7f) else SurfaceBorder
                            ),
                            modifier = Modifier.width(168.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = clip.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrispWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${clip.recordedFps} FPS • ${if (clip.aiPriorityFix != null) "AI Analyzed" else "Tap to Review"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (clip.aiPriorityFix != null) NeonGreen else MutedSilver
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewAndAnalyzeSubScreen(
    uiState: SwingLabUiState,
    profile: GolferProfile,
    savedClips: List<SwingClipEntity>,
    isSpeaking: Boolean,
    onImportVideo: () -> Unit,
    onSelectClip: (SwingClipEntity) -> Unit,
    onDeleteClip: (SwingClipEntity) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onAnalyzeClick: (Float?, Float?, Float?) -> Unit,
    onSpeakCue: (String) -> Unit,
    onSaveActiveCue: (String) -> Unit
) {
    val context = LocalContext.current
    val activeClip = uiState.activeClip

    val measurementState = remember(profile.handedness) {
        SwingMeasurementState(profile.handedness)
    }
    var activeTool by remember { mutableStateOf(OverlayMeasurementTool.SPINE_ANGLE) }
    var showOverlay by remember { mutableStateOf(true) }

    if (activeClip == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.SlowMotionVideo,
                contentDescription = null,
                tint = NeonGreen,
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No Swing Clip Loaded",
                style = MaterialTheme.typography.headlineMedium,
                color = CrispWhite
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Record a high-speed swing in Capture mode or import a slow-motion video from your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSilver
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onImportVideo,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Default.VideoFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import Slow-Motion Video", style = MaterialTheme.typography.labelLarge)
            }
        }
        return
    }

    val exoPlayer = remember(activeClip.id) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            setMediaItem(MediaItem.fromUri(Uri.parse(activeClip.videoUri)))
            prepare()
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }

    LaunchedEffect(uiState.playbackSpeed, exoPlayer) {
        exoPlayer.playbackParameters = PlaybackParameters(uiState.playbackSpeed)
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 1L
            delay(50L)
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // Clip switcher strip
        if (savedClips.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedClips, key = { it.id }) { clip ->
                        val selected = clip.id == activeClip.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonGreenDim else SurfacePanel,
                            border = BorderStroke(1.dp, if (selected) NeonGreen else SurfaceBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { onSelectClip(clip) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = clip.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) NeonGreen else CrispWhite
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Delete clip",
                                    tint = MutedSilver,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { onDeleteClip(clip) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Video Player + Interactive Angle & COM Measurement Overlay
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(PureBlack)
                    .border(1.5.dp, SurfaceBorder, RoundedCornerShape(18.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player != exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                InteractiveSwingMeasurementOverlay(
                    measurementState = measurementState,
                    activeTool = activeTool,
                    handedness = profile.handedness,
                    showOverlay = showOverlay
                )
            }
        }

        // Slow-motion Scrubber + Frame Step + Speed Buttons
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                border = BorderStroke(1.dp, SurfaceBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${currentPosMs}ms / ${durationMs}ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonGreen
                        )
                        Text(
                            text = "Speed ${uiState.playbackSpeed}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = TelemetryCyan
                        )
                    }

                    Slider(
                        value = currentPosMs.toFloat(),
                        onValueChange = { pos ->
                            exoPlayer.pause()
                            exoPlayer.seekTo(pos.toLong())
                        },
                        valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = NeonGreen,
                            activeTrackColor = NeonGreen,
                            inactiveTrackColor = SurfaceBorder
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Frame step back (-33ms)
                        OutlinedButton(
                            onClick = {
                                exoPlayer.pause()
                                exoPlayer.seekTo((exoPlayer.currentPosition - 33L).coerceAtLeast(0L))
                            },
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Replay5, contentDescription = "Step back 1 frame", tint = CrispWhite)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("-1F", style = MaterialTheme.typography.labelMedium, color = CrispWhite)
                        }

                        // Play / Pause
                        Button(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play"
                            )
                        }

                        // Frame step forward (+33ms)
                        OutlinedButton(
                            onClick = {
                                exoPlayer.pause()
                                exoPlayer.seekTo((exoPlayer.currentPosition + 33L).coerceAtMost(durationMs))
                            },
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("+1F", style = MaterialTheme.typography.labelMedium, color = CrispWhite)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.Forward5, contentDescription = "Step forward 1 frame", tint = CrispWhite)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.25f, 0.5f, 1.0f).forEach { speed ->
                            val selected = uiState.playbackSpeed == speed
                            FilterChip(
                                selected = selected,
                                onClick = { onSpeedSelected(speed) },
                                label = { Text("${speed}x", style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TelemetryCyan,
                                    selectedLabelColor = PureBlack,
                                    containerColor = SurfaceHighlight,
                                    labelColor = CrispWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            )
                        }
                    }
                }
            }
        }

        // Biomechanical Measurement Tools Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OverlayMeasurementTool.entries.forEach { tool ->
                    val selected = activeTool == tool
                    FilterChip(
                        selected = selected,
                        onClick = {
                            activeTool = tool
                            showOverlay = true
                        },
                        label = { Text(tool.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonGreen,
                            selectedLabelColor = PureBlack,
                            containerColor = SurfacePanel,
                            labelColor = CrispWhite
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
                IconButton(
                    onClick = { showOverlay = !showOverlay },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (showOverlay) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Toggle overlays",
                        tint = CrispWhite
                    )
                }
                IconButton(
                    onClick = { measurementState.reset(profile.handedness) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset measurements",
                        tint = AlertAmber
                    )
                }
            }
        }

        // Primary Gemini Analysis CTA
        item {
            Button(
                onClick = {
                    onAnalyzeClick(
                        measurementState.spineAngleDegrees(),
                        measurementState.hipToShoulderTurnDegrees(),
                        measurementState.comSwayPercentTowardTarget(profile.handedness)
                    )
                },
                enabled = uiState.analysisState !is AnalysisUiState.Analyzing,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("analyze_swing_gemini_button")
            ) {
                if (uiState.analysisState is AnalysisUiState.Analyzing) {
                    CircularProgressIndicator(
                        color = PureBlack,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("ANALYZING KINEMATICS...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ANALYZE SWING WITH GEMINI", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Analysis Result / Error
        when (val state = uiState.analysisState) {
            is AnalysisUiState.Error -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                        border = BorderStroke(1.5.dp, AlertRed)
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertRed,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is AnalysisUiState.Success -> {
                item {
                    GeminiCoachingBreakdownCard(
                        result = state.result,
                        isSpeaking = isSpeaking,
                        cueSavedBanner = uiState.cueSavedBanner,
                        onSpeakCue = onSpeakCue,
                        onSaveActiveCue = onSaveActiveCue
                    )
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun GeminiCoachingBreakdownCard(
    result: SwingAnalysisResult,
    isSpeaking: Boolean,
    cueSavedBanner: Boolean,
    onSpeakCue: (String) -> Unit,
    onSaveActiveCue: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // ONLY ONE Prioritized Mechanical Fix
        Card(
            colors = CardDefaults.cardColors(containerColor = NeonGreenDim.copy(alpha = 0.45f)),
            border = BorderStroke(2.dp, NeonGreen)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "PRIORITY #1 MECHANICAL FIX",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonGreen
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = result.prioritizedFix,
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = PureBlack,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SurfaceBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "SWING FEEL CUE",
                            style = MaterialTheme.typography.labelSmall,
                            color = TelemetryCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "\"${result.swingFeelCue}\"",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSpeakCue("${result.prioritizedFix}. Swing feel: ${result.swingFeelCue}")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tts_coaching_cue_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSpeaking) "STOP TTS" else "READ ALOUD", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = { onSaveActiveCue(result.swingFeelCue) },
                        border = BorderStroke(1.dp, TelemetryCyan),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TelemetryCyan),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_hud_cue_button")
                    ) {
                        Icon(
                            imageVector = if (cueSavedBanner) Icons.Default.CheckCircle else Icons.Default.BookmarkAdded,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (cueSavedBanner) "SAVED TO HUD" else "SET HUD CUE", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 3-Minute Range Drill
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfacePanel),
            border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.7f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "3-MINUTE RANGE DRILL",
                    style = MaterialTheme.typography.labelLarge,
                    color = AlertAmber
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = result.threeMinuteDrill,
                    style = MaterialTheme.typography.bodyLarge,
                    color = CrispWhite
                )
            }
        }

        // Kinetic Sequencing & Weight Shift
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfacePanel),
            border = BorderStroke(1.dp, SurfaceBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "KINETIC SEQUENCING & WEIGHT SHIFT",
                    style = MaterialTheme.typography.labelLarge,
                    color = TelemetryCyan
                )
                Text(
                    text = "Sequence: ${result.kineticSequencing}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrispWhite
                )
                Text(
                    text = "Weight Shift: ${result.weightShiftAnalysis}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
            }
        }

        // 5 Checkpoints
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfacePanel),
            border = BorderStroke(1.dp, SurfaceBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "5 SWING CHECKPOINTS",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonGreen
                )
                result.checkpoints.forEach { cp ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElevatedBlackSurface)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cp.phase, style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                            Text(cp.timestampHint, style = MaterialTheme.typography.labelSmall, color = TelemetryCyan)
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(cp.observation, style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
                    }
                }
            }
        }
    }
}

private val ElevatedBlackSurface = Color(0xFF0A0D0B)

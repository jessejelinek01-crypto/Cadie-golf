package com.example.ui.hud

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import java.util.Locale

@Composable
fun HudScreen(
    viewModel: HudViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    // Keep display awake during round for smart glasses mirroring
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (hasLocationPermission) {
            viewModel.measureDistanceToPin()
        }
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                viewModel.setVoiceListening(false)
            }
            override fun onError(error: Int) {
                viewModel.setVoiceListening(false)
            }
            override fun onResults(results: Bundle?) {
                viewModel.setVoiceListening(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    viewModel.processVoiceCommand(spoken)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted && speechRecognizer != null) {
            startSpeechListening(speechRecognizer, viewModel)
        }
    }

    val playsLike = state.conditions.playsLikeYards()
    val club = state.recommendedClub

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // BLOCK 1: Target Distance & Plays Like Yardage
        Card(
            colors = CardDefaults.cardColors(containerColor = PureBlack),
            border = BorderStroke(2.dp, NeonGreen),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PLAYS LIKE",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonGreen
                    )
                    Surface(
                        color = SurfacePanel,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, SurfaceBorder)
                    ) {
                        Text(
                            text = "${state.profile.handedness.shortCode} • ${state.gpsStatusText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TelemetryCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "$playsLike",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp),
                            color = NeonGreen
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "YDS",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrispWhite,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.adjustTargetYards(-5) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Target -5 yds", tint = CrispWhite)
                        }
                        Text(
                            text = "RAW ${state.conditions.targetYards}y",
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedSilver
                        )
                        IconButton(
                            onClick = { viewModel.adjustTargetYards(5) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Target +5 yds", tint = CrispWhite)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Wind, Slope & GPS quick controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { viewModel.cycleWindDirection() },
                        color = SurfacePanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SurfaceBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(Icons.Default.Air, contentDescription = null, tint = TelemetryCyan, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${state.conditions.windMph}mph ${state.conditions.windDirection.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispWhite
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val nextElev = when {
                                state.conditions.elevationFeet >= 30 -> -20
                                else -> state.conditions.elevationFeet + 10
                            }
                            viewModel.adjustElevationFeet(nextElev - state.conditions.elevationFeet)
                        },
                        color = SurfacePanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SurfaceBorder),
                        modifier = Modifier
                            .weight(0.75f)
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(Icons.Default.Terrain, contentDescription = null, tint = AlertAmber, modifier = Modifier.size(18.dp))
                            val sign = if (state.conditions.elevationFeet > 0) "+" else ""
                            Text(
                                text = "${sign}${state.conditions.elevationFeet}ft",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (hasLocationPermission) {
                                viewModel.pinGreenLocation()
                            } else {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        border = BorderStroke(1.dp, TelemetryCyan),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TelemetryCyan),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hud_pin_gps_button")
                    ) {
                        Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.gpsPinSet) "RE-PIN GREEN" else "PIN GREEN GPS", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        onClick = {
                            if (hasLocationPermission) {
                                viewModel.measureDistanceToPin()
                            } else {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        border = BorderStroke(1.dp, NeonGreen),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hud_measure_gps_button")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GPS YARDAGE", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // BLOCK 2: Recommended Club
        Card(
            colors = CardDefaults.cardColors(containerColor = PureBlack),
            border = BorderStroke(2.dp, TelemetryCyan),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECOMMENDED CLUB",
                        style = MaterialTheme.typography.labelLarge,
                        color = TelemetryCyan
                    )
                    FilterChip(
                        selected = state.useStingerDistance,
                        onClick = { viewModel.toggleStingerMode() },
                        label = {
                            Text(
                                text = if (state.useStingerDistance) "STINGER ON" else "STOCK FLIGHT",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AlertAmber,
                            selectedLabelColor = PureBlack,
                            containerColor = SurfacePanel,
                            labelColor = CrispWhite
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = club?.name?.uppercase() ?: "--",
                            style = MaterialTheme.typography.displayMedium,
                            color = CrispWhite
                        )
                        val carryVal = if (state.useStingerDistance) club?.stingerCarryYards else club?.stockCarryYards
                        Text(
                            text = "Carry ${carryVal ?: "--"}y • Miss: ${club?.typicalMiss ?: "--"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonGreen
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.stepClub(1) },
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("-1", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                        }
                        OutlinedButton(
                            onClick = { viewModel.stepClub(-1) },
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("+1", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                        }
                    }
                }
            }
        }

        // BLOCK 3: Single Active Swing Cue
        Card(
            colors = CardDefaults.cardColors(containerColor = PureBlack),
            border = BorderStroke(2.dp, CrispWhite),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.readActiveCue() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ACTIVE SWING CUE",
                        style = MaterialTheme.typography.labelLarge,
                        color = AlertAmber
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.profile.activeSwingCue,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                IconButton(
                    onClick = { viewModel.readActiveCue() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Read swing cue aloud",
                        tint = NeonGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // BLOCK 4: Hands-Free Voice Command Mic Button
        Button(
            onClick = {
                if (!hasMicPermission) {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else if (speechRecognizer != null) {
                    if (state.isListeningVoice) {
                        speechRecognizer.stopListening()
                        viewModel.setVoiceListening(false)
                    } else {
                        startSpeechListening(speechRecognizer, viewModel)
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isListeningVoice) AlertRed else NeonGreen,
                contentColor = if (state.isListeningVoice) CrispWhite else PureBlack
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .testTag("hud_voice_command_button")
        ) {
            Icon(
                imageVector = if (state.isListeningVoice) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = "Voice Command Mic",
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (state.isListeningVoice) "LISTENING FOR COMMAND..." else "VOICE COMMAND MIC",
                style = MaterialTheme.typography.titleLarge
            )
        }

        Text(
            text = state.lastVoiceCommandFeedback,
            style = MaterialTheme.typography.labelMedium,
            color = MutedSilver,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

private fun startSpeechListening(
    recognizer: SpeechRecognizer,
    viewModel: HudViewModel
) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }
    viewModel.setVoiceListening(true)
    recognizer.startListening(intent)
}

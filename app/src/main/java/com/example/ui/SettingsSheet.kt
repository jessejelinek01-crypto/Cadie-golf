package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.GolferProfile
import com.example.data.Handedness
import com.example.data.SkillLevel
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElevatedBlack
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceHighlight
import com.example.ui.theme.SurfacePanel
import com.example.ui.theme.TelemetryCyan
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GolferSettingsSheet(
    profile: GolferProfile,
    onDismiss: () -> Unit,
    onHandednessChange: (Handedness) -> Unit,
    onHeightChange: (Int) -> Unit,
    onSkillLevelChange: (SkillLevel) -> Unit,
    onActiveCueSave: (String) -> Unit
) {
    val context = LocalContext.current
    var cueDraft by remember(profile.activeSwingCue) { mutableStateOf(profile.activeSwingCue) }

    var camGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var locGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        camGranted = result[Manifest.permission.CAMERA] == true || camGranted
        micGranted = result[Manifest.permission.RECORD_AUDIO] == true || micGranted
        locGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true || locGranted
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ElevatedBlack,
        contentColor = CrispWhite
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GOLFER PROFILE & CALIBRATION",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonGreen
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close settings", tint = CrispWhite)
                    }
                }
            }

            // Handedness Toggle (Left-Handed default)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Swinging Side (Mirrors Guides & AI Lead/Trail)", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Handedness.entries.forEach { side ->
                            val selected = profile.handedness == side
                            FilterChip(
                                selected = selected,
                                onClick = { onHandednessChange(side) },
                                label = {
                                    Text("${side.label} (${side.shortCode})", style = MaterialTheme.typography.labelMedium)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonGreen,
                                    selectedLabelColor = PureBlack,
                                    containerColor = SurfacePanel,
                                    labelColor = CrispWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("handedness_${side.shortCode}")
                            )
                        }
                    }
                }
            }

            // Height Calibration
            item {
                val feet = profile.heightInches / 12
                val inches = profile.heightInches % 12
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Golfer Height (Kinematic Scale)", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                        Text("$feet' $inches\" (${profile.heightInches} in)", style = MaterialTheme.typography.labelLarge, color = TelemetryCyan)
                    }
                    Slider(
                        value = profile.heightInches.toFloat(),
                        onValueChange = { onHeightChange(it.roundToInt()) },
                        valueRange = 58f..80f,
                        colors = SliderDefaults.colors(
                            thumbColor = TelemetryCyan,
                            activeTrackColor = TelemetryCyan,
                            inactiveTrackColor = SurfaceBorder
                        )
                    )
                }
            }

            // Skill Level
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Skill Level", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SkillLevel.entries) { level ->
                            FilterChip(
                                selected = profile.skillLevel == level,
                                onClick = { onSkillLevelChange(level) },
                                label = {
                                    Text("${level.label} (${level.handicapHint})", style = MaterialTheme.typography.labelSmall)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TelemetryCyan,
                                    selectedLabelColor = PureBlack,
                                    containerColor = SurfacePanel,
                                    labelColor = CrispWhite
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            }

            // Active Swing Cue Editor
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Active HUD Swing Cue", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
                    OutlinedTextField(
                        value = cueDraft,
                        onValueChange = { cueDraft = it },
                        singleLine = false,
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonGreen,
                            unfocusedBorderColor = SurfaceBorder,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onActiveCueSave(cueDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_settings_cue_button")
                    ) {
                        Text("SAVE ACTIVE SWING CUE", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Permissions Summary Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                    border = BorderStroke(1.dp, SurfaceBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = AlertAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("SENSOR & PRIVACY PERMISSIONS", style = MaterialTheme.typography.labelLarge, color = AlertAmber)
                        }
                        PermissionStatusLine("Camera (High-speed Swing Lab & Live Coach)", camGranted)
                        PermissionStatusLine("Microphone (Live Coach & HUD Voice Commands)", micGranted)
                        PermissionStatusLine("Location (GPS Yardage & Wind in HUD Mode)", locGranted)
                        Text(
                            text = "Gallery video imports use Android's zero-permission Photo Picker so broad media permissions are never requested.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )
                        Button(
                            onClick = {
                                permissionsLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.CAMERA,
                                        Manifest.permission.RECORD_AUDIO,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SurfaceHighlight, contentColor = NeonGreen),
                            border = BorderStroke(1.dp, NeonGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("REQUEST ALL COURSE PERMISSIONS", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusLine(label: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CrispWhite,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (granted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Granted",
                    tint = NeonGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = if (granted) "READY" else "NEEDED",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) NeonGreen else AlertAmber
            )
        }
    }
}

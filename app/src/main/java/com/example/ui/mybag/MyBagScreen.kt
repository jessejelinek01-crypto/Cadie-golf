package com.example.ui.mybag

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GolfCourse
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ClubDispersionStats
import com.example.data.GolfClubEntity
import com.example.data.Handedness
import com.example.data.ShotLogEntity
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElevatedBlack
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonGreenDim
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceHighlight
import com.example.ui.theme.SurfacePanel
import com.example.ui.theme.TelemetryCyan
import kotlin.math.abs
import kotlin.math.roundToInt

private val MISS_BIAS_OPTIONS = listOf(
    "Left / Pull",
    "Right / Fade",
    "Thin",
    "Fat",
    "Straight"
)

private val SHOT_SHAPES = listOf(
    "Straight",
    "Pull",
    "Draw",
    "Fade",
    "Push",
    "Thin",
    "Fat"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyBagScreen(
    viewModel: MyBagViewModel,
    modifier: Modifier = Modifier
) {
    val clubsWithStats by viewModel.clubsWithStats.collectAsStateWithLifecycle()
    val selectedClubId by viewModel.selectedClubId.collectAsStateWithLifecycle()
    val profile by viewModel.golferProfile.collectAsStateWithLifecycle()

    val selectedClubEntry = clubsWithStats.firstOrNull { it.club.id == selectedClubId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .padding(horizontal = 16.dp)
    ) {
        // Bag Header Summary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "14-CLUB BAG & DISPERSION",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
                Text(
                    text = "${profile.handedness.label} • Tap a club for cone & shot log",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
            }
            Surface(
                color = NeonGreenDim,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NeonGreen)
            ) {
                Text(
                    text = "${clubsWithStats.sumOf { it.shots.size }} SHOTS",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonGreen,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            items(clubsWithStats, key = { it.club.id }) { entry ->
                ClubBagCard(
                    entry = entry,
                    onClick = { viewModel.selectClub(entry.club.id) }
                )
            }
        }
    }

    if (selectedClubEntry != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectClub(null) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ElevatedBlack,
            contentColor = CrispWhite
        ) {
            ClubDetailAndDispersionSheet(
                entry = selectedClubEntry,
                handedness = profile.handedness,
                onClose = { viewModel.selectClub(null) },
                onSaveMetrics = { stock, total, stinger, miss ->
                    viewModel.updateClubMetrics(selectedClubEntry.club, stock, total, stinger, miss)
                },
                onLogShot = { carry, offline, shape ->
                    viewModel.logShot(selectedClubEntry.club.id, carry, offline, shape)
                },
                onDeleteShot = viewModel::deleteShot,
                onClearShots = { viewModel.clearShotsForClub(selectedClubEntry.club.id) }
            )
        }
    }
}

@Composable
private fun ClubBagCard(
    entry: ClubWithStats,
    onClick: () -> Unit
) {
    val club = entry.club
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = SurfacePanel),
        border = BorderStroke(1.dp, SurfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("club_card_${club.shortCode}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = NeonGreenDim,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.7f)),
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = club.shortCode,
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonGreen
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = club.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Miss: ${club.typicalMiss} • Stinger ${club.stingerCarryYards}y",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
                if (entry.stats.shotCount > 0) {
                    val avgOff = entry.stats.avgOfflineYards
                    val dirLabel = when {
                        avgOff < -1.0 -> "${abs(avgOff).roundToInt()}y L"
                        avgOff > 1.0 -> "${avgOff.roundToInt()}y R"
                        else -> "On Line"
                    }
                    Text(
                        text = "${entry.stats.shotCount} logged • Avg ${entry.stats.avgCarryYards.roundToInt()}y ($dirLabel)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetryCyan
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${club.stockCarryYards}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NeonGreen
                )
                Text(
                    text = "TOT ${club.totalYards}y",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver
                )
            }
        }
    }
}

@Composable
private fun ClubDetailAndDispersionSheet(
    entry: ClubWithStats,
    handedness: Handedness,
    onClose: () -> Unit,
    onSaveMetrics: (Int, Int, Int, String) -> Unit,
    onLogShot: (Int, Int, String) -> Unit,
    onDeleteShot: (Long) -> Unit,
    onClearShots: () -> Unit
) {
    val club = entry.club
    var stockCarry by remember(club.id) { mutableIntStateOf(club.stockCarryYards) }
    var totalYards by remember(club.id) { mutableIntStateOf(club.totalYards) }
    var stingerCarry by remember(club.id) { mutableIntStateOf(club.stingerCarryYards) }
    var typicalMiss by remember(club.id) { mutableStateOf(club.typicalMiss) }

    var logCarry by remember(club.id) { mutableIntStateOf(club.stockCarryYards) }
    var logOffline by remember(club.id) { mutableIntStateOf(0) }
    var logShape by remember(club.id) { mutableStateOf("Straight") }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GolfCourse, contentDescription = null, tint = NeonGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${club.name} (${club.loftDegrees.toInt()}°)",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CrispWhite
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = CrispWhite)
                }
            }
        }

        // Visual Dispersion Cone
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                border = BorderStroke(1.dp, SurfaceBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DISPERSION CONE (${entry.stats.shotCount} SHOTS)",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonGreen
                        )
                        if (entry.shots.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlertRed,
                                modifier = Modifier
                                    .clickable { onClearShots() }
                                    .padding(4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    DispersionConeCanvas(
                        club = club,
                        shots = entry.shots,
                        stats = entry.stats,
                        handedness = handedness,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PureBlack)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
                    )
                }
            }
        }

        // Quick Shot Logger
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                border = BorderStroke(1.5.dp, NeonGreen.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "QUICK SHOT LOGGER",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonGreen
                    )

                    // Carry stepper
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Actual Carry", style = MaterialTheme.typography.bodyLarge, color = CrispWhite)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { logCarry = (logCarry - 2).coerceAtLeast(1) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease carry", tint = CrispWhite)
                            }
                            Text(
                                text = "$logCarry yds",
                                style = MaterialTheme.typography.titleLarge,
                                color = NeonGreen
                            )
                            IconButton(
                                onClick = { logCarry = (logCarry + 2).coerceAtMost(380) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase carry", tint = CrispWhite)
                            }
                        }
                    }

                    // Offline dispersion slider
                    val offlineLabel = when {
                        logOffline < 0 -> "${abs(logOffline)} yds LEFT"
                        logOffline > 0 -> "$logOffline yds RIGHT"
                        else -> "ON TARGET LINE (0 yds)"
                    }
                    Text(
                        text = "Offline: $offlineLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = TelemetryCyan
                    )
                    Slider(
                        value = logOffline.toFloat(),
                        onValueChange = { logOffline = it.roundToInt() },
                        valueRange = -30f..30f,
                        colors = SliderDefaults.colors(
                            thumbColor = TelemetryCyan,
                            activeTrackColor = TelemetryCyan,
                            inactiveTrackColor = SurfaceBorder
                        )
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SHOT_SHAPES) { shape ->
                            FilterChip(
                                selected = logShape == shape,
                                onClick = { logShape = shape },
                                label = { Text(shape, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TelemetryCyan,
                                    selectedLabelColor = PureBlack,
                                    containerColor = SurfaceHighlight,
                                    labelColor = CrispWhite
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { onLogShot(logCarry, logOffline, logShape) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("log_shot_button")
                    ) {
                        Text("LOG SHOT TO DISPERSION CONE", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Club Yardage & Miss Bias Calibration
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfacePanel),
                border = BorderStroke(1.dp, SurfaceBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = AlertAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CLUB CALIBRATION", style = MaterialTheme.typography.labelLarge, color = AlertAmber)
                    }

                    DistanceStepperRow("Stock Carry", stockCarry) { stockCarry = it.coerceIn(5, 360) }
                    DistanceStepperRow("Total Distance", totalYards) { totalYards = it.coerceIn(5, 400) }
                    DistanceStepperRow("Stinger / Knockdown", stingerCarry) { stingerCarry = it.coerceIn(5, 340) }

                    Text("Typical Miss Bias", style = MaterialTheme.typography.labelMedium, color = MutedSilver)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MISS_BIAS_OPTIONS) { bias ->
                            FilterChip(
                                selected = typicalMiss == bias,
                                onClick = { typicalMiss = bias },
                                label = { Text(bias, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AlertAmber,
                                    selectedLabelColor = PureBlack,
                                    containerColor = SurfaceHighlight,
                                    labelColor = CrispWhite
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onSaveMetrics(stockCarry, totalYards, stingerCarry, typicalMiss) },
                        border = BorderStroke(1.5.dp, NeonGreen),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_club_calibration_button")
                    ) {
                        Text("SAVE CLUB DISTANCES", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Recent shots list
        if (entry.shots.isNotEmpty()) {
            item {
                Text("RECENT LOGGED SHOTS", style = MaterialTheme.typography.labelMedium, color = MutedSilver)
            }
            items(entry.shots.take(10), key = { it.id }) { shot ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfacePanel)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val offText = when {
                        shot.offlineYards < 0 -> "${abs(shot.offlineYards)}y L"
                        shot.offlineYards > 0 -> "${shot.offlineYards}y R"
                        else -> "Center"
                    }
                    Text(
                        text = "${shot.carryYards} yds • $offText • ${shot.shotShape}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispWhite
                    )
                    IconButton(
                        onClick = { onDeleteShot(shot.id) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete shot", tint = MutedSilver)
                    }
                }
            }
        }
    }
}

@Composable
private fun DistanceStepperRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = CrispWhite)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(value - 2) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease $label", tint = CrispWhite)
            }
            Text("$value y", style = MaterialTheme.typography.labelLarge, color = CrispWhite)
            IconButton(onClick = { onChange(value + 2) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Increase $label", tint = CrispWhite)
            }
        }
    }
}

@Composable
private fun DispersionConeCanvas(
    club: GolfClubEntity,
    shots: List<ShotLogEntity>,
    stats: ClubDispersionStats,
    handedness: Handedness,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val origin = Offset(w * 0.5f, h * 0.90f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

        // Target centerline
        drawLine(
            color = CrispWhite.copy(alpha = 0.35f),
            start = origin,
            end = Offset(w * 0.5f, h * 0.08f),
            strokeWidth = 2f,
            pathEffect = dash
        )

        // Stock carry horizontal reference arc
        val stockY = h * 0.34f
        drawLine(
            color = NeonGreen.copy(alpha = 0.45f),
            start = Offset(w * 0.10f, stockY),
            end = Offset(w * 0.90f, stockY),
            strokeWidth = 2f,
            pathEffect = dash
        )

        // Cone boundaries from tee origin
        val spreadPx = if (stats.shotCount > 0) {
            (stats.lateralSpreadYards.toFloat() / 35f * (w * 0.45f)).coerceIn(30f, w * 0.42f)
        } else {
            w * 0.22f
        }
        val conePath = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(w * 0.5f - spreadPx, h * 0.14f)
            lineTo(w * 0.5f + spreadPx, h * 0.14f)
            close()
        }
        drawPath(conePath, color = NeonGreen.copy(alpha = 0.10f))
        drawLine(
            color = NeonGreen.copy(alpha = 0.4f),
            start = origin,
            end = Offset(w * 0.5f - spreadPx, h * 0.14f),
            strokeWidth = 1.5f
        )
        drawLine(
            color = NeonGreen.copy(alpha = 0.4f),
            start = origin,
            end = Offset(w * 0.5f + spreadPx, h * 0.14f),
            strokeWidth = 1.5f
        )

        val refCarry = club.stockCarryYards.coerceAtLeast(10).toFloat()
        val pxPerYardX = (w * 0.42f) / 30f

        // Shaded dispersion ellipse around mean landing zone
        if (stats.shotCount > 0) {
            val meanX = w * 0.5f + stats.avgOfflineYards.toFloat() * pxPerYardX
            val meanY = (stockY - ((stats.avgCarryYards.toFloat() - refCarry) / refCarry) * (h * 0.45f))
                .coerceIn(h * 0.12f, h * 0.82f)
            val rx = (stats.lateralSpreadYards.toFloat() * 1.5f * pxPerYardX).coerceIn(22f, w * 0.40f)
            val ry = ((stats.depthSpreadYards.toFloat() / refCarry) * h * 0.7f).coerceIn(18f, h * 0.24f)

            drawOval(
                color = TelemetryCyan.copy(alpha = 0.20f),
                topLeft = Offset(meanX - rx, meanY - ry),
                size = Size(rx * 2f, ry * 2f)
            )
            drawOval(
                color = TelemetryCyan,
                topLeft = Offset(meanX - rx, meanY - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 2.5f)
            )
        }

        // Individual shot dots
        shots.forEach { shot ->
            val sx = (w * 0.5f + shot.offlineYards * pxPerYardX).coerceIn(16f, w - 16f)
            val sy = (stockY - ((shot.carryYards - refCarry) / refCarry) * (h * 0.45f))
                .coerceIn(16f, h - 20f)
            drawCircle(color = NeonGreen, radius = 7f, center = Offset(sx, sy))
            drawCircle(color = PureBlack, radius = 2.5f, center = Offset(sx, sy))
        }

        val leftLabel = if (handedness == Handedness.LEFT) "L (PULL)" else "L (HOOK/PULL)"
        val rightLabel = if (handedness == Handedness.LEFT) "R (FADE/PUSH)" else "R (SLICE)"
        val labelStyle = TextStyle(
            color = MutedSilver,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFontFamily
        )
        drawText(textMeasurer, leftLabel, Offset(12f, h - 22f), labelStyle)
        drawText(textMeasurer, rightLabel, Offset(w - 115f, h - 22f), labelStyle)
        drawText(
            textMeasurer,
            "TARGET ${club.stockCarryYards}y",
            Offset(12f, stockY - 20f),
            labelStyle.copy(color = NeonGreen)
        )
    }
}

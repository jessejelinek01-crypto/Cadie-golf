package com.example.ui.swinglab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.data.Handedness
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.TelemetryCyan
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

enum class OverlayMeasurementTool(val label: String) {
    SPINE_ANGLE("Spine"),
    TURN_X_FACTOR("Turn"),
    COM_SWAY("COM Sway"),
    FREEHAND("Draw")
}

class SwingMeasurementState(handedness: Handedness) {
    // Normalized [0f..1f] coordinates so overlays adapt cleanly to any video aspect ratio
    private val isLeft = handedness == Handedness.LEFT

    var spineBase by mutableStateOf(Offset(if (isLeft) 0.54f else 0.46f, 0.58f))
    var spineTop by mutableStateOf(Offset(if (isLeft) 0.48f else 0.52f, 0.28f))

    var shoulderA by mutableStateOf(Offset(0.38f, 0.34f))
    var shoulderB by mutableStateOf(Offset(0.62f, 0.32f))
    var hipA by mutableStateOf(Offset(0.42f, 0.56f))
    var hipB by mutableStateOf(Offset(0.58f, 0.56f))

    var comSetupX by mutableStateOf(0.50f)
    var comImpactX by mutableStateOf(if (isLeft) 0.57f else 0.43f)

    val freehandStrokes = mutableStateListOf<List<Offset>>()

    fun spineAngleDegrees(): Float {
        val dx = spineTop.x - spineBase.x
        val dy = spineBase.y - spineTop.y
        return Math.toDegrees(atan2(abs(dx).toDouble(), dy.coerceAtLeast(0.001f).toDouble())).toFloat()
    }

    fun hipToShoulderTurnDegrees(): Float {
        val shoulderAngle = Math.toDegrees(
            atan2((shoulderB.y - shoulderA.y).toDouble(), (shoulderB.x - shoulderA.x).toDouble())
        )
        val hipAngle = Math.toDegrees(
            atan2((hipB.y - hipA.y).toDouble(), (hipB.x - hipA.x).toDouble())
        )
        // Project 2D tilt + foreshortening ratio as a visual turn proxy
        val shoulderLen = hypot((shoulderB.x - shoulderA.x).toDouble(), (shoulderB.y - shoulderA.y).toDouble())
        val hipLen = hypot((hipB.x - hipA.x).toDouble(), (hipB.y - hipA.y).toDouble())
        val ratioFactor = ((1.0 - (shoulderLen / hipLen.coerceAtLeast(0.05)).coerceIn(0.3, 1.4)) * 45.0).coerceAtLeast(0.0)
        return (abs(shoulderAngle - hipAngle) + ratioFactor).toFloat().coerceIn(0f, 90f)
    }

    fun comSwayPercentTowardTarget(handedness: Handedness): Float {
        // For Left-Handed face-on, target is toward +X (right side of screen)
        val rawDelta = (comImpactX - comSetupX) * 100f
        return if (handedness == Handedness.LEFT) rawDelta else -rawDelta
    }

    fun reset(handedness: Handedness) {
        val left = handedness == Handedness.LEFT
        spineBase = Offset(if (left) 0.54f else 0.46f, 0.58f)
        spineTop = Offset(if (left) 0.48f else 0.52f, 0.28f)
        shoulderA = Offset(0.38f, 0.34f)
        shoulderB = Offset(0.62f, 0.32f)
        hipA = Offset(0.42f, 0.56f)
        hipB = Offset(0.58f, 0.56f)
        comSetupX = 0.50f
        comImpactX = if (left) 0.57f else 0.43f
        freehandStrokes.clear()
    }
}

@Composable
fun CaptureAlignmentGuideOverlay(
    handedness: Handedness,
    cameraViewAngle: CameraViewAngle,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
        val isLeft = handedness == Handedness.LEFT

        // Spine / Centerline
        val centerX = w * 0.5f
        drawLine(
            color = NeonGreen.copy(alpha = 0.72f),
            start = Offset(centerX, h * 0.14f),
            end = Offset(centerX, h * 0.90f),
            strokeWidth = 3f,
            pathEffect = dash
        )

        if (cameraViewAngle == CameraViewAngle.FACE_ON) {
            // In Face-On view, Left-Handed golfer swings toward screen RIGHT (+X); Right-Handed toward screen LEFT (-X)
            val ballX = if (isLeft) w * 0.56f else w * 0.44f
            val targetArrowStart = if (isLeft) w * 0.62f else w * 0.38f
            val targetArrowEnd = if (isLeft) w * 0.88f else w * 0.12f

            // Ball position vertical & marker
            drawLine(
                color = TelemetryCyan.copy(alpha = 0.7f),
                start = Offset(ballX, h * 0.62f),
                end = Offset(ballX, h * 0.88f),
                strokeWidth = 2.5f,
                pathEffect = dash
            )
            drawCircle(
                color = NeonGreen,
                radius = 12f,
                center = Offset(ballX, h * 0.84f)
            )
            drawCircle(
                color = CrispWhite,
                radius = 5f,
                center = Offset(ballX, h * 0.84f)
            )

            // Target direction line
            drawLine(
                color = NeonGreen,
                start = Offset(targetArrowStart, h * 0.84f),
                end = Offset(targetArrowEnd, h * 0.84f),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
            val dirSign = if (isLeft) -1f else 1f
            drawLine(
                color = NeonGreen,
                start = Offset(targetArrowEnd, h * 0.84f),
                end = Offset(targetArrowEnd + dirSign * 18f, h * 0.84f - 12f),
                strokeWidth = 4f
            )
            drawLine(
                color = NeonGreen,
                start = Offset(targetArrowEnd, h * 0.84f),
                end = Offset(targetArrowEnd + dirSign * 18f, h * 0.84f + 12f),
                strokeWidth = 4f
            )

            drawLabel(
                textMeasurer,
                if (isLeft) "LH TARGET →" else "← RH TARGET",
                Offset(if (isLeft) w * 0.64f else w * 0.12f, h * 0.78f),
                NeonGreen
            )
            drawLabel(
                textMeasurer,
                "BALL",
                Offset(ballX - 24f, h * 0.87f),
                TelemetryCyan
            )
        } else {
            // Down-the-line view: golfer stands left of target line for LH, right of target line for RH
            val targetLineX = if (isLeft) w * 0.60f else w * 0.40f
            val bodyLineX = if (isLeft) w * 0.42f else w * 0.58f

            drawLine(
                color = NeonGreen.copy(alpha = 0.85f),
                start = Offset(targetLineX, h * 0.20f),
                end = Offset(targetLineX, h * 0.88f),
                strokeWidth = 3.5f
            )
            drawCircle(
                color = NeonGreen,
                radius = 11f,
                center = Offset(targetLineX, h * 0.82f)
            )
            // Swing plane cone guide
            drawLine(
                color = AlertAmber.copy(alpha = 0.65f),
                start = Offset(targetLineX, h * 0.82f),
                end = Offset(bodyLineX, h * 0.30f),
                strokeWidth = 2.5f,
                pathEffect = dash
            )
            drawLabel(
                textMeasurer,
                if (isLeft) "LH DTL TARGET LINE" else "RH DTL TARGET LINE",
                Offset(w * 0.28f, h * 0.15f),
                NeonGreen
            )
        }
    }
}

@Composable
fun InteractiveSwingMeasurementOverlay(
    measurementState: SwingMeasurementState,
    activeTool: OverlayMeasurementTool,
    handedness: Handedness,
    showOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    if (!showOverlay) return
    val textMeasurer = rememberTextMeasurer()

    var activeHandle by remember { mutableStateOf<String?>(null) }
    var activeStroke by remember { mutableStateOf<MutableList<Offset>?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(activeTool, handedness) {
                detectDragGestures(
                    onDragStart = { pos ->
                        val norm = Offset(
                            (pos.x / size.width.toFloat()).coerceIn(0.02f, 0.98f),
                            (pos.y / size.height.toFloat()).coerceIn(0.02f, 0.98f)
                        )
                        if (activeTool == OverlayMeasurementTool.FREEHAND) {
                            val stroke = mutableListOf(norm)
                            activeStroke = stroke
                            measurementState.freehandStrokes.add(stroke)
                            activeHandle = null
                        } else {
                            activeHandle = findClosestHandle(norm, activeTool, measurementState)
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val norm = Offset(
                            (change.position.x / size.width.toFloat()).coerceIn(0.02f, 0.98f),
                            (change.position.y / size.height.toFloat()).coerceIn(0.02f, 0.98f)
                        )
                        if (activeTool == OverlayMeasurementTool.FREEHAND) {
                            activeStroke?.let { stroke ->
                                stroke.add(norm)
                                val idx = measurementState.freehandStrokes.lastIndex
                                if (idx >= 0) {
                                    measurementState.freehandStrokes[idx] = stroke.toList()
                                }
                            }
                        } else {
                            when (activeHandle) {
                                "spineBase" -> measurementState.spineBase = norm
                                "spineTop" -> measurementState.spineTop = norm
                                "shoulderA" -> measurementState.shoulderA = norm
                                "shoulderB" -> measurementState.shoulderB = norm
                                "hipA" -> measurementState.hipA = norm
                                "hipB" -> measurementState.hipB = norm
                                "comSetup" -> measurementState.comSetupX = norm.x
                                "comImpact" -> measurementState.comImpactX = norm.x
                            }
                        }
                    },
                    onDragEnd = {
                        activeHandle = null
                        activeStroke = null
                    }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

        // Draw freehand strokes
        measurementState.freehandStrokes.forEach { points ->
            for (i in 0 until points.size - 1) {
                drawLine(
                    color = AlertAmber,
                    start = Offset(points[i].x * w, points[i].y * h),
                    end = Offset(points[i + 1].x * w, points[i + 1].y * h),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Spine angle vector + vertical reference
        val sBase = Offset(measurementState.spineBase.x * w, measurementState.spineBase.y * h)
        val sTop = Offset(measurementState.spineTop.x * w, measurementState.spineTop.y * h)
        drawLine(
            color = CrispWhite.copy(alpha = 0.4f),
            start = sBase,
            end = Offset(sBase.x, (sBase.y - h * 0.32f).coerceAtLeast(12f)),
            strokeWidth = 2f,
            pathEffect = dash
        )
        drawLine(
            color = NeonGreen,
            start = sBase,
            end = sTop,
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )
        drawHandleNode(sBase, NeonGreen, activeTool == OverlayMeasurementTool.SPINE_ANGLE)
        drawHandleNode(sTop, NeonGreen, activeTool == OverlayMeasurementTool.SPINE_ANGLE)
        drawLabel(
            textMeasurer,
            "SPINE ${measurementState.spineAngleDegrees().toInt()}°",
            Offset((sTop.x + 14f).coerceAtMost(w - 170f), sTop.y),
            NeonGreen
        )

        // Hip-to-Shoulder Turn lines
        val shA = Offset(measurementState.shoulderA.x * w, measurementState.shoulderA.y * h)
        val shB = Offset(measurementState.shoulderB.x * w, measurementState.shoulderB.y * h)
        val hpA = Offset(measurementState.hipA.x * w, measurementState.hipA.y * h)
        val hpB = Offset(measurementState.hipB.x * w, measurementState.hipB.y * h)
        drawLine(color = TelemetryCyan, start = shA, end = shB, strokeWidth = 5f, cap = StrokeCap.Round)
        drawLine(color = AlertAmber, start = hpA, end = hpB, strokeWidth = 5f, cap = StrokeCap.Round)
        if (activeTool == OverlayMeasurementTool.TURN_X_FACTOR) {
            drawHandleNode(shA, TelemetryCyan, true)
            drawHandleNode(shB, TelemetryCyan, true)
            drawHandleNode(hpA, AlertAmber, true)
            drawHandleNode(hpB, AlertAmber, true)
        }
        drawLabel(
            textMeasurer,
            "X-TURN ${measurementState.hipToShoulderTurnDegrees().toInt()}°",
            Offset(18f, 18f),
            TelemetryCyan
        )

        // COM Horizontal Sway proxy lines (Setup vs Impact)
        val setupX = measurementState.comSetupX * w
        val impactX = measurementState.comImpactX * w
        drawLine(
            color = CrispWhite.copy(alpha = 0.7f),
            start = Offset(setupX, h * 0.22f),
            end = Offset(setupX, h * 0.85f),
            strokeWidth = 3f,
            pathEffect = dash
        )
        drawLine(
            color = NeonGreen.copy(alpha = 0.85f),
            start = Offset(impactX, h * 0.22f),
            end = Offset(impactX, h * 0.85f),
            strokeWidth = 3.5f
        )
        if (activeTool == OverlayMeasurementTool.COM_SWAY) {
            drawHandleNode(Offset(setupX, h * 0.72f), CrispWhite, true)
            drawHandleNode(Offset(impactX, h * 0.72f), NeonGreen, true)
        }
        val swayPct = measurementState.comSwayPercentTowardTarget(handedness)
        val swayDir = if (swayPct >= 0f) "FWD" else "BACK"
        drawLabel(
            textMeasurer,
            "COM ${String.format("%.1f", abs(swayPct))}% $swayDir",
            Offset(18f, 52f),
            AlertAmber
        )
    }
}

private fun findClosestHandle(
    norm: Offset,
    tool: OverlayMeasurementTool,
    state: SwingMeasurementState
): String? {
    val candidates = when (tool) {
        OverlayMeasurementTool.SPINE_ANGLE -> listOf(
            "spineBase" to state.spineBase,
            "spineTop" to state.spineTop
        )
        OverlayMeasurementTool.TURN_X_FACTOR -> listOf(
            "shoulderA" to state.shoulderA,
            "shoulderB" to state.shoulderB,
            "hipA" to state.hipA,
            "hipB" to state.hipB
        )
        OverlayMeasurementTool.COM_SWAY -> listOf(
            "comSetup" to Offset(state.comSetupX, 0.72f),
            "comImpact" to Offset(state.comImpactX, 0.72f)
        )
        OverlayMeasurementTool.FREEHAND -> emptyList()
    }
    return candidates.minByOrNull { (_, point) ->
        hypot((norm.x - point.x).toDouble(), (norm.y - point.y).toDouble())
    }?.first
}

private fun DrawScope.drawHandleNode(center: Offset, color: Color, emphasized: Boolean) {
    val radius = if (emphasized) 16f else 9f
    drawCircle(color = Color.Black.copy(alpha = 0.75f), radius = radius + 3f, center = center)
    drawCircle(color = color, radius = radius, center = center)
    drawCircle(color = Color.Black, radius = radius * 0.42f, center = center)
}

private fun DrawScope.drawLabel(
    textMeasurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    color: Color
) {
    drawText(
        textMeasurer = textMeasurer,
        text = text,
        topLeft = topLeft,
        style = TextStyle(
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFontFamily
        )
    )
}

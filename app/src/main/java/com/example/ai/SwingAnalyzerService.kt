package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.example.data.GolferProfile
import com.example.data.Handedness
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

private const val TAG = "SwingAnalyzerService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_VIDEO_BYTES = 16 * 1024 * 1024L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class SwingAnalyzerService(private val context: Context) {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val swingSchema = Schema.obj(
        properties = mapOf(
            "checkpoints" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "phase" to Schema.string(description = "One of: Address, Top of Backswing, Transition/Downswing, Impact, Follow-Through"),
                        "timestampHint" to Schema.string(description = "Approximate frame or time marker in the swing"),
                        "observation" to Schema.string(description = "Concise biomechanical observation for this checkpoint")
                    )
                ),
                description = "Exactly 5 sequential swing checkpoints"
            ),
            "kineticSequencing" to Schema.string(description = "Evaluation of pelvis -> torso -> lead arm -> club kinematic sequence"),
            "weightShiftAnalysis" to Schema.string(description = "Evaluation of center-of-mass pressure shift toward target through impact"),
            "prioritizedFix" to Schema.string(description = "ONLY ONE prioritized mechanical fix — the highest-leverage root issue"),
            "swingFeelCue" to Schema.string(description = "One short, plain-English swing feel cue under 16 words suitable for TTS earbuds"),
            "threeMinuteDrill" to Schema.string(description = "One actionable 3-minute range drill targeting only the single prioritized fix")
        )
    )

    private val coachSystemInstruction = content {
        text(
            """
            You are an elite PGA Tour biomechanics and golf swing coach.
            Analyze the golfer's swing video or frame sequence rigorously.
            CRITICAL COACHING RULES:
            1. Respect the golfer's handedness! For a LEFT-HANDED golfer, the lead side is the RIGHT side (right arm/right hip/right leg toward target) and the trail side is the LEFT side. For a RIGHT-HANDED golfer, the lead side is the LEFT side.
            2. Identify all 5 checkpoints: Address, Top of Backswing, Transition/Downswing, Impact, and Follow-Through.
            3. Evaluate kinetic sequencing (pelvis -> torso -> lead arm -> club) and horizontal/vertical weight shift.
            4. Output ONLY ONE prioritized mechanical fix. Never list multiple fixes or secondary tweaks in prioritizedFix.
            5. Provide one memorable plain-English swingFeelCue (concise for earbuds) and one focused 3-minute range drill.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = swingSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = coachSystemInstruction
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = coachSystemInstruction
        )
    }

    suspend fun analyzeSwing(
        videoUri: Uri,
        profile: GolferProfile,
        clubName: String,
        cameraAngle: String,
        measuredSpineAngleDeg: Float?,
        measuredXFactorDeg: Float?,
        measuredSwayPercent: Float?
    ): SwingAnalysisResult = withContext(Dispatchers.IO) {
        val handednessNote = if (profile.handedness == Handedness.LEFT) {
            "LEFT-HANDED golfer (lead arm = right arm, trail arm = left arm, target is toward right hip in face-on)."
        } else {
            "RIGHT-HANDED golfer (lead arm = left arm, trail arm = right arm, target is toward left hip in face-on)."
        }
        val telemetryContext = buildString {
            appendLine("Golfer Profile: $handednessNote")
            appendLine("Height: ${profile.heightInches / 12}'${profile.heightInches % 12}\" | Skill: ${profile.skillLevel.label} (${profile.skillLevel.handicapHint})")
            appendLine("Club: $clubName | Camera View: $cameraAngle")
            measuredSpineAngleDeg?.let { appendLine("User-measured Spine Tilt Angle: ${it.toInt()} deg") }
            measuredXFactorDeg?.let { appendLine("User-measured Hip-to-Shoulder Turn Proxy: ${it.toInt()} deg") }
            measuredSwayPercent?.let { appendLine("User-measured COM Horizontal Sway Proxy: ${String.format("%.1f", it)}%") }
            appendLine("Return structured JSON matching the schema with all 5 checkpoints and ONLY ONE prioritized fix.")
        }

        val videoBytes = readVideoBytesIfSmall(videoUri)
        val promptContent = if (videoBytes != null) {
            val mime = context.contentResolver.getType(videoUri) ?: "video/mp4"
            content {
                inlineData(videoBytes, mime)
                text(telemetryContext)
            }
        } else {
            val frames = extractKeySwingFrames(videoUri)
            require(frames.isNotEmpty()) {
                "Unable to decode video frames from selected clip."
            }
            content {
                text("Chronological 8-frame sequence extracted from the golf swing video:")
                frames.forEachIndexed { idx, (timestampMs, bitmap) ->
                    text("Frame ${idx + 1} (${timestampMs}ms):")
                    image(bitmap)
                }
                text(telemetryContext)
            }
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            error("Gemini returned an empty swing analysis response.")
        }
        jsonParser.decodeFromString(SwingAnalysisResult.serializer(), rawJson)
    }

    private fun readVideoBytesIfSmall(uri: Uri): ByteArray? {
        return try {
            val length = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            if (length in 1..MAX_INLINE_VIDEO_BYTES) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } else if (length < 0) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readBytes()
                    if (bytes.size <= MAX_INLINE_VIDEO_BYTES) bytes else null
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Falling back to keyframe extraction for video URI", e)
            null
        }
    }

    private fun extractKeySwingFrames(uri: Uri): List<Pair<Long, Bitmap>> {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Pair<Long, Bitmap>>()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 3000L
            val frameCount = 8
            for (i in 0 until frameCount) {
                val timeMs = (durationMs * i) / (frameCount - 1).coerceAtLeast(1)
                val raw = retriever.getFrameAtTime(
                    timeMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: continue
                val maxDim = 640
                val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * scale).toInt().coerceAtLeast(1),
                        (raw.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else raw
                frames.add(timeMs to scaled)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Keyframe extraction failed", e)
        } finally {
            runCatching { retriever.release() }
        }
        return frames
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}

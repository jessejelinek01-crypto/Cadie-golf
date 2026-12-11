package com.example.ai

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log
import com.example.data.GolferProfile
import com.example.data.Handedness
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ActivityDetectionConfig
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.realtimeInputConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

private const val TAG = "LiveCoachManager"
private const val INPUT_SAMPLE_RATE = 16000
private const val OUTPUT_SAMPLE_RATE = 24000
private const val PRIMARY_LIVE_MODEL = "gemini-3.1-flash-live-preview"
private const val FALLBACK_LIVE_MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"

enum class LiveSessionStatus {
    DISCONNECTED,
    CONNECTING,
    LISTENING,
    COACH_SPEAKING,
    ERROR
}

enum class LiveTalkMode {
    HANDS_FREE,
    PUSH_TO_TALK
}

data class LiveTranscriptEntry(
    val id: Long,
    val speaker: String, // "YOU" or "COACH"
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class LiveCoachState(
    val status: LiveSessionStatus = LiveSessionStatus.DISCONNECTED,
    val talkMode: LiveTalkMode = LiveTalkMode.HANDS_FREE,
    val isPttPressed: Boolean = false,
    val isVideoStreaming: Boolean = false,
    val micLevel: Float = 0f,
    val activeModel: String = PRIMARY_LIVE_MODEL,
    val transcript: List<LiveTranscriptEntry> = emptyList(),
    val lastCoachCue: String = "",
    val errorMessage: String? = null
)

@OptIn(PublicPreviewAPI::class)
class LiveCoachManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(LiveCoachState())
    val state: StateFlow<LiveCoachState> = _state.asStateFlow()

    private var session: LiveSession? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var receiveJob: Job? = null
    private var micJob: Job? = null

    private var nextEntryId = 1L
    private val currentInputBuilder = StringBuilder()
    private val currentOutputBuilder = StringBuilder()
    private var lastFrameSentMs = 0L

    fun setTalkMode(mode: LiveTalkMode) {
        val wasConnected = _state.value.status == LiveSessionStatus.LISTENING ||
            _state.value.status == LiveSessionStatus.COACH_SPEAKING
        _state.update { it.copy(talkMode = mode, isPttPressed = false) }
        if (wasConnected) {
            // Reconnect cleanly so VAD config matches the selected mode
            val currentProfile = lastProfile
            if (currentProfile != null) {
                disconnect()
                connect(currentProfile, mode)
            }
        }
    }

    private var lastProfile: GolferProfile? = null

    @SuppressLint("MissingPermission")
    fun connect(profile: GolferProfile, mode: LiveTalkMode = _state.value.talkMode) {
        if (_state.value.status == LiveSessionStatus.CONNECTING ||
            _state.value.status == LiveSessionStatus.LISTENING ||
            _state.value.status == LiveSessionStatus.COACH_SPEAKING
        ) {
            return
        }
        lastProfile = profile
        _state.update {
            it.copy(
                status = LiveSessionStatus.CONNECTING,
                talkMode = mode,
                errorMessage = null
            )
        }

        scope.launch {
            try {
                val liveSession = connectWithFallback(profile, mode)
                session = liveSession
                setupAudioTrack()
                startReceiving(liveSession)
                startMicrophoneLoop(liveSession)

                _state.update {
                    it.copy(
                        status = LiveSessionStatus.LISTENING,
                        isVideoStreaming = true,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect Gemini Live session", e)
                cleanupResources()
                _state.update {
                    it.copy(
                        status = LiveSessionStatus.ERROR,
                        isVideoStreaming = false,
                        errorMessage = e.localizedMessage ?: "Unable to start Live Coach session."
                    )
                }
            }
        }
    }

    private suspend fun connectWithFallback(
        profile: GolferProfile,
        mode: LiveTalkMode
    ): LiveSession {
        return try {
            _state.update { it.copy(activeModel = PRIMARY_LIVE_MODEL) }
            createLiveModel(PRIMARY_LIVE_MODEL, profile, mode).connect()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Primary Live model failed, trying fallback $FALLBACK_LIVE_MODEL", e)
            _state.update { it.copy(activeModel = FALLBACK_LIVE_MODEL) }
            createLiveModel(FALLBACK_LIVE_MODEL, profile, mode).connect()
        }
    }

    private fun createLiveModel(
        modelName: String,
        profile: GolferProfile,
        mode: LiveTalkMode
    ) = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
        modelName = modelName,
        generationConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice("Fenrir"))
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
            if (mode == LiveTalkMode.PUSH_TO_TALK) {
                realtimeInputConfig = realtimeInputConfig {
                    automaticActivityDetection = ActivityDetectionConfig.disabled()
                }
            }
        },
        systemInstruction = content {
            val sideGuidance = if (profile.handedness == Handedness.LEFT) {
                "The golfer is LEFT-HANDED (lead shoulder/arm is RIGHT side, trail side is LEFT side; target line goes toward their right hip in face-on view)."
            } else {
                "The golfer is RIGHT-HANDED (lead shoulder/arm is LEFT side, trail side is RIGHT side; target line goes toward their left hip in face-on view)."
            }
            text(
                """
                You are CaddieLab Live Coach, a crisp, encouraging PGA golf coach speaking to the golfer over earbuds while watching their live setup camera.
                $sideGuidance
                Golfer Height: ${profile.heightInches / 12}'${profile.heightInches % 12}", Skill: ${profile.skillLevel.label}.
                Active Swing Cue: "${profile.activeSwingCue}".
                Rules:
                - Give immediate, actionable, spoken feedback in 1-3 short sentences (under 15 seconds).
                - Observe posture, spine tilt, ball position, shoulder alignment, grip, or tempo from the live video stream.
                - Focus on ONE clear cue at a time so the golfer can swing immediately without overthinking.
                """.trimIndent()
            )
        }
    )

    private fun setupAudioTrack() {
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(OUTPUT_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 2)
            .build()
            .apply { play() }
    }

    @SuppressLint("MissingPermission")
    private fun startMicrophoneLoop(liveSession: LiveSession) {
        micJob?.cancel()
        micJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3200)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
            audioRecord = recorder
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("Microphone AudioRecord failed to initialize")
            }
            recorder.startRecording()

            val buffer = ByteArray(3200) // ~100ms of 16kHz 16-bit mono PCM
            while (isActive && !liveSession.isClosed()) {
                val bytesRead = recorder.read(buffer, 0, buffer.size)
                if (bytesRead > 0) {
                    val shouldTransmit = _state.value.talkMode == LiveTalkMode.HANDS_FREE ||
                        _state.value.isPttPressed

                    val rms = computeNormalizedRms(buffer, bytesRead)
                    _state.update { it.copy(micLevel = if (shouldTransmit) rms else 0f) }

                    if (shouldTransmit) {
                        val chunk = buffer.copyOf(bytesRead)
                        runCatching {
                            liveSession.sendAudioRealtime(
                                InlineData(chunk, "audio/pcm;rate=16000")
                            )
                        }.onFailure { err ->
                            if (err !is CancellationException) {
                                Log.w(TAG, "Audio send warning: ${err.message}")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startReceiving(liveSession: LiveSession) {
        receiveJob?.cancel()
        receiveJob = scope.launch {
            try {
                liveSession.receive().collect { message ->
                    if (message is LiveServerContent) {
                        if (message.interrupted) {
                            runCatching {
                                audioTrack?.pause()
                                audioTrack?.flush()
                                audioTrack?.play()
                            }
                            flushPendingOutputTranscript()
                            _state.update { it.copy(status = LiveSessionStatus.LISTENING) }
                        }

                        message.inputTranscription?.text?.let { delta ->
                            if (delta.isNotEmpty()) {
                                currentInputBuilder.append(delta)
                            }
                        }

                        message.outputTranscription?.text?.let { delta ->
                            if (delta.isNotEmpty()) {
                                flushPendingInputTranscript()
                                currentOutputBuilder.append(delta)
                                _state.update { it.copy(status = LiveSessionStatus.COACH_SPEAKING) }
                            }
                        }

                        message.content?.parts?.forEach { part ->
                            if (part is InlineDataPart && part.mimeType.startsWith("audio/pcm")) {
                                flushPendingInputTranscript()
                                _state.update { it.copy(status = LiveSessionStatus.COACH_SPEAKING) }
                                val pcm = part.inlineData
                                if (pcm.isNotEmpty()) {
                                    audioTrack?.write(pcm, 0, pcm.size)
                                }
                            }
                        }

                        if (message.turnComplete || message.generationComplete) {
                            flushPendingInputTranscript()
                            flushPendingOutputTranscript()
                            _state.update { it.copy(status = LiveSessionStatus.LISTENING) }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live receive stream error", e)
                _state.update {
                    it.copy(
                        status = LiveSessionStatus.ERROR,
                        errorMessage = e.localizedMessage ?: "Live Coach stream disconnected."
                    )
                }
            }
        }
    }

    private fun flushPendingInputTranscript() {
        val text = currentInputBuilder.toString().trim()
        if (text.isNotEmpty()) {
            currentInputBuilder.clear()
            appendTranscript("YOU", text)
        }
    }

    private fun flushPendingOutputTranscript() {
        val text = currentOutputBuilder.toString().trim()
        if (text.isNotEmpty()) {
            currentOutputBuilder.clear()
            appendTranscript("COACH", text)
            _state.update { it.copy(lastCoachCue = extractConciseCue(text)) }
        }
    }

    private fun appendTranscript(speaker: String, text: String) {
        val entry = LiveTranscriptEntry(id = nextEntryId++, speaker = speaker, text = text)
        _state.update { current ->
            current.copy(transcript = (current.transcript + entry).takeLast(24))
        }
    }

    private fun extractConciseCue(coachText: String): String {
        val sentences = coachText.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        return sentences.lastOrNull()?.take(140) ?: coachText.take(140)
    }

    fun onPushToTalkStart() {
        val activeSession = session ?: return
        if (_state.value.talkMode != LiveTalkMode.PUSH_TO_TALK) return
        _state.update { it.copy(isPttPressed = true) }
        scope.launch {
            runCatching { activeSession.sendStartActivityRealtime() }
        }
    }

    fun onPushToTalkStop() {
        val activeSession = session ?: return
        if (!_state.value.isPttPressed) return
        _state.update { it.copy(isPttPressed = false, micLevel = 0f) }
        scope.launch {
            runCatching { activeSession.sendStopActivityRealtime() }
        }
    }

    fun sendQuickTextQuestion(question: String) {
        val activeSession = session ?: return
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        appendTranscript("YOU", trimmed)
        scope.launch {
            runCatching {
                activeSession.send(trimmed, turnComplete = true)
            }.onFailure { err ->
                Log.e(TAG, "Failed sending text question", err)
            }
        }
    }

    fun sendCameraFrame(jpegBytes: ByteArray) {
        val activeSession = session ?: return
        if (activeSession.isClosed()) return
        val now = System.currentTimeMillis()
        if (now - lastFrameSentMs < 1000L) return // 1 FPS recommended by Live API
        lastFrameSentMs = now
        scope.launch {
            runCatching {
                activeSession.sendVideoRealtime(InlineData(jpegBytes, "image/jpeg"))
            }.onFailure { err ->
                if (err !is CancellationException) {
                    Log.w(TAG, "Video frame send warning: ${err.message}")
                }
            }
        }
    }

    private fun computeNormalizedRms(buffer: ByteArray, bytesRead: Int): Float {
        var sumSq = 0.0
        var samples = 0
        var i = 0
        while (i + 1 < bytesRead) {
            val sample = ((buffer[i + 1].toInt() shl 8) or (buffer[i].toInt() and 0xFF)).toShort()
            val normalized = abs(sample.toInt()) / 32768.0
            sumSq += normalized * normalized
            samples++
            i += 2
        }
        if (samples == 0) return 0f
        return (sqrt(sumSq / samples).toFloat() * 4.5f).coerceIn(0f, 1f)
    }

    fun disconnect() {
        cleanupResources()
        _state.update {
            it.copy(
                status = LiveSessionStatus.DISCONNECTED,
                isPttPressed = false,
                isVideoStreaming = false,
                micLevel = 0f
            )
        }
    }

    private fun cleanupResources() {
        micJob?.cancel()
        micJob = null
        receiveJob?.cancel()
        receiveJob = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        val oldSession = session
        session = null
        if (oldSession != null) {
            scope.launch {
                runCatching { oldSession.close() }
            }
        }
        currentInputBuilder.clear()
        currentOutputBuilder.clear()
    }

    fun shutdown() {
        cleanupResources()
        scope.cancel()
    }
}

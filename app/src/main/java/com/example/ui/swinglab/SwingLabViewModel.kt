package com.example.ui.swinglab

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SwingAnalysisResult
import com.example.ai.SwingAnalyzerService
import com.example.ai.TtsHelper
import com.example.data.AppDatabase
import com.example.data.GolfRepository
import com.example.data.GolferProfile
import com.example.data.SwingClipEntity
import com.example.data.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "SwingLabViewModel"

enum class SwingLabTab {
    CAPTURE,
    ANALYZE
}

enum class CameraViewAngle(val label: String) {
    FACE_ON("Face-On"),
    DOWN_THE_LINE("Down-the-Line")
}

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data object Analyzing : AnalysisUiState
    data class Success(val result: SwingAnalysisResult) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

data class SwingLabUiState(
    val activeSubTab: SwingLabTab = SwingLabTab.CAPTURE,
    val cameraAngle: CameraViewAngle = CameraViewAngle.FACE_ON,
    val selectedClubName: String = "7 Iron",
    val detectedCameraFps: Int = 60,
    val isRecording: Boolean = false,
    val recordingElapsedSec: Int = 0,
    val activeClip: SwingClipEntity? = null,
    val analysisState: AnalysisUiState = AnalysisUiState.Idle,
    val playbackSpeed: Float = 0.25f,
    val cueSavedBanner: Boolean = false
)

class SwingLabViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = GolfRepository(db.golfClubDao(), db.shotLogDao(), db.swingClipDao())
    private val prefs = UserPreferencesRepository(application)
    private val analyzer = SwingAnalyzerService(application)
    val ttsHelper = TtsHelper(application)

    private val json = Json { ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(SwingLabUiState())
    val uiState: StateFlow<SwingLabUiState> = _uiState.asStateFlow()

    val golferProfile: StateFlow<GolferProfile> = prefs.golferProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GolferProfile())

    val savedClips: StateFlow<List<SwingClipEntity>> = repository.swingClips
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clubs = repository.clubs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureDefaultBagPopulated()
        }
        viewModelScope.launch {
            combine(savedClips, _uiState) { clips, current ->
                clips to current.activeClip
            }.collect { (clips, active) ->
                if (active == null && clips.isNotEmpty()) {
                    loadClipIntoReview(clips.first(), switchTab = false)
                }
            }
        }
    }

    fun setSubTab(tab: SwingLabTab) {
        _uiState.update { it.copy(activeSubTab = tab) }
    }

    fun setCameraAngle(angle: CameraViewAngle) {
        _uiState.update { it.copy(cameraAngle = angle) }
    }

    fun setSelectedClub(clubName: String) {
        _uiState.update { it.copy(selectedClubName = clubName) }
    }

    fun setDetectedFps(fps: Int) {
        _uiState.update { it.copy(detectedCameraFps = fps) }
    }

    fun setRecordingState(recording: Boolean, elapsedSec: Int = 0) {
        _uiState.update { it.copy(isRecording = recording, recordingElapsedSec = elapsedSec) }
    }

    fun setPlaybackSpeed(speed: Float) {
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun createSwingOutputFile(): File {
        val swingsDir = File(getApplication<Application>().filesDir, "swings").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(swingsDir, "swing_$stamp.mp4")
    }

    fun onVideoRecorded(fileUri: Uri) {
        viewModelScope.launch {
            val profile = golferProfile.value
            val current = _uiState.value
            val label = "${current.selectedClubName} • ${current.cameraAngle.label}"
            val entity = SwingClipEntity(
                title = label,
                videoUri = fileUri.toString(),
                handedness = profile.handedness.name,
                clubName = current.selectedClubName,
                recordedFps = current.detectedCameraFps
            )
            val id = repository.saveSwingClip(entity)
            loadClipIntoReview(entity.copy(id = id), switchTab = true)
        }
    }

    fun onVideoImported(sourceUri: Uri) {
        viewModelScope.launch {
            try {
                val destFile = createSwingOutputFile()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(sourceUri)?.use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Cannot read selected video")
                }
                val profile = golferProfile.value
                val current = _uiState.value
                val entity = SwingClipEntity(
                    title = "${current.selectedClubName} (Imported)",
                    videoUri = Uri.fromFile(destFile).toString(),
                    handedness = profile.handedness.name,
                    clubName = current.selectedClubName,
                    recordedFps = 120
                )
                val id = repository.saveSwingClip(entity)
                loadClipIntoReview(entity.copy(id = id), switchTab = true)
            } catch (e: Exception) {
                Log.e(TAG, "Video import failed", e)
                _uiState.update {
                    it.copy(analysisState = AnalysisUiState.Error("Unable to import video: ${e.localizedMessage}"))
                }
            }
        }
    }

    fun loadClipIntoReview(clip: SwingClipEntity, switchTab: Boolean = true) {
        val existingAnalysis = if (
            clip.aiCheckpointsJson != null &&
            clip.aiPriorityFix != null &&
            clip.aiSwingFeelCue != null &&
            clip.aiThreeMinuteDrill != null
        ) {
            runCatching {
                val checkpoints = json.decodeFromString<List<com.example.ai.SwingCheckpoint>>(clip.aiCheckpointsJson)
                AnalysisUiState.Success(
                    SwingAnalysisResult(
                        checkpoints = checkpoints,
                        kineticSequencing = clip.aiKineticSequencing.orEmpty(),
                        weightShiftAnalysis = clip.aiWeightShift.orEmpty(),
                        prioritizedFix = clip.aiPriorityFix,
                        swingFeelCue = clip.aiSwingFeelCue,
                        threeMinuteDrill = clip.aiThreeMinuteDrill
                    )
                )
            }.getOrDefault(AnalysisUiState.Idle)
        } else {
            AnalysisUiState.Idle
        }

        _uiState.update {
            it.copy(
                activeClip = clip,
                analysisState = existingAnalysis,
                activeSubTab = if (switchTab) SwingLabTab.ANALYZE else it.activeSubTab,
                cueSavedBanner = false
            )
        }
    }

    fun deleteClip(clip: SwingClipEntity) {
        viewModelScope.launch {
            repository.deleteSwingClip(clip.id)
            runCatching {
                val uri = Uri.parse(clip.videoUri)
                if (uri.scheme == "file") {
                    uri.path?.let { File(it).delete() }
                }
            }
            if (_uiState.value.activeClip?.id == clip.id) {
                _uiState.update { it.copy(activeClip = null, analysisState = AnalysisUiState.Idle) }
            }
        }
    }

    fun analyzeActiveSwing(
        measuredSpineAngleDeg: Float?,
        measuredXFactorDeg: Float?,
        measuredSwayPercent: Float?
    ) {
        val clip = _uiState.value.activeClip ?: return
        val profile = golferProfile.value
        val cameraAngle = _uiState.value.cameraAngle.label

        viewModelScope.launch {
            _uiState.update { it.copy(analysisState = AnalysisUiState.Analyzing, cueSavedBanner = false) }
            try {
                val result = analyzer.analyzeSwing(
                    videoUri = Uri.parse(clip.videoUri),
                    profile = profile,
                    clubName = clip.clubName,
                    cameraAngle = cameraAngle,
                    measuredSpineAngleDeg = measuredSpineAngleDeg,
                    measuredXFactorDeg = measuredXFactorDeg,
                    measuredSwayPercent = measuredSwayPercent
                )
                val updatedClip = clip.copy(
                    aiCheckpointsJson = json.encodeToString(result.checkpoints),
                    aiKineticSequencing = result.kineticSequencing,
                    aiWeightShift = result.weightShiftAnalysis,
                    aiPriorityFix = result.prioritizedFix,
                    aiSwingFeelCue = result.swingFeelCue,
                    aiThreeMinuteDrill = result.threeMinuteDrill
                )
                repository.updateSwingClip(updatedClip)
                _uiState.update {
                    it.copy(
                        activeClip = updatedClip,
                        analysisState = AnalysisUiState.Success(result)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini swing analysis failed", e)
                _uiState.update {
                    it.copy(
                        analysisState = AnalysisUiState.Error(
                            e.localizedMessage ?: "Swing analysis failed. Check connectivity and retry."
                        )
                    )
                }
            }
        }
    }

    fun saveCueAsActiveHudThought(cue: String) {
        viewModelScope.launch {
            prefs.setActiveSwingCue(cue)
            _uiState.update { it.copy(cueSavedBanner = true) }
        }
    }

    fun speakCue(text: String) {
        if (ttsHelper.isSpeaking.value) {
            ttsHelper.stop()
        } else {
            ttsHelper.speak(text)
        }
    }

    override fun onCleared() {
        ttsHelper.shutdown()
        super.onCleared()
    }
}

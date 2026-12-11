package com.example.ui.hud

import android.annotation.SuppressLint
import android.app.Application
import android.location.Location
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.TtsHelper
import com.example.data.AppDatabase
import com.example.data.CourseConditions
import com.example.data.GolfClubEntity
import com.example.data.GolfRepository
import com.example.data.GolfWeatherClient
import com.example.data.GolferProfile
import com.example.data.UserPreferencesRepository
import com.example.data.WindDirection
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG = "HudViewModel"

data class HudUiState(
    val profile: GolferProfile = GolferProfile(),
    val conditions: CourseConditions = CourseConditions(),
    val clubs: List<GolfClubEntity> = emptyList(),
    val recommendedClub: GolfClubEntity? = null,
    val useStingerDistance: Boolean = false,
    val gpsPinSet: Boolean = false,
    val gpsStatusText: String = "Manual Target",
    val isListeningVoice: Boolean = false,
    val lastVoiceCommandFeedback: String = "Say: \"Next club\", \"Log miss left\", \"Read swing cue\""
)

class HudViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = GolfRepository(db.golfClubDao(), db.shotLogDao(), db.swingClipDao())
    private val prefs = UserPreferencesRepository(application)
    private val weatherClient = GolfWeatherClient()
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)
    val ttsHelper = TtsHelper(application)

    private val _manualOverrideIndex = MutableStateFlow<Int?>(null)
    private val _useStinger = MutableStateFlow(false)
    private val _gpsPin = MutableStateFlow<Location?>(null)
    private val _gpsStatus = MutableStateFlow("Tap GPS to lock pin")
    private val _isListening = MutableStateFlow(false)
    private val _voiceFeedback = MutableStateFlow("Say: \"Next club\", \"Log miss left\", \"Read swing cue\"")

    val uiState: StateFlow<HudUiState> = combine(
        prefs.golferProfile,
        prefs.courseConditions,
        repository.clubs,
        _manualOverrideIndex,
        _useStinger,
        _gpsPin,
        _gpsStatus,
        _isListening,
        _voiceFeedback
    ) { arr ->
        val profile = arr[0] as GolferProfile
        val conditions = arr[1] as CourseConditions
        @Suppress("UNCHECKED_CAST")
        val clubs = arr[2] as List<GolfClubEntity>
        val overrideIdx = arr[3] as Int?
        val useStinger = arr[4] as Boolean
        val pin = arr[5] as Location?
        val gpsStatus = arr[6] as String
        val listening = arr[7] as Boolean
        val feedback = arr[8] as String

        val playsLike = conditions.playsLikeYards()
        val playable = clubs.filter { it.shortCode != "PT" }
        val autoClub = playable.minByOrNull { club ->
            val carry = if (useStinger) club.stingerCarryYards else club.stockCarryYards
            abs(carry - playsLike)
        }
        val activeClub = if (overrideIdx != null && clubs.isNotEmpty()) {
            clubs[overrideIdx.coerceIn(0, clubs.lastIndex)]
        } else {
            autoClub ?: clubs.firstOrNull()
        }

        HudUiState(
            profile = profile,
            conditions = conditions,
            clubs = clubs,
            recommendedClub = activeClub,
            useStingerDistance = useStinger,
            gpsPinSet = pin != null,
            gpsStatusText = gpsStatus,
            isListeningVoice = listening,
            lastVoiceCommandFeedback = feedback
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HudUiState())

    init {
        viewModelScope.launch {
            repository.ensureDefaultBagPopulated()
        }
    }

    fun adjustTargetYards(delta: Int) {
        _manualOverrideIndex.value = null
        val updated = (uiState.value.conditions.targetYards + delta).coerceIn(5, 650)
        viewModelScope.launch { prefs.updateConditions(targetYards = updated) }
    }

    fun adjustWindMph(delta: Int) {
        val updated = (uiState.value.conditions.windMph + delta).coerceIn(0, 45)
        viewModelScope.launch { prefs.updateConditions(windMph = updated) }
    }

    fun cycleWindDirection() {
        val values = WindDirection.entries
        val next = values[(values.indexOf(uiState.value.conditions.windDirection) + 1) % values.size]
        viewModelScope.launch { prefs.updateConditions(windDirection = next) }
    }

    fun adjustElevationFeet(delta: Int) {
        val updated = (uiState.value.conditions.elevationFeet + delta).coerceIn(-120, 120)
        viewModelScope.launch { prefs.updateConditions(elevationFeet = updated) }
    }

    fun toggleStingerMode() {
        _useStinger.value = !_useStinger.value
    }

    fun stepClub(delta: Int) {
        val clubs = uiState.value.clubs
        if (clubs.isEmpty()) return
        val currentIdx = _manualOverrideIndex.value
            ?: clubs.indexOfFirst { it.id == uiState.value.recommendedClub?.id }.coerceAtLeast(0)
        val nextIdx = (currentIdx + delta).coerceIn(0, clubs.lastIndex)
        _manualOverrideIndex.value = nextIdx
        val selected = clubs[nextIdx]
        _voiceFeedback.value = "Club: ${selected.name} (${selected.stockCarryYards}y)"
    }

    @SuppressLint("MissingPermission")
    fun pinGreenLocation() {
        _gpsStatus.value = "Locking Pin GPS..."
        val tokenSource = CancellationTokenSource()
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    _gpsPin.value = loc
                    _gpsStatus.value = "Pin Locked (±${loc.accuracy.roundToInt()}m)"
                    fetchWindAtLocation(loc)
                } else {
                    _gpsStatus.value = "GPS fix unavailable"
                }
            }
            .addOnFailureListener { err ->
                Log.w(TAG, "Pin GPS failed", err)
                _gpsStatus.value = "GPS error"
            }
    }

    @SuppressLint("MissingPermission")
    fun measureDistanceToPin() {
        val pin = _gpsPin.value
        if (pin == null) {
            pinGreenLocation()
            return
        }
        _gpsStatus.value = "Measuring..."
        val tokenSource = CancellationTokenSource()
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    val yards = (loc.distanceTo(pin) * 1.09361).roundToInt().coerceIn(5, 650)
                    val elev = ((pin.altitude - loc.altitude) * 3.28084).roundToInt()
                    viewModelScope.launch {
                        prefs.updateConditions(
                            targetYards = yards,
                            elevationFeet = if (pin.hasAltitude() && loc.hasAltitude()) elev else null
                        )
                    }
                    _gpsStatus.value = "GPS: ${yards}y to Pin"
                    fetchWindAtLocation(loc)
                } else {
                    _gpsStatus.value = "GPS unavailable"
                }
            }
            .addOnFailureListener {
                _gpsStatus.value = "GPS error"
            }
    }

    private fun fetchWindAtLocation(location: Location) {
        viewModelScope.launch {
            weatherClient.fetchCurrentWind(location.latitude, location.longitude)
                .onSuccess { reading ->
                    prefs.updateConditions(windMph = reading.windMph)
                }
        }
    }

    fun setVoiceListening(listening: Boolean) {
        _isListening.value = listening
    }

    fun processVoiceCommand(spokenText: String) {
        val normalized = spokenText.lowercase().trim()
        when {
            "next club" in normalized || "club up" in normalized -> {
                stepClub(-1)
                uiState.value.recommendedClub?.let { ttsHelper.speak("${it.name}, ${it.stockCarryYards} yards") }
            }
            "previous club" in normalized || "club down" in normalized -> {
                stepClub(1)
                uiState.value.recommendedClub?.let { ttsHelper.speak("${it.name}, ${it.stockCarryYards} yards") }
            }
            "miss left" in normalized || "pull" in normalized -> {
                logHudShot(-12, "Pull")
            }
            "miss right" in normalized || "fade" in normalized || "slice" in normalized -> {
                logHudShot(12, "Fade")
            }
            "straight" in normalized || "on target" in normalized -> {
                logHudShot(0, "Straight")
            }
            "cue" in normalized || "thought" in normalized || "read" in normalized -> {
                readActiveCue()
            }
            else -> {
                _voiceFeedback.value = "Heard \"$spokenText\" — try Next club, Log miss left, or Read swing cue"
            }
        }
    }

    private fun logHudShot(offlineYards: Int, shape: String) {
        val club = uiState.value.recommendedClub ?: return
        val carry = if (uiState.value.useStingerDistance) club.stingerCarryYards else club.stockCarryYards
        viewModelScope.launch {
            repository.logShot(club.id, carry, offlineYards, shape)
            val msg = when {
                offlineYards < 0 -> "Logged ${club.shortCode} ${abs(offlineYards)}y left"
                offlineYards > 0 -> "Logged ${club.shortCode} ${offlineYards}y right"
                else -> "Logged ${club.shortCode} on target"
            }
            _voiceFeedback.value = msg
            ttsHelper.speak(msg)
        }
    }

    fun readActiveCue() {
        val cue = uiState.value.profile.activeSwingCue
        _voiceFeedback.value = "Reading active cue"
        ttsHelper.speak(cue)
    }

    override fun onCleared() {
        ttsHelper.shutdown()
        super.onCleared()
    }
}

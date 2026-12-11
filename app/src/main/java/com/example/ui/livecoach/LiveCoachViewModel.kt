package com.example.ui.livecoach

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.LiveCoachManager
import com.example.ai.LiveCoachState
import com.example.ai.LiveTalkMode
import com.example.data.GolferProfile
import com.example.data.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

class LiveCoachViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = UserPreferencesRepository(application)
    private val liveManager = LiveCoachManager()

    val liveState: StateFlow<LiveCoachState> = liveManager.state

    val golferProfile: StateFlow<GolferProfile> = prefs.golferProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GolferProfile())

    private val _cueSavedConfirmed = MutableStateFlow(false)
    val cueSavedConfirmed: StateFlow<Boolean> = _cueSavedConfirmed.asStateFlow()

    fun toggleConnection() {
        val status = liveState.value.status
        if (status == com.example.ai.LiveSessionStatus.DISCONNECTED ||
            status == com.example.ai.LiveSessionStatus.ERROR
        ) {
            _cueSavedConfirmed.value = false
            liveManager.connect(golferProfile.value, liveState.value.talkMode)
        } else {
            liveManager.disconnect()
        }
    }

    fun setTalkMode(mode: LiveTalkMode) {
        liveManager.setTalkMode(mode)
    }

    fun onPttPress() {
        liveManager.onPushToTalkStart()
    }

    fun onPttRelease() {
        liveManager.onPushToTalkStop()
    }

    fun sendQuickQuestion(prompt: String) {
        liveManager.sendQuickTextQuestion(prompt)
    }

    fun processCameraBitmap(bitmap: Bitmap) {
        val maxDim = 768
        val scale = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap

        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 70, baos)
        liveManager.sendCameraFrame(baos.toByteArray())
    }

    fun saveLastCueToActiveThought() {
        val cue = liveState.value.lastCoachCue
        if (cue.isBlank()) return
        viewModelScope.launch {
            prefs.setActiveSwingCue(cue)
            _cueSavedConfirmed.value = true
        }
    }

    fun disconnectIfActive() {
        liveManager.disconnect()
    }

    override fun onCleared() {
        liveManager.shutdown()
        super.onCleared()
    }
}

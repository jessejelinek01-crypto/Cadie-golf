package com.example.ui.mybag

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.ClubDispersionStats
import com.example.data.GolfClubEntity
import com.example.data.GolfRepository
import com.example.data.GolferProfile
import com.example.data.ShotLogEntity
import com.example.data.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ClubWithStats(
    val club: GolfClubEntity,
    val shots: List<ShotLogEntity>,
    val stats: ClubDispersionStats
)

class MyBagViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = GolfRepository(db.golfClubDao(), db.shotLogDao(), db.swingClipDao())
    private val prefs = UserPreferencesRepository(application)

    val golferProfile: StateFlow<GolferProfile> = prefs.golferProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GolferProfile())

    val clubsWithStats: StateFlow<List<ClubWithStats>> = combine(
        repository.clubs,
        repository.allShots
    ) { clubs, shots ->
        val shotsByClub = shots.groupBy { it.clubId }
        clubs.map { club ->
            val clubShots = shotsByClub[club.id].orEmpty()
            ClubWithStats(
                club = club,
                shots = clubShots,
                stats = repository.computeDispersion(clubShots)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedClubId = MutableStateFlow<Int?>(null)
    val selectedClubId: StateFlow<Int?> = _selectedClubId.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultBagPopulated()
        }
    }

    fun selectClub(clubId: Int?) {
        _selectedClubId.value = clubId
    }

    fun updateClubMetrics(
        club: GolfClubEntity,
        stockCarry: Int,
        totalYards: Int,
        stingerCarry: Int,
        typicalMiss: String
    ) {
        viewModelScope.launch {
            repository.updateClub(
                club.copy(
                    stockCarryYards = stockCarry.coerceIn(1, 380),
                    totalYards = totalYards.coerceIn(1, 420),
                    stingerCarryYards = stingerCarry.coerceIn(1, 360),
                    typicalMiss = typicalMiss
                )
            )
        }
    }

    fun logShot(clubId: Int, carryYards: Int, offlineYards: Int, shotShape: String) {
        viewModelScope.launch {
            repository.logShot(
                clubId = clubId,
                carryYards = carryYards.coerceIn(1, 400),
                offlineYards = offlineYards.coerceIn(-60, 60),
                shotShape = shotShape
            )
        }
    }

    fun deleteShot(shotId: Long) {
        viewModelScope.launch {
            repository.deleteShot(shotId)
        }
    }

    fun clearShotsForClub(clubId: Int) {
        viewModelScope.launch {
            repository.clearClubShots(clubId)
        }
    }
}

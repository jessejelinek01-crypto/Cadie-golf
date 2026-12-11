package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlin.math.pow
import kotlin.math.sqrt

data class ClubDispersionStats(
    val shotCount: Int,
    val avgCarryYards: Double,
    val avgOfflineYards: Double,
    val lateralSpreadYards: Double,
    val depthSpreadYards: Double
)

class GolfRepository(
    private val clubDao: GolfClubDao,
    private val shotLogDao: ShotLogDao,
    private val swingClipDao: SwingClipDao
) {
    val clubs: Flow<List<GolfClubEntity>> = clubDao.observeAllClubs()
    val allShots: Flow<List<ShotLogEntity>> = shotLogDao.observeAllShots()
    val swingClips: Flow<List<SwingClipEntity>> = swingClipDao.observeAllClips()

    suspend fun ensureDefaultBagPopulated() {
        if (clubDao.getClubCount() == 0) {
            clubDao.insertAll(defaultFourteenClubs())
        }
    }

    suspend fun updateClub(club: GolfClubEntity) = clubDao.updateClub(club)

    suspend fun logShot(
        clubId: Int,
        carryYards: Int,
        offlineYards: Int,
        shotShape: String
    ) {
        shotLogDao.insertShot(
            ShotLogEntity(
                clubId = clubId,
                carryYards = carryYards,
                offlineYards = offlineYards,
                shotShape = shotShape
            )
        )
    }

    suspend fun deleteShot(shotId: Long) = shotLogDao.deleteShotById(shotId)

    suspend fun clearClubShots(clubId: Int) = shotLogDao.clearShotsForClub(clubId)

    suspend fun saveSwingClip(clip: SwingClipEntity): Long = swingClipDao.insertClip(clip)

    suspend fun updateSwingClip(clip: SwingClipEntity) = swingClipDao.updateClip(clip)

    suspend fun deleteSwingClip(clipId: Long) = swingClipDao.deleteClipById(clipId)

    fun computeDispersion(shots: List<ShotLogEntity>): ClubDispersionStats {
        if (shots.isEmpty()) {
            return ClubDispersionStats(
                shotCount = 0,
                avgCarryYards = 0.0,
                avgOfflineYards = 0.0,
                lateralSpreadYards = 0.0,
                depthSpreadYards = 0.0
            )
        }
        val avgCarry = shots.map { it.carryYards }.average()
        val avgOffline = shots.map { it.offlineYards }.average()
        val lateralStd = if (shots.size > 1) {
            sqrt(shots.map { (it.offlineYards - avgOffline).pow(2) }.average())
        } else 6.0
        val depthStd = if (shots.size > 1) {
            sqrt(shots.map { (it.carryYards - avgCarry).pow(2) }.average())
        } else 5.0

        return ClubDispersionStats(
            shotCount = shots.size,
            avgCarryYards = avgCarry,
            avgOfflineYards = avgOffline,
            lateralSpreadYards = lateralStd.coerceAtLeast(3.0),
            depthSpreadYards = depthStd.coerceAtLeast(3.0)
        )
    }

    companion object {
        fun defaultFourteenClubs(): List<GolfClubEntity> = listOf(
            GolfClubEntity(name = "Driver", shortCode = "DR", sortOrder = 0, stockCarryYards = 245, totalYards = 268, stingerCarryYards = 220, typicalMiss = "Left / Pull", loftDegrees = 10.5f),
            GolfClubEntity(name = "3 Wood", shortCode = "3W", sortOrder = 1, stockCarryYards = 222, totalYards = 238, stingerCarryYards = 202, typicalMiss = "Right / Fade", loftDegrees = 15.0f),
            GolfClubEntity(name = "Hybrid", shortCode = "3H", sortOrder = 2, stockCarryYards = 204, totalYards = 216, stingerCarryYards = 186, typicalMiss = "Left / Pull", loftDegrees = 19.0f),
            GolfClubEntity(name = "4 Iron", shortCode = "4i", sortOrder = 3, stockCarryYards = 190, totalYards = 200, stingerCarryYards = 172, typicalMiss = "Thin", loftDegrees = 22.0f),
            GolfClubEntity(name = "5 Iron", shortCode = "5i", sortOrder = 4, stockCarryYards = 178, totalYards = 186, stingerCarryYards = 160, typicalMiss = "Right / Fade", loftDegrees = 25.0f),
            GolfClubEntity(name = "6 Iron", shortCode = "6i", sortOrder = 5, stockCarryYards = 166, totalYards = 173, stingerCarryYards = 150, typicalMiss = "Right / Fade", loftDegrees = 28.0f),
            GolfClubEntity(name = "7 Iron", shortCode = "7i", sortOrder = 6, stockCarryYards = 155, totalYards = 161, stingerCarryYards = 138, typicalMiss = "Straight", loftDegrees = 32.0f),
            GolfClubEntity(name = "8 Iron", shortCode = "8i", sortOrder = 7, stockCarryYards = 143, totalYards = 148, stingerCarryYards = 128, typicalMiss = "Left / Pull", loftDegrees = 36.0f),
            GolfClubEntity(name = "9 Iron", shortCode = "9i", sortOrder = 8, stockCarryYards = 131, totalYards = 135, stingerCarryYards = 116, typicalMiss = "Left / Pull", loftDegrees = 41.0f),
            GolfClubEntity(name = "Pitching Wedge", shortCode = "PW", sortOrder = 9, stockCarryYards = 118, totalYards = 121, stingerCarryYards = 104, typicalMiss = "Straight", loftDegrees = 45.0f),
            GolfClubEntity(name = "Gap Wedge", shortCode = "GW", sortOrder = 10, stockCarryYards = 104, totalYards = 106, stingerCarryYards = 90, typicalMiss = "Fat", loftDegrees = 50.0f),
            GolfClubEntity(name = "Sand Wedge", shortCode = "SW", sortOrder = 11, stockCarryYards = 88, totalYards = 90, stingerCarryYards = 76, typicalMiss = "Fat", loftDegrees = 54.0f),
            GolfClubEntity(name = "Lob Wedge", shortCode = "LW", sortOrder = 12, stockCarryYards = 70, totalYards = 71, stingerCarryYards = 58, typicalMiss = "Thin", loftDegrees = 58.0f),
            GolfClubEntity(name = "Putter", shortCode = "PT", sortOrder = 13, stockCarryYards = 15, totalYards = 20, stingerCarryYards = 10, typicalMiss = "Left / Pull", loftDegrees = 3.0f)
        )
    }
}

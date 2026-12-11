package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GolfClubDao {
    @Query("SELECT * FROM golf_clubs ORDER BY sortOrder ASC")
    fun observeAllClubs(): Flow<List<GolfClubEntity>>

    @Query("SELECT COUNT(*) FROM golf_clubs")
    suspend fun getClubCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(clubs: List<GolfClubEntity>)

    @Update
    suspend fun updateClub(club: GolfClubEntity)
}

@Dao
interface ShotLogDao {
    @Query("SELECT * FROM shot_logs ORDER BY timestamp DESC")
    fun observeAllShots(): Flow<List<ShotLogEntity>>

    @Query("SELECT * FROM shot_logs WHERE clubId = :clubId ORDER BY timestamp DESC")
    fun observeShotsForClub(clubId: Int): Flow<List<ShotLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShot(shot: ShotLogEntity)

    @Query("DELETE FROM shot_logs WHERE id = :shotId")
    suspend fun deleteShotById(shotId: Long)

    @Query("DELETE FROM shot_logs WHERE clubId = :clubId")
    suspend fun clearShotsForClub(clubId: Int)
}

@Dao
interface SwingClipDao {
    @Query("SELECT * FROM swing_clips ORDER BY createdAt DESC")
    fun observeAllClips(): Flow<List<SwingClipEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClip(clip: SwingClipEntity): Long

    @Update
    suspend fun updateClip(clip: SwingClipEntity)

    @Query("DELETE FROM swing_clips WHERE id = :clipId")
    suspend fun deleteClipById(clipId: Long)
}

package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "golf_clubs")
data class GolfClubEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val shortCode: String,
    val sortOrder: Int,
    val stockCarryYards: Int,
    val totalYards: Int,
    val stingerCarryYards: Int,
    val typicalMiss: String,
    val loftDegrees: Float
)

@Entity(tableName = "shot_logs")
data class ShotLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clubId: Int,
    val carryYards: Int,
    val offlineYards: Int, // negative = left of target, positive = right of target
    val shotShape: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "swing_clips")
data class SwingClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val videoUri: String,
    val handedness: String,
    val clubName: String,
    val recordedFps: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val aiCheckpointsJson: String? = null,
    val aiKineticSequencing: String? = null,
    val aiWeightShift: String? = null,
    val aiPriorityFix: String? = null,
    val aiSwingFeelCue: String? = null,
    val aiThreeMinuteDrill: String? = null
)

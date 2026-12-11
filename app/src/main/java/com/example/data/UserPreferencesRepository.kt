package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "caddie_prefs")

enum class Handedness(val label: String, val shortCode: String) {
    LEFT("Left-Handed", "LH"),
    RIGHT("Right-Handed", "RH")
}

enum class SkillLevel(val label: String, val handicapHint: String) {
    BEGINNER("Beginner", "20+ HCP"),
    INTERMEDIATE("Intermediate", "10–19 HCP"),
    LOW_HANDICAP("Low Handicap", "2–9 HCP"),
    SCRATCH("Scratch / Pro", "≤ 1 HCP")
}

enum class WindDirection(val label: String, val multiplier: Double) {
    CALM("Calm", 0.0),
    HEADWIND("Into Wind", 1.0),
    TAILWIND("Downwind", -0.55),
    CROSS_LEFT("Cross L→R", 0.15),
    CROSS_RIGHT("Cross R→L", 0.15)
}

data class GolferProfile(
    val handedness: Handedness = Handedness.LEFT,
    val heightInches: Int = 70,
    val skillLevel: SkillLevel = SkillLevel.INTERMEDIATE,
    val activeSwingCue: String = "Keep lead shoulder down through transition; brush turf past the ball."
)

data class CourseConditions(
    val targetYards: Int = 155,
    val windMph: Int = 6,
    val windDirection: WindDirection = WindDirection.HEADWIND,
    val elevationFeet: Int = 0
) {
    fun playsLikeYards(): Int {
        val windDelta = (windMph * windDirection.multiplier * (targetYards / 150.0)).toInt()
        val slopeDelta = (elevationFeet / 3.0).toInt()
        return (targetYards + windDelta + slopeDelta).coerceAtLeast(1)
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val HANDEDNESS = stringPreferencesKey("handedness")
        val HEIGHT_INCHES = intPreferencesKey("height_inches")
        val SKILL_LEVEL = stringPreferencesKey("skill_level")
        val ACTIVE_SWING_CUE = stringPreferencesKey("active_swing_cue")
        val TARGET_YARDS = intPreferencesKey("target_yards")
        val WIND_MPH = intPreferencesKey("wind_mph")
        val WIND_DIRECTION = stringPreferencesKey("wind_direction")
        val ELEVATION_FEET = intPreferencesKey("elevation_feet")
    }

    val golferProfile: Flow<GolferProfile> = context.dataStore.data.map { prefs ->
        val handedness = prefs[Keys.HANDEDNESS]?.let {
            runCatching { Handedness.valueOf(it) }.getOrNull()
        } ?: Handedness.LEFT
        val height = prefs[Keys.HEIGHT_INCHES] ?: 70
        val skill = prefs[Keys.SKILL_LEVEL]?.let {
            runCatching { SkillLevel.valueOf(it) }.getOrNull()
        } ?: SkillLevel.INTERMEDIATE
        val cue = prefs[Keys.ACTIVE_SWING_CUE]
            ?: "Keep lead shoulder down through transition; brush turf past the ball."
        GolferProfile(
            handedness = handedness,
            heightInches = height,
            skillLevel = skill,
            activeSwingCue = cue
        )
    }

    val courseConditions: Flow<CourseConditions> = context.dataStore.data.map { prefs ->
        CourseConditions(
            targetYards = prefs[Keys.TARGET_YARDS] ?: 155,
            windMph = prefs[Keys.WIND_MPH] ?: 6,
            windDirection = prefs[Keys.WIND_DIRECTION]?.let {
                runCatching { WindDirection.valueOf(it) }.getOrNull()
            } ?: WindDirection.HEADWIND,
            elevationFeet = prefs[Keys.ELEVATION_FEET] ?: 0
        )
    }

    suspend fun setHandedness(handedness: Handedness) {
        context.dataStore.edit { it[Keys.HANDEDNESS] = handedness.name }
    }

    suspend fun setHeightInches(inches: Int) {
        context.dataStore.edit { it[Keys.HEIGHT_INCHES] = inches.coerceIn(54, 84) }
    }

    suspend fun setSkillLevel(skillLevel: SkillLevel) {
        context.dataStore.edit { it[Keys.SKILL_LEVEL] = skillLevel.name }
    }

    suspend fun setActiveSwingCue(cue: String) {
        val cleaned = cue.trim()
        if (cleaned.isNotEmpty()) {
            context.dataStore.edit { it[Keys.ACTIVE_SWING_CUE] = cleaned }
        }
    }

    suspend fun updateConditions(
        targetYards: Int? = null,
        windMph: Int? = null,
        windDirection: WindDirection? = null,
        elevationFeet: Int? = null
    ) {
        context.dataStore.edit { prefs ->
            targetYards?.let { prefs[Keys.TARGET_YARDS] = it.coerceIn(5, 650) }
            windMph?.let { prefs[Keys.WIND_MPH] = it.coerceIn(0, 50) }
            windDirection?.let { prefs[Keys.WIND_DIRECTION] = it.name }
            elevationFeet?.let { prefs[Keys.ELEVATION_FEET] = it.coerceIn(-120, 120) }
        }
    }
}

package com.gympr.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.localDataStore by preferencesDataStore(name = "gympr_local")

/** One exercise logged in a normal training session (not a PR). */
@Serializable
data class WorkoutEntry(
    val id: String,
    val date: String, // yyyy-MM-dd
    val exerciseName: String,
    val sets: Int,
    val reps: Int,
    val weightKg: Double, // 0 = bodyweight
    val loggedAt: Long
) {
    val volumeKg: Double get() = sets * reps * weightKg
    val totalReps: Int get() = sets * reps
}

/**
 * A saved reminder. Two kinds:
 *  - at a time:  hour/minute (+ optional weekdays), e.g. "Gym 18:00 Mon-Fri"
 *  - repeating:  intervalMinutes > 0, e.g. "Water every 90 minutes" (7:00-22:00)
 *
 * `days` uses java.util.Calendar numbering (Sunday = 1 ... Saturday = 7);
 * an empty list means every day.
 */
@Serializable
data class Reminder(
    val id: String,
    val type: String, // GYM | WATER | FOOD | CUSTOM
    val label: String,
    val hour: Int = 18,
    val minute: Int = 0,
    val days: List<Int> = emptyList(),
    val intervalMinutes: Int = 0,
    val enabled: Boolean = true
)

/**
 * On-phone storage for the workout log and reminders — nothing here touches
 * the backend. Each list is stored as one JSON string inside DataStore.
 */
class LocalStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val workoutSerializer = ListSerializer(WorkoutEntry.serializer())
    private val reminderSerializer = ListSerializer(Reminder.serializer())

    private val workoutKey = stringPreferencesKey("workout_entries")
    private val reminderKey = stringPreferencesKey("reminders")

    private fun decodeWorkouts(raw: String?): List<WorkoutEntry> =
        raw?.let { runCatching { json.decodeFromString(workoutSerializer, it) }.getOrNull() }.orEmpty()

    private fun decodeReminders(raw: String?): List<Reminder> =
        raw?.let { runCatching { json.decodeFromString(reminderSerializer, it) }.getOrNull() }.orEmpty()

    val workouts: Flow<List<WorkoutEntry>> =
        context.localDataStore.data.map { decodeWorkouts(it[workoutKey]) }

    val reminders: Flow<List<Reminder>> =
        context.localDataStore.data.map { decodeReminders(it[reminderKey]) }

    suspend fun addWorkout(entry: WorkoutEntry) {
        context.localDataStore.edit { prefs ->
            val updated = (decodeWorkouts(prefs[workoutKey]) + entry).takeLast(MAX_WORKOUT_ENTRIES)
            prefs[workoutKey] = json.encodeToString(workoutSerializer, updated)
        }
    }

    suspend fun deleteWorkout(id: String) {
        context.localDataStore.edit { prefs ->
            val updated = decodeWorkouts(prefs[workoutKey]).filterNot { it.id == id }
            prefs[workoutKey] = json.encodeToString(workoutSerializer, updated)
        }
    }

    /** Adds the reminder, or replaces the one with the same id. */
    suspend fun upsertReminder(reminder: Reminder) {
        context.localDataStore.edit { prefs ->
            val current = decodeReminders(prefs[reminderKey])
            val updated = if (current.any { it.id == reminder.id }) {
                current.map { if (it.id == reminder.id) reminder else it }
            } else {
                current + reminder
            }
            prefs[reminderKey] = json.encodeToString(reminderSerializer, updated)
        }
    }

    suspend fun deleteReminder(id: String) {
        context.localDataStore.edit { prefs ->
            val updated = decodeReminders(prefs[reminderKey]).filterNot { it.id == id }
            prefs[reminderKey] = json.encodeToString(reminderSerializer, updated)
        }
    }

    private companion object {
        const val MAX_WORKOUT_ENTRIES = 500
    }
}

package com.gympr.app.ui.screens.recordpr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.GymprRepository
import com.gympr.app.network.ExerciseDto
import com.gympr.app.network.RetrofitClient
import com.gympr.app.network.friendlyMessage
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** Shown after a PR is saved. */
data class SavedPr(val exerciseName: String, val unit: String, val value: Double, val previousBest: Double?)

data class RecordPrUiState(
    val exercises: List<ExerciseDto> = emptyList(),
    val selectedExercise: ExerciseDto? = null,
    val resultValue: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    /** The gym the PR also counts for (my active gym, or my own gym if I'm an owner). Null = recorded on its own. */
    val gymId: String? = null,
    val gymName: String? = null,
    /** My current best per exercise id, so the screen can show what has to be beaten. */
    val bestByExercise: Map<String, Double> = emptyMap(),
    /** A proof video recorded but not uploaded yet (uploaded when the PR is saved). */
    val videoFile: File? = null,
    val saved: SavedPr? = null,
    val errorMessage: String? = null
) {
    val currentBest: Double? get() = selectedExercise?.let { bestByExercise[it.id] }
}

class RecordPrViewModel(
    private val repository: GymprRepository,
    private val token: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecordPrUiState())
    val uiState: StateFlow<RecordPrUiState> = _uiState

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val exercisesCall = async { repository.getExercises() }
            val membershipsCall = async { repository.getMyMemberships(token) }
            val meCall = async { repository.getMe(token) }

            val exercisesResult = exercisesCall.await()
            val exercises = exercisesResult.getOrNull()
            if (exercises == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exercisesResult.exceptionOrNull()?.friendlyMessage("Couldn't load exercises")
                    )
                }
                return@launch
            }

            val me = meCall.await().getOrNull()
            val membership = membershipsCall.await().getOrNull()?.firstOrNull { it.status == "active" }
            val ownedGym = if (me?.role == "OWNER") repository.getMyGyms(token).getOrNull()?.firstOrNull() else null
            _uiState.update {
                it.copy(
                    isLoading = false,
                    exercises = exercises,
                    selectedExercise = it.selectedExercise ?: exercises.firstOrNull(),
                    gymId = membership?.gymId ?: ownedGym?.id,
                    gymName = membership?.gym?.name ?: ownedGym?.name
                )
            }
            loadBests(me?.id)
        }
    }

    private suspend fun loadBests(userId: String?) {
        if (userId == null) return
        repository.getPrHistory(token, userId).onSuccess { history ->
            val bests = history.groupBy { it.exerciseId }.mapValues { (_, list) -> list.maxOf { it.value } }
            _uiState.update { it.copy(bestByExercise = bests) }
        }
    }

    fun selectExercise(exercise: ExerciseDto) {
        _uiState.update { it.copy(selectedExercise = exercise, resultValue = "", errorMessage = null) }
    }

    fun onVideoRecorded(file: File) {
        _uiState.value.videoFile?.delete() // replace any earlier take
        _uiState.update { it.copy(videoFile = file, errorMessage = null) }
    }

    fun clearVideo() {
        _uiState.value.videoFile?.delete()
        _uiState.update { it.copy(videoFile = null) }
    }

    fun showError(text: String) {
        _uiState.update { it.copy(errorMessage = text) }
    }

    fun onResultChange(value: String) {
        // Digits and one decimal point only — works for reps and for kg.
        if (value.isEmpty() || value.matches(Regex("^\\d*\\.?\\d*$"))) {
            _uiState.update { it.copy(resultValue = value, errorMessage = null) }
        }
    }

    fun savePr() {
        val state = _uiState.value
        val exercise = state.selectedExercise ?: return
        val value = state.resultValue.toDoubleOrNull()
        if (value == null || value <= 0) {
            _uiState.update { it.copy(errorMessage = "Enter a valid result") }
            return
        }
        val best = state.currentBest
        if (best != null && value <= best) {
            _uiState.update { it.copy(errorMessage = "Your current best is ${formatNumber(best)} — a PR has to beat it") }
            return
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            // Upload the proof video first (if there is one) and use its address for the PR.
            var videoUrl = "none"
            val video = state.videoFile
            if (video != null) {
                val uploaded = repository.uploadPrVideo(token, video)
                if (uploaded.isFailure) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = uploaded.exceptionOrNull()
                                ?.friendlyMessage("Couldn't upload the video — try again, or remove it")
                        )
                    }
                    return@launch
                }
                videoUrl = RetrofitClient.BASE_URL.trimEnd('/') + uploaded.getOrThrow()
            }

            repository.createPrRecord(token, exercise.id, state.gymId, value, videoUrl)
                .onSuccess { record ->
                    video?.delete()
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            videoFile = null,
                            saved = SavedPr(exercise.name, exercise.unit, value, record.previousBest),
                            bestByExercise = it.bestByExercise + (exercise.id to value)
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = error.friendlyMessage("Couldn't save your PR — try again"))
                    }
                }
        }
    }
}

internal fun formatNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)

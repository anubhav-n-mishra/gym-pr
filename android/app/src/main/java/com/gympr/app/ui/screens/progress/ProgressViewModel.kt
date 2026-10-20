package com.gympr.app.ui.screens.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.GymprRepository
import com.gympr.app.network.ProgressDto
import com.gympr.app.network.friendlyMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** My best result on one exercise. */
data class BestLift(val exerciseName: String, val unit: String, val value: Double, val gymName: String?)

data class ProgressUiState(
    val isLoading: Boolean = true,
    val progress: ProgressDto? = null,
    val bests: List<BestLift> = emptyList(),
    val errorMessage: String? = null
)

class ProgressViewModel(
    private val repository: GymprRepository,
    private val token: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val progressResult = repository.getProgress(token)
            val progress = progressResult.getOrNull()
            if (progress == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = progressResult.exceptionOrNull()?.friendlyMessage("Couldn't load your progress")
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isLoading = false, progress = progress, errorMessage = null) }

            // "Your records": the best result per exercise from my PR history.
            val me = repository.getMe(token).getOrNull() ?: return@launch
            repository.getPrHistory(token, me.id).onSuccess { history ->
                val bests = history
                    .filter { it.exercise != null }
                    .groupBy { it.exerciseId }
                    .map { (_, list) ->
                        val top = list.maxByOrNull { it.value }!!
                        BestLift(top.exercise!!.name, top.exercise.unit, top.value, top.gym?.name)
                    }
                    .sortedBy { it.exerciseName }
                _uiState.update { it.copy(bests = bests) }
            }
        }
    }
}

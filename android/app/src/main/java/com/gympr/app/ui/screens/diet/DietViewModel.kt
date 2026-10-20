package com.gympr.app.ui.screens.diet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.DietProfile
import com.gympr.app.data.FoodEntry
import com.gympr.app.data.LocalStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

const val WATER_GOAL_GLASSES = 8 // about 2 litres

data class DietUiState(
    val profile: DietProfile? = null,
    val targets: DietCalc.Targets? = null,
    val todaysFoods: List<FoodEntry> = emptyList(),
    val waterGlasses: Int = 0
) {
    val calories: Int get() = todaysFoods.sumOf { it.calories }
    val proteinG: Double get() = todaysFoods.sumOf { it.proteinG }
    val carbsG: Double get() = todaysFoods.sumOf { it.carbsG }
    val fatG: Double get() = todaysFoods.sumOf { it.fatG }
}

/** The Diet screen: targets, a food log and water, all stored on the phone. */
class DietViewModel(private val store: LocalStore) : ViewModel() {

    val uiState: StateFlow<DietUiState> =
        combine(store.dietProfile, store.foods, store.water) { profile, foods, water ->
            val today = LocalDate.now().toString()
            DietUiState(
                profile = profile,
                targets = profile?.let { DietCalc.targets(it) },
                todaysFoods = foods.filter { it.date == today }.sortedBy { it.loggedAt },
                waterGlasses = water.firstOrNull { it.date == today }?.glasses ?: 0
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DietUiState())

    fun saveProfile(profile: DietProfile) {
        viewModelScope.launch { store.saveDietProfile(profile) }
    }

    fun addFood(meal: String, name: String, calories: Int, proteinG: Double, carbsG: Double, fatG: Double) {
        viewModelScope.launch {
            store.addFood(
                FoodEntry(
                    id = UUID.randomUUID().toString(),
                    date = LocalDate.now().toString(),
                    meal = meal,
                    name = name,
                    calories = calories,
                    proteinG = proteinG,
                    carbsG = carbsG,
                    fatG = fatG,
                    loggedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteFood(id: String) {
        viewModelScope.launch { store.deleteFood(id) }
    }

    fun changeWater(delta: Int) {
        val next = (uiState.value.waterGlasses + delta).coerceAtLeast(0)
        viewModelScope.launch { store.setWater(LocalDate.now().toString(), next) }
    }
}

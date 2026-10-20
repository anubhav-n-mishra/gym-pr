package com.gympr.app.ui.screens.diet

import com.gympr.app.data.DietProfile
import kotlin.math.roundToInt

/**
 * Daily calorie and macro targets from the standard Mifflin-St Jeor equation.
 * Plain formulas, no machine learning: they're well established and explainable.
 * These are estimates, not medical advice.
 */
object DietCalc {

    data class Targets(
        val calories: Int,
        val proteinG: Int,
        val carbsG: Int,
        val fatG: Int,
        /** Calories to stay at the current weight. */
        val maintenance: Int
    )

    /** Calories burned at rest. */
    fun bmr(p: DietProfile): Double =
        10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + if (p.sex == "M") 5 else -161

    fun activityFactor(activity: String): Double = when (activity) {
        "SEDENTARY" -> 1.2
        "LIGHT" -> 1.375
        "VERY" -> 1.725
        else -> 1.55 // MODERATE
    }

    fun targets(p: DietProfile): Targets {
        val maintenance = bmr(p) * activityFactor(p.activity)
        val floor = if (p.sex == "M") 1500.0 else 1200.0

        val calories = when (p.goal) {
            // ~0.5 kg a week, but never below a safe minimum, and never above maintenance
            "LOSE" -> (maintenance - 500).coerceAtLeast(floor).coerceAtMost(maintenance)
            "GAIN" -> maintenance + 300
            else -> maintenance
        }

        val proteinPerKg = when (p.goal) {
            "LOSE" -> 2.0 // more protein helps keep muscle while cutting
            "GAIN" -> 1.8
            else -> 1.6
        }
        val proteinG = p.weightKg * proteinPerKg
        val fatG = calories * 0.25 / 9
        val carbsG = ((calories - proteinG * 4 - fatG * 9) / 4).coerceAtLeast(0.0)

        return Targets(
            calories = calories.roundToInt(),
            proteinG = proteinG.roundToInt(),
            carbsG = carbsG.roundToInt(),
            fatG = fatG.roundToInt(),
            maintenance = maintenance.roundToInt()
        )
    }
}

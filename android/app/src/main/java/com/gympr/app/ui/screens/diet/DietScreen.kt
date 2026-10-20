package com.gympr.app.ui.screens.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gympr.app.data.DietProfile
import com.gympr.app.data.FoodEntry
import com.gympr.app.navigation.Routes
import com.gympr.app.ui.components.EmptyNote
import com.gympr.app.ui.components.GymprBottomNav
import com.gympr.app.ui.components.GymprButton
import com.gympr.app.ui.components.GymprCard
import com.gympr.app.ui.components.GymprTextField
import com.gympr.app.ui.components.Pill
import com.gympr.app.ui.components.SectionLabel
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.BorderSubtle
import com.gympr.app.ui.theme.TextPrimary
import com.gympr.app.ui.theme.TextSecondary

private data class QuickFood(val name: String, val calories: Int, val protein: Double, val carbs: Double, val fat: Double)

// Rough values per serving, only to save typing — edit them before adding if yours differ.
private val QUICK_FOODS = listOf(
    QuickFood("Roti (1)", 100, 3.0, 18.0, 1.5),
    QuickFood("Rice (1 cup)", 200, 4.0, 45.0, 0.5),
    QuickFood("Dal (1 bowl)", 150, 9.0, 22.0, 3.0),
    QuickFood("Paneer (100 g)", 265, 18.0, 3.5, 20.0),
    QuickFood("Egg (1)", 75, 6.5, 0.5, 5.0),
    QuickFood("Chicken breast (100 g)", 165, 31.0, 0.0, 3.6),
    QuickFood("Curd (1 bowl)", 100, 6.0, 8.0, 5.0),
    QuickFood("Oats (40 g)", 150, 5.0, 27.0, 3.0),
    QuickFood("Milk (1 glass)", 150, 8.0, 12.0, 8.0),
    QuickFood("Banana (1)", 105, 1.3, 27.0, 0.4),
    QuickFood("Peanuts (30 g)", 170, 7.0, 5.0, 14.0),
    QuickFood("Whey (1 scoop)", 120, 24.0, 3.0, 1.5)
)

private val MEALS = listOf("BREAKFAST" to "Breakfast", "LUNCH" to "Lunch", "DINNER" to "Dinner", "SNACK" to "Snack")

@Composable
fun DietScreen(viewModel: DietViewModel, onNavigate: (String) -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var editingProfile by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = Routes.DIET, onNavigate = onNavigate) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }
            item { Text("Diet", style = MaterialTheme.typography.headlineMedium, color = TextPrimary) }

            item { TodayCard(state = state, onEdit = { editingProfile = true }) }

            if (state.profile == null || editingProfile) {
                item {
                    ProfileForm(
                        initial = state.profile ?: DietProfile(),
                        onSave = {
                            viewModel.saveProfile(it)
                            editingProfile = false
                        }
                    )
                }
            }

            item { WaterCard(glasses = state.waterGlasses, onChange = viewModel::changeWater) }
            item { AddFoodForm(onAdd = viewModel::addFood) }
            item { MealsCard(foods = state.todaysFoods, onDelete = viewModel::deleteFood) }

            item {
                Text(
                    "Targets are estimates from the Mifflin-St Jeor formula, not medical advice. " +
                        "Quick-add values are rough averages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// ---------------------------------------------------------------------------
// Today's totals vs targets
// ---------------------------------------------------------------------------

@Composable
private fun TodayCard(state: DietUiState, onEdit: () -> Unit) {
    val targets = state.targets
    GymprCard {
        SectionLabel("Today")
        Spacer(Modifier.height(8.dp))
        if (targets == null) {
            Text("Set up your daily targets", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
                "Fill in the form below and you'll see calories and macros to aim for.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            Text("Eaten so far: ${state.calories} kcal", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            return@GymprCard
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text("${state.calories}", style = MaterialTheme.typography.headlineMedium, color = AccentLime)
            Text("of ${targets.calories} kcal", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Spacer(Modifier.height(6.dp))
        Bar(progress = state.calories.toFloat() / targets.calories, color = AccentLime)
        val left = targets.calories - state.calories
        Text(
            text = if (left >= 0) "$left kcal left" else "${-left} kcal over",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(Modifier.height(12.dp))
        MacroRow("Protein", state.proteinG, targets.proteinG, Color(0xFF7CC4FF))
        Spacer(Modifier.height(8.dp))
        MacroRow("Carbs", state.carbsG, targets.carbsG, Color(0xFFFFC857))
        Spacer(Modifier.height(8.dp))
        MacroRow("Fat", state.fatG, targets.fatG, Color(0xFFFF8A5B))

        Spacer(Modifier.height(12.dp))
        GymprButton("Edit profile", onClick = onEdit, secondary = true)
    }
}

@Composable
private fun MacroRow(label: String, eaten: Double, target: Int, color: Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text("${eaten.toInt()} / $target g", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.height(4.dp))
        Bar(progress = if (target > 0) (eaten / target).toFloat() else 0f, color = color)
    }
}

@Composable
private fun Bar(progress: Float, color: Color) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = color,
        trackColor = BorderSubtle
    )
}

// ---------------------------------------------------------------------------
// Profile -> targets
// ---------------------------------------------------------------------------

@Composable
private fun ProfileForm(initial: DietProfile, onSave: (DietProfile) -> Unit) {
    var sex by remember { mutableStateOf(initial.sex) }
    var age by remember { mutableStateOf(initial.age.toString()) }
    var height by remember { mutableStateOf(initial.heightCm.toString()) }
    var weight by remember { mutableStateOf(initial.weightKg.toString().removeSuffix(".0")) }
    var activity by remember { mutableStateOf(initial.activity) }
    var goal by remember { mutableStateOf(initial.goal) }
    var error by remember { mutableStateOf<String?>(null) }

    GymprCard {
        SectionLabel("Your details")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Male", sex == "M", { sex = "M" })
            Pill("Female", sex == "F", { sex = "F" })
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymprTextField(age, { age = it }, "Age", Modifier.weight(1f), KeyboardType.Number)
            GymprTextField(height, { height = it }, "Height", Modifier.weight(1f), KeyboardType.Number, suffix = "cm")
            GymprTextField(weight, { weight = it }, "Weight", Modifier.weight(1f), KeyboardType.Decimal, suffix = "kg")
        }
        Spacer(Modifier.height(10.dp))
        SectionLabel("How active are you?")
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Mostly sitting", activity == "SEDENTARY", { activity = "SEDENTARY" })
            Pill("Light", activity == "LIGHT", { activity = "LIGHT" })
            Pill("Moderate", activity == "MODERATE", { activity = "MODERATE" })
            Pill("Very active", activity == "VERY", { activity = "VERY" })
        }
        Spacer(Modifier.height(10.dp))
        SectionLabel("Goal")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Lose fat", goal == "LOSE", { goal = "LOSE" })
            Pill("Maintain", goal == "MAINTAIN", { goal = "MAINTAIN" })
            Pill("Build muscle", goal == "GAIN", { goal = "GAIN" })
        }
        error?.let {
            Text(it, color = AccentLime, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        GymprButton(
            "Calculate my targets",
            onClick = {
                val a = age.toIntOrNull()
                val h = height.toIntOrNull()
                val w = weight.toDoubleOrNull()
                if (a == null || a !in 14..90 || h == null || h !in 120..230 || w == null || w < 30 || w > 250) {
                    error = "Check your details (age 14-90, height 120-230 cm, weight 30-250 kg)"
                } else {
                    error = null
                    onSave(DietProfile(sex, a, h, w, activity, goal))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------------------------------------------------------------------
// Water
// ---------------------------------------------------------------------------

@Composable
private fun WaterCard(glasses: Int, onChange: (Int) -> Unit) {
    GymprCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                SectionLabel("Water")
                Text("$glasses / $WATER_GOAL_GLASSES glasses", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GymprButton("−", onClick = { onChange(-1) }, secondary = true, enabled = glasses > 0)
                GymprButton("+ Glass", onClick = { onChange(1) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Bar(progress = glasses.toFloat() / WATER_GOAL_GLASSES, color = Color(0xFF7CC4FF))
        Text("Set a repeating water reminder in the Train tab.", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.padding(top = 6.dp))
    }
}

// ---------------------------------------------------------------------------
// Food log
// ---------------------------------------------------------------------------

@Composable
private fun AddFoodForm(onAdd: (String, String, Int, Double, Double, Double) -> Unit) {
    var meal by remember { mutableStateOf("LUNCH") }
    var name by remember { mutableStateOf("") }
    var calories by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    GymprCard {
        SectionLabel("Log food")
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MEALS.forEach { (key, label) -> Pill(label, meal == key, { meal = key }) }
        }
        Spacer(Modifier.height(10.dp))
        Text("Quick add (tap to fill, then edit if needed)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_FOODS.forEach { food ->
                Pill(food.name, selected = false, onClick = {
                    name = food.name
                    calories = food.calories.toString()
                    protein = food.protein.toString()
                    carbs = food.carbs.toString()
                    fat = food.fat.toString()
                })
            }
        }
        Spacer(Modifier.height(10.dp))
        GymprTextField(name, { name = it }, "What did you eat?", Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymprTextField(calories, { calories = it }, "kcal", Modifier.weight(1f), KeyboardType.Number)
            GymprTextField(protein, { protein = it }, "Protein", Modifier.weight(1f), KeyboardType.Decimal, suffix = "g")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymprTextField(carbs, { carbs = it }, "Carbs", Modifier.weight(1f), KeyboardType.Decimal, suffix = "g")
            GymprTextField(fat, { fat = it }, "Fat", Modifier.weight(1f), KeyboardType.Decimal, suffix = "g")
        }
        error?.let {
            Text(it, color = AccentLime, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        GymprButton(
            "Add to today",
            onClick = {
                val kcal = calories.toIntOrNull()
                if (name.isBlank() || kcal == null || kcal < 0) {
                    error = "Enter what you ate and its calories"
                } else {
                    error = null
                    onAdd(
                        meal, name.trim(), kcal,
                        protein.toDoubleOrNull() ?: 0.0,
                        carbs.toDoubleOrNull() ?: 0.0,
                        fat.toDoubleOrNull() ?: 0.0
                    )
                    name = ""; calories = ""; protein = ""; carbs = ""; fat = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MealsCard(foods: List<FoodEntry>, onDelete: (String) -> Unit) {
    GymprCard {
        SectionLabel("Eaten today")
        Spacer(Modifier.height(8.dp))
        if (foods.isEmpty()) {
            EmptyNote("Nothing logged yet.")
            return@GymprCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MEALS.forEach { (key, label) ->
                val items = foods.filter { it.meal == key }
                if (items.isNotEmpty()) {
                    Column {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = AccentLime)
                        items.forEach { food ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(food.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                    Text(
                                        "${food.calories} kcal · P ${food.proteinG.toInt()} C ${food.carbsG.toInt()} F ${food.fatG.toInt()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                IconButton(onClick = { onDelete(food.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

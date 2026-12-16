package com.tapovya.app.feature.food

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.logic.NutritionMath
import com.tapovya.app.core.model.Meal
import com.tapovya.app.core.model.MealItem
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.feature.train.LoadStepper
import com.tapovya.app.feature.train.Stepper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Manual meal entry: pick catalog foods, set portions, live totals, save as confirmed. */
@Composable
fun ManualMealScreen(onDone: () -> Unit, mealId: String? = null) {
    val repo = koinInject<AppRepository>()
    val vm: ManualMealViewModel = viewModel(key = mealId ?: "new-meal", factory = ManualMealViewModel.factory(repo, mealId))
    val state by vm.state.collectAsState()
    var showCustom by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customGrams by remember { mutableStateOf("") }
    var customKcal by remember { mutableStateOf("") }
    var customProtein by remember { mutableStateOf("") }
    var customCarbs by remember { mutableStateOf("") }
    var customFat by remember { mutableStateOf("") }
    fun clearCustomForm() {
        customName = ""; customGrams = ""; customKcal = ""; customProtein = ""; customCarbs = ""; customFat = ""
    }
    val customValues = listOf(customGrams, customKcal, customProtein, customCarbs, customFat).map { it.toDoubleOrNull() }
    val customValid = customName.isNotBlank() && customValues.all { it != null && it.isFinite() && it >= 0.0 } && (customValues[0] ?: 0.0) > 0.0

    if (showCustom) AlertDialog(
        onDismissRequest = { showCustom = false; clearCustomForm() },
        title = { Text("Add unlisted food") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter values for the portion you ate. These numbers are user supplied.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(customName, { customName = it }, label = { Text("Food name") }, singleLine = true)
                OutlinedTextField(customGrams, { customGrams = it }, label = { Text("Portion (g)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(customKcal, { customKcal = it }, label = { Text("Calories (kcal)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(customProtein, { customProtein = it }, label = { Text("Protein (g)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(customCarbs, { customCarbs = it }, label = { Text("Carbs (g)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(customFat, { customFat = it }, label = { Text("Fat (g)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
        },
        confirmButton = { TextButton(onClick = {
            if (customValid) {
                vm.addCustomFood(customName.trim(), customValues.map { it!! })
                showCustom = false
                clearCustomForm()
            }
        }, enabled = customValid) { Text("Add food") } },
        dismissButton = { TextButton(onClick = { showCustom = false; clearCustomForm() }) { Text("Cancel") } },
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(if (mealId == null) "Add meal manually" else "Correct meal", style = MaterialTheme.typography.headlineMedium)
        QuietNote(if (mealId == null) "Everything you enter is user-confirmed data."
            else "Your corrected meal replaces the old record. All values are estimates you control.")
        if (state.missing) QuietNote("This meal is no longer available. Return to Food and open another record.")
        state.error?.let { QuietNote(it) }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("breakfast", "lunch", "dinner", "snack").forEach { t ->
                val active = state.mealType == t
                Text(
                    t.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { vm.setMealType(t) }
                        .background(
                            if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            MaterialTheme.shapes.extraSmall,
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionHeader("Foods")

        state.selected.forEach { sel ->
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(sel.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${sel.kcal.roundToInt()} kcal • ${sel.portionG.roundToInt()} g",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { vm.removeFood(sel.id) }) { Text("Remove") }
                }
                Stepper(
                    label = "PORTION G (±25)",
                    value = sel.portionG.roundToInt(),
                    onDelta = { d -> vm.adjustPortion(sel.id, d * 25.0) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.search,
            onValueChange = vm::setSearch,
            label = { Text("Search foods") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        state.searchResults.forEach { food ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clickable { vm.addFood(food.id) },
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(food.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${food.kcal100g.roundToInt()} kcal/100 g • ${food.portionLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("+", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        TextButton(onClick = { showCustom = true }) { Text("+ Add unlisted food") }

        Spacer(Modifier.height(16.dp))
        SectionHeader("Totals (estimates and your entries)")
        Text(
            "${state.totalKcal.roundToInt()} kcal • P ${state.totalProtein.roundToInt()} g • " +
                "C ${state.totalCarbs.roundToInt()} g • F ${state.totalFat.roundToInt()} g",
            style = MaterialTheme.typography.titleMedium,
        )

        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = state.notes,
            onValueChange = vm::setNotes,
            label = { Text("Notes (optional)") },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(20.dp))
        TapPrimaryButton(
            if (mealId == null) "Save meal" else "Save correction",
            onClick = { vm.save(onDone) },
            enabled = state.loaded && !state.saving && state.selected.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }
}

class ManualMealViewModel(private val repo: AppRepository, private val mealId: String?) : ViewModel() {

    data class SelectedFood(
        val id: String,
        val name: String,
        val portionG: Double,
        val kcal: Double,
        val proteinG: Double,
        val carbsG: Double,
        val fatG: Double,
        val foodId: String?,
    )

    data class UiState(
        val mealType: String = "lunch",
        val search: String = "",
        val searchResults: List<com.tapovya.app.core.model.FoodEntry> = emptyList(),
        val selected: List<SelectedFood> = emptyList(),
        val notes: String = "",
        val loaded: Boolean = true,
        val saving: Boolean = false,
        val missing: Boolean = false,
        val error: String? = null,
    ) {
        val totalKcal get() = selected.sumOf { it.kcal }
        val totalProtein get() = selected.sumOf { it.proteinG }
        val totalCarbs get() = selected.sumOf { it.carbsG }
        val totalFat get() = selected.sumOf { it.fatG }
    }

    private val _state = MutableStateFlow(UiState(searchResults = Catalog.foods.take(8), loaded = mealId == null))
    val state: StateFlow<UiState> = _state

    private var original: Meal? = null

    init {
        if (mealId != null) viewModelScope.launch {
            original = repo.mealById(mealId)
            _state.value = _state.value.copy(
                mealType = original?.mealType ?: "lunch",
                notes = original?.notes.orEmpty(),
                selected = original?.items?.map { item ->
                    SelectedFood(item.id, item.foodName, item.portionG, item.kcal,
                        item.proteinG, item.carbsG, item.fatG, item.foodId)
                }.orEmpty(),
                loaded = original != null,
                missing = original == null,
            )
        }
    }

    fun setMealType(t: String) = setState { it.copy(mealType = t) }
    fun setNotes(notes: String) = setState { it.copy(notes = notes) }
    fun removeFood(id: String) = setState { it.copy(selected = it.selected.filterNot { food -> food.id == id }) }
    fun setSearch(q: String) = setState {
        it.copy(
            search = q,
            searchResults = if (q.isBlank()) Catalog.foods.take(8) else Catalog.foods.filter { f ->
                f.name.contains(q, ignoreCase = true)
            }.take(10),
        )
    }

    fun addFood(foodId: String) {
        val f = Catalog.foods.find { it.id == foodId } ?: return
        val scaled = NutritionMath.scale(
            NutritionMath.Per100(f.kcal100g, f.protein100g, f.carbs100g, f.fat100g),
            f.typicalPortionG,
        )
        setState {
            it.copy(
                selected = it.selected + SelectedFood(
                    id = repo.newId(), name = f.name, portionG = f.typicalPortionG,
                    kcal = scaled.kcal, proteinG = scaled.proteinG, carbsG = scaled.carbsG, fatG = scaled.fatG,
                    foodId = f.id,
                ),
            )
        }
    }

    fun addCustomFood(name: String, values: List<Double>) {
        if (name.isBlank() || values.size != 5 || values.any { !it.isFinite() || it < 0.0 } || values[0] <= 0.0) return
        setState { it.copy(selected = it.selected + SelectedFood(
            id = repo.newId(), name = name.trim(), portionG = values[0], kcal = values[1],
            proteinG = values[2], carbsG = values[3], fatG = values[4], foodId = null,
        )) }
    }

    fun adjustPortion(id: String, deltaG: Double) = setState { s ->
        s.copy(
            selected = s.selected.map { sel ->
                if (sel.id != id) {
                    sel
                } else {
                    val f = Catalog.foods.find { it.id == sel.foodId }
                    val newPortion = (sel.portionG + deltaG).coerceAtLeast(10.0)
                    if (f == null) {
                        val ratio = newPortion / sel.portionG
                        sel.copy(portionG = newPortion, kcal = sel.kcal * ratio,
                            proteinG = sel.proteinG * ratio, carbsG = sel.carbsG * ratio, fatG = sel.fatG * ratio)
                    } else {
                        val t = NutritionMath.scale(
                            NutritionMath.Per100(f.kcal100g, f.protein100g, f.carbs100g, f.fat100g), newPortion,
                        )
                        sel.copy(portionG = newPortion, kcal = t.kcal, proteinG = t.proteinG, carbsG = t.carbsG, fatG = t.fatG)
                    }
                }
            },
        )
    }

    fun save(onDone: () -> Unit) {
        viewModelScope.launch {
            val s = _state.value
            if (!s.loaded || s.saving || s.selected.isEmpty()) return@launch
            _state.value = s.copy(saving = true)
            val newId = repo.newId()
            val corrected = Meal(
                    id = newId,
                    loggedAtEpochMs = original?.loggedAtEpochMs ?: System.currentTimeMillis(),
                    mealType = s.mealType,
                    status = "confirmed",
                    source = original?.source ?: "manual",
                    photoUri = original?.photoUri,
                    notes = s.notes.ifBlank { null },
                    items = s.selected.map {
                        MealItem(
                            id = repo.newId(), mealId = newId, foodName = it.name, foodId = it.foodId,
                            portionG = it.portionG, kcal = it.kcal, proteinG = it.proteinG,
                            carbsG = it.carbsG, fatG = it.fatG, confidence = null, source = "user_confirmed",
                        )
                    },
                )
            try {
                if (mealId == null) repo.upsertMeal(corrected) else repo.replaceMeal(mealId, corrected)
                onDone()
            } catch (_: Exception) {
                _state.value = _state.value.copy(saving = false, error = "Could not save the meal. Please try again.")
            }
        }
    }

    private fun setState(transform: (UiState) -> UiState) {
        _state.value = transform(_state.value)
    }

    companion object {
        fun factory(repo: AppRepository, mealId: String? = null) = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ManualMealViewModel(repo, mealId) as T
        }
    }
}

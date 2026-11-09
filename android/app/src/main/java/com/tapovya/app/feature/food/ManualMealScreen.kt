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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
fun ManualMealScreen(onDone: () -> Unit) {
    val repo = koinInject<AppRepository>()
    val vm: ManualMealViewModel = viewModel(factory = ManualMealViewModel.factory(repo))
    val state by vm.state.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Add meal manually", style = MaterialTheme.typography.headlineMedium)
        QuietNote("For times when a photo isn't an option. Everything you enter is user-confirmed data.")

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
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(sel.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${sel.kcal.roundToInt()} kcal • ${sel.portionG.roundToInt()} g",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Stepper(
                    label = "GRAMS ±25",
                    value = (sel.portionG / 25).toInt(),
                    onDelta = { d -> vm.adjustPortion(sel.id, d * 25.0) },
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

        Spacer(Modifier.height(16.dp))
        SectionHeader("Totals (from reference data)")
        Text(
            "${state.totalKcal.roundToInt()} kcal • P ${state.totalProtein.roundToInt()} g • " +
                "C ${state.totalCarbs.roundToInt()} g • F ${state.totalFat.roundToInt()} g",
            style = MaterialTheme.typography.titleMedium,
        )

        Spacer(Modifier.height(20.dp))
        TapPrimaryButton(
            "Save meal",
            onClick = { vm.save(onDone) },
            enabled = state.selected.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }
}

class ManualMealViewModel(private val repo: AppRepository) : ViewModel() {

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
    ) {
        val totalKcal get() = selected.sumOf { it.kcal }
        val totalProtein get() = selected.sumOf { it.proteinG }
        val totalCarbs get() = selected.sumOf { it.carbsG }
        val totalFat get() = selected.sumOf { it.fatG }
    }

    private val _state = MutableStateFlow(UiState(searchResults = Catalog.foods.take(8)))
    val state: StateFlow<UiState> = _state

    fun setMealType(t: String) = setState { it.copy(mealType = t) }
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

    fun adjustPortion(id: String, deltaG: Double) = setState { s ->
        s.copy(
            selected = s.selected.map { sel ->
                if (sel.id != id || sel.foodId == null) {
                    sel
                } else {
                    val f = Catalog.foods.find { it.id == sel.foodId }
                    if (f == null) {
                        sel
                    } else {
                        val newPortion = (sel.portionG + deltaG).coerceAtLeast(10.0)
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
            val mealId = repo.newId()
            val s = _state.value
            repo.upsertMeal(
                Meal(
                    id = mealId,
                    loggedAtEpochMs = System.currentTimeMillis(),
                    mealType = s.mealType,
                    status = "confirmed",
                    source = "manual",
                    items = s.selected.map {
                        MealItem(
                            id = it.id, mealId = mealId, foodName = it.name, foodId = it.foodId,
                            portionG = it.portionG, kcal = it.kcal, proteinG = it.proteinG,
                            carbsG = it.carbsG, fatG = it.fatG, confidence = null, source = "user_confirmed",
                        )
                    },
                ),
            )
            onDone()
        }
    }

    private fun setState(transform: (UiState) -> UiState) {
        _state.value = transform(_state.value)
    }

    companion object {
        fun factory(repo: AppRepository) = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ManualMealViewModel(repo) as T
        }
    }
}

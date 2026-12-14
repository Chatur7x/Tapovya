package com.tapovya.app.feature.food

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.logic.NutritionMath
import com.tapovya.app.core.model.Meal
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.StatBlock
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Food home: daily totals, camera-first capture, manual path, recent meals, product scan entry. */
@Composable
fun FoodHomeScreen(
    onCapture: () -> Unit,
    onManual: () -> Unit,
    onSuggestions: () -> Unit,
    onScanProduct: () -> Unit,
    onOpenMeal: (String) -> Unit,
) {
    val repo = koinInject<AppRepository>()
    val coach = koinInject<CoachService>()
    val vm: FoodViewModel = viewModel(factory = FoodViewModel.factory(repo, coach))
    val state by vm.state.collectAsState()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp)) {
            Text("Food", style = MaterialTheme.typography.displaySmall)
            Text(
                "Capture. Confirm. Understand.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                TapCard {
                    Column {
                        SectionHeader("Today's nutrition")
                        Text(
                            "${state.todayKcal} kcal",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        QuietNote("Estimated from meals you confirmed")
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatBlock("Protein g", "${state.todayProtein.roundToInt()}", modifier = Modifier.weight(1f))
                            StatBlock("Carbs g", "${state.todayCarbs.roundToInt()}", modifier = Modifier.weight(1f))
                            StatBlock("Fat g", "${state.todayFat.roundToInt()}", modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(12.dp))
                        QuietNote("Reference values are approximate. Edit every photo suggestion before saving.")
                        state.dailyNotes.forEach { QuietNote(it) }
                    }
                }
            }
            item {
                TapPrimaryButton("Log with photo", onClick = onCapture, modifier = Modifier.fillMaxWidth())
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TapSecondaryButton("Add manually", onClick = onManual, modifier = Modifier.weight(1f))
                    TapSecondaryButton("Suggestions", onClick = onSuggestions, modifier = Modifier.weight(1f))
                }
            }
            item {
                TapCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickableRow(onScanProduct),
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.padding(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Scan a product", style = MaterialTheme.typography.titleSmall)
                            QuietNote("Barcode or ingredient label — with honest unknowns.")
                        }
                    }
                }
            }
            item { SectionHeader("Recent meals") }
            if (state.recentMeals.isEmpty()) {
                item { QuietNote("Nothing logged yet. Snap a photo or add manually — both take under a minute.") }
            } else {
                items(state.recentMeals, key = { it.id }) { meal ->
                    MealCard(meal, onClick = { onOpenMeal(meal.id) })
                }
            }
        }
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

@Composable
private fun MealCard(meal: Meal, onClick: () -> Unit) {
    TapCard(modifier = Modifier.clickable(onClick = onClick)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Instant.ofEpochMilli(meal.loggedAtEpochMs).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("MMM d, HH:mm")) + " • " +
                        meal.mealType.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (meal.status == "confirmed") Badge("confirmed", BadgeTone.ACCENT)
                else Badge("estimate", BadgeTone.WARN)
                if (meal.source == "photo") Badge("photo", BadgeTone.NEUTRAL)
            }
            if (meal.items.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                meal.items.forEach { item ->
                    Row(Modifier.padding(vertical = 2.dp)) {
                        Text(
                            "${item.foodName} • ${item.portionG.roundToInt()} g",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${item.kcal.roundToInt()} kcal",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Total ${meal.items.sumOf { it.kcal }.roundToInt()} kcal",
                    style = MaterialTheme.typography.labelLarge,
                )
            } else {
                Spacer(Modifier.height(4.dp))
                QuietNote("No items — edit this meal to add some.")
            }
        }
    }
}

class FoodViewModel(private val repo: AppRepository, private val coach: CoachService) : ViewModel() {

    data class UiState(
        val todayKcal: Int = 0,
        val todayProtein: Double = 0.0,
        val todayCarbs: Double = 0.0,
        val todayFat: Double = 0.0,
        val recentMeals: List<Meal> = emptyList(),
        val dailyNotes: List<String> = emptyList(),
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch { repo.mealsFlow().collect { refresh(it) } }
    }

    private fun refresh(allMeals: List<Meal>) {
        val today = java.time.LocalDate.now()
        val meals = allMeals.filter {
            it.status == "confirmed" && Instant.ofEpochMilli(it.loggedAtEpochMs)
                .atZone(ZoneId.systemDefault()).toLocalDate() == today
        }
        val totals = meals.flatMap { it.items }.fold(NutritionMath.Totals(0.0, 0.0, 0.0, 0.0)) { acc, i ->
            acc + NutritionMath.Totals(i.kcal, i.proteinG, i.carbsG, i.fatG)
        }
        _state.value = UiState(
            todayKcal = totals.kcal.roundToInt(),
            todayProtein = totals.proteinG,
            todayCarbs = totals.carbsG,
            todayFat = totals.fatG,
            recentMeals = allMeals,
            dailyNotes = NutritionMath.dailyKcalNotes(totals.kcal),
        )
    }

    companion object {
        fun factory(repo: AppRepository, coach: CoachService) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = FoodViewModel(repo, coach) as T
            }
    }
}

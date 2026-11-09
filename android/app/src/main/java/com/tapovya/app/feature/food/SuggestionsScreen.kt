package com.tapovya.app.feature.food

import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TopBarScaffold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Meal suggestions adapted to goals, diet, allergies, region — each with its reason. */
@Composable
fun SuggestionsScreen(onBack: () -> Unit) {
    val settings = koinInject<SettingsStore>()
    val coach = koinInject<CoachService>()
    val vm: SuggestionsViewModel = viewModel(factory = SuggestionsViewModel.factory(settings, coach))
    val state by vm.state.collectAsState()

    TopBarScaffold(title = "Suggestions", onBack = onBack) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            state.filteredFor.forEach {
                Badge("filtered: $it", BadgeTone.ACCENT, Modifier.padding(start = 16.dp, top = 8.dp))
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.suggestions, key = { it.title }) { s ->
                    TapCard {
                        Column {
                            Text(s.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "≈ ${s.kcalEstimate.toInt()} kcal",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("Why it fits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(s.why, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            s.foods.forEach { f ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Text(f.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(
                                        "${f.portionLabel} • ${f.kcal.toInt()} kcal",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    QuietNote(
                        "Suggestions adapt to your goals, dietary preferences, allergies, and region. " +
                            "They're general guidance, not a prescription. Nutrition values are reference estimates.",
                    )
                }
            }
        }
    }
}

class SuggestionsViewModel(private val settings: SettingsStore, private val coach: CoachService) : ViewModel() {

    data class UiState(
        val suggestions: List<com.tapovya.app.core.model.MealSuggestion> = emptyList(),
        val filteredFor: List<String> = emptyList(),
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            val prefs = settings.snapshotPrefs()
            val hour = java.time.LocalTime.now().hour
            val mealType = when (hour) {
                in 5..10 -> "breakfast"
                in 11..15 -> "lunch"
                in 16..18 -> "snack"
                else -> "dinner"
            }
            _state.value = UiState(
                suggestions = coach.suggestions(mealType, prefs),
                filteredFor = prefs.allergies,
            )
        }
    }

    companion object {
        fun factory(settings: SettingsStore, coach: CoachService) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SuggestionsViewModel(settings, coach) as T
            }
    }
}

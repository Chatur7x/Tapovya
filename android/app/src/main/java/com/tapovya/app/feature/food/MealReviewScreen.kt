package com.tapovya.app.feature.food

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.FoodCandidate
import com.tapovya.app.core.model.Meal
import com.tapovya.app.core.model.MealItem
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.ConfidenceMeter
import com.tapovya.app.core.ui.LoadingState
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File
import kotlin.math.roundToInt

/**
 * Review/confirm flow — the heart of honest food logging:
 * 1. Photo is analyzed (demo-mock by default: SIMULATED, always labeled).
 * 2. Candidates are shown with editable portions and confidence.
 * 3. NOTHING is saved until the user confirms; saved items keep their estimate provenance.
 */
@Composable
fun MealReviewScreen(photoPath: String, onDone: () -> Unit, onManual: () -> Unit) {
    val repo = koinInject<AppRepository>()
    val coach = koinInject<CoachService>()
    val settings = koinInject<SettingsStore>()
    val vm: MealReviewViewModel = viewModel(
        key = photoPath,
        factory = MealReviewViewModel.factory(repo, coach, settings, photoPath),
    )
    val state by vm.state.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Review meal", style = MaterialTheme.typography.headlineMedium)

        if (photoPath.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
                    .semantics { contentDescription = "Meal photo preview" },
            ) {
                Image(
                    painter = rememberAsyncImagePainter(model = File(photoPath)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        when {
            state.loading -> LoadingState("Analyzing photo…")
            state.error != null -> {
                com.tapovya.app.core.ui.ErrorState(state.error ?: "", onRetry = { vm.analyze() })
                TapSecondaryButton("Add items manually", onClick = onManual, modifier = Modifier.fillMaxWidth())
            }
            else -> {
                // Provider disclosure — the demo simulation is never presented as real vision.
                if (state.providerName == "demo-mock") {
                    Badge("demo analysis • simulated", BadgeTone.WARN)
                } else {
                    Badge("cloud analysis • ${state.providerName}", BadgeTone.INFO)
                }
                Spacer(Modifier.height(4.dp))
                QuietNote(
                    "Candidates are estimates from reference nutrition data — not measurements. " +
                        "Adjust portions, remove items, then confirm.",
                )

                Spacer(Modifier.height(12.dp))
                SectionHeader("Candidates")

                state.candidates.forEachIndexed { i, cand ->
                    CandidateCard(
                        candidate = cand.food,
                        included = cand.included,
                        onPortionChange = { grams -> vm.setPortion(i, grams) },
                        onInclude = { vm.toggleInclude(i) },
                        onRename = { name -> vm.rename(i, name) },
                    )
                    Spacer(Modifier.height(10.dp))
                }

                Spacer(Modifier.height(8.dp))
                TapCard {
                    Column {
                        SectionHeader("Meal totals (est.)")
                        Text(
                            "${state.selectedKcal.roundToInt()} kcal • P ${state.selectedProtein.roundToInt()} g • " +
                                "C ${state.selectedCarbs.roundToInt()} g • F ${state.selectedFat.roundToInt()} g",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                TapPrimaryButton(
                    "Confirm & save",
                    onClick = { vm.saveConfirmed(onDone) },
                    enabled = state.candidates.any { it.included },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                TapSecondaryButton("Discard", onClick = onDone, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                QuietNote("Unconfirmed estimates are never written to your log as facts.")
            }
        }
    }
}

@Composable
private fun CandidateCard(
    candidate: FoodCandidate,
    included: Boolean,
    onPortionChange: (Double) -> Unit,
    onInclude: () -> Unit,
    onRename: (String) -> Unit,
) {
    TapCard {
        Column(Modifier.animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(candidate.foodName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${candidate.kcal.roundToInt()} kcal • P ${candidate.proteinG.roundToInt()} • " +
                            "C ${candidate.carbsG.roundToInt()} • F ${candidate.fatG.roundToInt()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    Modifier
                        .clickable(onClick = onInclude)
                        .background(
                            if (included) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            CircleShape,
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        if (included) "Included" else "Include",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (included) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            ConfidenceMeter(candidate.confidence)
            Spacer(Modifier.height(8.dp))
            Text("PORTION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                candidate.portionOptionsG.forEach { grams ->
                    val selected = grams.roundToInt() == candidate.selectedPortionG.roundToInt()
                    Text(
                        "${grams.roundToInt()} g",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable { onPortionChange(grams) }
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                MaterialTheme.shapes.extraSmall,
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            QuietNote(candidate.rationale)
        }
    }
}

class MealReviewViewModel(
    private val repo: AppRepository,
    private val coach: CoachService,
    private val settings: SettingsStore,
    private val photoPath: String,
) : ViewModel() {
    private var photoSaved = false

    override fun onCleared() {
        if (!photoSaved && photoPath.isNotBlank()) repo.deleteLocalPhoto(photoPath)
        super.onCleared()
    }

    data class SelectableCandidate(
        val food: FoodCandidate,
        val included: Boolean = true,
    )

    data class UiState(
        val loading: Boolean = true,
        val error: String? = null,
        val providerName: String = "demo-mock",
        val candidates: List<SelectableCandidate> = emptyList(),
        val mealType: String = "lunch",
    ) {
        val selectedKcal: Double get() = candidates.filter { it.included }.sumOf { it.food.kcal }
        val selectedProtein: Double get() = candidates.filter { it.included }.sumOf { it.food.proteinG }
        val selectedCarbs: Double get() = candidates.filter { it.included }.sumOf { it.food.carbsG }
        val selectedFat: Double get() = candidates.filter { it.included }.sumOf { it.food.fatG }
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        analyze()
    }

    fun analyze() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val prefs = settings.snapshotPrefs()
                val hour = java.time.LocalTime.now().hour
                val mealType = when (hour) {
                    in 5..10 -> "breakfast"
                    in 11..15 -> "lunch"
                    in 16..18 -> "snack"
                    else -> "dinner"
                }
                val bytes = if (photoPath.isNotBlank()) File(photoPath).readBytes() else ByteArray(64)
                val analysis = coach.analyzeMealPhoto(bytes, mealType, prefs)
                _state.value = UiState(
                    loading = false,
                    providerName = analysis.provider,
                    candidates = analysis.candidates.map { SelectableCandidate(it, included = true) },
                    mealType = mealType,
                )
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = "Photo analysis failed. You can still add the meal manually.",
                )
            }
        }
    }

    fun setPortion(index: Int, grams: Double) {
        val entry = _state.value.candidates.getOrNull(index) ?: return
        val updated = coach.scaleCandidate(entry.food, grams)
        _state.value = _state.value.copy(
            candidates = _state.value.candidates.toMutableList().also { it[index] = entry.copy(food = updated) },
        )
    }

    fun toggleInclude(index: Int) {
        val entry = _state.value.candidates.getOrNull(index) ?: return
        _state.value = _state.value.copy(
            candidates = _state.value.candidates.toMutableList().also { it[index] = entry.copy(included = !entry.included) },
        )
    }

    fun rename(index: Int, name: String) {
        val entry = _state.value.candidates.getOrNull(index) ?: return
        _state.value = _state.value.copy(
            candidates = _state.value.candidates.toMutableList().also {
                it[index] = entry.copy(food = entry.food.copy(foodName = name))
            },
        )
    }

    fun saveConfirmed(onDone: () -> Unit) {
        viewModelScope.launch {
            val mealId = repo.newId()
            val s = _state.value
            val items = s.candidates.filter { it.included }.map { sel ->
                val c = sel.food
                MealItem(
                    id = repo.newId(), mealId = mealId, foodName = c.foodName, foodId = c.foodId,
                    portionG = c.selectedPortionG, kcal = c.kcal, proteinG = c.proteinG,
                    carbsG = c.carbsG, fatG = c.fatG,
                    confidence = c.confidence, source = "user_confirmed",
                )
            }
            repo.upsertMeal(
                Meal(
                    id = mealId,
                    loggedAtEpochMs = System.currentTimeMillis(),
                    mealType = s.mealType,
                    status = "confirmed",
                    source = if (photoPath.isBlank()) "manual" else "photo",
                    photoUri = if (photoPath.isBlank()) null else photoPath,
                    notes = null,
                    items = items,
                ),
            )
            photoSaved = true
            onDone()
        }
    }

    companion object {
        fun factory(repo: AppRepository, coach: CoachService, settings: SettingsStore, photoPath: String) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MealReviewViewModel(repo, coach, settings, photoPath) as T
            }
    }
}

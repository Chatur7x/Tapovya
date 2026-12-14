package com.tapovya.app.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.logic.CoachRules
import com.tapovya.app.core.model.Meal
import com.tapovya.app.core.model.TrainingSession
import com.tapovya.app.core.ui.GroundingBadge
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.StatBlock
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.theme.Accent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Today dashboard: one primary action, compact context, plan, coach note grounded in records. */
@Composable
fun TodayScreen(
    onTrain: () -> Unit,
    onFood: () -> Unit,
    onSkinHair: () -> Unit,
    onProducts: () -> Unit,
    onCoach: () -> Unit,
    onSettings: () -> Unit,
) {
    val settings = koinInject<SettingsStore>()
    val repo = koinInject<AppRepository>()
    val coach = koinInject<CoachService>()
    val vm: TodayViewModel = viewModel(factory = TodayViewModel.factory(settings, repo, coach))
    val state by vm.state.collectAsState()

    LaunchedEffect(Unit) { vm.refresh() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Your day", style = MaterialTheme.typography.displaySmall)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings")
            }
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF263718), Color(0xFF172015), Color(0xFF111413)),
                            ),
                            MaterialTheme.shapes.medium,
                        )
                        .padding(20.dp),
                ) {
                    Text(
                        "YOUR NEXT STEP  /  ${state.planMode.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Accent,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (state.hasActiveSession) "Pick up where you left off." else state.planTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (state.hasActiveSession) "Your session is still open." else state.planDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(20.dp))
                    TapPrimaryButton(
                        if (state.hasActiveSession) "Resume workout" else "View workout",
                        onClick = onTrain,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBlock(
                        "Sessions",
                        "${state.sessions7d}",
                        hint = "last 7 days",
                        modifier = Modifier.weight(1f),
                    )
                    StatBlock(
                        "Minutes",
                        "${state.trainedMinutes7d}",
                        hint = "trained",
                        modifier = Modifier.weight(1f),
                    )
                    StatBlock(
                        "Kcal est.",
                        "${state.todayKcal}",
                        hint = "logged today",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item {
                Column {
                    SectionHeader("Capture & explore")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TodayAction("01", "Log a meal", "Photo or manual", onFood, Modifier.weight(1f))
                        TodayAction("02", "Skin & hair", if (state.skinHairDue) "Check-in due" else "Open journal", onSkinHair, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TodayAction("03", "Scan product", "Read the label", onProducts, Modifier.weight(1f))
                        TodayAction("04", "Ask coach", "Based on your log", onCoach, Modifier.weight(1f))
                    }
                }
            }
            item {
                TapCard {
                    Column {
                        SectionHeader("Coach note")
                        state.coachNote.take(1).forEach { g ->
                            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                                GroundingBadge(g.source.name.lowercase())
                                Spacer(Modifier.padding(4.dp))
                                Text(
                                    g.statement,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 8.dp).weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Ask the coach ›",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .let { m ->
                                    m.then(
                                        Modifier.androidClickable(onClick = onCoach),
                                    )
                                },
                        )
                    }
                }
            }
            item {
                TapCard {
                    Column {
                        SectionHeader("Skin & hair")
                        Text(
                            if (state.skinHairDue) "A journal check-in is due today" else "Journal is up to date",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        QuietNote(
                            "Photos are affected by lighting and angle. Comparisons organize your records — they don't prove change.",
                        )
                        Spacer(Modifier.height(10.dp))
                        TapPrimaryButton(
                            if (state.skinHairDue) "Add entry" else "Open journal",
                            onClick = onSkinHair,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            item {
                TapCard {
                    Column {
                        SectionHeader("Recent meals")
                        if (state.recentMeals.isEmpty()) {
                            QuietNote("Nothing logged yet. Snap a photo or add a meal manually.")
                            Spacer(Modifier.height(10.dp))
                            TapPrimaryButton("Log food", onClick = onFood, modifier = Modifier.fillMaxWidth())
                        } else {
                            state.recentMeals.take(3).forEach { meal ->
                                MealRow(meal)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Open food ›",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.androidClickable(onClick = onFood),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayAction(
    number: String,
    title: String,
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(106.dp),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(number, style = MaterialTheme.typography.labelSmall, color = Accent)
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MealRow(meal: Meal) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                meal.mealType.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                meal.items.joinToString(", ") { it.foodName }.ifEmpty { "No items" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "${meal.items.sumOf { it.kcal }.roundToInt()} kcal",
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                if (meal.status == "confirmed") "confirmed" else "estimate",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Small helper: clickable text. */
private fun Modifier.androidClickable(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

class TodayViewModel(
    private val settings: SettingsStore,
    private val repo: AppRepository,
    private val coach: CoachService,
) : ViewModel() {

    data class UiState(
        val hasActiveSession: Boolean = false,
        val todayKcal: Int = 0,
        val sessions7d: Int = 0,
        val trainedMinutes7d: Int = 0,
        val planTitle: String = "Move with purpose.",
        val planMode: String = "Home",
        val planDetail: String = "A focused session for today",
        val skinHairDue: Boolean = true,
        val recentMeals: List<Meal> = emptyList(),
        val coachNote: List<com.tapovya.app.core.model.GroundedStatement> = emptyList(),
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            combine(repo.sessionsFlow(), repo.mealsFlow(), repo.skinHairEntriesFlow()) { _, _, _ -> Unit }
                .collect { refresh() }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val dayMs = 24 * 60 * 60 * 1000L
            val today = LocalDate.now()
            val todayMeals = repo.mealsOn(today).filter { it.status == "confirmed" }
            val sessions = repo.completedSince(System.currentTimeMillis() - 7 * dayMs)
            val skinHair = repo.allSkinHairEntries()
            val lastEntry = skinHair.maxByOrNull { it.capturedAtEpochMs }
            val due = lastEntry == null || (System.currentTimeMillis() - lastEntry.capturedAtEpochMs) > 3 * dayMs

            val snap = CoachRules.Snapshot(
                last7dSessions = repo.sessionsSince(System.currentTimeMillis() - 7 * dayMs),
                last7dMeals = todayMeals,
                skinHairEntries = skinHair,
            )
            val profile = settings.snapshotProfile()
            val prefs = settings.snapshotPrefs()
            val mode = if ("full_gym" in prefs.equipment) "gym" else "home"
            val goal = prefs.goals.firstOrNull() ?: "general_wellness"
            val plan = Catalog.templates.filter { it.mode == mode }
                .minByOrNull { if (it.goal == goal) 0 else 1 }
            _state.value = UiState(
                hasActiveSession = repo.sessionsSince(System.currentTimeMillis() - dayMs)
                    .any { it.status == "active" },
                todayKcal = todayMeals.sumOf { m -> m.items.sumOf { it.kcal } }.roundToInt(),
                sessions7d = sessions.size,
                trainedMinutes7d = sessions.sumOf { it.durationMin }.roundToInt(),
                planTitle = plan?.name ?: "Move with purpose.",
                planMode = mode.replaceFirstChar { it.uppercase() },
                planDetail = plan?.let { "${it.blocks.size} movements · ${goal.replace('_', ' ')}" }
                    ?: "Choose a training mode to begin.",
                skinHairDue = due,
                recentMeals = todayMeals.asReversed(),
                coachNote = CoachRules.answer("progress", snap, profile.weightKg, profile.experienceLevel),
            )
        }
    }

    companion object {
        fun factory(settings: SettingsStore, repo: AppRepository, coach: CoachService) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = TodayViewModel(settings, repo, coach) as T
            }
    }
}

package com.tapovya.app.feature.progress

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.logic.CoachRules
import com.tapovya.app.core.model.WeeklyReview
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.EmptyState
import com.tapovya.app.core.ui.LoadingState
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.StatBlock
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapSecondaryButton
import com.tapovya.app.core.theme.Accent
import com.tapovya.app.core.theme.Chart2
import com.tapovya.app.core.theme.Chart3
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Progress: weekly trends from ACTUAL logged data — adherence, volume, duration,
 * meal patterns, photo milestones — plus the coach's weekly review with citations
 * into the user's own records. Charts reveal after data loads (no looping decor).
 */
@Composable
fun ProgressScreen(onSkinHair: () -> Unit) {
    val coach = koinInject<CoachService>()
    val repo = koinInject<AppRepository>()
    val vm: ProgressViewModel = viewModel(factory = ProgressViewModel.factory(coach, repo))
    val state by vm.state.collectAsState()

    LaunchedEffect(Unit) { vm.load() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text("Progress", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(16.dp))

        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (0..2).forEach { back ->
                val week = LocalDate.now().with(DayOfWeek.MONDAY).minusWeeks(back.toLong())
                val active = state.weekStart == week
                Text(
                    if (back == 0) "This week" else "–${back}w",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { vm.setWeek(week) }
                        .background(
                            if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            MaterialTheme.shapes.extraSmall,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                state.loading -> item { LoadingState("Crunching your records…") }
                state.review == null -> item {
                    EmptyState(
                        title = "No data yet",
                        body = "Log a workout or a meal and this screen fills with your real trends.",
                    )
                }
                else -> {
                    val review = state.review!!
                    item {
                        TapCard {
                            Column {
                                SectionHeader("Week of ${review.metrics.weekStartIso}")
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    StatBlock("adherence", "${review.metrics.adherencePct.roundToInt()}%", modifier = Modifier.weight(1f))
                                    StatBlock("volume", "${review.metrics.volumeKg.roundToInt()} kg", modifier = Modifier.weight(1f))
                                    StatBlock("trained", "${review.metrics.durationMin.roundToInt()} min", modifier = Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    StatBlock(
                                        "avg kcal/day",
                                        review.metrics.avgKcalPerDay?.roundToInt()?.toString() ?: "—",
                                        hint = if (review.metrics.avgKcalPerDay != null) "estimate" else "need 2+ days",
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatBlock("meals days", "${review.metrics.mealsLoggedDays}", modifier = Modifier.weight(1f))
                                    StatBlock("photos", "${review.metrics.photoEntries}", modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    item {
                        TapCard {
                            Column {
                                SectionHeader("Adherence")
                                AdherenceBar(review.metrics.adherencePct.toFloat())
                                Spacer(Modifier.height(12.dp))
                                SectionHeader("Volume by day")
                                DayBars(state.volumeByDay, review.metrics.weekStartIso)
                                Spacer(Modifier.height(12.dp))
                                SectionHeader("Duration by day")
                                DayBars(state.durationByDay, review.metrics.weekStartIso, color = Chart2)
                            }
                        }
                    }
                    item {
                        TapCard {
                            Column {
                                SectionHeader("Coach review")
                                Text(review.reviewText, style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(8.dp))
                                if (review.citations.isNotEmpty()) {
                                    SectionHeader("Cited from your records")
                                    review.citations.forEach { c ->
                                        Row(Modifier.padding(vertical = 3.dp)) {
                                            Badge(c.refType, BadgeTone.NEUTRAL)
                                            Spacer(Modifier.padding(4.dp))
                                            Text(
                                                "${c.date}: ${c.detail}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(start = 8.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        TapSecondaryButton("Open skin & hair journal", onClick = onSkinHair, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun AdherenceBar(pct: Float) {
    val animated by animateFloatAsState(pct.coerceIn(0f, 100f) / 100f, tween(600), label = "adherence")
    Column {
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxWidth()
                .height(14.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.extraSmall),
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth(animated)
                    .height(14.dp)
                    .background(Accent, MaterialTheme.shapes.extraSmall),
            )
        }
        Spacer(Modifier.height(4.dp))
        QuietNote("Completed sessions vs the 3-per-week plan for your level.")
    }
}

@Composable
private fun DayBars(values: List<Double>, weekStartIso: String, color: androidx.compose.ui.graphics.Color = Accent) {
    val reveal by animateFloatAsState(1f, tween(700), label = "chart-reveal")
    Canvas(Modifier.fillMaxWidth().height(96.dp)) {
        if (values.isEmpty()) return@Canvas
        val max = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val n = values.size
        val gap = 10.dp.toPx()
        val barW = (size.width - gap * (n - 1)) / n
        values.forEachIndexed { i, v ->
            val h = ((v / max * (size.height - 8.dp.toPx())) * reveal).toFloat()
            drawRoundRect(
                color = if (v > 0) color else androidx.compose.ui.graphics.Color(0xFF2A2E2E),
                topLeft = Offset(i * (barW + gap), size.height - h),
                size = androidx.compose.ui.geometry.Size(barW, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
        }
    }
    Text(
        "Mon – Sun of $weekStartIso",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

class ProgressViewModel(private val coach: CoachService, private val repo: AppRepository) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val weekStart: LocalDate = LocalDate.now().with(DayOfWeek.MONDAY),
        val review: WeeklyReview? = null,
        val volumeByDay: List<Double> = emptyList(),
        val durationByDay: List<Double> = emptyList(),
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            combine(repo.sessionsFlow(), repo.mealsFlow(), repo.skinHairEntriesFlow()) { _, _, _ -> Unit }
                .collect { load() }
        }
    }

    fun load() {
        viewModelScope.launch {
            val week = _state.value.weekStart
            val review = coach.weeklyReview(week)
            // volume/duration per weekday from real sessions
            val sessions = repo.sessionsSince(week.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
                .filter { it.startedAtEpochMs < week.plusDays(7).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
            val volume = MutableList(7) { 0.0 }
            val duration = MutableList(7) { 0.0 }
            sessions.filter { it.status == "completed" }.forEach { s ->
                val dow = CoachRules.localDate(s.startedAtEpochMs).dayOfWeek.value - 1
                if (dow in 0..6) {
                    volume[dow] += s.totalVolumeKg
                    duration[dow] += s.durationMin
                }
            }
            _state.value = UiState(
                loading = false,
                weekStart = week,
                review = review,
                volumeByDay = volume,
                durationByDay = duration,
            )
        }
    }

    fun setWeek(week: LocalDate) {
        _state.value = _state.value.copy(weekStart = week)
        load()
    }

    companion object {
        fun factory(coach: CoachService, repo: AppRepository) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ProgressViewModel(coach, repo) as T
            }
    }
}

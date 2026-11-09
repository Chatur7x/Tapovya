package com.tapovya.app.core.logic

import com.tapovya.app.core.model.Citation
import com.tapovya.app.core.model.CoachAction
import com.tapovya.app.core.model.GroundedStatement
import com.tapovya.app.core.model.GroundingSource
import com.tapovya.app.core.model.Meal
import com.tapovya.app.core.model.SkinHairEntry
import com.tapovya.app.core.model.TrainingSession
import com.tapovya.app.core.model.WeeklyMetrics
import com.tapovya.app.core.model.WeeklyReview
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * The local Tapovya Coach brain: deterministic rules over the user's own records.
 * Every statement is grounded (user_data / general_guidance / estimate).
 * An optional LLM layer can REWRITE the text — it never generates the numbers.
 */
object CoachRules {

    data class Snapshot(
        val last7dSessions: List<TrainingSession>,
        val last7dMeals: List<Meal>,
        val skinHairEntries: List<SkinHairEntry>,
        val plannedPerWeek: Int = 3,
    )

    fun classifyIntent(text: String): String {
        val t = text.lowercase()
        return when {
            listOf("progress", "how am i doing", "week", "review", "streak", "adherence").any { it in t } -> "progress"
            listOf("eat", "food", "meal", "diet", "protein", "calorie", "kcal").any { it in t } -> "nutrition"
            listOf("workout", "train", "exercise", "plan", "routine", "sets", "reps", "rest").any { it in t } -> "training"
            listOf("burn", "energy").any { it in t } -> "energy"
            listOf("skin", "hair", "face", "scalp", "acne", "dandruff").any { it in t } -> "skin"
            listOf("help", "what can you").any { it in t } -> "help"
            else -> "general"
        }
    }

    fun answer(question: String, snap: Snapshot, weightKg: Double?, experience: String): List<GroundedStatement> {
        val done = snap.last7dSessions.filter { it.status == "completed" }
        val volume = done.sumOf { it.totalVolumeKg }
        val duration = done.sumOf { it.durationMin }
        val kcalByDay = snap.last7dMeals.groupBy { dayKey(it.loggedAtEpochMs) }
            .mapValues { (_, meals) -> meals.sumOf { m -> m.items.sumOf { it.kcal } } }
        return when (classifyIntent(question)) {
            "progress" -> listOfNotNull(
                if (done.isEmpty()) GroundedStatement(
                    "No completed workouts in the last 7 days — a short session today builds the streak back.",
                    GroundingSource.USER_DATA,
                ) else GroundedStatement(
                    "You completed ${done.size} workouts in the last 7 days (${duration.roundToInt()} min, ${volume.roundToInt()} kg total volume).",
                    GroundingSource.USER_DATA,
                ),
                kcalLine(kcalByDay),
                GroundedStatement(
                    "Progress shows volume, duration, and meal patterns from your records.",
                    GroundingSource.GENERAL_GUIDANCE,
                ),
            )
            "nutrition" -> listOf(
                kcalLine(kcalByDay),
                GroundedStatement(
                    "For meal ideas, Food → Suggestions adapts to your goals, diet, and allergy list.",
                    GroundingSource.GENERAL_GUIDANCE,
                ),
            )
            "training" -> {
                val latest = done.maxByOrNull { it.startedAtEpochMs }
                listOfNotNull(
                    if (done.isEmpty()) GroundedStatement(
                        "No completed workouts logged in the last 7 days.", GroundingSource.USER_DATA,
                    ) else GroundedStatement(
                        "You completed ${done.size} workouts (${duration.roundToInt()} min) in the last 7 days.",
                        GroundingSource.USER_DATA,
                    ),
                    latest?.let {
                        GroundedStatement(
                            "Your latest session: “${it.title}” on ${isoDate(it.startedAtEpochMs)} (${it.durationMin.roundToInt()} min).",
                            GroundingSource.USER_DATA,
                        )
                    },
                    GroundedStatement(progressionHint(experience), GroundingSource.GENERAL_GUIDANCE),
                )
            }
            "energy" -> {
                val w = weightKg ?: 70.0
                val (lo, hi) = EnergyMath.range(6.0, w, 45.0)
                listOf(
                    GroundedStatement(
                        "A typical 45-minute mixed workout is roughly $lo–$hi kcal for someone around ${w.roundToInt()} kg (MET-based estimate, not a measurement).",
                        GroundingSource.ESTIMATE,
                    ),
                    GroundedStatement(
                        "Session energy ranges use the formula in docs/calculations.md; they are population-average estimates.",
                        GroundingSource.GENERAL_GUIDANCE,
                    ),
                )
            }
            "skin" -> listOf(
                GroundedStatement(
                    "Your journal has ${snap.skinHairEntries.size} entries. Photos are affected by lighting and angle — comparisons organize your records, they don't prove change.",
                    GroundingSource.USER_DATA,
                ),
                GroundedStatement(
                    "For diagnosis or treatment, see a dermatologist — app guidance is general care only.",
                    GroundingSource.GENERAL_GUIDANCE,
                ),
            )
            "help" -> listOf(
                GroundedStatement("I can explain your training progress, meal patterns, product scans, and skin & hair journal — all from your own records.", GroundingSource.GENERAL_GUIDANCE),
                GroundedStatement("Everything I say is labeled: your data, general guidance, or an estimate.", GroundingSource.GENERAL_GUIDANCE),
            )
            else -> listOfNotNull(
                if (done.isEmpty()) GroundedStatement("No completed workouts in the last 7 days.", GroundingSource.USER_DATA)
                else GroundedStatement("You completed ${done.size} workouts in the last 7 days.", GroundingSource.USER_DATA),
                GroundedStatement("Ask me about your training week, meals, products, or skin & hair journal.", GroundingSource.GENERAL_GUIDANCE),
            )
        }
    }

    fun suggestedActions(question: String): List<CoachAction> = when (classifyIntent(question)) {
        "progress" -> listOf(CoachAction("Open progress", "progress"))
        "nutrition" -> listOf(CoachAction("See suggestions", "food/suggestions"))
        "training" -> listOf(CoachAction("Start today's workout", "train"))
        "skin" -> listOf(CoachAction("Open skin & hair", "skinhair"))
        else -> emptyList()
    }

    private fun kcalLine(kcalByDay: Map<String, Double>): GroundedStatement =
        if (kcalByDay.size < 2) GroundedStatement(
            "Not enough logged meals yet for a pattern read — logging 2+ days enables daily estimates.",
            GroundingSource.USER_DATA,
        ) else GroundedStatement(
            "Average intake across ${kcalByDay.size} logged days: ~${kcalByDay.values.average().roundToInt()} kcal/day (estimate from your confirmed items).",
            GroundingSource.ESTIMATE,
        )

    fun progressionHint(experience: String): String =
        "Start with a load you can control for all sets, leaving ~2 reps in reserve. " +
            "When you hit the top of your rep range at an RPE around ${if (experience == "advanced") "8" else "7"}, add 2.5 kg next session."

    fun actionsFor(question: String) = suggestedActions(question)

    /** Weekly review computed locally from the user's records, with citations. */
    fun weeklyReview(
        weekStart: LocalDate,
        sessions: List<TrainingSession>,
        meals: List<Meal>,
        photoEntries: Int,
        plannedPerWeek: Int = 3,
    ): WeeklyReview {
        val weekEnd = weekStart.plusDays(7)
        val inWeek = sessions.filter {
            val d = localDate(it.startedAtEpochMs)
            !d.isBefore(weekStart) && d.isBefore(weekEnd)
        }
        val done = inWeek.filter { it.status == "completed" }
        val volume = done.sumOf { it.totalVolumeKg }
        val duration = done.sumOf { it.durationMin }
        val mealDays = meals.filter {
            val d = localDate(it.loggedAtEpochMs)
            !d.isBefore(weekStart) && d.isBefore(weekEnd) && it.status == "confirmed"
        }.groupBy { localDate(it.loggedAtEpochMs) }
        val avgKcal = mealDays.takeIf { it.size >= 2 }
            ?.let { days -> days.values.sumOf { ms -> ms.sumOf { m -> m.items.sumOf { it.kcal } } } / days.size }

        val metrics = WeeklyMetrics(
            weekStartIso = weekStart.toString(),
            sessionsDone = done.size,
            sessionsPlanned = plannedPerWeek,
            adherencePct = if (plannedPerWeek > 0) (100.0 * done.size / plannedPerWeek).roundToInt().toDouble() else 0.0,
            volumeKg = (volume * 10).roundToInt() / 10.0,
            durationMin = (duration * 10).roundToInt() / 10.0,
            mealsLoggedDays = mealDays.size,
            avgKcalPerDay = avgKcal?.roundToInt()?.toDouble(),
            photoEntries = photoEntries,
        )

        val lines = mutableListOf<String>()
        if (done.isNotEmpty()) {
            lines += "You trained ${done.size} of $plannedPerWeek planned sessions (${metrics.adherencePct.roundToInt()}% adherence), ${duration.roundToInt()} minutes and ${volume.roundToInt()} kg of total volume."
            lines += "Session dates: " + done.sortedBy { it.startedAtEpochMs }.joinToString(", ") { isoDate(it.startedAtEpochMs) } + "."
        } else {
            lines += "No completed sessions this week — a fresh week starts now."
        }
        lines += if (avgKcal != null) {
            "Meals were logged on ${mealDays.size} days, averaging ~${avgKcal.roundToInt()} kcal/day (estimate)."
        } else {
            "Fewer than 2 days of meals logged — daily nutrition estimates need more data."
        }

        val citations = done.sortedBy { it.startedAtEpochMs }.map {
            Citation(
                refType = "session", refId = it.id, date = isoDate(it.startedAtEpochMs),
                detail = "${it.title} — ${it.durationMin.roundToInt()} min, ${it.totalVolumeKg.roundToInt()} kg volume",
            )
        }
        return WeeklyReview(metrics, lines.joinToString(" "), citations)
    }

    fun dayKey(epochMs: Long): String = localDate(epochMs).toString()
    fun localDate(epochMs: Long): LocalDate = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    fun isoDate(epochMs: Long): String = localDate(epochMs).toString()
}

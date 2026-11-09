package com.tapovya.app.feature.products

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.logic.IngredientAnalyzer
import com.tapovya.app.core.model.ProductAnalysisResult
import com.tapovya.app.core.model.ProductScan
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.EmptyState
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TopBarScaffold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Product result: source + freshness, readable ingredient breakdown, allergen and
 * added-sugar callouts, rule-based alternatives, and an honest "insufficient data" state.
 * Never a safety score. Never "chemical-free" as a classification.
 */
@Composable
fun ProductResultScreen(scanId: String, onBack: () -> Unit) {
    val repo = koinInject<AppRepository>()
    var scan by remember { mutableStateOf<ProductScan?>(null) }
    var conflicts by remember { mutableStateOf<List<String>>(emptyList()) }
    val settings = koinInject<SettingsStore>()

    LaunchedEffect(scanId) {
        scan = repo.sessionByIdPublic(scanId)
        settings.snapshotPrefs().allergies.let { allergies ->
            scan?.result?.let { analysis -> conflicts = IngredientAnalyzer.allergenConflicts(analysis, allergies) }
        }
    }

    TopBarScaffold(title = "Product", onBack = onBack) {
        val s = scan
        when {
            s == null -> EmptyState(title = "Scan not found", body = "This scan is no longer available.")
            s.result == null -> EmptyState(
                title = "No analysis yet",
                body = "Re-scan the product or add its ingredient list.",
            )
            else -> ResultBody(s.result!!, s, conflicts)
        }
    }
}

@Composable
private fun ResultBody(analysis: ProductAnalysisResult, scan: ProductScan, conflicts: List<String>) {
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(analysis.productName ?: scan.productName ?: "Product", style = MaterialTheme.typography.headlineMedium)
                if (analysis.barcode != null) {
                    Text("Barcode ${analysis.barcode}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(4.dp))
                Row {
                    Badge(
                        when (analysis.source) {
                            "openfoodfacts" -> "source: open food facts"
                            else -> "source: your label entry"
                        },
                        BadgeTone.NEUTRAL,
                    )
                }
                Text(
                    "Scanned ${Instant.ofEpochMilli(scan.scannedAtEpochMs).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (analysis.status == "insufficient_data") {
            item {
                TapCard {
                    Column {
                        Text("Not enough data", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            analysis.disclaimer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            if (conflicts.isNotEmpty()) {
                item {
                    TapCard {
                        Column {
                            Row {
                                Badge("your allergens present", BadgeTone.DANGER)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "This label contains: ${conflicts.joinToString(", ")} — matching your saved allergy list.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = com.tapovya.app.core.theme.Danger,
                            )
                        }
                    }
                }
            }
            if (analysis.allergenHits.isNotEmpty() && conflicts.isEmpty()) {
                item {
                    TapCard {
                        Column {
                            SectionHeader("Allergens on label")
                            Text(analysis.allergenHits.joinToString(", "), style = MaterialTheme.typography.bodyLarge)
                            QuietNote("None of these match your saved allergy list.")
                        }
                    }
                }
            }
            if (analysis.addedSugars.isNotEmpty()) {
                item {
                    TapCard {
                        Column {
                            SectionHeader("Added sugars")
                            Text(analysis.addedSugars.joinToString(", "), style = MaterialTheme.typography.bodyLarge)
                            QuietNote("These sweetener entries count toward added-sugar intake.")
                        }
                    }
                }
            }
            item { SectionHeader("Ingredients (${analysis.totalIngredients})") }
            items(analysis.ingredients, key = { it.name + it.hashCode() }) { ing ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(ing.name, style = MaterialTheme.typography.bodyLarge)
                        if (ing.matched) {
                            val meta = buildString {
                                append(ing.category.replace("_", " "))
                                ing.allergenGroup?.let { append(" • allergen: ${it.replace("_", " ")}") }
                                if (ing.isAddedSugar) append(" • added sugar")
                                if (ing.irritant) append(" • common irritant")
                            }
                            Text(
                                meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (ing.note != null) {
                                Text(ing.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text(
                                "Unknown to the reference knowledge base — no guess made.",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.tapovya.app.core.theme.Warn,
                            )
                        }
                    }
                    Badge(
                        when {
                            ing.allergenGroup != null -> "allergen"
                            ing.isAddedSugar -> "sugar"
                            ing.irritant -> "irritant"
                            ing.matched -> "known"
                            else -> "unknown"
                        },
                        when {
                            ing.allergenGroup != null -> BadgeTone.DANGER
                            ing.isAddedSugar -> BadgeTone.WARN
                            ing.irritant -> BadgeTone.WARN
                            ing.matched -> BadgeTone.NEUTRAL
                            else -> BadgeTone.WARN
                        },
                    )
                }
            }
            if (analysis.unknownCount > 0) {
                item {
                    QuietNote("${analysis.unknownCount} ingredient(s) could not be matched. They're listed as unknown rather than guessed.")
                }
            }
            if (analysis.alternatives.isNotEmpty()) {
                item { SectionHeader("Practical alternatives") }
                items(analysis.alternatives, key = { it.title }) { alt ->
                    TapCard {
                        Column {
                            Text(alt.title, style = MaterialTheme.typography.titleSmall)
                            Text(alt.why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                QuietNote(analysis.disclaimer)
                if (analysis.dataFreshness != null) {
                    QuietNote(analysis.dataFreshness ?: "")
                }
            }
        }
    }
}

private suspend fun AppRepository.sessionByIdPublic(id: String): ProductScan? =
    scansFlow().first().firstOrNull { it.id == id }

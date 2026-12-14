package com.tapovya.app.feature.products

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.ProductScan
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TopBarScaffold
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ProductHistoryScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val repo = koinInject<AppRepository>()
    val scans by remember(repo) { repo.scansFlow() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<ProductScan?>(null) }

    TopBarScaffold(title = "Saved scans", onBack = onBack) {
        if (scans.isEmpty()) {
            QuietNote("No products scanned yet. Scan a barcode or enter an ingredient label.", Modifier.padding(20.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(scans, key = { it.id }) { scan ->
                    TapCard(modifier = Modifier.fillMaxWidth().clickable { onOpen(scan.id) }) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(scan.productName ?: scan.barcode ?: "Ingredient label", style = MaterialTheme.typography.titleMedium)
                                QuietNote(Instant.ofEpochMilli(scan.scannedAtEpochMs).atZone(ZoneId.systemDefault())
                                    .format(DateTimeFormatter.ofPattern("MMM d, yyyy • HH:mm")))
                            }
                            TextButton(onClick = { pendingDelete = scan }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { scan -> AlertDialog(
        onDismissRequest = { pendingDelete = null },
        title = { Text("Delete saved scan?") },
        text = { Text("The product analysis will be removed from your local history.") },
        confirmButton = { TextButton(onClick = {
            pendingDelete = null
            scope.launch { repo.deleteScan(scan.id) }
        }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Keep") } },
    ) }
}

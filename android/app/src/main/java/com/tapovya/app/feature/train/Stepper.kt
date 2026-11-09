package com.tapovya.app.feature.train

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Integer stepper (reps). 48dp touch targets, immediate feedback. */
@Composable
fun Stepper(
    label: String,
    value: Int,
    onDelta: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            StepButton("−", "decrease $label") { onDelta(-1) }
            Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                Text(value.toString(), style = MaterialTheme.typography.labelLarge)
            }
            StepButton("+", "increase $label") { onDelta(1) }
        }
    }
}

/** Load stepper with 2.5 kg increments. */
@Composable
fun LoadStepper(
    value: Double,
    onDelta: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text("LOAD KG", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            StepButton("−", "decrease load") { onDelta(-2.5) }
            Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                Text(if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(value), style = MaterialTheme.typography.labelLarge)
            }
            StepButton("+", "increase load") { onDelta(2.5) }
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .height(48.dp)
            .fillMaxWidth(0.22f)
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.extraSmall)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MaterialTheme.typography.headlineSmall)
    }
}

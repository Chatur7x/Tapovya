package com.tapovya.app.feature.onboarding

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.theme.Accent
import com.tapovya.app.core.theme.TextSecondary
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import org.koin.compose.koinInject

/**
 * Welcome: near-black canvas, typographic promise, one lime action.
 * The abstract linework is drawn in-canvas (original project asset).
 */
@Composable
fun WelcomeScreen(onStart: () -> Unit, onDemo: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Spacer(Modifier.height(48.dp))
            Text(
                "TAPOVYA",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                "Train. Eat. Understand.",
                style = MaterialTheme.typography.headlineSmall,
                color = Accent,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                "A personal improvement companion for training, food, products, and skin & hair —" +
                    " built on your records, honest estimates, and your consent.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Original abstract linework: concentric arcs suggesting motion.
        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2
                val cy = size.height / 2
                repeat(5) { i ->
                    drawArc(
                        color = if (i == 4) Accent.copy(alpha = 0.9f) else Color(0xFF2A2E2E),
                        startAngle = -60f + i * 12f,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(cx - 30.dp.toPx() - i * 14.dp.toPx(), cy - 30.dp.toPx() - i * 14.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(60.dp.toPx() + i * 28.dp.toPx(), 60.dp.toPx() + i * 28.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            TapPrimaryButton(
                "Start fresh",
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            TapSecondaryButton(
                "Explore in demo mode",
                onClick = onDemo,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Demo mode works fully offline with sample data. You can connect your own server later in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Onboarding: one decision per screen, progress dots, back/skip paths,
 * plain-language consent steps.
 */
@Composable
fun OnboardingScreen(demoMode: Boolean, onDone: () -> Unit) {
    val settings = koinInject<com.tapovya.app.core.data.prefs.SettingsStore>()
    val repo = koinInject<com.tapovya.app.core.data.repo.AppRepository>()
    val vm: OnboardingViewModel = viewModel(
        key = "onboarding-$demoMode",
        factory = OnboardingViewModel.factory(settings, repo, demoMode),
    )
    val state by vm.state.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(OnboardingViewModel.STEPS.size) { i ->
                val active = i == state.step
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(width = if (active) 22.dp else 8.dp, height = 8.dp)
                        .background(
                            if (active) Accent else Color(0xFF2A2E2E),
                            CircleShape,
                        ),
                )
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .animateContentSize(),
        ) {
            when (OnboardingViewModel.STEPS[state.step]) {
                OnboardingViewModel.Step.GOALS -> ChoiceStep(
                    title = "What are you training for?",
                    subtitle = "Pick any that apply.",
                    options = mapOf(
                        "strength" to "Strength",
                        "conditioning" to "Conditioning",
                        "mobility" to "Mobility",
                        "body_composition" to "Body composition",
                        "general_wellness" to "General wellness",
                        "martial_arts" to "Martial arts",
                    ),
                    selected = state.goals,
                    onToggle = vm::toggleGoal,
                )
                OnboardingViewModel.Step.EXPERIENCE -> ChoiceStep(
                    title = "How much training experience?",
                    subtitle = "This shapes starting volume and progression.",
                    options = mapOf("beginner" to "Beginner", "intermediate" to "Intermediate", "advanced" to "Advanced"),
                    selected = listOf(state.experience),
                    onToggle = { vm.setExperience(it) },
                    single = true,
                )
                OnboardingViewModel.Step.ACTIVITY -> ChoiceStep(
                    title = "Daily activity outside training?",
                    subtitle = null,
                    options = mapOf(
                        "sedentary" to "Mostly sitting",
                        "light" to "Lightly active",
                        "moderate" to "Moderately active",
                        "active" to "Active",
                        "athlete" to "Athlete-level",
                    ),
                    selected = listOf(state.activity),
                    onToggle = { vm.setActivity(it) },
                    single = true,
                )
                OnboardingViewModel.Step.DIET -> ChoiceStep(
                    title = "Dietary preferences?",
                    subtitle = "Used to filter meal suggestions. Optional.",
                    options = mapOf(
                        "no_restrictions" to "No restrictions",
                        "vegetarian" to "Vegetarian",
                        "vegan" to "Vegan",
                        "eggetarian" to "Eggetarian",
                        "pescatarian" to "Pescatarian",
                        "high_protein" to "High protein focus",
                        "low_sugar" to "Low added sugar",
                    ),
                    selected = state.dietary,
                    onToggle = vm::toggleDietary,
                )
                OnboardingViewModel.Step.ALLERGIES -> ChoiceStep(
                    title = "Any allergies?",
                    subtitle = "We'll flag these in meals and product scans.",
                    options = mapOf(
                        "milk" to "Milk", "eggs" to "Eggs", "peanuts" to "Peanuts",
                        "tree_nuts" to "Tree nuts", "soy" to "Soy", "wheat_gluten" to "Wheat / gluten",
                        "fish" to "Fish", "shellfish" to "Shellfish", "sesame" to "Sesame",
                        "mustard" to "Mustard", "coconut" to "Coconut",
                    ),
                    selected = state.allergies,
                    onToggle = vm::toggleAllergy,
                )
                OnboardingViewModel.Step.EQUIPMENT -> ChoiceStep(
                    title = "What do you have access to?",
                    subtitle = "Plans adapt to your equipment.",
                    options = mapOf(
                        "bodyweight" to "Bodyweight only", "dumbbells" to "Dumbbells",
                        "kettlebell" to "Kettlebell", "resistance_bands" to "Resistance bands",
                        "pull_up_bar" to "Pull-up bar", "bench" to "Bench",
                        "full_gym" to "Full gym", "mat" to "Mat",
                    ),
                    selected = state.equipment,
                    onToggle = vm::toggleEquipment,
                )
                OnboardingViewModel.Step.PRIVACY -> ConsentStep(state = state, vm = vm)
            }
            Spacer(Modifier.height(24.dp))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (state.step > 0) {
                TapSecondaryButton("Back", onClick = vm::back, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
            }
            TapPrimaryButton(
                if (state.step == OnboardingViewModel.STEPS.size - 1) "Finish" else "Continue",
                onClick = { vm.next(onDone) },
                modifier = Modifier.weight(1f),
                enabled = state.step != OnboardingViewModel.STEPS.size - 1 || state.cameraConsent != null,
            )
        }
    }
}

@Composable
private fun ChoiceStep(
    title: String,
    subtitle: String?,
    options: Map<String, String>,
    selected: List<String>,
    onToggle: (String) -> Unit,
    single: Boolean = false,
) {
    Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
    if (subtitle != null) {
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(16.dp))
    options.forEach { (key, label) ->
        val isSelected = key in selected
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clickable { onToggle(key) }
                .border(
                    1.dp,
                    if (isSelected) Accent else MaterialTheme.colorScheme.outline,
                    MaterialTheme.shapes.small,
                )
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    MaterialTheme.shapes.small,
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (isSelected) {
                Text("✓", color = Accent, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun ConsentStep(state: OnboardingViewModel.UiState, vm: OnboardingViewModel) {
    Text("Privacy & permissions", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp))
    QuietNote(
        "Tapovya is designed for sensitive wellness data. Everything is stored locally on your device by default. " +
            "Each permission below is separate, revocable in Settings, and never required to use the app.",
    )
    Spacer(Modifier.height(16.dp))

    ConsentRow(
        "Camera use",
        "Used only on capture screens: meals, product labels, skin & hair, form checks.",
        state.cameraConsent,
    ) { vm.setCameraConsent(it) }
    ConsentRow(
        "Store photos on device",
        "Photos stay in app-private storage. You can delete any photo, any time.",
        state.mediaConsent,
    ) { vm.setMediaConsent(it) }
    ConsentRow(
        "Cloud image analysis",
        "Optional. OFF means photos never leave your device; analysis uses on-device/demo modes only.",
        state.cloudConsent,
    ) { vm.setCloudConsent(it) }
    ConsentRow(
        "Reminders",
        "Local notifications for journal and training nudges. No marketing, ever.",
        state.notificationConsent,
    ) { vm.setNotificationConsent(it) }
    Spacer(Modifier.height(8.dp))
    QuietNote(
        "Health Connect integration is planned; consent will be requested separately when it ships.",
    )
}

@Composable
private fun ConsentRow(title: String, body: String, granted: Boolean?, onSet: (Boolean) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
            .padding(14.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row {
            ConsentPill("Allow", granted == true) { onSet(true) }
            Spacer(Modifier.width(8.dp))
            ConsentPill("Don't allow", granted == false) { onSet(false) }
        }
    }
}

@Composable
private fun ConsentPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clickable(onClick = onClick)
            .border(
                1.dp,
                if (selected) Accent else MaterialTheme.colorScheme.outlineVariant,
                CircleShape,
            )
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, CircleShape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Accent else TextSecondary)
    }
}

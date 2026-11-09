package com.tapovya.app.feature.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.CoachMessage
import com.tapovya.app.core.ui.GroundingBadge
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.TapSecondaryButton
import com.tapovya.app.core.theme.Accent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * One coach, chat-style. Every reply shows its grounding: your data, general
 * guidance, or an estimate. Suggested actions route into the app.
 */
@Composable
fun CoachScreen() {
    val coach = koinInject<CoachService>()
    val repo = koinInject<AppRepository>()
    val vm: CoachViewModel = viewModel(factory = CoachViewModel.factory(coach, repo))
    val messages by vm.messages.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        Text("Coach", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(16.dp))
        QuietNote(
            "Answers come from your logged records, general guidance, or estimates — each statement is labeled.",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text("Ask anything about your training, food, products, or skin & hair.", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(12.dp))
                        listOf(
                            "How was my training week?",
                            "What should I eat after a workout?",
                            "Any meal ideas for tonight?",
                            "What can you help with?",
                        ).forEach { suggestion ->
                            TapSecondaryButton(
                                suggestion,
                                onClick = { vm.ask(suggestion) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            )
                        }
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                MessageBubble(msg)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask your coach…") },
                modifier = Modifier.weight(1f),
                maxLines = 3,
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (input.isNotBlank()) {
                        vm.ask(input)
                        input = ""
                    }
                },
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Accent)
            }
        }
    }
}

@Composable
private fun MessageBubble(msg: CoachMessage) {
    val isUser = msg.role == "user"
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .background(
                    if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    MaterialTheme.shapes.medium,
                )
                .padding(12.dp),
        ) {
            Text(msg.text, style = MaterialTheme.typography.bodyMedium)
            if (!isUser) {
                if (msg.grounding.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    msg.grounding.forEach { g ->
                        Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                            GroundingBadge(g.source.name.lowercase())
                            Text(
                                if (g.source.name == "USER_DATA") "" else "",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                if (msg.actions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    msg.actions.forEach { a ->
                        Text(
                            "${a.label} ›",
                            style = MaterialTheme.typography.labelLarge,
                            color = Accent,
                        )
                    }
                }
            }
        }
    }
}

class CoachViewModel(private val coach: CoachService, private val repo: AppRepository) : ViewModel() {

    val messages: StateFlow<List<CoachMessage>> = repo.coachMessagesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun ask(text: String) {
        viewModelScope.launch {
            repo.addCoachMessage(
                CoachMessage(
                    id = repo.newId(), role = "user", text = text,
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
            coach.ask(text)
        }
    }

    companion object {
        fun factory(coach: CoachService, repo: AppRepository) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    CoachViewModel(coach, repo) as T
            }
    }
}

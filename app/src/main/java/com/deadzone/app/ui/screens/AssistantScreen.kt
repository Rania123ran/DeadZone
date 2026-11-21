package com.deadzone.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deadzone.app.ui.components.AppCard
import com.deadzone.app.ui.components.InferenceSourceChip
import com.deadzone.app.ui.components.StatusBadge
import com.deadzone.app.ui.components.VerbatimCitationCard
import com.deadzone.app.ui.theme.*
import com.deadzone.core.DeadZoneCore
import com.deadzone.core.domain.model.AskResult
import kotlinx.coroutines.launch

data class UiChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val result: AskResult? = null
)

@Composable
fun AssistantScreen(
    core: DeadZoneCore,
    tripId: String = "manali-leh-2026"
) {
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var inputQuery by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }

    val messages = remember {
        mutableStateListOf(
            UiChatMessage(
                isUser = false,
                text = "Welcome to DeadZone Co-Pilot! I am grounded in your offline Manali → Leh trip documents. Ask me anything about tickets, checkpoints, fuel, hotels, or emergencies."
            )
        )
    }

    val sampleQueries = listOf(
        "Where is the last petrol pump?",
        "What time does the bus leave?",
        "Is Rohtang Pass open right now?",
        "Where can I rent scuba diving gear?",
        "What is the emergency helpline number?"
    )

    fun sendQuestion(query: String) {
        val q = query.trim()
        if (q.isEmpty() || isThinking) return

        messages.add(UiChatMessage(isUser = true, text = q))
        inputQuery = ""
        isThinking = true

        coroutineScope.launch {
            try {
                val askResult = core.ask(q, tripId)
                val responseText = when (askResult.status) {
                    AskResult.Status.ANSWERED -> askResult.answer ?: "Answer verified against offline documents."
                    AskResult.Status.QUEUED -> askResult.answer ?: "Question queued for live reconnect."
                    AskResult.Status.NOT_IN_DOCS -> "This query is not covered in your verified offline travel documents. To prevent hallucinations in the dead zone, no answer is invented."
                    AskResult.Status.ERROR -> askResult.answer ?: "An error occurred during query processing."
                }
                messages.add(UiChatMessage(isUser = false, text = responseText, result = askResult))
            } catch (t: Throwable) {
                messages.add(
                    UiChatMessage(
                        isUser = false,
                        text = "Exception: ${t.javaClass.simpleName}: ${t.message}",
                        result = AskResult(
                            status = AskResult.Status.ERROR,
                            answer = t.message,
                            path = AskResult.Path.RETRIEVAL_ONLY,
                            latencyMs = 0L
                        )
                    )
                )
            } finally {
                isThinking = false
                listState.animateScrollToItem(messages.size - 1)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy900)
    ) {
        // Chat Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DeadZone Co-Pilot Assistant",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LightText
                )
                Text(
                    text = "Strict Verbatim Hallucination Guard Enforced",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldGreen
                )
            }
            StatusBadge(
                label = "HYBRID NANO",
                containerColor = EmeraldBg,
                contentColor = EmeraldGreen
            )
        }

        HorizontalDivider(color = NavyBorder)

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                if (msg.isUser) {
                    UserMessageBubble(text = msg.text)
                } else {
                    AssistantMessageBubble(message = msg)
                }
            }

            if (isThinking) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = BluePrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Retrieving local facts & verifying with Gemini Nano...",
                            color = SlateText,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Preset query suggestions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sampleQueries.take(2).forEach { sample ->
                Box(
                    modifier = Modifier
                        .background(Navy700, RoundedCornerShape(8.dp))
                        .clickable { sendQuestion(sample) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(text = sample, color = SlateText, fontSize = 11.sp, maxLines = 1)
                }
            }
        }

        // Input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy800)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputQuery,
                onValueChange = { inputQuery = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask about fuel, schedule, emergency...", color = SlateText, fontSize = 13.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = LightText,
                    unfocusedTextColor = LightText,
                    focusedBorderColor = BluePrimary,
                    unfocusedBorderColor = NavyBorder,
                    focusedContainerColor = Navy900,
                    unfocusedContainerColor = Navy900
                ),
                shape = RoundedCornerShape(12.dp),
                maxLines = 3
            )

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = { sendQuestion(inputQuery) },
                enabled = inputQuery.isNotBlank() && !isThinking,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = BluePrimary,
                    disabledContainerColor = Navy700
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun UserMessageBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(BluePrimary, RoundedCornerShape(16.dp, 16.dp, 2.dp, 16.dp))
                .padding(12.dp)
        ) {
            Text(text = text, color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable
fun AssistantMessageBubble(message: UiChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        AppCard(
            modifier = Modifier.widthIn(max = 340.dp),
            backgroundColor = Navy800
        ) {
            val res = message.result

            if (res != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (res.status) {
                        AskResult.Status.ANSWERED -> {
                            InferenceSourceChip(
                                path = res.path,
                                latencyMs = res.latencyMs,
                                modelName = res.modelName
                            )
                            if (res.guardPassed == true) {
                                StatusBadge(
                                    label = "🛡️ VerbatimGuard: PASSED (Grounding Verified)",
                                    containerColor = EmeraldBg,
                                    contentColor = EmeraldGreen
                                )
                            }
                        }
                        AskResult.Status.QUEUED -> {
                            StatusBadge(
                                label = "⚡ OFFLINE QUEUED (${res.queuedId?.take(8) ?: "Pending"})",
                                containerColor = AmberBg,
                                contentColor = AmberWarning
                            )
                        }
                        AskResult.Status.NOT_IN_DOCS -> {
                            StatusBadge(
                                label = "🛡️ VerbatimGuard: BLOCKED (Ungrounded Refusal)",
                                containerColor = RedBg,
                                contentColor = RedError
                            )
                        }
                        AskResult.Status.ERROR -> {
                            StatusBadge(
                                label = "❌ ERROR",
                                containerColor = RedBg,
                                contentColor = RedError
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = message.text,
                color = LightText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            // Verbatim Quote Badge if answered with citation
            res?.citation?.let { citation ->
                Spacer(modifier = Modifier.height(10.dp))
                VerbatimCitationCard(citation = citation)
            }
        }
    }
}

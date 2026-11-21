package com.deadzone.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deadzone.app.ui.theme.*
import com.deadzone.core.domain.model.AskResult

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(containerColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun InferenceSourceChip(
    path: AskResult.Path,
    latencyMs: Long,
    modelName: String? = null,
    modifier: Modifier = Modifier
) {
    val label = when (path) {
        AskResult.Path.ON_DEVICE -> "⚡ ${modelName ?: "On-Device: Gemini Nano (PREVIEW_FAST)"} (${latencyMs}ms)"
        AskResult.Path.CLOUD -> "☁️ ${modelName ?: "Cloud: gemini-3.8-flash"} (${latencyMs}ms)"
        AskResult.Path.STATIC -> "🛡️ ${modelName ?: "Static Emergency Protocol"} (${latencyMs}ms)"
        AskResult.Path.QUEUED -> "⚡ ${modelName ?: "Offline Reconnect Queue"} (${latencyMs}ms)"
        AskResult.Path.RETRIEVAL_ONLY -> "🔍 ${modelName ?: "Retrieval Only"} (${latencyMs}ms)"
    }

    val (containerColor, contentColor) = when (path) {
        AskResult.Path.ON_DEVICE -> Pair(EmeraldBg, EmeraldGreen)
        AskResult.Path.CLOUD -> Pair(Color(0xFF1E3A8A), BluePrimary)
        AskResult.Path.STATIC -> Pair(AmberBg, AmberWarning)
        AskResult.Path.QUEUED -> Pair(AmberBg, AmberWarning)
        AskResult.Path.RETRIEVAL_ONLY -> Pair(Navy700, SlateText)
    }

    StatusBadge(
        label = label,
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier
    )
}

@Composable
fun VerbatimCitationCard(
    citation: AskResult.Citation,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0F231D), RoundedCornerShape(10.dp))
            .border(1.dp, Color(0xFF1B4D3E), RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "✓ VERBATIM SOURCE CITATION",
                color = EmeraldGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Fact #${citation.factId}",
                color = SlateText,
                fontSize = 11.sp
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "\"${citation.quote}\"",
            color = Color(0xFFE2E8F0),
            fontSize = 13.sp,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
        )
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = SlateText
            )
        }
    }
}

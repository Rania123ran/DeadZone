package com.deadzone.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
    backgroundColor: Color = Navy800,
    borderColor: Color = NavyBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor, RoundedCornerShape(14.dp))
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(16.dp),
        content = content
    )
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
            .background(containerColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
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
        AskResult.Path.ON_DEVICE -> "⚡ ${modelName ?: "Gemini Nano · On device"} (${latencyMs}ms)"
        AskResult.Path.CLOUD -> "☁️ ${modelName ?: "Cloud · gemini-2.5-flash"} (${latencyMs}ms)"
        AskResult.Path.STATIC -> "🛡️ ${modelName ?: "Static · Emergency protocol"} (${latencyMs}ms)"
        AskResult.Path.QUEUED -> "⚡ ${modelName ?: "Queued · Offline reconnect"} (${latencyMs}ms)"
        AskResult.Path.RETRIEVAL_ONLY -> "🔍 ${modelName ?: "Offline Hybrid · Local BM25 + VerbatimGuard"} (${latencyMs}ms)"
    }

    val (containerColor, contentColor) = when (path) {
        AskResult.Path.ON_DEVICE -> Pair(EmeraldBg, EmeraldGreen)
        AskResult.Path.CLOUD -> Pair(Navy700, BluePrimary)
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
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
            Text(
                text = "Fact ID: ${citation.factId}",
                color = SlateText,
                fontSize = 10.sp
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "\"${citation.quote}\"",
            color = Color(0xFFE2E8F0),
            fontSize = 13.sp,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            lineHeight = 18.sp
        )
    }
}

@Composable
fun SectionTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = LightText
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SlateText
            )
        }
    }
}

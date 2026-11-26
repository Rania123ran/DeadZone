package com.deadzone.core.ai

import com.deadzone.core.domain.model.Fact
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class QAResponse(
    val verdict: Verdict,
    val answer: String? = null,
    val factId: String? = null,
    val quote: String? = null
) {
    @Serializable
    enum class Verdict {
        ANSWERED,
        NEEDS_LIVE,
        NOT_IN_DOCS
    }
}

object QAPromptBuilder {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun buildPrompt(
        question: String,
        facts: List<Fact>,
        isRetry: Boolean = false,
        tripContext: com.deadzone.core.domain.engine.TripContext? = null
    ): String {
        val tripHeader = if (tripContext != null && (tripContext.origin.isNotBlank() || tripContext.destination.isNotBlank() || tripContext.stops.isNotEmpty())) {
            """
TRIP CONTEXT:
- Route: ${tripContext.origin} → ${tripContext.destination} (${tripContext.title})
- Travel Date: ${tripContext.travelDate}
- Travel Mode / Vehicle: ${tripContext.travelMode}
- Preferences: ${tripContext.preferences}
- Notes / Description: ${tripContext.description}
- Ordered Waypoints / Stops: ${tripContext.stops.joinToString(" → ")}
            """.trimIndent()
        } else ""

        val factsBlock = facts.joinToString("\n\n") { f ->
            "FACT [${f.id}] (${f.category.name}): ${f.title}\n${f.text}"
        }

        val retryWarning = if (isRetry) {
            "\nCRITICAL: Answer directly and accurately based on the trip context and facts above."
        } else ""

        return """
You are DeadZone Co-Pilot, an intelligent, conversational offline travel assistant. Answer the traveler's question directly, concisely, and helpfully using the trip context and verified saved facts below.

$tripHeader

SAVED FACTS:
$factsBlock$retryWarning

INSTRUCTIONS:
1. Provide a direct, helpful, natural conversational answer based on the trip context and facts above. Do NOT output robotic or canned templates.
2. If the user's question asks about something completely unrelated to travel or this route, or if zero relevant information exists in the trip details and saved facts:
   {"verdict":"NOT_IN_DOCS"}
3. If the question requires live internet telemetry (current road blockages today, live fuel price right now, live weather this hour):
   {"verdict":"NEEDS_LIVE"}
4. If answered:
   - "verdict": "ANSWERED"
   - "answer": direct, helpful conversational answer
   - "factId": exact ID of supporting fact, or "${tripContext?.tripId ?: "trip"}-context" if derived from trip details
   - "quote": concise supporting quote or reference

Output raw JSON: {"verdict": "ANSWERED"|"NEEDS_LIVE"|"NOT_IN_DOCS", "factId": "...", "quote": "...", "answer": "..."}

Question: $question
        """.trimIndent()
    }

    fun parseResponse(raw: String): QAResponse {
        val cleaned = raw
            .replace(Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*```$"), "")
            .trim()

        return try {
            jsonParser.decodeFromString<QAResponse>(cleaned)
        } catch (_: Exception) {
            // Regex fallback if LLM adds text around JSON
            val verdictMatch = Regex("\"verdict\"\\s*:\\s*\"(ANSWERED|NEEDS_LIVE|NOT_IN_DOCS)\"", RegexOption.IGNORE_CASE).find(cleaned)
            val answerMatch = Regex("\"answer\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(cleaned)
            val factIdMatch = Regex("\"factId\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(cleaned)
            val quoteMatch = Regex("\"quote\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(cleaned)

            if (verdictMatch != null) {
                val verdict = when (verdictMatch.groupValues[1].uppercase()) {
                    "ANSWERED" -> QAResponse.Verdict.ANSWERED
                    "NEEDS_LIVE" -> QAResponse.Verdict.NEEDS_LIVE
                    else -> QAResponse.Verdict.NOT_IN_DOCS
                }
                QAResponse(
                    verdict = verdict,
                    answer = answerMatch?.groupValues?.get(1),
                    factId = factIdMatch?.groupValues?.get(1),
                    quote = quoteMatch?.groupValues?.get(1)
                )
            } else {
                QAResponse(verdict = QAResponse.Verdict.NOT_IN_DOCS)
            }
        }
    }
}

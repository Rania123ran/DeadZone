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

    fun buildPrompt(question: String, facts: List<Fact>, isRetry: Boolean = false): String {
        val factsBlock = facts.joinToString("\n\n") { f ->
            "FACT [${f.id}]: ${f.title}\n${f.text}"
        }

        val retryWarning = if (isRetry) {
            "\nCRITICAL: Your previous response failed quote verification. Ensure your quote is 100% VERBATIM word-for-word from the chosen fact, and every single number/time in your answer is present in that quote."
        } else ""

        return """
You are DeadZone Co-Pilot, an offline travel assistant. Answer the question ONLY from the verified facts below. Do NOT assume or invent information.

FACTS:
$factsBlock$retryWarning

INSTRUCTIONS:
1. If question is not answerable from facts: {"verdict":"NOT_IN_DOCS"}
2. If question requires live telemetries (current delays, traffic right now, weather today): {"verdict":"NEEDS_LIVE"}
3. If answered:
   - "verdict": "ANSWERED"
   - "factId": exact ID of supporting fact
   - "quote": exact verbatim excerpt from that fact
   - "answer": concise response. Every number and time in answer MUST appear in quote.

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

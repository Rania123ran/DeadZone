package com.deadzone.core.ai

import com.deadzone.core.domain.model.Fact

data class GuardResult(
    val isValid: Boolean,
    val error: String? = null,
    val normalizedQuote: String? = null
)

object VerbatimGuard {

    private fun normalize(str: String): String {
        return str.lowercase().replace(Regex("\\s+"), " ").trim()
    }

    fun extractNumbers(text: String): List<String> {
        val matches = Regex("\\d+(?:[.:]\\d+)?").findAll(text)
        return matches.map { it.value.trim() }.toList()
    }

    fun validate(
        answer: String?,
        factId: String?,
        quote: String?,
        retrievedFacts: List<Fact>
    ): GuardResult {
        if (answer.isNullOrBlank() || factId.isNullOrBlank() || quote.isNullOrBlank()) {
            return GuardResult(isValid = false, error = "Missing answer, factId, or quote.")
        }

        // 1. factId must be in retrieved facts
        val targetFact = retrievedFacts.find { it.id == factId }
            ?: return GuardResult(
                isValid = false,
                error = "Quoted factId '$factId' is not among retrieved facts."
            )

        // 2. quote must appear verbatim (normalized) in the fact
        val normFact = normalize("${targetFact.title} ${targetFact.text}")
        val normQuote = normalize(quote)

        if (normQuote.length < 5) {
            return GuardResult(isValid = false, error = "Citation quote is too short to verify.")
        }

        if (!normFact.contains(normQuote)) {
            return GuardResult(
                isValid = false,
                error = "Quote was not found verbatim in fact '${targetFact.title}'."
            )
        }

        // 3. Every number/time in answer must appear in quote
        val answerNumbers = extractNumbers(answer)
        val quoteNumbers = extractNumbers(quote).toSet()

        for (num in answerNumbers) {
            if (num !in quoteNumbers) {
                return GuardResult(
                    isValid = false,
                    error = "Hallucination guard: Number/time '$num' in answer is not supported by the quote."
                )
            }
        }

        return GuardResult(
            isValid = true,
            normalizedQuote = quote.trim()
        )
    }
}

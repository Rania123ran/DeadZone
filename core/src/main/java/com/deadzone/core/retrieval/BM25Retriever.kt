package com.deadzone.core.retrieval

import com.deadzone.core.domain.model.Fact
import kotlin.math.ln

data class ScoredFact(
    val fact: Fact,
    val score: Double,
    val matchedTerms: List<String>
)

object BM25Retriever {

    private val STOPWORDS = setOf(
        "a", "about", "above", "after", "again", "against", "all", "am", "an", "and", "any", "are",
        "as", "at", "be", "because", "been", "before", "being", "below", "between", "both", "but", "by",
        "can", "did", "do", "does", "doing", "down", "during", "each", "few", "for", "from",
        "had", "has", "have", "having", "he", "her", "here", "him", "his", "how", "i", "if", "in",
        "into", "is", "it", "its", "just", "me", "more", "most", "my", "no", "nor", "not", "now",
        "of", "off", "on", "once", "only", "or", "other", "our", "out", "over", "own", "same", "she",
        "should", "so", "some", "such", "than", "that", "the", "their", "them", "then", "there",
        "these", "they", "this", "those", "through", "to", "too", "under", "until", "up", "very",
        "was", "we", "were", "what", "when", "where", "which", "while", "who", "why", "with", "you", "your"
    )

    private val SYNONYM_GROUPS = listOf(
        listOf("fuel", "petrol", "diesel", "pump", "gas", "refuel", "gasoline", "oil", "tank"),
        listOf("hotel", "stay", "checkin", "check-in", "checkout", "check-out", "room", "booking", "reservation", "lodge", "camp", "homestay"),
        listOf("atm", "cash", "money", "currency", "bank", "withdraw", "rupees"),
        listOf("bus", "transit", "transport", "ticket", "departure", "depart", "arrival", "arrive", "seat", "timing", "schedule", "hrtc"),
        listOf("bike", "motorcycle", "rental", "rent", "deposit", "himalayan", "enfield", "scooter"),
        listOf("permit", "pass", "ilp", "innerline", "inner-line", "checkpoint", "rohtang", "sarchu", "koksar", "barrier"),
        listOf("medical", "doctor", "altitude", "ams", "hospital", "oxygen", "clinic", "emergency", "chamber", "medic", "sick", "health")
    )

    private val SYNONYM_LOOKUP: Map<String, List<String>> = buildMap {
        for (group in SYNONYM_GROUPS) {
            for (term in group) {
                put(term, group.filter { it != term })
            }
        }
    }

    fun stem(word: String): String {
        val w = word.lowercase()
        return when {
            w.endsWith("ing") && w.length > 5 -> w.substring(0, w.length - 3)
            w.endsWith("ies") && w.length > 4 -> w.substring(0, w.length - 3) + "y"
            w.endsWith("ed") && w.length > 4 -> w.substring(0, w.length - 2)
            w.endsWith("es") && w.length > 4 -> w.substring(0, w.length - 2)
            w.endsWith("s") && !w.endsWith("ss") && w.length > 3 -> w.substring(0, w.length - 1)
            else -> w
        }
    }

    fun tokenize(text: String): List<String> {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 1 && it !in STOPWORDS }
            .map { stem(it) }
    }

    fun expandTokens(tokens: List<String>): List<String> {
        val expanded = tokens.toMutableSet()
        for (token in tokens) {
            SYNONYM_LOOKUP[token]?.forEach { syn ->
                expanded.add(stem(syn))
            }
        }
        return expanded.toList()
    }

    /**
     * BM25 retrieval constrained to a strict ~1200-token budget (~4800 chars)
     */
    fun retrieve(
        facts: List<Fact>,
        query: String,
        tokenBudget: Int = 1200,
        titleBoost: Double = 1.5,
        minScoreThreshold: Double = 0.15
    ): List<ScoredFact> {
        val rawTokens = tokenize(query)
        val queryTokens = expandTokens(rawTokens)
        if (queryTokens.isEmpty() || facts.isEmpty()) return emptyList()

        val docTokens = facts.map {
            tokenize(it.text) to tokenize(it.title)
        }
        val totalDocs = facts.size
        val avgDocLen = docTokens.sumOf { it.first.size + it.second.size }.toDouble() / totalDocs

        val dfMap = queryTokens.associateWith { qTerm ->
            docTokens.count { qTerm in it.first || qTerm in it.second }
        }

        val k1 = 1.2
        val b = 0.75
        val scoredList = mutableListOf<ScoredFact>()

        facts.forEachIndexed { i, fact ->
            val (bodyToks, titleToks) = docTokens[i]
            val docLen = bodyToks.size + titleToks.size
            var score = 0.0
            val matched = mutableListOf<String>()

            for (qTerm in queryTokens) {
                val df = dfMap[qTerm] ?: 0
                if (df == 0) continue

                val idf = ln(1.0 + (totalDocs - df + 0.5) / (df + 0.5))
                val bodyTf = bodyToks.count { it == qTerm }
                val titleTf = titleToks.count { it == qTerm }
                val effectiveTf = bodyTf + titleTf * titleBoost

                if (effectiveTf > 0) {
                    matched.add(qTerm)
                    val tfPart = (effectiveTf * (k1 + 1.0)) / (effectiveTf + k1 * (1.0 - b + b * (docLen / (if (avgDocLen > 0) avgDocLen else 1.0))))
                    score += idf * tfPart
                }
            }

            if (score >= minScoreThreshold) {
                scoredList.add(ScoredFact(fact, score, matched))
            }
        }

        scoredList.sortByDescending { it.score }

        // Apply strict ~1200-token budget (~4 chars per token)
        val selected = mutableListOf<ScoredFact>()
        var tokenCount = 0

        for (item in scoredList) {
            val factTokens = (item.fact.title.length + item.fact.text.length) / 4
            if (tokenCount + factTokens > tokenBudget && selected.isNotEmpty()) {
                break
            }
            selected.add(item)
            tokenCount += factTokens
        }

        return selected
    }
}

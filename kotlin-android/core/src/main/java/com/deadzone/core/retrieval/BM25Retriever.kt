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
        listOf("fuel", "petrol", "diesel", "pump", "gas", "refuel", "gasoline", "oil", "tank", "station", "stop"),
        listOf("hotel", "stay", "checkin", "check-in", "checkout", "check-out", "room", "booking", "reservation", "lodge", "camp", "homestay", "destination"),
        listOf("atm", "cash", "money", "currency", "bank", "withdraw", "rupees", "services"),
        listOf("bus", "transit", "transport", "ticket", "departure", "depart", "arrival", "arrive", "seat", "timing", "schedule", "hrtc", "express"),
        listOf("bike", "motorcycle", "rental", "rent", "deposit", "himalayan", "enfield", "scooter", "vehicle", "car"),
        listOf("permit", "pass", "ilp", "innerline", "inner-line", "checkpoint", "rohtang", "sarchu", "koksar", "barrier", "darcha", "upshi", "checkpost", "need"),
        listOf("medical", "doctor", "altitude", "ams", "hospital", "oxygen", "clinic", "emergency", "chamber", "medic", "sick", "health", "facility"),
        listOf("stage", "waypoint", "milestone", "route", "next", "traverse", "itinerary", "distance", "elevation")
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
            val categoryKeywords = when (it.category) {
                com.deadzone.core.domain.model.FactCategory.FUEL -> "fuel petrol diesel pump gas refill oil station"
                com.deadzone.core.domain.model.FactCategory.MEDICAL -> "medical hospital doctor clinic oxygen ams health first aid"
                com.deadzone.core.domain.model.FactCategory.ACCOMMODATION -> "hotel stay room booking lodge camp transit camp"
                com.deadzone.core.domain.model.FactCategory.TRANSPORT -> "transport bus bike vehicle rental car flight schedule departure timing ticket"
                com.deadzone.core.domain.model.FactCategory.PERMITS -> "permit pass checkpoint checkpost ilp border police"
                com.deadzone.core.domain.model.FactCategory.EMERGENCY -> "emergency helpline police ambulance 112 1077 rescue sos"
                com.deadzone.core.domain.model.FactCategory.ATM_SERVICES -> "atm cash money currency bank withdraw"
                com.deadzone.core.domain.model.FactCategory.ROUTE_WAYPOINT -> "route waypoint pass summit mountain road milestone stage"
                else -> ""
            }
            val contentText = "${it.title} ${it.description} ${it.text} ${it.locationName.orEmpty()} ${it.category.name} ${it.kind.name} $categoryKeywords"
            tokenize(contentText) to tokenize(it.title)
        }
        val totalDocs = facts.size
        val avgDocLen = docTokens.sumOf { it.first.size + it.second.size }.toDouble() / totalDocs

        val dfMap = queryTokens.associateWith { qTerm ->
            docTokens.count { qTerm in it.first || qTerm in it.second }
        }

        val k1 = 1.2
        val b = 0.75
        val scoredList = mutableListOf<ScoredFact>()

        for (i in facts.indices) {
            val fact = facts[i]
            val (bodyToks, titleToks) = docTokens[i]
            val docLen = bodyToks.size + titleToks.size
            if (docLen == 0) continue

            var score = 0.0
            val matched = mutableListOf<String>()

            for (term in queryTokens) {
                val tfBody = bodyToks.count { it == term }
                val tfTitle = titleToks.count { it == term }
                val weightedTf = tfBody + (tfTitle * titleBoost)

                if (weightedTf > 0) {
                    matched.add(term)
                    val df = dfMap[term] ?: 0
                    val idf = ln((totalDocs - df + 0.5) / (df + 0.5) + 1.0)
                    val termWeight = if (term in rawTokens) 1.0 else 0.6
                    val tfComponent = (weightedTf * (k1 + 1.0)) / (weightedTf + k1 * (1.0 - b + b * (docLen / avgDocLen)))
                    score += idf * tfComponent * termWeight
                }
            }

            if (score >= minScoreThreshold) {
                scoredList.add(ScoredFact(fact = fact, score = score, matchedTerms = matched))
            }
        }

        // Rank by score descending
        val sorted = scoredList.sortedByDescending { it.score }

        // Token budget truncation (~4 chars per token)
        val maxChars = tokenBudget * 4
        var accumulatedChars = 0
        val budgeted = mutableListOf<ScoredFact>()

        for (sf in sorted) {
            val factChars = sf.fact.text.length + sf.fact.title.length
            if (accumulatedChars + factChars <= maxChars || budgeted.isEmpty()) {
                budgeted.add(sf)
                accumulatedChars += factChars
            } else {
                break
            }
        }

        return budgeted
    }
}

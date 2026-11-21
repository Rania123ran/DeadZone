package com.deadzone.core

import com.deadzone.core.ai.FakeEngine
import com.deadzone.core.ai.FakeEngineConfig
import com.deadzone.core.ai.VerbatimGuard
import com.deadzone.core.domain.builder.FactBuilder
import com.deadzone.core.domain.model.*
import com.deadzone.core.retrieval.BM25Retriever
import com.deadzone.core.router.QuestionRouter
import com.deadzone.core.router.RouterDecision
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Phase 1 Unit Tests verifying Core AI logic:
 * - Deterministic FactBuilder
 * - BM25 Retriever with Travel Synonyms & Custom Fact retrieval
 * - Question Router (Emergency card with disclaimer, Reconnect Queue with QUEUED status, Safe Not-In-Docs)
 * - Verbatim Quote Guard (Hallucination, Invented quote & Number/Time safety)
 * - FakeEngine execution
 */
class CoreLogicTest {

    private val tripId = "manali-leh-2026"
    private lateinit var sampleFacts: List<Fact>

    @Before
    fun setUp() {
        val entry = TripData(
            tripId = tripId,
            title = "Manali to Leh 2026",
            transports = listOf(
                TransportEntry(
                    carrier = "HRTC",
                    type = "Bus",
                    fromLocation = "Manali ISBT",
                    toLocation = "Keylong",
                    departureTime = "06:00 AM",
                    seatNumber = "14B"
                )
            ),
            hotels = listOf(
                HotelEntry(
                    hotelName = "Hotel Dekyid",
                    location = "Keylong",
                    checkInDate = "2026-06-15",
                    checkInTime = "14:00",
                    checkOutTime = "10:00 AM",
                    notes = "Early luggage drop permitted at 10:00 AM"
                )
            ),
            itineraryItems = listOf(
                ItineraryEntry(
                    dayNumber = 1,
                    date = "2026-06-15",
                    activity = "Drive from Manali through Atal Tunnel to Keylong",
                    notes = "Route: Manali, Atal Tunnel, Keylong"
                )
            ),
            emergencyContacts = listOf(
                EmergencyContactEntry(
                    name = "Himachal Disaster Helpline",
                    roleOrPost = "Government Authority",
                    phoneNumber = "1077",
                    locationHint = "Himachal Pradesh"
                )
            )
        )

        // Build deterministic facts from manual entry
        val built = FactBuilder.buildFactsFromTrip(entry)

        // Add additional pack and static emergency facts
        sampleFacts = built + listOf(
            Fact(
                id = "pack-fuel-05",
                tripId = tripId,
                kind = Fact.Kind.PACK,
                title = "Critical Route Advisory: Fuel at Tandi",
                text = "Tandi Indian Oil pump (km 110) is the LAST fuel station before Karu/Leh. The distance to the next fuel pump is 365 km with zero filling stations in between.",
                source = Fact.Source.CLOUD,
                updatedAt = System.currentTimeMillis()
            ),
            Fact(
                id = "emergency-helpline-06",
                tripId = tripId,
                kind = Fact.Kind.EMERGENCY,
                title = "Official National Emergency Number",
                text = "National Emergency: 112. Police, Fire, Ambulance 24x7.",
                source = Fact.Source.STATIC,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    @Test
    fun factBuilder_convertsManualFormEntriesDeterministically() {
        assertTrue(sampleFacts.any { it.title.contains("HRTC") && it.text.contains("06:00 AM") })
        assertTrue(sampleFacts.any { it.title.contains("Hotel Dekyid") && it.text.contains("14:00") })
        assertTrue(sampleFacts.any { it.title.contains("Emergency Contact") && it.text.contains("1077") })
    }

    @Test
    fun bm25Retriever_matchesTravelSynonyms_fuelToPetrol() {
        val results = BM25Retriever.retrieve(sampleFacts, "Where is the last petrol pump?")

        assertFalse("Expected retrieved facts for petrol query", results.isEmpty())
        assertEquals("pack-fuel-05", results[0].fact.id)
        assertTrue(results[0].matchedTerms.contains("fuel") || results[0].matchedTerms.contains("pump"))
    }

    @Test
    fun bm25Retriever_matchesBusSchedule() {
        val results = BM25Retriever.retrieve(sampleFacts, "What time does the morning bus leave?")

        assertFalse("Expected retrieved facts for bus query", results.isEmpty())
        assertTrue(results[0].fact.text.contains("06:00 AM"))
    }

    @Test
    fun bm25Retriever_retrievesCustomFact() {
        val customFact = Fact(
            id = "custom-oxygen-01",
            tripId = tripId,
            kind = Fact.Kind.HOTEL,
            title = "Keylong Hotel Oxygen Cylinder Availability",
            text = "Hotel Dekyid keeps two portable medical oxygen cylinders at the front desk for high altitude emergencies.",
            source = Fact.Source.USER,
            updatedAt = System.currentTimeMillis()
        )

        val updatedFacts = sampleFacts + customFact
        val results = BM25Retriever.retrieve(updatedFacts, "Does the hotel have oxygen cylinders?")

        assertFalse("Expected retrieved custom fact for oxygen query", results.isEmpty())
        assertEquals("custom-oxygen-01", results[0].fact.id)
        assertTrue(results[0].fact.text.contains("portable medical oxygen cylinders"))
    }

    @Test
    fun questionRouter_routesEmergencyKeywordsToStaticCard() {
        val decision = QuestionRouter.route("What is the emergency helpline number?", tripId, sampleFacts, 0L)

        assertTrue(decision is RouterDecision.StaticEmergency)
        val result = (decision as RouterDecision.StaticEmergency).result
        assertEquals(AskResult.Status.ANSWERED, result.status)
        assertEquals(AskResult.Path.STATIC, result.path)
        assertTrue(result.answer?.contains("112") == true || result.answer?.contains("1077") == true)
        assertTrue(
            "Emergency response must contain regional disclaimer",
            result.answer?.contains("Regional control-room numbers vary by district — verify locally. Last verified: Nov 2026") == true
        )
    }

    @Test
    fun questionRouter_routesLiveIntentToOfflineQueue() {
        val decision = QuestionRouter.route("Is Rohtang Pass open right now?", tripId, sampleFacts, 0L)

        assertTrue(decision is RouterDecision.QueueLiveInfo)
        val result = (decision as RouterDecision.QueueLiveInfo).result
        // Verify queued item reports QUEUED status, not RETRIEVAL_ONLY
        assertEquals(AskResult.Status.QUEUED, result.status)
        assertNotEquals(AskResult.Path.RETRIEVAL_ONLY, result.path)
        assertEquals(AskResult.Path.QUEUED, result.path)
        assertNotNull(result.queuedId)
    }

    @Test
    fun questionRouter_routesUnrelatedQuestionsToSafeNotInDocs() {
        val decision = QuestionRouter.route("Where can I rent scuba diving gear?", tripId, sampleFacts, 0L)

        assertTrue(decision is RouterDecision.NotInDocs)
        val result = (decision as RouterDecision.NotInDocs).result
        assertEquals(AskResult.Status.NOT_IN_DOCS, result.status)
        assertEquals(AskResult.Path.RETRIEVAL_ONLY, result.path)
    }

    @Test
    fun verbatimGuard_acceptsVerbatimQuote() {
        val fact = sampleFacts.first { it.id == "pack-fuel-05" }
        val answer = "Tandi Indian Oil pump (km 110) is the LAST fuel station before Karu/Leh."
        val quote = "Tandi Indian Oil pump (km 110) is the LAST fuel station before Karu/Leh."

        val guard = VerbatimGuard.validate(answer, fact.id, quote, listOf(fact))
        assertTrue(guard.isValid)
        assertNull(guard.error)
    }

    @Test
    fun verbatimGuard_blocksInventedQuoteNotInFact() {
        val fact = sampleFacts.first { it.id == "pack-fuel-05" }
        val answer = "Fuel is available at Sarchu campsite."
        val fakeQuote = "Fuel is available at Sarchu campsite for 150 rupees."

        val guard = VerbatimGuard.validate(answer, fact.id, fakeQuote, listOf(fact))
        assertFalse("Guard must reject fabricated quote", guard.isValid)
        assertTrue(guard.error?.contains("was not found verbatim") == true)
    }

    @Test
    fun verbatimGuard_blocksInventedNumberOrTime() {
        val fact = sampleFacts.first { it.id == "pack-fuel-05" }
        val quote = "Tandi Indian Oil pump (km 110) is the LAST fuel station before Karu/Leh."
        val hallucinatedAnswer = "The pump is at km 110 and open until 22:00 PM."

        val guard = VerbatimGuard.validate(hallucinatedAnswer, fact.id, quote, listOf(fact))
        assertFalse("Guard must reject fabricated time not in source quote", guard.isValid)
        assertTrue(guard.error?.contains("Hallucination guard: Number/time") == true)
    }

    @Test
    fun fakeEngine_producesDeterministicAnswersInTests() = runTest {
        val engine = FakeEngine(FakeEngineConfig(simulatedPath = AskResult.Path.ON_DEVICE))
        val output = engine.generateQA(
            question = "Where is the last fuel pump?",
            facts = listOf(sampleFacts.first { it.id == "pack-fuel-05" })
        )

        assertEquals(AskResult.Path.ON_DEVICE, output.source)
        assertTrue(output.rawText.contains("Tandi"))
    }

}

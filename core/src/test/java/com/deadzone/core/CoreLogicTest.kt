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
 * - Enriched Local Route Intelligence Schema (FactCategory, distanceKm, isVerifiedBooking)
 * - BM25 Retriever with Travel Synonyms & Custom Fact retrieval
 * - Question Router (Emergency card, RequiresLiveCheck with opt-in queueing, Safe Not-In-Docs)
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

        // Add additional enriched route pack facts and static emergency facts
        sampleFacts = built + listOf(
            Fact(
                id = "pack-fuel-05",
                tripId = tripId,
                category = FactCategory.FUEL,
                title = "Critical Route Advisory: Fuel at Tandi",
                description = "Tandi Indian Oil pump (km 110) is the LAST fuel station before Karu/Leh. The distance to the next fuel pump is 365 km with zero filling stations in between.",
                locationName = "Tandi Junction",
                distanceKm = 110.0,
                connectivityZone = SignalClassification.WEAK_ESTIMATED,
                sourceType = FactSourceType.AI_ROUTE_RESEARCH,
                sourceLabel = "AI Route Research",
                isVerifiedBooking = false,
                kind = Fact.Kind.PACK,
                text = "Tandi Indian Oil pump (km 110) is the LAST fuel station before Karu/Leh. The distance to the next fuel pump is 365 km with zero filling stations in between.",
                source = Fact.Source.CLOUD,
                updatedAt = System.currentTimeMillis()
            ),
            Fact(
                id = "pack-medical-07",
                tripId = tripId,
                category = FactCategory.MEDICAL,
                title = "Sarchu Military Transit Medical Camp",
                description = "Sarchu Military Transit Medical Camp at km 222 (4,290m) has hyperbaric chamber and emergency oxygen cylinders for high altitude emergencies.",
                locationName = "Sarchu",
                distanceKm = 222.0,
                connectivityZone = SignalClassification.DEAD_ZONE_ESTIMATED,
                sourceType = FactSourceType.AI_ROUTE_RESEARCH,
                sourceLabel = "AI Route Research",
                isVerifiedBooking = false,
                kind = Fact.Kind.PACK,
                text = "Sarchu Military Transit Medical Camp at km 222 (4,290m) has hyperbaric chamber and emergency oxygen cylinders for high altitude emergencies.",
                source = Fact.Source.CLOUD,
                updatedAt = System.currentTimeMillis()
            ),
            Fact(
                id = "emergency-helpline-06",
                tripId = tripId,
                category = FactCategory.EMERGENCY,
                title = "Official National Emergency Number",
                description = "National Emergency: 112. Police, Fire, Ambulance 24x7.",
                locationName = "National",
                distanceKm = 0.0,
                connectivityZone = SignalClassification.UNKNOWN,
                sourceType = FactSourceType.OFFICIAL_STATIC,
                sourceLabel = "National Emergency Protocol",
                isVerifiedBooking = true,
                kind = Fact.Kind.EMERGENCY,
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
    fun fact_enrichedSchema_verifiesFieldsAndDefaults() {
        val fuelFact = sampleFacts.first { it.id == "pack-fuel-05" }
        assertEquals(FactCategory.FUEL, fuelFact.category)
        assertEquals(110.0, fuelFact.distanceKm!!, 0.01)
        assertEquals(FactSourceType.AI_ROUTE_RESEARCH, fuelFact.sourceType)
        assertFalse(fuelFact.isVerifiedBooking)
        assertEquals("Tandi Junction", fuelFact.locationName)
    }

    @Test
    fun bm25Retriever_matchesNextSavedFuelStop() {
        val results = BM25Retriever.retrieve(sampleFacts, "Where is my next saved fuel stop?")

        assertFalse("Expected retrieved facts for next saved fuel stop query", results.isEmpty())
        assertEquals("pack-fuel-05", results[0].fact.id)
        assertTrue(results[0].fact.text.contains("Tandi Indian Oil"))
    }

    @Test
    fun bm25Retriever_matchesNearestSavedMedicalFacility() {
        val results = BM25Retriever.retrieve(sampleFacts, "Where is the nearest saved medical facility along my route?")

        assertFalse("Expected retrieved facts for nearest medical facility query", results.isEmpty())
        assertEquals("pack-medical-07", results[0].fact.id)
        assertTrue(results[0].fact.text.contains("Sarchu"))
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
            category = FactCategory.ACCOMMODATION,
            title = "Hotel Dekyid Oxygen Cylinder Facility",
            description = "Hotel Dekyid front desk provides medical oxygen cylinders for hotel guests facing breathing difficulties.",
            text = "Hotel Dekyid front desk provides medical oxygen cylinders for hotel guests facing breathing difficulties.",
            sourceType = FactSourceType.USER_CONFIRMED,
            source = Fact.Source.USER,
            updatedAt = System.currentTimeMillis()
        )

        val updatedFacts = sampleFacts + customFact
        val results = BM25Retriever.retrieve(updatedFacts, "Does Hotel Dekyid have oxygen cylinders?")

        assertFalse("Expected retrieved custom fact for oxygen query", results.isEmpty())
        assertEquals("custom-oxygen-01", results[0].fact.id)
        assertTrue(results[0].fact.text.contains("medical oxygen cylinders"))
    }

    @Test
    fun questionRouter_doesNotUseIndiaNumbersForAnUnverifiedDestination() {
        val decision = QuestionRouter.route("Emergency helpline", "another-trip", sampleFacts, 0L)
        val result = (decision as RouterDecision.StaticEmergency).result
        assertTrue(result.answer.orEmpty().contains("No verified emergency number"))
        assertFalse(result.answer.orEmpty().contains("112"))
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
            result.answer?.contains("Confirm any regional contacts with local authorities.") == true
        )
    }

    @Test
    fun questionRouter_routesLiveIntentToRequiresLiveCheck_notAutoQueued() {
        val decision = QuestionRouter.route("Is Rohtang Pass open right now?", tripId, sampleFacts, 0L)

        assertTrue("Live condition queries must return RequiresLiveCheck", decision is RouterDecision.RequiresLiveCheck)
        val result = (decision as RouterDecision.RequiresLiveCheck).result
        assertEquals(AskResult.Status.REQUIRES_LIVE_CHECK, result.status)
        assertEquals(AskResult.Path.RETRIEVAL_ONLY, result.path)
        assertTrue(
            "Must explain inability to verify live conditions without internet",
            result.answer?.contains("cannot verify live road/weather conditions without internet") == true
        )
        assertNull("Must not auto-create a queued ID without explicit user opt-in", result.queuedId)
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

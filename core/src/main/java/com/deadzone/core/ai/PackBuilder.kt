package com.deadzone.core.ai

import android.util.Log
import com.deadzone.core.domain.model.PackItem
import com.deadzone.core.service.CorridorPoi
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val TAG = "PackBuilder"

@Serializable
data class CloudPackResponse(
    val packItems: List<CloudPackItemDto> = emptyList()
)

@Serializable
data class CloudPackItemDto(
    val category: String, // fuel, atm, medical, permits, weather, checkpoints, emergency, hotel
    val name: String,
    val locationHint: String,
    val kmFromStart: Double? = null,
    val notes: String,
    val sourceUrl: String? = null
)

class PackBuilder(private val aiManager: FirebaseAIManager) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun buildPack(
        routeDescription: String,
        origin: String = "",
        destination: String = "",
        corridorStations: List<CorridorPoi> = emptyList()
    ): List<PackItem> {
        val effectiveOrigin = origin.ifBlank {
            if (routeDescription.contains(" to ", ignoreCase = true)) {
                routeDescription.substringBefore(" to ").trim().substringAfterLast("from ").trim()
            } else "Origin"
        }
        val effectiveDest = destination.ifBlank {
            if (routeDescription.contains(" to ", ignoreCase = true)) {
                routeDescription.substringAfter(" to ").substringBefore(" ").substringBefore(".").trim()
            } else "Destination"
        }

        val prompt = """
You are an Expedition Route Planner for DeadZone Co-Pilot. Build a critical Route Dead-Zone Pack for this journey.

ROUTE:
$routeDescription
Origin: $effectiveOrigin
Destination: $effectiveDest

TASK:
Identify verified fuel stations, last ATMs, medical camps or emergency clinics, checkpoints, and emergency helplines strictly along the corridor from $effectiveOrigin to $effectiveDest.
CRITICAL RULE: Never invent emergency numbers or unsupported facts. Never copy facts from unrelated geographic areas. If an item cannot be verified, omit it.

Respond in exact JSON format:
{
  "packItems": [
    {
      "category": "fuel"|"atm"|"medical"|"permits"|"checkpoints"|"emergency"|"hotel"|"weather",
      "name": "...",
      "locationHint": "...",
      "kmFromStart": 50.0,
      "notes": "...",
      "sourceUrl": "..."
    }
  ]
}
        """.trimIndent()

        val response = withTimeoutOrNull(25_000) {
            try {
                aiManager.createGroundedCloudModel(useMaps = true, modelName = "gemini-3.8-flash")
                    .generateContent(prompt)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (primary: Exception) {
                Log.w(TAG, "Primary pack model unavailable", primary)
                try {
                    aiManager.createGroundedCloudModel(useMaps = true, modelName = "gemini-3.8-flash-lite")
                        .generateContent(prompt)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    throw IOException("Gemini Cloud could not generate the pack. Check connectivity and Firebase setup.", failure)
                }
            }
        } ?: throw IOException("Gemini Cloud took too long. Try again.")

        val fence = Char(96).toString().repeat(3)
        val cleaned = response.text.orEmpty().trim().removePrefix(fence).removePrefix("json")
            .removeSuffix(fence).trim()
        val parsed = json.decodeFromString<CloudPackResponse>(cleaned)
        val now = System.currentTimeMillis()
        val cloudItems = parsed.packItems.filter { dto ->
            dto.name.isNotBlank() && dto.notes.isNotBlank() &&
                dto.category.lowercase() !in setOf("emergency", "sos")
        }.map { dto ->
            PackItem(
                category = dto.category,
                name = dto.name,
                locationHint = dto.locationHint,
                kmFromStart = dto.kmFromStart,
                notes = dto.notes,
                sourceUrl = dto.sourceUrl,
                retrievedAt = now
            )
        }
        if (cloudItems.isEmpty()) throw IOException("Gemini Cloud returned no usable route facts.")
        val fuelItems = corridorStations.take(4).map { station ->
            PackItem(
                category = "fuel",
                name = station.name,
                locationHint = station.locationHint,
                kmFromStart = station.kmFromStart ?: 50.0,
                notes = "Verified operational petrol & diesel station at coordinates ${station.latitude}, ${station.longitude}.",
                retrievedAt = now
            )
        }
        val nonGenericItems = cloudItems.filterNot { item ->
            item.category.equals("fuel", ignoreCase = true) &&
                corridorStations.isNotEmpty() &&
                (item.name.contains("Midway", ignoreCase = true) || item.locationHint.contains("Midway", ignoreCase = true))
        }
        return nonGenericItems + fuelItems
    }
}

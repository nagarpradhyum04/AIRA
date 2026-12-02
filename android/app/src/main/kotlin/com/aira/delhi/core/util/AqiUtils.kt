package com.aira.delhi.core.util

import androidx.compose.ui.graphics.Color
import com.aira.delhi.core.theme.AqiGood
import com.aira.delhi.core.theme.AqiModerate
import com.aira.delhi.core.theme.AqiPoor
import com.aira.delhi.core.theme.AqiSatisfactory
import com.aira.delhi.core.theme.AqiSevere
import com.aira.delhi.core.theme.AqiVeryPoor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object AqiUtils {
    private val displayTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM, hh:mm a", Locale.ENGLISH)
            .withZone(ZoneId.of("Asia/Kolkata"))

    fun colorForAqi(aqi: Int): Color = when {
        aqi <= 50 -> AqiGood
        aqi <= 100 -> AqiSatisfactory
        aqi <= 200 -> AqiModerate
        aqi <= 300 -> AqiPoor
        aqi <= 400 -> AqiVeryPoor
        else -> AqiSevere
    }

    fun categoryForAqi(aqi: Int): String = when {
        aqi <= 50 -> "Good"
        aqi <= 100 -> "Satisfactory"
        aqi <= 200 -> "Moderate"
        aqi <= 300 -> "Poor"
        aqi <= 400 -> "Very Poor"
        else -> "Severe"
    }

    fun formatTimestampIst(isoString: String?): String {
        if (isoString.isNullOrBlank()) return "Unknown"
        return try {
            val instant = runCatching { Instant.parse(isoString) }.getOrElse {
                runCatching { java.time.OffsetDateTime.parse(isoString).toInstant() }.getOrElse {
                    java.time.LocalDateTime.parse(isoString).toInstant(java.time.ZoneOffset.UTC)
                }
            }
            displayTimeFormatter.format(instant) + " IST"
        } catch (_: Exception) {
            isoString.take(16).replace("T", " ")
        }
    }

    fun formatTemperature(tempC: Double?, units: String): String {
        if (tempC == null) return "--"
        return if (units == "imperial") {
            val f = tempC * 9.0 / 5.0 + 32.0
            String.format(Locale.ENGLISH, "%.1f°F", f)
        } else {
            String.format(Locale.ENGLISH, "%.1f°C", tempC)
        }
    }

    fun formatWind(windKmh: Double?, units: String): String {
        if (windKmh == null) return "--"
        return if (units == "imperial") {
            val mph = windKmh * 0.621371
            String.format(Locale.ENGLISH, "%.1f mph", mph)
        } else {
            String.format(Locale.ENGLISH, "%.1f km/h", windKmh)
        }
    }

    fun formatDataAge(ageMinutes: Int): String = when {
        ageMinutes <= 1 -> "Just now"
        ageMinutes < 60 -> "$ageMinutes min ago"
        else -> "${ageMinutes / 60}h ${ageMinutes % 60}m ago"
    }

    fun categoryTitle(rawCategory: String): String = when (rawCategory) {
        "waste_burning" -> "Waste Burning"
        "industrial_smoke" -> "Industrial Smoke"
        "construction_dust" -> "Construction Dust"
        "road_dust" -> "Road Dust"
        else -> "Other Pollution"
    }
}

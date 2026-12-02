package com.aira.delhi

import com.aira.delhi.core.util.AqiUtils
import com.aira.delhi.data.remote.dto.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class DtoSerializationTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun `dashboard response deserializes cleanly`() {
        val sample = """
            {
              "primary_station": {
                "station_id": 4,
                "station_code": "DL_ITO",
                "station_name": "ITO CPCB",
                "area": "ITO",
                "city": "New Delhi",
                "zone": "Central Delhi",
                "latitude": 28.6286,
                "longitude": 77.241,
                "agency": "CPCB",
                "aqi_value": 384,
                "aqi_category": "Very Poor",
                "color_hex": "#FF0000",
                "health_advisory": "Respiratory illness on prolonged exposure.",
                "dominant_pollutant": "PM2.5",
                "pm25": 227.4,
                "pm10": 265.1,
                "no2": 70.0,
                "so2": 18.0,
                "co": 2.1,
                "o3": 35.0,
                "sub_indices": {"PM2.5": 384, "PM10": 215},
                "is_cpcb_valid": true,
                "measured_at": "2026-12-02T19:00:00Z",
                "data_age_minutes": 15,
                "is_stale": false,
                "data_label": "ESTIMATED",
                "source_name": "Open-Meteo CAMS",
                "is_demo": false,
                "weather": {
                  "temperature_c": 14.5,
                  "humidity_pct": 78.0,
                  "wind_speed_kmh": 5.2,
                  "wind_direction_deg": 285.0,
                  "pressure_hpa": 1015.0,
                  "measured_at": "2026-12-02T19:00:00Z",
                  "data_label": "ESTIMATED"
                }
              },
              "active_alert_count": 12,
              "unread_notification_count": 3,
              "forecast_24h_aqi": 227.0,
              "forecast_24h_trend": "Improving",
              "personalized_advisory": "Limit outdoor exertion."
            }
        """.trimIndent()

        val dto = json.decodeFromString<DashboardResponseDto>(sample)
        assertEquals("ITO CPCB", dto.primaryStation.stationName)
        assertEquals(384, dto.primaryStation.aqiValue)
        assertEquals("ESTIMATED", dto.primaryStation.dataLabel)
        assertEquals(227.0, dto.forecast24hAqi!!, 0.1)
    }

    @Test
    fun `prediction and source responses deserialize cleanly`() {
        val predJson = """
            {
              "station_id": 4,
              "station_name": "ITO CPCB",
              "current_aqi": 384,
              "input_timestamp": "2026-12-02T19:00:00Z",
              "model_name": "XGBoost Multi-Horizon AQI Regressor",
              "model_version": "1.0.0",
              "last_trained_at": "2026-12-02T18:56:17+00:00",
              "trained_on": "Open-Meteo CAMS",
              "is_placeholder_baseline": false,
              "data_label": "MODEL-PREDICTED",
              "validation_metrics": {"24h": {"mae": 65.27, "rmse": 85.33}},
              "forecasts": [
                {
                  "horizon_hours": 24,
                  "target_timestamp": "2026-12-03T19:00:00Z",
                  "predicted_aqi": 227.0,
                  "predicted_category": "Poor",
                  "color_hex": "#FF9900",
                  "confidence_low": 124.0,
                  "confidence_high": 330.0,
                  "trend": "Improving"
                }
              ]
            }
        """.trimIndent()
        val pred = json.decodeFromString<PredictionResponseDto>(predJson)
        assertEquals(1, pred.forecasts.size)
        assertEquals("MODEL-PREDICTED", pred.dataLabel)
        assertFalse(pred.isPlaceholderBaseline)
        assertEquals("10 min ago", AqiUtils.formatDataAge(10))
    }
}

"""Official Indian CPCB National Air Quality Index (NAQI) calculation engine.

Reference: Central Pollution Control Board (CPCB), National Air Quality Index (2014).
Units:
  - PM2.5: ug/m3 (24-hr avg)
  - PM10:  ug/m3 (24-hr avg)
  - NO2:   ug/m3 (24-hr avg)
  - SO2:   ug/m3 (24-hr avg)
  - CO:    mg/m3 (8-hr avg)
  - O3:    ug/m3 (8-hr avg)
"""

from dataclasses import dataclass
from typing import Dict, List, Optional, Tuple

# (conc_low, conc_high, index_low, index_high)
# Uses continuous piecewise intervals matching official CPCB NAQI sub-index formulas.
CPCB_BREAKPOINTS: Dict[str, List[Tuple[float, float, int, int]]] = {
    "PM2.5": [
        (0.0, 30.0, 0, 50),
        (30.0, 60.0, 51, 100),
        (60.0, 90.0, 101, 200),
        (90.0, 120.0, 201, 300),
        (120.0, 250.0, 301, 400),
        (250.0, 380.0, 401, 500),
    ],
    "PM10": [
        (0.0, 50.0, 0, 50),
        (50.0, 100.0, 51, 100),
        (100.0, 250.0, 101, 200),
        (250.0, 350.0, 201, 300),
        (350.0, 430.0, 301, 400),
        (430.0, 510.0, 401, 500),
    ],
    "NO2": [
        (0.0, 40.0, 0, 50),
        (40.0, 80.0, 51, 100),
        (80.0, 180.0, 101, 200),
        (180.0, 280.0, 201, 300),
        (280.0, 400.0, 301, 400),
        (400.0, 520.0, 401, 500),
    ],
    "SO2": [
        (0.0, 40.0, 0, 50),
        (40.0, 80.0, 51, 100),
        (80.0, 380.0, 101, 200),
        (380.0, 800.0, 201, 300),
        (800.0, 1600.0, 301, 400),
        (1600.0, 2400.0, 401, 500),
    ],
    "CO": [
        (0.0, 1.0, 0, 50),
        (1.0, 2.0, 51, 100),
        (2.0, 10.0, 101, 200),
        (10.0, 17.0, 201, 300),
        (17.0, 34.0, 301, 400),
        (34.0, 51.0, 401, 500),
    ],
    "O3": [
        (0.0, 50.0, 0, 50),
        (50.0, 100.0, 51, 100),
        (100.0, 168.0, 101, 200),
        (168.0, 208.0, 201, 300),
        (208.0, 748.0, 301, 400),
        (748.0, 1288.0, 401, 500),
    ],
}

AQI_CATEGORIES = [
    (0, 50, "Good", "#00B050", "Minimal impact. Air quality is clean for outdoor activities."),
    (51, 100, "Satisfactory", "#92D050", "Minor breathing discomfort to sensitive people."),
    (101, 200, "Moderate", "#E6B800", "Breathing discomfort to people with lung, asthma, or heart diseases."),
    (201, 300, "Poor", "#FF9900", "Breathing discomfort to most people on prolonged exposure."),
    (301, 400, "Very Poor", "#FF0000", "Respiratory illness on prolonged exposure. Limit outdoor exertion."),
    (401, 1000, "Severe", "#7E0023", "Affects healthy people and seriously impacts those with existing diseases."),
]


@dataclass(frozen=True)
class AqiResult:
    aqi: int
    category: str
    color_hex: str
    advisory: str
    dominant_pollutant: str
    sub_indices: Dict[str, int]
    is_cpcb_valid: bool


def calculate_sub_index(pollutant: str, concentration: Optional[float]) -> Optional[int]:
    if concentration is None or concentration < 0:
        return None
    table = CPCB_BREAKPOINTS.get(pollutant)
    if not table:
        return None

    for c_low, c_high, i_low, i_high in table:
        if concentration <= c_high:
            if c_high == c_low:
                return i_low
            raw = ((i_high - i_low) / (c_high - c_low)) * (concentration - c_low) + i_low
            return int(round(raw))

    # Above highest listed upper bound: extrapolate linearly from top Severe band, capped at 500 per CPCB scale
    c_low, c_high, i_low, i_high = table[-1]
    raw = ((i_high - i_low) / (c_high - c_low)) * (concentration - c_low) + i_low
    return min(500, max(401, int(round(raw))))


def classify_aqi(aqi_value: int) -> Tuple[str, str, str]:
    clamped = max(0, aqi_value)
    for low, high, category, color_hex, advisory in AQI_CATEGORIES:
        if low <= clamped <= high:
            return category, color_hex, advisory
    return "Severe", "#7E0023", AQI_CATEGORIES[-1][4]


def calculate_cpcb_aqi(
    pm25: Optional[float] = None,
    pm10: Optional[float] = None,
    no2: Optional[float] = None,
    so2: Optional[float] = None,
    co_mg_m3: Optional[float] = None,
    o3: Optional[float] = None,
) -> AqiResult:
    readings: Dict[str, Optional[float]] = {
        "PM2.5": pm25,
        "PM10": pm10,
        "NO2": no2,
        "SO2": so2,
        "CO": co_mg_m3,
        "O3": o3,
    }
    sub_indices: Dict[str, int] = {}
    for pollutant, value in readings.items():
        idx = calculate_sub_index(pollutant, value)
        if idx is not None:
            sub_indices[pollutant] = idx

    if not sub_indices:
        return AqiResult(
            aqi=0,
            category="Good",
            color_hex="#00B050",
            advisory="Insufficient pollutant readings to calculate AQI.",
            dominant_pollutant="N/A",
            sub_indices={},
            is_cpcb_valid=False,
        )

    dominant = max(sub_indices, key=lambda k: sub_indices[k])
    overall = sub_indices[dominant]
    is_cpcb_valid = len(sub_indices) >= 3 and ("PM2.5" in sub_indices or "PM10" in sub_indices)
    category, color_hex, advisory = classify_aqi(overall)

    return AqiResult(
        aqi=overall,
        category=category,
        color_hex=color_hex,
        advisory=advisory,
        dominant_pollutant=dominant,
        sub_indices=sub_indices,
        is_cpcb_valid=is_cpcb_valid,
    )

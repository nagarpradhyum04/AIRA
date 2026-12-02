import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "backend"))

from app.services.aqi_calculator import calculate_cpcb_aqi, calculate_sub_index, classify_aqi


def test_cpcb_pm25_breakpoints():
    assert calculate_sub_index("PM2.5", 0.0) == 0
    assert calculate_sub_index("PM2.5", 30.0) == 50
    assert calculate_sub_index("PM2.5", 60.0) == 100
    assert calculate_sub_index("PM2.5", 90.0) == 200
    assert calculate_sub_index("PM2.5", 120.0) == 300
    assert calculate_sub_index("PM2.5", 250.0) == 400
    assert calculate_sub_index("PM2.5", 380.0) == 500
    assert calculate_sub_index("PM2.5", 450.0) == 500


def test_cpcb_other_pollutant_breakpoints():
    assert calculate_sub_index("PM10", 100.0) == 100
    assert calculate_sub_index("PM10", 250.0) == 200
    assert calculate_sub_index("NO2", 80.0) == 100
    assert calculate_sub_index("SO2", 380.0) == 200
    assert calculate_sub_index("CO", 2.0) == 100
    assert calculate_sub_index("CO", 10.0) == 200
    assert calculate_sub_index("O3", 168.0) == 200


def test_overall_aqi_dominant_and_validity():
    res = calculate_cpcb_aqi(pm25=120.0, pm10=180.0, no2=40.0, co_mg_m3=1.0)
    assert res.aqi == 300
    assert res.category == "Poor"
    assert res.dominant_pollutant == "PM2.5"
    assert res.is_cpcb_valid is True

    # Fewer than 3 pollutants -> invalid official CPCB index, still graceful
    partial = calculate_cpcb_aqi(pm25=45.0, no2=30.0)
    assert partial.is_cpcb_valid is False
    assert partial.aqi == 76
    assert partial.category == "Satisfactory"

    # Missing PM2.5 and PM10 -> invalid official CPCB index
    gas_only = calculate_cpcb_aqi(no2=40.0, so2=40.0, o3=50.0)
    assert gas_only.is_cpcb_valid is False


def test_category_classification_colors():
    assert classify_aqi(25)[0] == "Good"
    assert classify_aqi(75)[0] == "Satisfactory"
    assert classify_aqi(150)[0] == "Moderate"
    assert classify_aqi(250)[0] == "Poor"
    assert classify_aqi(350)[0] == "Very Poor"
    assert classify_aqi(450)[0] == "Severe"
    assert classify_aqi(450)[1] == "#7E0023"

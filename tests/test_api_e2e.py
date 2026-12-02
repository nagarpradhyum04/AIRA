import os
import sys
import tempfile
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "backend"))
sys.path.insert(0, str(ROOT))

# Configure isolated test environment BEFORE importing app
_TMP_DIR = tempfile.mkdtemp(prefix="aira_test_")
os.environ["DATABASE_URL"] = f"sqlite:///{Path(_TMP_DIR, 'test_aira.db').as_posix()}"
os.environ["UPLOAD_DIR"] = str(Path(_TMP_DIR, "uploads"))
os.environ["ENABLE_BACKGROUND_INGESTION"] = "false"
os.environ["RATE_LIMIT_PER_MINUTE"] = "1000"

from app.core.config import get_settings

get_settings.cache_clear()

from app.main import create_app  # noqa: E402


@pytest.fixture(scope="module")
def client():
    app = create_app()
    with TestClient(app) as c:
        yield c


def test_health_and_live_dashboard(client: TestClient):
    res = client.get("/health")
    assert res.status_code == 200
    assert res.json()["status"] == "ok"

    live = client.get("/api/v1/aqi/live")
    assert live.status_code == 200
    body = live.json()
    assert body["station_count"] >= 10
    first = body["stations"][0]
    assert first["data_label"] in ("MEASURED", "ESTIMATED", "MODEL-PREDICTED")
    assert "sub_indices" in first

    dash = client.get("/api/v1/aqi/dashboard")
    assert dash.status_code == 200
    d = dash.json()
    assert "primary_station" in d
    assert d["cleanest_station"]["aqi_value"] <= d["worst_station"]["aqi_value"]


def test_auth_profile_health_and_recommendations_flow(client: TestClient):
    reg = client.post(
        "/api/v1/auth/register",
        json={
            "email": "student.test@aira-ncr.in",
            "password": "Password123!",
            "full_name": "Riya Verma",
            "role": "citizen",
        },
    )
    assert reg.status_code == 201
    token = reg.json()["access_token"]
    headers = {"Authorization": f"Bearer {token}"}

    # Duplicate email rejected
    dup = client.post(
        "/api/v1/auth/register",
        json={
            "email": "student.test@aira-ncr.in",
            "password": "Password123!",
            "full_name": "Riya Verma",
        },
    )
    assert dup.status_code == 409

    # Health profile upsert alters recommendations & threshold
    hp = client.put(
        "/api/v1/profile/health",
        headers=headers,
        json={
            "age_group": "adult",
            "has_asthma": True,
            "has_respiratory_condition": False,
            "has_heart_condition": False,
            "is_outdoor_worker": False,
            "has_child_or_elderly_at_home": True,
            "notes": "Mild seasonal asthma",
        },
    )
    assert hp.status_code == 200
    assert hp.json()["sensitivity_level"] == "high"
    assert hp.json()["effective_aqi_threshold"] <= 120

    rec = client.get("/api/v1/recommendations", headers=headers)
    assert rec.status_code == 200
    assert rec.json()["personalized_for_health_profile"] is True
    assert "Asthma sensitivity" in rec.json()["vulnerability_factors"]

    # Delete health profile
    hp_del = client.delete("/api/v1/profile/health", headers=headers)
    assert hp_del.status_code == 204
    hp_get = client.get("/api/v1/profile/health", headers=headers)
    assert hp_get.status_code == 404


def test_predictions_sources_history_and_alerts(client: TestClient):
    stations = client.get("/api/v1/stations").json()
    st_id = stations[0]["station_id"]

    pred = client.get(f"/api/v1/predictions/{st_id}")
    assert pred.status_code == 200
    pb = pred.json()
    assert pb["data_label"] == "MODEL-PREDICTED"
    assert pb["model_version"] == "1.0.0"
    assert len(pb["forecasts"]) == 3

    src = client.get(f"/api/v1/sources/{st_id}")
    assert src.status_code == 200
    sb = src.json()
    assert sb["data_label"] == "ESTIMATED"
    assert abs(sum(s["percentage"] for s in sb["shares"]) - 100.0) <= 0.5
    assert "ESTIMATED" in sb["methodology_note"]

    hist = client.get(f"/api/v1/history?station_id={st_id}&range_type=weekly")
    assert hist.status_code == 200
    assert len(hist.json()["points"]) >= 1

    alerts = client.get("/api/v1/alerts")
    assert alerts.status_code == 200


def test_report_upload_and_authority_rbac_and_what_if(client: TestClient):
    citizen_login = client.post(
        "/api/v1/auth/login",
        json={"email": "citizen@aira-ncr.in", "password": "Citizen@123"},
    )
    assert citizen_login.status_code == 200
    c_headers = {"Authorization": f"Bearer {citizen_login.json()['access_token']}"}

    # Upload 1x1 PNG pollution report
    png_bytes = (
        b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR\x00\x00\x00\x01\x00\x00\x00\x01"
        b"\x08\x02\x00\x00\x00\x90wS\xde\x00\x00\x00\x0cIDATx\x9cc```\x00\x00\x00\x04\x00\x01"
        b"\x27\x34\x27\x0a\x00\x00\x00\x00IEND\xaeB`\x82"
    )
    rep = client.post(
        "/api/v1/reports",
        headers=c_headers,
        data={
            "category": "waste_burning",
            "description": "Smoke rising from garbage pile near ring road",
            "latitude": "28.6290",
            "longitude": "77.2415",
            "address_text": "ITO Ring Road",
        },
        files={"image": ("smoke.png", png_bytes, "image/png")},
    )
    assert rep.status_code == 201
    report_id = rep.json()["id"]
    assert len(rep.json()["image_urls"]) == 1
    assert rep.json()["status"] == "Submitted"

    # Citizen forbidden from authority endpoints
    assert client.get("/api/v1/authority/hotspots", headers=c_headers).status_code == 403
    assert (
        client.patch(
            f"/api/v1/reports/{report_id}/status",
            headers=c_headers,
            json={"status": "Under review"},
        ).status_code
        == 403
    )

    # Authority login & control actions
    auth_login = client.post(
        "/api/v1/auth/login",
        json={"email": "authority@aira-ncr.in", "password": "Authority@123"},
    )
    assert auth_login.status_code == 200
    a_headers = {"Authorization": f"Bearer {auth_login.json()['access_token']}"}

    upd = client.patch(
        f"/api/v1/reports/{report_id}/status",
        headers=a_headers,
        json={"status": "Resolved", "remark": "Municipal team extinguished fire"},
    )
    assert upd.status_code == 200
    assert upd.json()["status"] == "Resolved"
    assert len(upd.json()["status_history"]) == 2

    hotspots = client.get("/api/v1/authority/hotspots", headers=a_headers)
    assert hotspots.status_code == 200
    top_station_id = hotspots.json()["ranked_hotspots"][0]["station_id"]

    what_if = client.post(
        "/api/v1/authority/what-if",
        headers=a_headers,
        json={
            "station_id": top_station_id,
            "vehicle_reduction_pct": 30,
            "construction_dust_reduction_pct": 50,
            "industry_reduction_pct": 20,
            "biomass_reduction_pct": 40,
        },
    )
    assert what_if.status_code == 200
    wi = what_if.json()
    assert wi["data_label"] == "ESTIMATED"
    assert wi["estimated_projected_aqi"] <= wi["baseline_aqi"]

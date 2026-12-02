"""Personalized smart recommendations engine driven by AQI, forecasts, and HealthProfile."""

from typing import Any, Dict, List, Optional

from app.models.entities import HealthProfile, Prediction


def build_recommendations(
    *,
    current_aqi: int,
    dominant_pollutant: str,
    predictions: List[Prediction],
    worst_areas: List[Dict[str, Any]],
    cleanest_areas: List[Dict[str, Any]],
    health: Optional[HealthProfile],
) -> Dict[str, Any]:
    is_sensitive = False
    vulnerability_reasons: List[str] = []

    if health is not None:
        if health.has_asthma:
            is_sensitive = True
            vulnerability_reasons.append("Asthma sensitivity")
        if health.has_respiratory_condition:
            is_sensitive = True
            vulnerability_reasons.append("Respiratory condition")
        if health.has_heart_condition:
            is_sensitive = True
            vulnerability_reasons.append("Cardiovascular sensitivity")
        if health.is_outdoor_worker:
            is_sensitive = True
            vulnerability_reasons.append("Extended outdoor exposure")
        if health.has_child_or_elderly_at_home:
            is_sensitive = True
            vulnerability_reasons.append("Children or elderly at home")
        if health.age_group in ("child", "senior"):
            is_sensitive = True
            vulnerability_reasons.append(f"Age group ({health.age_group})")

    effective_aqi = current_aqi + (40 if is_sensitive else 0)

    # Mask & Indoor guidance
    if effective_aqi >= 301:
        mask_advice = "Wear a well-fitted N95/FFP2 respirator mask whenever stepping outdoors; avoid surgical or cloth masks."
        indoor_advice = "Stay indoors with windows sealed. Run a HEPA air purifier continuously and avoid incense/frying smoke indoors."
        activity_window = "Postpone outdoor exercise completely today; prefer 1:00 PM – 4:00 PM only for essential errands."
    elif effective_aqi >= 201:
        mask_advice = "N95/FFP2 mask strongly recommended for commutes and outdoor work."
        indoor_advice = "Keep doors/windows closed during morning & late-evening inversion hours; ventilate briefly mid-afternoon if outdoor AQI dips."
        activity_window = "Best window for unavoidable outdoor tasks: 1:00 PM – 4:00 PM (stronger solar mixing)."
    elif effective_aqi >= 101:
        mask_advice = "Sensitive individuals should carry an N95 mask along high-traffic corridors."
        indoor_advice = "Use exhaust fans while cooking and keep indoor spaces dust-free with wet mopping."
        activity_window = "Moderate exertion acceptable between 11:00 AM – 4:30 PM; avoid peak traffic hours."
    else:
        mask_advice = "No mask required for general population; carry one if crossing construction zones."
        indoor_advice = "Cross-ventilate home naturally while air quality remains Satisfactory/Good."
        activity_window = "Morning and afternoon outdoor activities are safe."

    # Forecast-informed timing tip
    if predictions:
        next_24 = next((p for p in predictions if p.horizon_hours == 24), predictions[0])
        if next_24.predicted_aqi > current_aqi + 20:
            activity_window += f" Note: Forecast indicates worsening air tomorrow (projected AQI {int(round(next_24.predicted_aqi))})."
        elif next_24.predicted_aqi < current_aqi - 20:
            activity_window += f" Forecast shows improvement tomorrow (projected AQI {int(round(next_24.predicted_aqi))})."

    commute_tips = [
        "Prefer Delhi Metro or closed-cabin transit over open two-wheelers on arterial ring roads.",
        "Keep vehicle AC on recirculation mode when passing congested intersections or dust zones.",
        "Avoid jogging or cycling alongside Ring Road, NH-24, or Anand Vihar corridors during peak hours (8–11 AM, 6–10 PM).",
    ]
    if is_sensitive:
        commute_tips.insert(0, "Personalized: Keep rescue inhaler/medications accessible during transit and minimize exposure < 20 mins.")

    emission_tips = [
        "Use Metro, electric buses, or carpool to reduce tailpipe NO2 and PM2.5.",
        "Never burn dry leaves, plastic, or municipal waste; report local burning via the Report tab.",
        "Switch off vehicle engines at red lights (>15 seconds) and keep tyre pressure & PUC checks updated.",
        "Sprinkle water before sweeping driveways or construction perimeters to suppress road dust.",
    ]

    awareness = [
        f"Current dominant pollutant is {dominant_pollutant}. PM2.5 particles (<2.5 microns) penetrate deep into alveoli and bloodstream.",
        "Indian CPCB NAQI categorizes >300 as Very Poor and >400 as Severe, triggering GRAP Stage III/IV interventions.",
    ]

    return {
        "personalized_for_health_profile": is_sensitive,
        "vulnerability_factors": vulnerability_reasons,
        "risk_tier": (
            "Severe Precaution" if effective_aqi >= 301 else
            "High Precaution" if effective_aqi >= 201 else
            "Moderate Precaution" if effective_aqi >= 101 else
            "Low Risk"
        ),
        "mask_guidance": mask_advice,
        "indoor_air_guidance": indoor_advice,
        "best_time_window": activity_window,
        "commute_suggestions": commute_tips,
        "areas_to_avoid": worst_areas[:3],
        "cleaner_areas": cleanest_areas[:3],
        "personal_emission_tips": emission_tips,
        "awareness_notes": awareness,
        "data_label": "ESTIMATED",
    }

# AIRA Minor Project Demo & Viva Script (5 Minutes)

## Setup Before Demo
1. Start backend: `cd backend && .\run_backend.ps1` (verify `http://127.0.0.1:8000/docs`).
2. Launch Android app on emulator (pointed at `10.0.2.2:8000`).

## Step-by-Step Walkthrough
1. **Splash & Onboarding (20s)**: Show AIRA branding, 3-slide overview (Monitoring -> AI Prediction -> Alerts & Control Support), skip/complete into Auth.
2. **Citizen Login & Home Dashboard (45s)**: Tap **Citizen Demo** (`citizen@aira-ncr.in`). Highlight large Indian CPCB AQI number, category color, PM2.5/PM10, temperature/humidity, dominant pollutant, data age, and explicit `ESTIMATED (Open-Meteo CAMS)` provenance badge.
3. **Live Monitoring & NCR Map (45s)**: Open **Live** tab, filter by city (`Noida`, `Gurugram`), tap a station to inspect all 6 pollutants + CPCB sub-indices. Switch to **Map** tab, show severity-colored markers, hotspot rings, cleaner vs worst bar, and optional Fire Layer toggle.
4. **AI Prediction & Source Analysis (60s)**: Open **AI Forecast** tab, display 24h/48h/72h XGBoost forecast cards, confidence-band chart, and **Model Provenance Card** (`XGBoost v1.0.0`, `last_trained_at`, `input_timestamp`, MAE/RMSE). Open **Source Analysis** from Dashboard to explain `ESTIMATED` sector shares and methodology note.
5. **Health Profile, Recommendations & Alerts (45s)**: Open **Health Profile**, toggle Asthma & Save (threshold tightens automatically to <= 120). Open **Smart Recommendations** to show personalized mask/indoor/commute guidance. Open **Alerts** and tap **Notify Now** to trigger WorkManager local notification.
6. **Citizen Reporting + Offline Queue (30s)**: Open **Report** tab, pick category (`Waste Burning`), attach photo, submit report, and inspect status timeline (`Submitted`).
7. **Authority Control-Support & What-If Simulator (45s)**: In **Settings**, Logout and sign in with **Authority Demo** (`authority@aira-ncr.in`). Open **Authority Control** from Dashboard, review ranked NCR hotspots + citizen report counts, adjust What-If sliders (Vehicle/Construction/Industry/Biomass curbs), and run **What-If Estimate** (`ESTIMATED`). Resolve a citizen report and show status update.

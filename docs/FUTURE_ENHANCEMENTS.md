# Future Enhancements

1. **Direct CPCB CAAQMS & Low-Cost IoT Sensor Network**: Integrate real-time CPCB/DPCC ground feeds and neighborhood LoRaWAN/MQTT PM2.5 nodes to hyper-localize street-level hotspots.
2. **Multi-Year CPCB Retraining & Quantile XGBoost**: Retrain the swap-in `XGBoostAqiPredictor` on 3–5 years of verified CPCB + IMD + stubble-fire archives with quantile regression (`reg:quantileerror`) for sharper asymmetric winter spike bounds.
3. **Multilingual UI (Hindi & Regional NCR Support)**: Add full Hindi (`hi`) localization and voice-assisted health advisories for outdoor workers and senior citizens.
4. **Satellite AOD & Back-Trajectory Integration**: Fuse MODIS/VIIRS Aerosol Optical Depth and HYSPLIT wind-trajectory vectors to improve 48h–72h transboundary smoke forecasting.
5. **Personal Exposure Dosage Tracking**: Estimate cumulative daily PM2.5 inhaled dose (µg/day) using optional background GPS commute logs and indoor/outdoor time splits.
6. **Live FCM Push & Ward-Level Authority Heatmaps**: Wire `google-services.json` + Firebase Admin SDK for instant Severe-AQI push broadcasts and municipal ward enforcement SLAs.

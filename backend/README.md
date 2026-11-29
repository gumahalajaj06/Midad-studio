# Midad Studio — Secure AI Music Backend Proxy

For security and Google Play compliance, third-party Music AI keys (`ELEVENLABS_API_KEY`, `STABILITY_API_KEY`) must **never** be embedded inside the Android APK/AAB.

## Quick Run (Node.js 20+)

```bash
export PORT=8080
export ELEVENLABS_API_KEY="your_elevenlabs_key"
export STABILITY_API_KEY="your_stability_key"
node backend/music-proxy-server.mjs
```

Deploy this server to **Cloud Run**, **Firebase Cloud Functions (v2)**, or any HTTPS host, then paste its HTTPS URL inside:
**AI Music Studio -> إعدادات المزود (Provider Settings)** inside the Midad Studio Android app.

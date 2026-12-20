# CellHealth v4 — Pixel 6 Pro Battery Health & Live Usage Runtime Estimator

Native Android app built in **Kotlin + Jetpack Compose** tailored for the **Google Pixel 6 Pro** (5003 mAh typical / 4905 mAh rated, 3.88 V nominal).

## What's New in v4: Detailed App & Multi-App Usage Time Estimator
- **Live Health-Scaled Runtime:** Computes exact remaining runtime from your **current battery % × live battery health %** and live temperature efficiency.
- **Granular Real-World Controls:** Switch **Video Quality** (`1080p / 720p / 480p`), **Speaker Volume** (`100% / 80% / 75% / 70% / 50% / 20%`), **Phone Speakers vs. Bluetooth Earphones**, **Wi-Fi vs. 5G**, and **Screen Brightness** (`Low / Med / High`).
- **13 Major Apps Calibrated for Pixel 6 Pro:** YouTube, Instagram, TikTok/Shorts, TradingView, Exness/XM, WhatsApp Chats, WhatsApp Video Call, Netflix/Prime, YouTube Music/Spotify, Chrome, Google Maps, Heavy Gaming (BGMI/CODM), and 4K Camera.
- **9 Curated Multi-App Combinations + Custom 2–4 App Combo Builder:** Includes YouTube + Instagram, TradingView + Exness/XM, TradingView + YouTube, Full Trading Desk, Social Binge, Study Mode, and more—with realistic Android multitasking overhead.

## Build the APK in GitHub Codespaces (1 Command)
```bash
unzip -o CellHealth-Pixel6Pro-v4.zip && rm CellHealth-Pixel6Pro-v4.zip && git add . && git commit -m "Add CellHealth v4" && git push
```
*(Remember to uninstall any older debug build of CellHealth on your Pixel before installing the new `app-debug.apk`.)*

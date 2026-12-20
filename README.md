# CellHealth v3 — Instant Live Battery Health Test for Google Pixel 6 Pro

Native Android app built in **Kotlin + Jetpack Compose** tailored for the **Google Pixel 6 Pro** (5003 mAh typical / 4905 mAh rated battery).

## New in v3: Instant 15-Second Live Battery Health Test
Tap **Run Live Health Test (15s)** on the home screen to take **30 live hardware samples** (every 500 ms) and compute an immediate **Battery Health %** score by fusing:
1. **Capacity Retention (55%):** Smoothed coulomb-counter full capacity (`BATTERY_PROPERTY_CHARGE_COUNTER / level%`) vs. Pixel 6 Pro design capacity.
2. **Voltage Curve & Load Sag (20%):** Live voltage vs. expected Li-ion curve + millivolt spread stability.
3. **Kernel Cycle Wear (15%):** Android 14+ `EXTRA_CYCLE_COUNT` retention curve (auto-redistributed if unavailable).
4. **Thermal Health & System Flag (10%):** Average temperature, thermal drift during scan, and OS `EXTRA_HEALTH` status.

## Build the APK in GitHub Codespaces (1 Command)
```bash
unzip -o CellHealth-Pixel6Pro-v3.zip && rm CellHealth-Pixel6Pro-v3.zip && git add . && git commit -m "Add CellHealth v3" && git push
```

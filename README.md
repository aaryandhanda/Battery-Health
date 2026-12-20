# CellHealth v2 — Battery Health Monitor for Google Pixel 6 Pro

Native Android app built in **Kotlin + Jetpack Compose** tailored for the **Google Pixel 6 Pro** (5003 mAh typical / 4905 mAh rated battery).

## What's New in v2
- **Two-Tab Dashboard (`Overview` + `Calibrate & Log`):** Cleaner, faster layout with zero extra icon-pack bloat.
- **Live 60-Second Power Sparkline:** Real-time wattage graph while charging or discharging.
- **Charging Speed Tier & ETA:** Detects USB-PD Rapid / Standard / Trickle charging and estimates time to 80% and 100%.
- **80% Health Threshold Bar:** Visualizes usable capacity directly against Google's 80% service mark.
- **Modern GitHub Actions CI (`checkout@v6`, `setup-java@v5`, `setup-gradle@v6`):** Zero Node.js 20 deprecation warnings and automatic Android SDK license acceptance.

## Build the APK in GitHub Codespaces (1 Command)
1. Create a new GitHub repository (check **Add a README file**).
2. Open **Code → Codespaces → Create codespace on main**.
3. Upload `CellHealth-Pixel6Pro-v2.zip` into the Codespace sidebar.
4. Run this single command in the Codespaces terminal:
   ```bash
   unzip -o CellHealth-Pixel6Pro-v2.zip && rm CellHealth-Pixel6Pro-v2.zip && git add . && git commit -m "Add CellHealth v2" && git push
   ```
5. Open the **Actions** tab → download **`CellHealth-Pixel6Pro-APK`** → unzip and install **`app-debug.apk`**.

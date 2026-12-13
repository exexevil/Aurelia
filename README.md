# Lumina — Offline Music Player

Lumina is a lightweight Android offline music player built with Kotlin, Jetpack Compose, and Jetpack Media3, featuring real-time speed and pitch control, automatic `MediaStore` library synchronization, finger-following gestures, and a Liquid Glass UI.

## Android Build & Toolchain Configuration

- **Application Module:** `:app` (`applicationId`: `com.aistudio.luminaaudio.vqxkpm`)
- **Compile SDK:** `36.1` (`release(36) { minorApiLevel = 1 }`)
- **Target SDK:** `36`
- **Minimum SDK:** `24`
- **Build Tools:** `36.0.0`
- **Android Gradle Plugin:** `9.1.1`
- **Gradle Wrapper:** `9.3.1`
- **Java / JDK:** JDK `21` (`sourceCompatibility` / `targetCompatibility` `JavaVersion.VERSION_11`)

## GitHub Actions CI & Debug APK Automation

The workflow at `.github/workflows/android-build.yml` configures JDK 21 and Android `cmdline-tools` (`platforms;android-36.1` and `build-tools;36.0.0`, without the deprecated `tools` package), builds the Debug APK, and publishes it automatically on:

- Pushes to `main`
- Pull requests targeting `main`
- Manual triggers via `workflow_dispatch`

### How to Run the Workflow Manually

1. Open your GitHub repository and select the **Actions** tab.
2. Select **Android Debug APK Build** from the left workflow sidebar.
3. Click **Run workflow**, choose the `main` branch, and confirm **Run workflow**.

### Where to Download the APK

1. Open the completed **Android Debug APK Build** workflow run in the **Actions** tab.
2. Scroll down to the **Artifacts** section at the bottom of the run summary.
3. Download **`lumina-debug-apk`** (contains `app-debug.apk`), unzip it, and install `app-debug.apk` on any Android device running Android 7.0 (API 24) or higher.

## Local Command-Line Build

```bash
# Ensure debug.keystore exists (decoded from debug.keystore.base64 if needed)
if [ ! -f debug.keystore ] && [ -f debug.keystore.base64 ]; then
  base64 --decode debug.keystore.base64 > debug.keystore
fi

./gradlew :app:assembleDebug
```

The generated APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

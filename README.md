# Living Aquarium – Android prototype

A first playable 2D portrait aquarium prototype with tap-to-feed, XP/coins, simple fish animation, and an Android live-wallpaper service.

## Open and build
1. Install Android Studio (recent stable version) and Android SDK Platform 35.
2. Open this folder in Android Studio.
3. Allow Gradle sync to complete.
4. Select Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Install the generated APK on your Android phone.
6. In the app, tap the aquarium to feed fish. Use SET LIVE WALLPAPER to open Android's wallpaper picker.

## Prototype limitations
- This is an early visual/gameplay prototype, not a polished release.
- Fish are procedurally drawn shapes; original illustrated sprite artwork and species-specific behavior are next.
- Progression is currently a simple XP/coin counter. Fish unlocks, achievements, decorations, and a proper collection screen are planned.
- Wallpaper animation is a minimal proof of concept and needs device testing and battery/performance optimization.
- Android Studio/Gradle build and physical-device testing are required; this source bundle is not a precompiled APK.


## Build APK online without Android Studio on your laptop

This project includes a GitHub Actions workflow at `.github/workflows/build-apk.yml`.

1. Create a GitHub account if you do not already have one.
2. Create a new repository and upload the contents of this project ZIP.
3. Open the repository's **Actions** tab and select **Build Android APK**.
4. Press **Run workflow** (or push the files to the `main` branch).
5. When the run finishes, open the run and download the `LivingAquarium-debug-apk` artifact.
6. Extract the downloaded artifact ZIP; it contains `app-debug.apk`.
7. Transfer the APK to your Android phone and install it. Android may ask you to allow installation from that source.

The GitHub-hosted runner performs the Android build in the cloud, so Android Studio is not needed on your laptop. You will need a GitHub account and an internet connection. This workflow has been prepared but has not yet been run or verified in a live GitHub repository.

# Cleaner Pro

Offline-first Android storage analysis, duplicate detection, APK inspection, and safe cleanup app built with Kotlin, Jetpack Compose, Material 3, and Room.

## Repository Structure

- Standard Android Gradle project (`gradlew`, `gradle/wrapper/`, `app/build.gradle.kts`)
- Automated GitHub Actions APK workflow: `.github/workflows/build-apk.yml`

## Automatic APK Builds & Direct Phone Downloads

1. **Push to `main` (or `master`)**:
   - GitHub Actions automatically runs `./gradlew assembleDebug` and uploads `app-debug.apk` under the **Actions** tab (`app-debug` artifact).
2. **Publish a Public Release Link (Direct Phone Download)**:
   - Push a version tag such as `v1.0.0`:
     ```bash
     git tag v1.0.0
     git push origin v1.0.0
     ```
   - The workflow automatically creates a GitHub **Release** with `app-debug.apk` attached so you can download it directly from your phone without logging in or unzipping Artifacts.
   - Alternatively, you can download `app-debug` from **Actions**, unzip it, and attach `app-debug.apk` manually under **Releases → Create a new release**.
3. **Install on Android**:
   - Open your repository's **Releases** page on your phone, tap `app-debug.apk` to download, allow installs from your browser/file manager if prompted, and tap **Install**.

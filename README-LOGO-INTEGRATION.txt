VOICE CONTACT LOGO INTEGRATION

Copy the app/ folder contents from this package into the matching locations in your Android project.

Files included:
- app/src/main/AndroidManifest.xml (complete replacement; retains all three permissions and speech-recognition query)
- app/src/main/java/com/voicecontact/app/MainActivity.kt (complete replacement based on the MainActivity.kt you supplied; preserves existing search, permissions and direct-call behavior)
- app/src/main/res/drawable-nodpi/voice_contact_logo.png
- app/src/main/res/drawable/voice_contact_splash_background.xml
- app/src/main/res/mipmap-* and app/src/main/res/mipmap-anydpi-v26/ (launcher icon resources)
- app/src/main/res/values/themes.xml
- app/src/main/res/values-v31/themes.xml
- app/src/main/res/colors.xml

No app/build.gradle.kts dependency change is required for this implementation.

After copying:
1. In Android Studio, use Build > Clean Project, then Build > Rebuild Project.
2. Uninstall the old app from the phone if the launcher continues showing a cached old icon, then install/run again.
3. The launcher icon uses the adaptive icon resources; Android 12+ uses the native system splash; Android 8-11 gets a Compose splash fallback; the app header shows the same logo.

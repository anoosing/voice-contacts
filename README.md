# Voice Contact (Android)

A simple, local-first Android app for older users. Tap the large microphone button, speak a contact name in Hindi or English, select a matching contact, and open the Android dialer.

## Technology

- Kotlin
- Jetpack Compose / Material 3
- Android `SpeechRecognizer`
- Android `ContactsContract`
- Android ICU transliteration
- Local fuzzy contact matching
- No backend, account, or app database

## Requirements

- Android Studio with Android SDK 36 installed
- JDK 17
- Android Gradle Plugin 8.13.2 / Gradle 8.13
- A physical Android device is recommended for speech-recognition testing

## Open and build

1. Extract the ZIP.
2. Open the `VoiceContact` folder in Android Studio.
3. Allow Gradle sync and install any requested Android SDK components.
4. Connect an Android phone with USB debugging enabled, or start an emulator.
5. Select the `app` run configuration and press Run.

Command-line build (after generating the Gradle wrapper if needed):

```bash
gradle wrapper --gradle-version 8.13
./gradlew assembleDebug
```

Windows:

```bat
gradle wrapper --gradle-version 8.13
gradlew.bat assembleDebug
```

The debug APK is generated at:

`app/build/outputs/apk/debug/app-debug.apk`

## Permissions

On first launch the app requests:

- `READ_CONTACTS`: to list contact names and phone numbers
- `RECORD_AUDIO`: to listen after the user taps the microphone

It intentionally does **not** request `CALL_PHONE`. Selecting a contact launches `ACTION_DIAL`; the user confirms the call in the phone app.

## Speech recognition and automatic language handling

On Android 14 (API 34) and later, the app requests language detection and automatic language switching between `en-IN` and `hi-IN`. The recognition provider must support those options and have the corresponding language models available. Android documents that these extras may be ignored by a recognition provider.

On earlier Android versions, the app uses the device's current language as the recognition hint. Contact matching still supports both scripts after speech-to-text, but transcription of the other language depends on the installed speech service.

The Android speech recognizer may use a remote service. The app itself does not upload, store, or transmit contacts or retain audio recordings. Recognition provider privacy/network behavior is controlled by the device/provider.

## Contact matching

The matcher:
- Removes common call-command words in English and Hindi
- Normalizes case, whitespace, and punctuation
- Uses Android ICU to transliterate Devanagari to Latin
- Compares normalized forms
- Scores exact, prefix, substring, token and edit-distance matches
- Returns at most 10 ranked contacts

The initial language registry is deliberately extensible. To add another script:
1. Add a `LanguageProvider` implementation (or configure `IcuScriptLanguageProvider` with an ICU transliterator ID).
2. Register it in `LanguageRegistry.defaultProviders()`.
3. Add language-specific command words to the matcher if needed.

For example, Marathi shares Devanagari script with Hindi. A separate Marathi provider may be useful for language-specific command vocabulary, while the transliterator can be shared. Gujarati can use an ICU transliterator such as `Gujarati-Latin; Latin-ASCII` if available on the target Android ICU version.

## Important limitations / production hardening

- Automatic Hindi/English speech switching is recognizer-provider dependent. Test on the actual target phones.
- If a contact has multiple phone numbers, the app asks the user to choose which number to open in the dialer.
- Fuzzy matching is intentionally conservative but can still produce similar-name matches. The user must select the right contact; the app never calls automatically.
- Contacts are loaded when permission is granted. For production, add a refresh action or reload when the app returns to the foreground.
- Test TalkBack, font scaling, permission denial, no-network recognition, and devices with different speech providers before release.

## Project layout

```text
app/src/main/java/com/voicecontact/app/
  MainActivity.kt
  contacts/
    Contact.kt
    AndroidContactsRepository.kt
  language/
    LanguageProvider.kt
    LanguageRegistry.kt
  search/
    SearchResult.kt
    ContactMatcher.kt
  speech/
    VoiceRecognitionManager.kt
```

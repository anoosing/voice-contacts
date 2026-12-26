# # Voice Contact – Android Voice Search and Dialer App

Voice Contact is a Kotlin-based Android application that allows users to find and call contacts using voice commands. It supports multilingual voice recognition, including Hindi and English, making contact searching easier, especially for users who prefer speaking instead of typing.

A simple, local-first Android application designed to make calling contacts easier, especially for older users.

Speak a contact's name in Hindi or English using the large microphone button, search manually if needed, view matching contacts, and call the selected contact directly from the app.

The app supports Hindi and English contact searches, including transliterated names and approximate/fuzzy matching. It runs locally on the device and does not require an account, backend, or app database.

## Features

- **Voice contact search:** Search contacts by speaking their names in Hindi or English.
- **Manual search:** Search contacts by typing a name.
- **Hindi and English support:** Supports Devanagari and Latin-script contact searches.
- **Transliteration:** Converts between supported scripts to improve matching.
- **Fuzzy matching:** Finds contacts even when the search text is not an exact match.
- **Multiple matching results:** Displays up to 10 ranked matching contacts.
- **Flexible name matching:** Supports partial names, multiple words, and approximate matches.
- **Multiple phone numbers:** Lets the user choose a number when a contact has more than one.
- **Direct calling:** Starts a phone call directly from the app using Android's `ACTION_CALL`.
- **Default SIM handling:** Uses the device's configured default SIM. If the device is configured to ask every time, Android may display its SIM selection prompt.
- **Local-first:** Contacts are read from Android Contacts Provider. No app backend or account is required.

## Technology

- Kotlin
- Jetpack Compose / Material 3
- Android `SpeechRecognizer`
- Android `ContactsContract`
- Android ICU transliteration
- Local fuzzy contact matching
- Android runtime permissions
- Android `Intent.ACTION_CALL`
- No backend, account, or app database

## Requirements

- Android Studio with Android SDK 36 installed
- JDK 17
- Android Gradle Plugin 8.13.2
- Gradle 8.13
- Android device with calling capability recommended
- A physical Android device recommended for speech-recognition testing

## Open and build

1. Clone or extract the project.
2. Open the `VoiceContact` folder in Android Studio.
3. Allow Gradle sync to complete.
4. Install any requested Android SDK components.
5. Connect an Android phone with USB debugging enabled, or start an emulator.
6. Select the `app` run configuration.
7. Click **Run** to install and launch the application.

### Command-line build

If the Gradle wrapper is not present, generate it using:

```bash
gradle wrapper --gradle-version 8.13
```

Build the debug APK:

```bash
./gradlew assembleDebug
```

### Windows

```bat
gradle wrapper --gradle-version 8.13
gradlew.bat assembleDebug
```

### APK location

After a successful build:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Permissions

On first launch, the application requests the following Android runtime permissions:

| Permission | Purpose |
|---|---|
| `READ_CONTACTS` | Reads contact names and phone numbers from the device. |
| `RECORD_AUDIO` | Allows voice recognition when the user taps the microphone. |
| `CALL_PHONE` | Allows the app to initiate calls directly without opening the dialer confirmation screen. |

All three permissions are requested together on the first launch if they have not already been granted.

If a permission is denied, the corresponding functionality may not be available. The user can grant permissions later through Android application settings.

## Direct calling

The app uses Android's:

```kotlin
Intent.ACTION_CALL
```

When the user selects a contact:

1. If the contact has one phone number, the app initiates the call directly.
2. If the contact has multiple phone numbers, the app displays a selection dialog.
3. After the user selects a number, the app initiates the call.
4. Android uses the device's configured default SIM, or displays SIM selection if the device is configured to ask every time.

**Important:** Direct calling requires the `CALL_PHONE` permission. The app does not automatically call a contact based on voice recognition; the user must select the intended contact first.

## Speech recognition and automatic language handling

On Android 14 (API 34) and later, the app requests language detection and automatic language switching between:

- `en-IN` – English (India)
- `hi-IN` – Hindi (India)

The recognition provider must support these options and have the corresponding language models available. Android speech-recognition providers may ignore unsupported language detection or switching options.

On earlier Android versions, the app uses the device's current language as the recognition hint.

Contact matching supports both scripts after speech-to-text conversion, but transcription accuracy for different languages depends on the installed speech-recognition service.

The Android speech recognizer may use a remote service. The app itself does not upload, store, or transmit contacts or retain audio recordings. Recognition provider privacy and network behavior are controlled by the device and provider.

## Contact matching

The contact matcher is designed to handle variations in how users pronounce or type contact names.

It supports:

- Removal of common call-command words in English and Hindi.
- Case, whitespace, and punctuation normalization.
- Devanagari-to-Latin transliteration using Android ICU.
- Reverse transliteration where supported by the configured language provider.
- Comparison of original and transliterated contact-name forms.
- Partial-name and substring matching.
- Word-level matching independent of word order.
- Approximate matching using edit distance.
- Ranking of matching contacts.
- Returning up to 10 matching results.

The matcher uses a scoring system to prioritize exact and stronger matches over approximate matches.

## Adding more languages

The language registry is designed to be extensible.

To add another language:

1. Add a `LanguageProvider` implementation or configure `IcuScriptLanguageProvider` with an appropriate ICU transliterator ID.
2. Register the provider in `LanguageRegistry.defaultProviders()`.
3. Add language-specific command words to the contact matcher where necessary.
4. Configure and test speech recognition for the new language.

For example:

- **Marathi:** Shares the Devanagari script with Hindi. A separate Marathi provider may be useful for language-specific command vocabulary.
- **Gujarati:** Can use an ICU transliterator such as `Gujarati-Latin; Latin-ASCII`, if available on the target Android ICU version.

Adding transliteration support does not automatically guarantee speech-recognition support. The installed recognition service must also support the language.

## Important limitations and production considerations

- Automatic Hindi/English speech switching depends on the speech-recognition provider.
- Speech recognition may require an internet connection depending on the installed provider.
- Direct calling requires the `CALL_PHONE` permission and a device with calling capability.
- If the device is configured to ask for a SIM on every call, Android may display its SIM selection prompt.
- Contacts with multiple phone numbers require the user to select a number.
- Fuzzy matching can return similar-name contacts. The user must select the correct contact before calling.
- The app does not automatically place calls based solely on recognized speech.
- Contacts are loaded when permission is granted. Consider adding a refresh action or reloading contacts when the app returns to the foreground.
- Test TalkBack, font scaling, permission denial, no-network recognition, and different speech-recognition providers before production release.

## Project layout

```text
VoiceContact/
│
├── app/
│   └── src/
│       └── main/
│           ├── java/com/voicecontact/app/
│           │   ├── MainActivity.kt
│           │   ├── contacts/
│           │   │   ├── Contact.kt
│           │   │   └── AndroidContactsRepository.kt
│           │   ├── language/
│           │   │   ├── LanguageProvider.kt
│           │   │   └── LanguageRegistry.kt
│           │   ├── search/
│           │   │   ├── SearchResult.kt
│           │   │   └── ContactMatcher.kt
│           │   └── speech/
│           │       └── VoiceRecognitionManager.kt
│           │
│           └── AndroidManifest.xml
│
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── LICENSE
└── README.md
```

## License

This project is licensed under the MIT License.

See the [LICENSE](LICENSE) file for details.

## Privacy

Voice Contact reads contacts locally through Android's Contacts Provider and does not maintain its own contact database or backend.

Speech recognition behavior, including possible network communication, depends on the recognition service installed on the device.

# Voice Contact — Android Voice Search for Contacts

**Find a person in your phone contacts by speaking their name. Review the match, then call.**

Voice Contact is an open-source Android app built with Kotlin and Jetpack Compose. It helps people search their address book by voice or text, with Hindi and English search support and script transliteration to help match names saved in different scripts.

[**Download the latest APK**](https://github.com/anoosing/voice-contacts/releases/latest) · [Source code](https://github.com/anoosing/voice-contacts) · [Report a problem](https://github.com/anoosing/voice-contacts/issues)

> Voice Contact is an independent project. It is not affiliated with Google or any phone manufacturer.

## For Android users

### What it does

- Search your Android contacts by speaking a name.
- Type a name when you prefer manual search.
- Search Hindi and English names, including Devanagari and Latin-script variants.
- Match names using transliteration and name-token comparison.
- Review matching contacts before placing a call.
- Choose a phone number when a contact has multiple numbers.
- Start a direct phone call after selecting a contact.

The app reads names and phone numbers from Android Contacts Provider. It does not require an account or a project-operated backend.

### Download and install

1. Open the [latest Voice Contact release](https://github.com/anoosing/voice-contacts/releases/latest).
2. Download the APK attached to the release.
3. Open the downloaded APK on your Android phone.
4. If Android asks, allow installation from the source you used, then continue installation.

Only install APKs you trust. Android may show a warning because this APK is distributed outside Google Play.

**Current release:** [0.0.1 — Initial Release](https://github.com/anoosing/voice-contacts/releases/tag/0.0.1)

### Permissions

The current app implementation declares and requests these runtime permissions:

| Permission | Why it is used |
|---|---|
| `READ_CONTACTS` | Read contact names and phone numbers for search. |
| `RECORD_AUDIO` | Capture speech when you use voice search. |
| `CALL_PHONE` | Place a call directly after you select a contact and number. |

The current first-launch permission flow requests contacts, microphone, and calling permissions together. This is documented as current behavior, not as a promise about a future release.

### Privacy

Contact lookup is performed on the device through Android's Contacts Provider; the app does not maintain a separate account or contact database. Android speech recognition is provided by the recognition service installed on your device. That service may process audio remotely depending on its provider, settings, and language model. See the [Privacy Policy](docs/PRIVACY.html).

## For Android developers

### Technology

- Kotlin
- Jetpack Compose and Material 3
- Android SpeechRecognizer
- Android Contacts Provider / ContactsContract
- Android ICU transliteration
- Runtime permissions and Android calling intents

### Requirements

- Android Studio
- JDK 17
- Android SDK 36
- Android Gradle Plugin 8.13.2
- Gradle 8.13 (Gradle wrapper is included)

### Build from source

Clone the repository:

```bash
git clone https://github.com/anoosing/voice-contacts.git
cd voice-contacts
```

Build the debug APK:

```bash
./gradlew assembleDebug
```

On Windows:

```bat
gradlew.bat assembleDebug
```

The debug APK is generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

To install on a connected device with USB debugging enabled:

```bash
./gradlew installDebug
```

Open the project directory in Android Studio if you prefer the IDE workflow. Let Gradle sync and install the Android SDK components requested by the project.

### Project structure

```
app/src/main/
├── AndroidManifest.xml
└── java/com/voicecontact/app/
    ├── MainActivity.kt
    ├── contacts/
    ├── language/
    ├── search/
    └── speech/
```

### Language support and contributions

Hindi and English are the currently documented speech-search languages. The language-provider registry is structured to support additional transliteration providers, but transliteration support alone does not guarantee that a device speech-recognition service supports a language.

If you want to add a language, improve matching, fix an issue, or improve accessibility:

1. Open an [issue](https://github.com/anoosing/voice-contacts/issues) describing the use case and example contact/search text.
2. For code changes, fork the repository and create a focused pull request.
3. Include device/Android version details and reproducible steps for bugs.

Please do not include real contact names, phone numbers, recordings, or other personal data in issues.

## Frequently asked questions

**Does it work without typing?**  
Yes. Tap the microphone and speak a contact name. Manual text search is also available.

**Does it support Hindi names?**  
It supports Hindi and English contact searching, including Devanagari and Latin-script variants. Actual speech transcription depends on the recognition service installed on the phone.

**Does it call someone automatically when it hears a name?**  
No. The user reviews the results and selects a contact before the call is started.

**Does it need internet?**  
The app itself has no project-operated backend. Speech recognition may require internet depending on the Android recognition provider and its configuration.

**Can I contribute?**  
Yes. Please use GitHub issues and pull requests. See the contribution notes above.

## License

Voice Contact is released under the [MIT License](LICENSE).

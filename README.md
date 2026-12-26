# Voice Contact — Android Voice Search & Dialer

**Find and call Android contacts by speaking their names.** Voice Contact is an open-source Kotlin Android app with voice and typed contact search, Hindi and English recognition workflows, transliteration-aware matching, and direct calling after the user selects a contact.

[Download the latest APK](https://github.com/anoosing/voice-contacts/releases/latest) · [Source code](https://github.com/anoosing/voice-contacts) · [Website](https://anoosing.github.io/voice-contacts/) · [Privacy policy](https://anoosing.github.io/voice-contacts/privacy.html)

## What is Voice Contact?

Voice Contact helps people find someone in their Android address book without having to type a name. Tap the microphone and say a contact's name, or type it into the search field. Review the matching contacts and tap the intended person to call.

The voice-first interface is useful for people who find typing difficult, including older adults, while manual search remains available.

## Features

- **Voice search:** Find contacts by speaking a name.
- **Hindi and English workflows:** Search using Devanagari or Latin-script names. Speech language detection and switching depend on the installed Android recognition provider.
- **Transliteration-aware matching:** Compare supported script variants to help match names saved in a different script.
- **Flexible contact matching:** Normalize case, spaces and punctuation; support partial, multi-word and approximate matches.
- **Typed search:** Search contacts manually when speaking is inconvenient.
- **Ranked results:** Show up to 10 matching contacts.
- **Multiple phone numbers:** Choose which number to call when a contact has more than one.
- **Direct calling:** Start a call only after the user selects a contact and, when needed, a phone number.
- **Local-first contact access:** Read names and phone numbers through Android's Contacts Provider. The app does not require an account or its own application backend.

## Download and install

1. Open [GitHub Releases](https://github.com/anoosing/voice-contacts/releases).
2. Download the APK attached to the latest release.
3. Open the downloaded APK on your Android phone.
4. If Android asks, allow installation from that source, then follow the installer.
5. Open Voice Contact and grant the permissions needed for contact search, voice input and calling.

Android may show a warning when installing an APK downloaded outside Google Play. Only install releases from this repository if you trust the source.

## How to use

1. Open Voice Contact.
2. Grant the requested Android permissions.
3. Tap the microphone and speak a contact's name, or type the name.
4. Review the matching contact results.
5. Tap the correct contact. If multiple phone numbers are available, choose the number.
6. Confirm any Android system prompts and continue the call.

The app does not place a call merely because a name was recognized; the user must select the contact.

## Build from source

### Requirements

- Android Studio
- Android SDK 36
- JDK 17
- Android Gradle Plugin 8.13.2
- Gradle 8.13 (via the project Gradle wrapper)

### Android Studio

1. Clone this repository:
   ```bash
   git clone https://github.com/anoosing/voice-contacts.git
   ```
2. Open the cloned project in Android Studio.
3. Allow Gradle sync to finish and install any requested SDK components.
4. Connect an Android device with USB debugging enabled, or use a suitable emulator.
5. Select the `app` run configuration and click **Run**.

### Command line

On macOS or Linux:

```bash
./gradlew assembleDebug
```

On Windows:

```bat
gradlew.bat assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

For a distributable release APK, use Android Studio's **Build → Generate Signed Bundle / APK** and keep your signing key secure. Do not commit signing keys, passwords or private credentials to Git.

## Technology

- Kotlin
- Android SDK
- Jetpack Compose and Material 3
- Android SpeechRecognizer
- Android Contacts Provider / ContactsContract
- Android ICU transliteration
- Runtime permissions and Android direct-call intents

## Permissions

| Android permission | Why the app needs it |
|---|---|
| `READ_CONTACTS` | Read contact names and phone numbers from the device address book. |
| `RECORD_AUDIO` | Capture speech when the user starts voice search. |
| `CALL_PHONE` | Initiate a phone call after the user selects a contact and number. |

Permissions are controlled by Android. The app's voice-recognition service may be provided by the device manufacturer, Google, or another installed provider. Provider behavior and privacy practices are governed by that provider.

## Languages and contact matching

The current app is designed around Hindi and English contact-search workflows. It can compare Latin and Devanagari forms using Android ICU transliteration and language-provider implementations. The language registry is intended to be extensible, but adding a transliterator alone does not guarantee speech recognition for a new language. Recognition depends on the Android speech service and available language models.

## Privacy

Voice Contact reads contacts from the device after Android grants contact permission. The app does not require an account or operate its own application backend. Android's speech-recognition provider may process voice input according to its own implementation and privacy policy; offline recognition availability varies by device and provider.

Read the [Voice Contact privacy policy](https://anoosing.github.io/voice-contacts/privacy.html) before installing.

## Known limitations

- Speech recognition language detection and automatic language switching depend on the installed recognition provider and available language models.
- Speech recognition may require an internet connection, depending on the provider and device settings.
- Direct calling requires Android's `CALL_PHONE` permission and a device with calling capability.
- Android may show a SIM-selection prompt if the device is configured to ask which SIM to use.
- Approximate matching can return similar names. Always verify the selected contact before calling.

## Contributing

Issues, bug reports and pull requests are welcome. Please include your Android version, device model, reproduction steps and relevant logs when reporting a problem. Do not include real contact names, phone numbers, recordings or other personal data in public issues.

## License

Voice Contact is released under the [MIT License](LICENSE).

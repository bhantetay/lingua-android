> **Release setup:** Use [CLOUD-BUILD.md](CLOUD-BUILD.md) for the permanent signing and direct APK release workflow. Earlier debug build instructions below are for local development only.

# SerenReader — Thai-first native Android reader

SerenReader was previously called Lingua. Existing installations can update in place. The Android package remains `org.lingua.reader` and the updater still looks for `Lingua.apk`.

## Historical setup notes for the 0.1.0 prototype

This is a native Android application project (Java, Android framework Views), not a web app or WebView. Android is the initial target because the reference app was supplied as a Google Play link. The iOS version is not included. UI is inspired by the restrained typography and uncluttered layout of Apple Books; no Apple assets or Smart Book source were copied.

## Build / install

1. Install Android Studio and Android SDK Platform 35, plus JDK 17 (Android Studio's embedded JDK is generally suitable).
2. Extract this ZIP and open the `lingua-android` directory in Android Studio. The project uses Android Gradle Plugin 8.7.3, which requires Gradle 8.9. A Gradle wrapper is not bundled; use a local Gradle 8.9 installation or generate a wrapper by running `gradle wrapper --gradle-version 8.9` with a compatible Gradle installation in the project directory. Set Android Studio's Gradle JDK to JDK 17 and choose the wrapper or local Gradle distribution.
3. Sync Gradle and connect an Android 8.0+ phone with USB debugging enabled, or start an emulator. Run the `app` configuration.
4. To build a debug APK using the generated wrapper: `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`). Output: `app/build/outputs/apk/debug/app-debug.apk`. Install only your own build; public distribution requires signing, release testing and policy review.

Internet access is required for build dependency downloads and live AI calls. The supplied environment did not have Android SDK, Gradle, or a device; no APK was built, and the app has not been run. Java grammar parsing and XML parsing are the only automated checks performed here. The source may still contain Android compilation or runtime defects.

## First launch

- Open the sample Thai book, *A quiet morning* (original text written for this prototype).
- Tap a Thai word. The native ICU word-break iterator is used; the sample includes a limited local dictionary. Segmentation and definitions need native-speaker testing.
- Switch between original and parallel reading, change font size, and use paragraph/word Listen. Android's installed TTS engine must support Thai; voices and their offline availability vary by device.
- Save a definition to Words. Books, page progress, words, preferences and AI results are saved locally.
- Import UTF-8 TXT files, set title and source/target languages. Use language names such as Thai, English, Sinhala, Japanese, or BCP-47 tags such as `th-TH`, `en`, `si-LK`. Each nonempty line is a paragraph; very long lines are split using a word iterator. File import is limited to 2 MB. EPUB/PDF/FB2 are not implemented.

## AI

Settings has separate provider/model/key profiles for paragraph translation and word explanations. Supported HTTP adapters are OpenAI Chat Completions, Google Gemini generateContent, Anthropic Messages and DeepSeek Chat Completions. Model IDs are editable; example defaults are not guaranteed available for any given account. Claude requires a manually entered model ID. API keys and API billing are separate from consumer chat subscriptions. No keys are included and the offline sample does not require one. API adapters have not been live tested.

Enter your own key in the app, not in source code. Keys are encrypted at rest using Android Keystore AES/GCM and are sent directly to the selected provider over HTTPS. Translation requests include the selected text and up to three nearby paragraphs (truncated to 2,400 UTF-16 characters per context paragraph). The provider may process or retain text according to its own terms. Do not use sensitive texts without reviewing that provider's terms. No project-operated backend exists. BYOK is intended for private testing, not a production shared-secret service.

Tap Translate to request a paragraph translation; in the sample, prewritten translations are displayed by default and the Translate button explicitly requests AI when a key is present. Auto AI (off by default) sequentially translates uncached paragraphs on the current page and subsequent pages during a reading session; explicit consent is requested first. Cached results depend on model, provider, languages, selected text and context. New requests can incur charges. Leaving the reader stops queued automatic requests, but a request already in flight may still complete and be billed. Word explanations are explicitly requested. No usage budget, token estimate, retry strategy, or cost dashboard is implemented yet.

## Design and engineering priorities after device testing

- Refine native typography, icons, dark-mode dialogs, accessibility, tablet layout, text selection, and transition animations.
- Thai phrase selection, contextual pronunciation, tones, romanization, better dictionary coverage, and segmentation accuracy.
- EPUB import, a continuous reading mode, paragraph-level provider comparison, translation prefetch controls, and multilingual speech settings.
- Flashcards/spaced repetition, robust local database with migrations, export and backups, cloud sync if desired, and a signed APK.
- iOS native client or shared cross-platform architecture if required.

## Smoke test checklist (not executed)

1. Install and launch; verify Library, Reader, Words and Settings navigation.
2. Tap Thai words including compounds; verify correct selected boundaries and unchanged reading flow.
3. Test original/parallel switch, font sizes, theme settings and page progress after restart.
4. Save, reopen, listen to, and remove vocabulary. Confirm app works without internet for sample content.
5. Import a Thai UTF-8 text, including long paragraphs; restart and verify persistence.
6. Test Thai TTS with/without installed voice.
7. With a low-limit personal API key, test each provider and model individually, error handling, cached results, Auto AI consent, and cancellation of queued requests.
8. Test invalid keys, airplane mode, device rotation, display cutouts and keyboard insets.

References: https://smart-book.net/questions ; https://smart-book.net/policy ; https://unicode-org.github.io/icu/userguide/boundaryanalysis/ ; https://developers.openai.com/api/reference/chat-completions/overview/ ; https://ai.google.dev/api/generate-content ; https://platform.claude.com/docs/en/api/overview ; https://api-docs.deepseek.com/ .

# Lingua — Thai pronunciation and interaction quality pass

Cumulative source update based on Phase 3. Android package ID, build workflow and signing configuration are unchanged. This is a native Android Java/View application.

## Pronunciation design

- Thai vocabulary headings always show the reading next to the Thai spelling, with smaller typography and natural wrapping. The reader-only romanization setting does not hide this information in Words. Review cards reveal the reading with the answer.
- A conservative Latin phonemic transcription uses doubled long vowels, aspiration distinctions, vowel quality symbols, and a tone mark on each syllable. Explicit labels and Chao pitch letters accompany the tones. Mid = macron / ˧; low = grave / ˨˩; falling = circumflex / ˥˩; high = acute / ˦˥; rising = caron / ˩˩˦. These are lexical tone categories, not the exact changing pitch of an entire spoken sentence.
- Words → Thai pronunciation → Download pronunciation dictionary retrieves the 23 July 2022 clean TSV from PyThaiNLP's Thai G2P Wiktionary corpus (Wiktionary contributors; WikiPron extraction; corpus CC BY-SA 3.0). Source and licence are accessible in the app. No user vocabulary, keys or book text are sent for this download. The corpus is stored separately, offline, in app-private storage. The 12 MiB download cap, network timeouts and strict parser prevent unbounded or malformed data. The corpus bytes could not be downloaded in the development container; live download remains untested. The data is not bundled in this patch.
- Corpus entries are exact spelling matches. Alternative supported readings are retained; the interface does not silently pick a reading. The user can select an appropriate alternative in the vocabulary editor or enter a checked correction. No AI-generated text is silently promoted to a trusted reading. Existing `pronunciation` text is retained as an unverified note, separate from the new `thaiReading` and `thaiReadingWord` fields; manual corrections are tied to spelling. New fields follow the existing JSON vocabulary backup format.
- Starter readings cover the original sample vocabulary and some common expressions, explicitly labelled unverified. Unknown or unsupported entries display an unavailable state. The system is not a comprehensive Thai grapheme-to-phoneme or sentence prosody engine. Romanization accuracy, lexical source quality and context selection require native-speaker review. IPA is retained from successfully parsed corpus rows and displayed in the reader dictionary.

Reference: https://github.com/PyThaiNLP/thai-g2p-wiktionary-corpus ; https://creativecommons.org/licenses/by-sa/3.0/ ; https://en.wiktionary.org/wiki/Wiktionary:Thai_romanization

## UI and settings source audit

| Surface / control | Code path and change | Acceptance test on device |
| --- | --- | --- |
| App theme | `colors`, `base` | Switch day/night/system and inspect all screens; contrast at large font scales |
| Reader modes and theme | `readerMode`, `themeBackground`, `readerColors`, `refreshLiveReader`, `closeAppearance` | Change theme while reading; toolbar and audio bar update; no unexpected navigation |
| Reader colours | `roleColor`, `segments`, `styleReading`, `refreshLiveReader` | Try each colour role with a saved/learned/selected word; confirm it affects the corresponding element |
| Fonts | `fontPref`, `numberPref`, `readingFont`, `styleReading` | Choose source/target typography; only languages of current book exposed; show parallel text to see target typography. Existing default fallback retained. Device fonts may fall back for Thai glyphs. |
| Custom font and wallpaper | `importAppearance`, `applyWallpaper` | Import valid and invalid files, reopen book, remove wallpaper; inspect image sizing |
| Paragraph | `applyLiveRow`, `setReaderInsets`, `segments`, `paragraphTools` | Test margins, spacing, indent, divider, icon size and each hide switch; imported-book editing stays accessible even when other actions hidden |
| Translation only | `applyLiveRow` | Confirm original remains until translation exists; label now reflects conditional behavior |
| Reading navigation | `onSaveInstanceState`, `readBook`, `restoreAnchor` | Rotate on reader/Words/Settings, open reader appearance from Settings, confirm passage retained; no automatic paid requests on recreation |
| Thai assistance | `lexicalRanges`, `studioSheet` | Toggle compound recognition and reader pronunciation; vocabulary still shows pronunciation |
| AI settings | `config`, `selectProvider`, `prefetchSettings`, `pumpTranslations` | Change task/provider/model, test cache isolation; changing prefetch settings stops active automatic session and explains how to resume |
| Audio | `audioSettings`, `setupAudio`, `playSpeech`, `advanceSpeech`, `mountAudio` | Test speed, pause, repeat, sequence, navigation and closing; previous/next/close controls have accessibility labels |
| Vocabulary | `wordRows`, `reviewCard`, `entryMenu`, `thaiHeading`, `thaiSearch` | Search/filter words including pronunciation; keyboard remains in place after asynchronous dictionary load; review hides reading until answer; menu uses shared sheet |
| Progress | `studyStats`, `backFromStats` | Back returns to Words or Settings depending on origin |
| Data | `portableResult`, `portableManifest` | Backup then merge on test data; confirm new correction fields retained and credentials excluded |
| Updates | `checkUpdates`, `downloadUpdate`, `verifyUpdate` | Check version, cancel/defer/reopen installation, verify package and signer |

## Validation and boundaries

- Java grammar parsed for all 17 app and test Java files; all XML parsed.
- Pure-Java Thai tests cover five tone conversions, long vowels, multi-syllable parsing, duplicates, ambiguous headwords, unknown words and malformed input. This is not a native speaker accuracy test.
- Existing pure-Java regression tests: alignment 1,600; reader window 32,580; prefetch 407,875; speech chunking 1,000; review schedule 14,604; backup round-trip, collision and rejection checks.
- The Android SDK is unavailable locally. No APK, emulator run, TalkBack audit, real-device frame timing, API testing, external corpus download or screenshot-based UI verification has been performed for this patch. The source review does not prove every setting works on every device. Specialized legacy dialogs remain. Do not treat this as final quality acceptance.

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
| Dark interface | `colors`, `base`, `LinguaBase` | Launch under both Android system themes and with old preferences. Verify dark startup, dialogs and reader. |
| Atmosphere | `AtmosphereOptions`, `mountAtmosphere`, `AtmosphereLayer`, `Fireflies`, `Galaxy`, `Starlight`, `OldLibrary`, `LibraryBackdrop`, `Moonlight`, `LunarPhase`, `MoonBackdrop` | Compare Stillness, Fireflies, Galaxy, Starlight, The Old Library and Moonlight at low and high intensity in the preview, grid, list, dialogs and book. Verify separate reading choices, focus, scrolling, hidden windows, disabled animations and battery saver. |
| Reader presets | `ap`, `themeBackground`, `readerColors`, `refreshLiveReader`, `closeAppearance` | Change theme while reading; toolbar and audio bar update; no unexpected navigation |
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

## Settings and reader controls

Settings uses nine destinations. Settings → Atmosphere offers Stillness (default), Fireflies, Galaxy, Starlight, The Old Library and Moonlight. Existing Fireflies users keep their intensity and colour. Natural mix is the default palette. Each atmosphere remembers its own intensity, Show in open books and Use Library intensity in Read choices. Both switches live under Advanced. Show in open books controls books and the word inspector. The Read shelf stays enabled. Use Library intensity in Read applies separately to the shelf and to enabled, unstyled books. Matched covers, wallpaper, custom backgrounds and other book themes take priority. Galaxy and Starlight remember separate Twinkle intensity values from 0 to 100%, starting at 60% and 65% respectively. At zero, Galaxy keeps its drift and moving dust. Starlight holds still. The Old Library has a separate Dust intensity slider in Advanced. Zero removes the motes while allowing the lamps to burn at night. Advanced previews the night scene. Switch Oil lamps off and on and verify that Lamp brightness (initially 70%) survives. Return after a clock change and check the 3.6-second ease to the new light, including with zero dust. Reduced motion should use the current light immediately. SerenReader always uses the dark interface. Android Back returns from a section to the Settings index.

| Destination | Behavior and checks |
| --- | --- |
| Interface | Open the existing live appearance editor. Toggle dividers and margin menus, then check that Reading tools still opens paragraph tools. |
| Reading | Vertical uses the continuous window. Page by page uses the existing previous/next controls. Volume keys scroll in the reader and turn pages at a page boundary. Disable auto bookmark, move ahead and reopen. Bookmark here explicitly saves the current paragraph. |
| Reading translations | Automatic display uses imported, cached and prepared translations. Auto AI still needs session consent and a request cap. Translation only keeps the original where no translation exists. Saved meanings insert the preferred sense into display text only. Check Thai selection, copy, speech, and tapping a gloss with each spacing mode. Bionic emphasis uses character boundaries. |
| Paragraphs | New drafts and file imports default to line breaks when original division is enabled and sentences otherwise. Import settings can override the default. Existing books retain anchors and parallel alignment. Long sections still use the reader's size bounds. |
| Pronunciation | Android engine selection, system settings, installed offline voice per language, rate, volume, source and translation buttons, and pronunciation on tap. Check missing voices and both languages of a parallel text. The sleep timer applies to continuous playback, with zero disabling it. |
| Translators & actions | Translation language sets Dictionary and new book defaults. Existing book pairs stay intact. Word and paragraph providers use their existing profiles. Auto AI and offline preparation share a service linked to paragraphs by default. Dictionary lookup has its own translator linked to words by default. Cached only disables new automatic requests. Compare opens the existing two-model flow at the saved paragraph. Free-only checks remain at dispatch. Lingua uses its supported providers and has no credentials for third-party app services. |
| Translation panel | Check compact, standard and expanded starting heights, personal entry priority, the translation shortcut, dictionary installation and Thai reading controls. |
| AI actions | Drag or tap a handle to move an action. Enable, disable, create, edit and delete actions. The list controls the reader AI menu. Disabling the selected word action returns taps to Dictionary. Confirm that no request runs on a tap alone. |
| Advanced | English and Thai cover navigation and Settings labels. Existing dialogs, help and other screens remain partly English. Test reopen, timer and recommendations. The last 250 distinct unsaved tap identities are retained locally. Dictionary shows up to five matching candidates at the threshold for the selected language pair. |
| Connection | Only LEXiTRON data and licence downloads use the public mirror preference. Auto chooses jsDelivr for Asia and GitHub otherwise. Explicit server choice overrides region. API keys, private updates and book text never go through this setting. |
| Privacy and data | Optional screen counters and the latest exception type and code location stay local and can be cleared. Backup uses the existing additive import. Cleanup confirms removal of the downloaded installer and temporary AI results. Reset restores UI, reader, playback and action preferences while retaining provider configuration, free-only policy, custom prompts, credentials and learning data. |

Use disposable data to test restore, cleanup, reset and crash collection. Run SettingRulesTest for reset exclusions, mirror choice and annotated offsets. These checks do not exercise an actual speech engine, live provider billing, or Android gestures.

## Searchable Settings and book removal

Settings now has nine destinations. Search follows visible controls in the active language pair and accepts older names such as “Synthesis application” and “Own API keys”. The index holds labels and keywords only. Verify voice, Gemini, spacing and backup, the brief highlight, Back to results and clearing the query. Check the Thai interface, enlarged text, rotation, Android Back and the update indicator.

| Destination | Behaviour to verify |
| --- | --- |
| Languages | Switch dictionary and download offline packs. Existing books retain their language pairs. |
| Atmosphere | Compare all six illustrated choices without a sideways swipe. Check the active mark, one live preview, light and motion controls, system Back and Settings search. |
| Reading | Reader appearance opens the current book preview and returns here without recording a visit. Change layout, paragraph display and assistance. Thai-specific assistance follows the dictionary language. |
| Audio | Confirm voice, engine and playback controls. Thai Tone Flow controls stay separate. |
| Translation | Check accounts, Gemini on tap, Word lookup and AI actions. Free models only takes priority. |
| Learning | Review batch size is scoped to a language pair, defaults to 20 and accepts 1–100. It limits scheduled sessions and the daily goal. Free practice and grading intervals are unchanged. |
| Research & sync | Open the existing sync controls and prompt settings. Delivery permission stays per batch. |
| Storage & backup | Check export and restore with disposable data. Advanced → Text encoding defaults to UTF-8 for new text imports. Existing drafts keep their encoding. |
| About & updates | Check version, manual update, notifications, help and privacy. Turning off automatic checks disables automatic downloads while retaining the previous choice. |

For imported or created books, open the three dots in Library or Read, cancel Delete book once, then confirm with a disposable book. Verify the other book, original file, personal dictionary and shared cover survive, and the removed title and its bookmarks stay gone after restart. The built-in sample remains available. Book removal leaves existing backups and the shared translation cache alone.


### Ambient motion checks

- Keep the dark interface legible throughout. Both scenes use the visible layout and leave the Research artwork, text, active controls and decisions clear. Compare the same covers in Stillness before judging brightness.
- Fireflies keep the bright part of the glow inside available space. A soft outer falloff avoids rectangular cutouts at label padding. Look for an occasional two or three turns around a nearby capital O in a plain label or wrapped title. Once the loop starts, drag slowly, reverse and fling. Only that insect should follow the same printed O through the scroll. A clipped, obscured or replaced letter must release it. Check several Os, recycled titles, neighbouring marks and menu edges. Exclude lowercase letters, zeros, truncated lines and active reading.
- Galaxy keeps a local random seed independent of reading data. Compare the same fine star clusters and branching dark lanes across tabs, sheets and a restart. The distant sky develops off the UI thread and sits behind the content. Light shifts locally through the dust. Near stars respond slightly to a gesture. A meteor requires an open path and disappears if the path closes. Check the edges of covers, menus and text at low, default and high intensity. In a plain book, check the default quiet foreground settles after about 25 seconds. With Use Library intensity in Read enabled, check the stronger sky persists. Confirm there are no meteors or rare flares over a book. Change the theme, cover match, background colour and wallpaper in Aa. Check that each immediately replaces both the atmosphere and its motion, and that returning to a plain background restores the atmosphere and reading position. Disabling motion leaves a still scene.
- Starlight keeps points in fixed positions on charcoal. Compare the same shelf in Stillness and Starlight. Check for occasional independent fades and long quiet stretches. Scroll and open menus to ensure light stays clear of covers, controls, text and artwork. Check the mode strip in English and Thai with enlarged fonts. Confirm disabling reading, matching a book cover or setting wallpaper removes the lights in a book. Switch between all five modes, then restart and check the selection, levels and reading options.
- The Old Library starts at 45% intensity, 60% dust, 85% sunbeam brightness and 70% lamp brightness. In Advanced, both brightness sliders span 0–100%. Each switches the sample to its own time of day. Check that the saved dimmers are independent and leaving the preview restores the live clock. At zero sunbeam the direct shafts disappear. At zero lamp brightness the wicks go out. Compare the same page with Stillness and check small captions against the brightest part of the light. Look for slow, independent movement, a short local response to a sheet and a sideways drift on page turns. Compare morning, noon, dusk and night. Check clock changes on resume, two independent flames and still lighting with motion disabled. Check settling after 25 seconds in a plain book, the full intensity override, focus, power saving and return from a custom book style. Ensure covers, Thai marks and the Research landscape stay clear. Check that zero dust still allows flame motion at night, that disabling both stops the animation and that Stillness removes the room completely.


### Moonlight and app name
- Compare the lake with Stillness on the same shelf. Check the clearing beside a heading on dense shelves, the cabin, branches and reflections during a scroll, and the continuous horizon across sheets. Check full-intensity Thai and translations. Cover and wallpaper choices retain priority.
- Compare an overflowing grid and list. Swipe up and down past a mix of short and wrapping titles. Verify that the moon stays anchored and visible in a clear part of the header. Allow diffuse light if the header has no room. Check the cloud texture join, fog behind the pines and moving water at 55% and 100%. Use the same scroll and stationary windows before and after, without screen recording during timing.
- Check both sides of the terminator through the lunar month. The markings should keep their orientation and the unlit edge should merge with the sky. Test the rare owl in a disposable scene with controlled timing and verify that reduced motion, a book, an inspector or a sheet prevents an encounter. Confirm that normal branches, stars, water and fog still animate without an encounter.
- Confirm that a real phase in the preview agrees with the date, including after resume and with motion off. Check the two quarters, new moon and full moon offline. Turn off Follow lunar phases for a full moon. Zero Breeze stops animation independently of phase and brightness. Verify that reopening Advanced retains both choices.
- Upgrade an existing Lingua install in place and check the SerenReader label, library, update screen and saved atmosphere. Keep the package, signing certificate, update asset, backup identifiers and existing spreadsheet tab names compatible.

### Atmosphere reading colours and wings

- Each active atmosphere remembers Match text to atmosphere independently. Check both Advanced and Reading appearance. Compare the same Thai and English lines, saved and learned spans, player, selection and word panel with matching off and on. Check scrolling position, individual colour overrides, changing presets, a matched cover and Show in open books off. See [Live appearance](LIVE-APPEARANCE.md#reading-colours-for-atmospheres).
- Check the two translucent wings at arm’s length. Look for a brief glint in flight, a fold on landing and clearance around type, perches, sheets and the capital O. Check Classic green and Warm amber as well as the mixed palette.


### Motion on the Honor

On the same 12-book list and at the same intensity, warm each mode before measuring. Reset Android frame statistics before a stationary interval and before two pairs of identical swipes. Repeat both trials. Record submitted and late frames, render duration, slow UI and command submission counts. Do not interpret a quiet atmosphere’s lower redraw rate as a dropped frame. Keep captures separate from timing. Repeat after the signed upgrade.

Check that a transparent touch area has no artificial ledge. Test ellipses, Thai marks, icons, blank space, wrapped text and moving book covers. Look for a fixed foot contact with quiet body motion and a larger hovering motion in open air. Recheck selection, scrolling, the capital O loop, sheets and Android motion settings. Keep the two reading switches independent. Verify that turning off effects inside books still allows an undimmed Read shelf.


### Fireflies between tabs

Under Settings → Atmosphere, select Fireflies and open Advanced. Show wings starts on. Switch it off and check for the same lights, motion and contacts without wings in the preview and across the app. Follow between tabs starts off. Enable it, then move from Library to Read to Dictionary to Settings. Watch the same group arrive in stages from the left. Reverse direction and check for arrivals from the right. Try rapid changes, a dialog, a search field, a rotation and another visit. A new journey replaces any unfinished one. A same-tab refresh should never trigger one. Check the stationary alternative with motion disabled or power saving active. Test with Thai labels, large text and manually styled books. Both switches are independent of reading preferences.

### Interactive tutorial

- Start a disposable installation from the launcher. Select a sample language, advance, press Back, rotate, leave and reopen. Check that the same example resumes. Skip or finish, restart and verify that the tour stays closed. A new install receiving an image should handle the image directly.
- Upgrade a populated installation with a book, reading position, saved vocabulary and custom settings. The tutorial is available through Settings → About & updates and on the empty shelf. Search for “tutorial” or “walkthrough”. A replay should close back to the same screen.
- Follow one word from a sample passage to a practice flashcard. Check the underlined word and its labelled alternative, the prompt, reply and explicit review step. Verify that clipping, keyboard focus and navigation remain usable at large type and in landscape. Exercise Thai labels and screen reader navigation.
- Compare books, dictionary, clipboard and language settings before and after. The buttons rehearse actions entirely in the tour. There are no real prompts, AI requests, Sheets writes, practice records or demonstration books.

### Occasional movement

Open a list, menu, word panel, book and settings preview in each scene. Check that a pair of lights, twin stars and a passing draught only start on eligible shelves. A zero Dust, Breeze or Starlight Twinkle setting should stop its encounter. Galaxy's meteor timing follows Intensity. Verify that Stillness needs no clock. Review the text beside the controls, including the two-minute observation window and the separate capital O probability.

### Backup integrity and reset across language pairs

- Create backup saves passage bookmarks and highlights with the library. Existing schema 1 files remain readable. Restore checks paragraph hash and UTF-16 boundaries, skips duplicates and changed passages, and gives new marks independent IDs. It reports how many marks and pictures were added.
- Private dictionary pictures are optional and off by default. Only linked JPEGs and their credits are included. Restore with a current app version. Existing albums take priority. A changed meaning or different entry ID prevents attachment. Vocabulary JSON, research files and Sheets do not carry the new backup data. The ZIP remains limited to 64 MiB of uncompressed data, 12 million bytes per item and 10,000 items. Picture files also have the existing 6 million byte decoding limit. Backups are private files, not encrypted archives.
- Settings reset recognises the same audio, AI action order and practice preferences for the original Thai pair and later study profiles. Free-only, provider credentials, positions, vocabulary, review history and research prompts remain outside this change.
- Verify on disposable data with a populated library, a prior backup and repeated imports. Check both a changed passage and a second meaning with its own photo. Do not run restore or reset against the owner's live collection as a test.

# Word inspector redesign

The reader and lookup stay mounted together. No storage migration or network request is needed to open the panel.

## Design contract
- Compact, Standard and Expanded target 24.5%, 49% and 74% of available height, adjusted for small displays. Tap the grip to cycle sizes or drag to snap. Drag below Compact to dismiss, or use Back. The compact dictionary view hides tabs and services so the book stays visible.
- The centered word, optional transcription and tone information sit between Add (a check for saved words) and Listen. A saved dictionary form appears when different from the selected spelling.
- Scroll the underlined action tabs to choose an enabled task. The pinned bottom row selects local dictionaries, Google ML Kit or Gemini. Tap Local again to choose a dictionary. A provider tap from Local selects Translation when enabled. Custom actions can specify their own provider. Use Word options → Translator settings to change the model for this lookup. Set up opens the saved provider profile.
- Switching tabs and providers reads cached answers only. For a cloud provider, Translate, Ask AI and Refresh send the selection and context. Keep free-only restrictions in effect. Switching away invalidates pending UI updates. During sense selection Cancel and Save replace the provider row.
- Show the preferred personal meaning first, followed by installed evidence. Give each sense its own source and part of speech when known. Expand Other meanings for alternatives and tap a sense with a plus sign for its details. English passage overlap is a ranking hint only.
- In this passage uses sentence boundaries enclosing the original selection, with the selected text highlighted. Display an available translation at paragraph scope. Expanding the passage never starts a translation request.
- The reader source menu remembers a pack ID per ordered, canonical language pair. All sources searches matching installed packs and can use the sample glossary. Missing packs fall back to combined results with an explanation. An installed pack with no match stays selected. An error in one pack does not discard results from others.
- The plus button adds a single local result for a new word directly. Multiple results, existing entries and AI meanings retain the inline selection step. Save merges meanings without deleting existing ones. My meaning opens the editor with editable context, passage reuse and audio. More details reveals notes and pronunciation corrections. More includes review, learned status, pronunciation and phrase tools. Switching sources is disabled while choosing meanings.

## On-device translation

Translation defaults to Google ML Kit for the word panel, standalone dictionary, paragraphs and automatic preparation. Existing cloud profiles, credentials, model overrides and cached translations remain stored. Choose a cloud service again under Translators & actions to use it by default. Selecting a logo in the reader affects only the current lookup. The dictionary remains the normal first view.

- ML Kit translates the selection itself. The first request can download a language pack over Wi-Fi or mobile data. Later requests use the installed model. There is no automatic cloud fallback. Unsupported pairs and failed downloads return an error.
- ML Kit always selects Translation. Other actions such as Explanation, Definition and Transcription need a cloud model. Free models only accepts ML Kit and the existing restricted OpenRouter routes.
- Keep accessible names on the bundled marks. Source and licensing information is in Translation-brands.txt. Use the Google translation badge for on-device results.
- On a device, translate อ่าน in the sample book, refresh it, switch to a cloud provider without dispatching, and return to ML Kit. Use Translate paragraph explicitly and check for attribution because the sample also has built-in English text. Test new phrases after the model downloads.

## Validation
ReaderLookupTest covers drag thresholds, pair direction, scripts, fallback, personal priority, distinct source credits and quick-save eligibility. WordSensesTest covers selection and merge. Verify physical layout, drag, playback, installed packs and save flows on Android separately.

## Device acceptance
1. Open sample paragraph containing เรียน with LEXiTRON installed. Expand Other meanings and confirm source, all three senses, no expanded example until tapped. Ensure word/romanization do not overlap at system font scales.
2. Tap the plus, select learn only, Save (1). Inspect vocabulary and verify correct meaning and source; verify Cancel does not change saved data.
3. Tap another word without closing panel. Switch AI and source, request an explanation, check late responses don't overwrite another word. Confirm all custom actions available and saved data retained.
4. Drag panel, rotate, switch light/dark, try long definitions and narrow screens. Compare a single grip tap from Expanded to Compact with a slow drag. Both should expose the first short meaning without scrolling. Check bottom system inset, reading anchor, contrast and TalkBack. More actions should remain accessible without the stock selection dialog.
5. Existing source picker and secondary menus still use custom sheets; full-app menu/editor visual redesign is outside this focused patch.

## Fast reader lookups

- The dictionary opens locally. Free-only mode uses the saved free OpenRouter route for generative tabs when the translation default is ML Kit. A cloud request still requires Ask AI or Translate. An available local sense stays visible until the first answer text arrives.
- The reader uses a sentence around the selection. Extend context switches to a bounded excerpt with adjacent paragraphs. Review the scope before sending. Use sentence only returns to the original scope. ML Kit remains on device.
- The translation preferences file stores complete results by language direction, spelling, task, prompt, provider, requested model and exact excerpt. Book identity is deliberately excluded. Identical inputs can share results across books. ML Kit uses the expression alone. Old cache records remain stored separately.
- Free OpenRouter word actions stream plain text, request low latency and enforce zero pricing on both attempts. An overload, timeout or invalid stream allows one retry via the free router or an explicit free NVIDIA model. Both routes use the same OpenRouter account. Authentication failures do not trigger a retry. Stop, switching away and closing the panel invalidate pending output. A request already received by the service may count against its free allowance.
- Run QuickLookupTest with the standalone suite. For stream fixtures compile tests/integration/FreeStreamTest.java with org.json:json:20240303 on the JVM classpath and run with assertions enabled. Exercise new and repeated lookups, changing context and stopping in flight on Android.

### Provider icons and translation timing

The reader keeps three evenly spaced shortcuts for dictionaries, on-device Google translation and Gemini. The separate word options menu stays available. Tap the book again to choose an installed dictionary. Hiding the Translation action also hides its on-device shortcut. With on-device translation selected, generative tabs default to Gemini unless free-only routing or a custom action overrides it. Other profiles remain available through Settings. The underline tracks the selected shortcut. Answers from other configured services retain text attribution.

Settings → Translators & actions → Translation speed measures a single uncached request for อ่าน through completion, excluding queue time. It uses the saved key, a fixed model and a built-in Thai sentence. It never reads book text or changes defaults. Direct Gemini and Groq tests require an unbilled account for free use and remain blocked by Free models only. Check billing with the provider before testing. Compare multiple runs with a warm on-device language pack.

### Gemini study answers

Built-in Explanation and Definitions (including their English variants) request plain text. Explanation leads with the contextual meaning and a beginner sentence, then a phrase from the passage with its translation if available. Definitions request up to three distinct senses, best match first. Each line stays independently selectable when adding meanings. Lingua supplies the numbering and typography.

StudyAnswer normalizes fresh and cached replies. Lookup keys include the new instructions. Older entries remain readable through a fallback to the previous prompt, without rewriting saved vocabulary or sending another request. Refresh requests the new format. Other actions and custom prompts retain their own formats.

Routine word lookups show the destination and scope of shared text without a recurring billing reminder. Automatic and bulk actions keep their separate confirmation steps. The shared Google Translate attribution uses the original artwork at up to 110 × 10 dp beside on-device results.

### Combined Gemini reader lookups

Translation, Explanation and Definitions now share one explicit Gemini request per selection and passage scope. The English variants join when English is the target. Lingua validates the three results before updating them together. Source phrases must occur in the passage. The three tabs share pending work. Returning to a different service, action or scope invalidates pending results. Refresh requests all three again. Previous individual answers remain readable until a combined result is available. Other services, custom actions and paragraph translation keep their separate behavior.

In Translation speed the Gemini sample measures a complete uncached set through validation. The sample never saves an answer or sends the current book. Run tests/integration/GeminiStudyTest.java with the same JSON dependency as FreeStreamTest.

### Gemini on tap

Settings → Translators & actions → Words → Gemini on tap opts this device into automatic reader lookups. The switch preserves the previous word action and service for when it is off. Free models only pauses direct Gemini use. Selecting a word sends the selection and short sentence context on a cache miss. Translation, Explanation and Definitions share the combined answer. Other enabled built-in tabs such as Etymology request their own answers only when opened. Switching to wider context or a custom action still requires manual submission. Reopening the editor does not trigger a request.

A personal entry remains available in Dictionary. Show saved meanings first can override the automatic opening for saved entries. Test with the sample book, switch between the three tabs while loading, then open Etymology and return to it. Check for saved answers after restarting. Confirm that another selection cannot display the previous result.

### Dictionary first

With Gemini on tap, Open Dictionary first defaults to on. Local results remain visible while a single sentence lookup fills the study tabs. Show saved meanings first suppresses the automatic request for personal entries when explicitly enabled. Google Translate runs on selection in the reader and automatically for on-device dictionary searches. First use may download language packs. Only the selected expression goes to the on-device translator. Saved entries show their pronunciation and word class with a highlighted passage excerpt.

### Translate a selection

Long-press the original text and drag Android’s selection handles within one paragraph. Choose **Translate with Gemini** in the selection toolbar or its overflow. Copy and Look up remain available. Only Look up has a 300-character limit. The translation uses the original selected range without display separators, inline glosses or surrounding prose. The result sheet offers listening, copying and retry. Selection results have a separate local cache and do not overwrite paragraph translations or vocabulary. Android handles cannot cross separate paragraph views.

When the meaning panel is open, tap another word to switch the lookup at the same panel height. Tap blank space to dismiss it. Paragraph controls, scrolling and native long-press selection retain their own gestures.

### Focused playback and Tone flow

* Select text within one original paragraph and choose **Read selection** to hear only that range. Android may put the action in the selection toolbar’s overflow. Display spacing and separators are excluded.
* Choose **Read sentence** from the word menu or selection toolbar to hear the sentence containing the first selected character. Android identifies boundaries for the book language. An unpunctuated Thai paragraph can be a single sentence. Use **Read selection** for exact boundaries.
* The margin speaker and **Read just this paragraph** stop at the end of the paragraph. The speaker is visible by default unless turned off in reading settings. Repeat stays inside the chosen range. These actions leave the continuous listening position intact. **Play from this paragraph** still uses the original, translated or bilingual playback preference.
* Tap the speed to select 0.25× to 2×. The underlined value marks the selected preset. Playback settings and the pronunciation slider share this range. The installed voice determines how it interprets speed requests.
* Expand **Tone flow** for Thai. Each curve represents a syllable in the local reading, with manual corrections taking priority. Dashes mark uncertain readings. Tap a word to pause and hear that word again. A saved Thai entry with a known reading also has a collapsible chart.
* The contours illustrate lexical tones. They do not measure the voice. The marker follows a continuous path through syllable and word boundaries. The connecting lines are visual transitions. The playhead uses speech-engine ranges where available and estimates timing between boundaries. “Estimated” indicates that no word timing has arrived. In buffered Thai playback, the player’s pause button holds the audio frame. Changing speed restarts at the current word. Direct playback resumes from the current word. Reduced motion keeps the active marker still within each syllable.

Check a middle selection with Thai spacing enabled, a paragraph containing multiple sentences, an unpunctuated passage, and a missing voice. Verify the end boundary with repeat on and off. Check scrolling, switching words, blank taps and replay after rotation.

### Natural speech

The expanded Thai reader player offers Learning and Natural speech. Natural speech is the initial choice. Both modes retain word highlighting and replay. The reader speed applies to this player and its replay taps. Dictionary, saved-word and standalone pronunciation actions use normal speed.

For Thai playback the installed speech engine prepares a short section at a time. Android receives a temporary private file descriptor. Lingua unlinks the cache path immediately after submission and uses the returned PCM chunks in memory. There is no microphone input. The next section prepares during playback. Each decoded section is limited to 6 MiB and the player releases both buffers on exit. Unsupported formats, synthesis errors and preparation timeouts fall back to Android speech with estimated timing and range updates where available.

The chart, progress bar and text highlight share the audio playback head. The chart draws on display frames and interpolates between audio position updates. Engine word markers anchor the text wherever supplied. Within a range the app estimates syllable timing and discounts long unvoiced intervals. Device routing, Bluetooth latency, missing markers and voice-specific segmentation can affect alignment.

Natural speech estimates fundamental frequency over 40 ms windows about 10 ms apart. The logarithmic trace softens isolated pitch fluctuations and suppresses brief harmonic jumps. The playhead stays centered, with neighboring sections drawn as the audio buffers become ready. A filled marker follows voiced portions. A hollow marker crosses gaps without drawing a pitch where none was detected. The stronger line shows recent speech and the muted line previews what comes next. Learning shows the local tone guide with dashed segments for unresolved readings. Where available the labels show alternative pronunciations when a single one cannot be established. Tapping a word in either mode plays that word alone. The next Play continues from the tapped word.

Check a long paragraph and a short selection. Switch modes, pause, resume, replay, and compare saved-word audio at different player speeds. Synthetic signal tests cover frequency estimation and chunk boundaries, not linguistic accuracy.

Learning uses a saved correction or single reading first. If alternatives share the same tone sequence it keeps the tones without choosing one pronunciation. Regular syllable spellings and the Thai repetition sign can supply further contours. Natural speech can show measured pitch even for words without a local lexical tone. These spelling rules cover a subset of Standard Thai, not arbitrary compounds, names or regional pronunciations.

Tone Flow checks ambiguous Thai tokens against surrounding expressions in the local pronunciation dictionary before falling back to spelling or pitch. It uses only a single recorded phrase reading with a matching syllable sequence and keeps manual corrections first. This is local phrase matching, not full grammatical analysis. Android still synthesises the original text and can choose a different reading.

Long passages start with a short group of words. The next group queues during playback, with its own pitch buffer. Word offsets remain relative to the full sentence. Sentence navigation and pause settings apply at the original boundaries. Voices may pause briefly between groups. In saved entries, tap the pronunciation row to expand the tone chart.

Lingua requests the current book’s voice when the engine becomes ready and when switching books. This loads the language without sending book text or playing silent audio. Cold engine startup time still depends on the device.

Slow reader playback with all voices and faster playback with eSpeak variants uses normal-rate synthesis followed by pitch-preserving AudioTrack speed adjustment. Timeline positions use source frames and the timeout includes speed. Engines without buffered playback fall back to the system speech rate, which may be limited. Dictionary pronunciation remains separate.

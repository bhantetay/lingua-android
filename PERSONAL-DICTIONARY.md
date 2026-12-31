# Personal Dictionary and AI Research Studio

Cumulative update based on `Lingua_Read_Shelf_update.zip`. Native Java UI, existing application ID, signing, dictionaries, reader, Thai pronunciation, backups, Noto and Lucide build integration remain in place. This is a source patch, not a built APK.

## Personal dictionary

- Words opens My Dictionary. Existing vocabulary objects are retained. One preferred sense is displayed in the list and in the live dictionary inspector. Other senses remain saved and can be expanded; external sources follow the personal entry. Older entries use their first saved sense until the user changes it.
- Headword identity uses NFC, trimmed spelling, canonical language tags, standard Thai and Sinhala country-tag normalization, and preserves case and script (important for German and Chinese, for example). Source/target order matters. Existing duplicates are not deleted or silently merged; use My Dictionary > more > Find duplicate headwords to inspect and resolve them. Imported duplicate identities are skipped under the pre-existing non-overwriting backup policy.
- Word menu: choose preferred meaning, review with AI, view revision history. Meaning changes record up to 12 previous revisions (bounded text excerpts), including previous source credit and provider when available. Review counts, manual Thai readings and other existing fields are preserved. History and approved source metadata travel with the existing vocabulary JSON/backup format. Manual spelling or meaning edits invalidate review status rather than mislabeling changed text as reviewed.
- Bulk meaning review is a sequential, user-driven queue of unique saved entries, optionally filtered by the current search term. No automatic AI requests or batch rewrites. Existing duplicate entries must be resolved separately. A reviewed sense is not an independently verified linguistic fact.

## Research workflow

1. Tap a word in the reader, open Dictionary > Review (or use the saved-word menu).
2. A custom sheet loads exact-headword excerpts from installed packs for the language pair (bounded to 8 per source and ~6,000 characters overall), and shows the saved preferred meaning and passage.
3. Optional Retrieve Wiktionary reference performs a real MediaWiki Action API request against English Wiktionary, locates the matching language section, and retrieves it at the specific revision. Only the selected headword is sent to Wiktionary. No provider keys or book passage are sent to Wiktionary. Section text is cleaned with jsoup and bounded to 4,500 characters; the source revision link and CC BY-SA attribution are displayed. English Wiktionary is an English-language reference, not a guaranteed bilingual translation for every target language. No entry/section/network success is invented. This is NOT general-purpose web search and no Longdo API integration is claimed.
4. Ask AI explicitly sends the selected word, current passage, available translation, personal senses, preferred meaning and retrieved excerpts to the selected provider. Prompt instructs the model to treat source text as data, return one concise target-language meaning and a reason in JSON, avoid fabricated references, and state uncertainty. Parser rejects malformed output, multiline or oversized meanings and explicit HTTP URLs in the response. Model claims are not proof of correctness. Only app-retrieved source identifiers are stored as evidence. Model review result is cached using provider, model, language, word, context, saved meanings, source identifiers and evidence. No silent paid fallback or automatic web fetch.
5. Switch provider/model and request a second review to compare it with the previous suggestion. Only the current proposal is directly approvable; it is editable. For independent comparison use explicit different model IDs, not the automatic free router. Provider may route the free router to different models; exact resolved identity is not recorded. A changed saved meaning requires a fresh review before approval.
6. Choose Keep current, Add and prefer, or Replace preferred sense only. Other senses stay. New entries can save a preferred meaning. Approval records provenance/status, not a claim of external validation. Context and existing pronunciation data are preserved. No autonomous save.

## Providers and costs

Existing OpenAI, Gemini, Claude, DeepSeek routes retained. Added OpenAI-compatible Groq (`api.groq.com/openai/v1/chat/completions`), OpenRouter (`openrouter.ai/api/v1/chat/completions`), NVIDIA (`integrate.api.nvidia.com/v1/chat/completions`). API keys stay encrypted with Android Keystore in provider profiles and excluded from backup. Model IDs editable; catalog links in profile editor. New research task profile defaults to the configured word model until changed. Custom action can specify provider and model override (existing built-in actions still share word profile). Existing paragraph comparison, review scheduler, pronunciation reference system and offline dictionary imports remain.

Settings > Translation > Free models only is a conservative, live dispatch guard in `Ai.ask`, also covering paragraph requests, prefetch, offline preparation, model comparison and custom actions. It permits only `OpenRouter` with `openrouter/free` or a named `vendor/model:free` ID, sending a zero prompt/completion max-price constraint. Cached responses do not make requests and remain accessible. No app-level automatic provider fallback. A request already dispatched before changing policy cannot be recalled. Free allowances and service-side policy may change; the app cannot verify an account's billing arrangement for other providers. Configure OpenRouter explicitly and use provider-side spending limits; free mode does not switch models automatically. No claim of unlimited free AI or zero cost from a paid provider.

Upstream documentation reviewed:
- https://openrouter.ai/collections/free-models
- https://openrouter.ai/openrouter/free
- https://openrouter.ai/blog/tutorials/how-to-get-the-lowest-cost-llm-inference-on-openrouter/
- https://console.groq.com/docs/api-reference
- https://docs.api.nvidia.com/nim/reference/llm-apis
- https://www.mediawiki.org/wiki/API:Parse
- https://www.mediawiki.org/wiki/API:Etiquette

## Verification

13 dependency-free JVM test suites passed; new PersonalLexiconTest ran 20,238 assertions covering language identity, Unicode normalization, case/script preservation, preferred-sense ordering, replacement without loss of unrelated senses, output validation and free model allowlist. Existing dictionary parsing, Thai phonology, segmentation, reader offset mapping, scheduling, backup and palette regression checks passed. 36 Java sources parsed successfully using javac grammar parsing, XML well-formedness checks and 3 mocked visual asset generation tests passed. Initial test compilation omitted Design.java from its class list; corrected and reran successfully. No Android SDK or credentials here: full Java/Android type checking, Gradle build, provider API requests, MediaWiki live response parsing, pricing constraint acceptance, Android rendering, end-to-end persistence and backup restoration are unverified. The JSON model-response parser and MediaWiki parser depend on Android/org.json/jsoup and have not been exercised by the JVM-only tests. No provider model quality benchmark was run.

Acceptance test on device: open existing saved Thai word and confirm personal sense first, alternate senses expandable and other sources still visible. Review a new and existing word using local evidence, fetch Wiktionary, confirm revision link opens, request concise proposal, keep existing, add, replace preferred only, compare with second specific model, check revision history, export and reimport into a separate test install. Enable free-only and check that non-OpenRouter requests fail before provider traffic; verify a real free OpenRouter request, refusal for paid model ID, cached result without request, and no auto fallback. Confirm duplicate scan does not delete anything. Test a non-Thai language pair, missing headword, no installed dictionary, no API key, rate limit, no network, malformed response, rotation/dismissal and unchanged font/palette/shelf behaviour.

Still outstanding: general multi-source online web retrieval, automated duplicate merging with complete metadata conflict resolution, direct online bilingual dictionary APIs, offline local LLMs, dedicated per-built-in-action model assignments, provider model discovery in-app, real Thai accuracy benchmark, device visual polish and full Android build. Existing installed dictionaries and API cache are not part of portable backups; approved personal entries, revision history and provenance are included. No remote service credentials supplied or used during development.

## Dictionary navigation

Dictionary opens on Look up, with Saved and Review alongside it. Choose the two languages or tap the arrows to reverse them. Search checks the personal dictionary, installed sources and a small Thai–English starter list. Starter examples also work in reverse. The illustrated word rotates through ten original example pairs. Other language pairs use installed and personal data.

- Suggestions use the existing local index. Typing does not call an online provider. Submit a query, select a suggestion or open an entry to record it locally. Clear removes recent searches for the current direction. The eight most recent selections per pair stay out of backups.
- Tap a bookmark to keep an individual meaning. A check opens the existing entry for editing. Personal meanings come first. AI review and online evidence remain explicit choices. The three-dot menu contains dictionary packs, Thai pronunciation and data tools.
- Saved supports text search, learning status, source language, book and sort order. New reader saves can record a book ID. Older and standalone entries without an ID appear under No linked book. Context remains editable.
- Review opens scheduled flashcards, progress and the separate meaning review flow. The due count is independent of the Saved filters.
- Device checks should cover long titles, Thai tone marks, font scaling, both themes, screen rotation, back navigation, changing direction during search, offline results, editing and review using disposable data.

## Pronunciation, translation and saving while reading

Dictionary entries show readings in parentheses. Thai uses the learner’s checked correction first, then the bundled or refreshed Wiktionary dataset, then starter readings. A slash separates alternatives. A mark over a vowel indicates tone and a doubled vowel indicates length. For example, จะ (jà) has a low tone. The optional reader transcription setting still controls the reading panel. The Dictionary screen always displays Thai headword hints. A typed correction belongs to its spelling and language direction.

The ≈ sign marks a reading assembled from smaller entries or a transliteration. Letter conversion can differ substantially from speech, particularly for names, silent letters, scripts shared across languages and unvowelled writing. American English entries use CMUdict converted to broad IPA without stress marks. For other entries use the speaker with an installed voice, AI reading, or a pronunciation note. No offline lookup can resolve every language, name or ambiguous reading. Keep estimates visibly separate from source readings.

In Dictionary, open the three-dot menu and select AI translation provider. OpenAI uses a separate API account and billing. OpenRouter’s openrouter/free requires an OpenRouter key and is subject to service limits. The Free models only setting blocks paid routes at dispatch. Never put a key in the repository. Use the masked profile field in the app. The word provider is shared with reader lookups. Paragraph translation retains its separate setting.

Look up a word, then tap Translate or AI reading. Typing and switching providers do not initiate requests. Each new request sends the selected text, language pair and task instructions. Responses are cached locally by provider, model, language pair, text and task. AI reading is an estimate. The bookmark saves a translation only when chosen. In a book, tap a word and use My meaning to write a definition, Save to choose local senses, or AI translation followed by Translate to ask about the selection with nearby paragraph context. Check the provider before sending. Saved entries remain available in Dictionary → Saved. Use the word menu to mark one learned, edit, choose a preferred meaning or review changes.

New saves retain source credit per definition in meaningSources and preserve the legacy dictionarySource string. Older entries may have only combined source credit. A book link and passage survive a later dictionary lookup. If an existing entry already has its own example, bookContext can hold the first linked passage. No silent AI rewrites.

### Offline assets and checks

app/src/main/assets/notices contains the dataset notices. The .gzip extension preserves the compressed streams under Android packaging. The Thai archive is the unmodified PyThaiNLP clean July 2022 TSV compressed with gzip. The English archive contains sorted CMUdict spellings, one tab and pipe-separated ARPAbet variants, with comments and variant numbering removed. Readings load off the UI thread. Run tests/ReadingDataTest.java with the standalone suite and run the following for each APK before installing.

```bash
python3 -B tests/check_reading_apk.py app/build/outputs/apk/debug/app-debug.apk
```

The corpus test measures parsing coverage. It cannot establish pronunciation accuracy. Confirm actual rendering with Thai marks, ambiguous spellings, long words and reversed language pairs. Provider availability, costs and output quality depend on the configured service.

### Vocabulary editor

Word or phrase shows the local reading and a listen button. Pronunciation and Part of speech are editable above the meanings. New Gemini word replies include pronunciation and contextual part of speech in the existing combined request. Older replies still work. Where available Lingua uses local readings and dictionary labels for missing information. A suggestion may be wrong for the passage. A pronunciation note never replaces a checked Thai reading.

The context preview highlights the expression and shortens long passages around the selection. Edit opens the complete text. Only editing the full text changes what is saved. Notes, dictionary form, learned state and Thai corrections are under More details. The sheet keeps Save outside the scrolling area.

## Saved word exports and review

Dictionary → Saved → Export offers the whole personal dictionary or the current results. The sliders menu combines language, book, part of speech and date added with search and learning status. Date ranges include both endpoints using the phone's time zone. New entries record their creation time once. Older and imported entries without it stay in Date unknown, with an empty CSV date. Choosing a filter never edits entries.

CSV uses UTF-8, quoted fields and spreadsheet formula protection. Import it into Google Sheets with comma separators. PDF uses A4 pages, original context, meanings, pronunciation, notes and attribution. Both files can contain personal text. Android's document picker determines where to save them. JSON and library backup remain the formats for restoring data.

In Review the first meaning is the saved preference. Show meaning reveals it above the shortened passage. More details contains other senses, notes and source details. Grading controls remain below the scrolling content and show the existing scheduler's intervals. Only a grade changes review progress.

## Filtered study and external research

Saved and Review share filters for language, book, part of speech, date, learning status, search text, collection and research status. Free practice shuffles all matches and leaves scheduling untouched. Scheduled review grades up to 20 due matches. Collections begin empty and are created explicitly. Removing a collection keeps its words. Mark for research works independently of collections.

Each headword can have multiple numbered meanings. Each row has a short translation, definition and optional distinctions, usage and bilingual example. Existing lines remain distinct and commas stay within a single meaning. Pronunciation, part of speech, etymology, references and optional Thai regional details belong to the whole entry.

In Dictionary → Research → Files, choose marked words, current results or all words. Research CSV and JSON include saved context. Share only excerpts you want an outside service to see. Private notes, credentials and study history are excluded. Copy and edit a prompt separately. For Sheets, import the CSV as text with automatic type conversion disabled and download the edited sheet as CSV. The regular printable PDF and general CSV are for reading, not updating entries.

Keep all research columns, identifiers, language pair, word, context and revision unchanged. Each sense has an S number. Duplicate a row with the next number to add a distinct sense. Blank suggestions keep existing values. Review returned file shows saved and proposed details. Choose individual entries or Select all, then tap Apply. Edited or ambiguous records block the file. Imports mark accepted entries Research received. Undo is available until a later vocabulary change or grade. The shared translation check is advisory and scoped to the language pair.

The file workflow runs locally. There is no background upload, live Sheets sync or scheduled external review. Research files are limited to 6 MB, 5,000 rows and 100 senses per entry. Run tests/integration/ResearchFileTest.java with org.json on the JVM classpath for round trips and rejection checks.

## Research batches and the Google Sheets inbox

Dictionary → Research uses the active filters. Tap Marked or All matches to change scope. Preparing 10, 20, 50 or a custom count selects words, with one output row per sense. Ordering by taps uses the recommendation history collected before saving. Manual checkboxes override the initial selection. Changing the order or batch size starts a fresh selection.

Prepare batch → Copy prompt includes the selected input and requests a JSON reply. Paste the whole response into Lingua. Each word groups keyed meanings, examples, comparisons and related words. Add repeats an existing key for a distinct new sense. Replace corrects a sense and Remove requires a surviving verified result. Full replies can reorder meanings. Short book excerpts are opt-in. Sheets retains its separate tabular inbox.

Research received separates ready words, already saved results and issues. Import all ready words explicitly or review a selection. An incomplete meaning holds its word together so a linked rename or removal cannot be applied in isolation. Fix with ChatGPT copies a correction request for the affected words to use in the same conversation. The app never sends the request automatically. Invalid or truncated JSON may need a complete fresh copy. Exact applied replies are recognised using per-entry row hashes bound to the saved revision. The last matching pre-update undo snapshot also supports replay of older tables. Edited or unknown entries still require review.

Lingua checks duplicate English headwords after processing all returned meanings for a word together. Replacements can swap headwords or reuse one that another row removes. A conflict with an unchanged meaning still blocks that word. Review and Apply remain separate.

Google Sheets → Check results reads the inbox on demand. Send batch appends missing keys and reads them back. Only the Research inbox tab is used by the app. The curated Dictionary tab, its family formulas, study progress and private notes remain separate. No automatic uploads or deletions. Archive old inbox rows before reaching 5,000 rows. Direct access requires Google Play services, Sheets API enabled, Android OAuth registration for the installed package and signing certificate, and the user's consent to Google spreadsheet access. Access tokens stay in memory. Clipboard exchange works independently of registration. Test ResearchBatchTest and ResearchFileTest with org.json on the JVM classpath.

### Full research standard and additional fields

Research → Prepare batch → Full instructions shows the editorial standard plus the return format. Research focus adds emphasis without removing the core checks. The bundled text mirrors the editorial sections in Research prompt. Workbook selection and write instructions are replaced with rules for the submitted batch. Research → Prompt settings can preview a refresh from Google Sheets with read-only authorization, accept pasted editorial text or restore the built-in copy. Review before accepting. Changes apply to future batches and default file prompts. Previously customised file prompts remain editable.

The inbox keeps the original A–P columns. Q–AI hold etymology, literal meaning, distinctions, antonyms, regional information, two additional example sets, an origin source, equivalence, a breakdown and source grammar. A new Ready row needs the equivalent, part of speech, definition, reading and first example with reading, translation and direct source. Additional examples and origin must include their sources. Use a dash for missing fields. These checks validate structure only. Review the evidence before accepting changes. Older 16-column rows and earlier CSV and JSON files still import. Upgrade old inbox headings before sending a new batch. Saved → Usage and research shows details for accepted entries without expanding the word list.

### Research tab

Dictionary → Research uses the same search and filters as Saved. Choose marked or matching words, order, batch size and optional excerpts directly on the tab. Prepare batch opens the focus editor, word preview, ChatGPT and Google Sheets actions. Prompt settings, Paste results, Files and Google Sheets are accessible above the list. Files includes Review returned file and Undo last research import.

### Review research

Tap **Paste** beside ChatGPT reply to fill the results field from the clipboard. Lingua checks before replacing different text. Tap **Review** to inspect the results before applying any changes.

Paste results accepts the full ChatGPT message with introductory text, a timing label, code fences and trailing commentary. Lingua reads keyed rows with tabs, including the wide spaces some chat editors substitute for tabs. It never guesses columns from ordinary spaces. New replies use 36 columns. Older 35- and 16-column replies still work. A short saved reply with a fenced 35-column table can also be opened through Files → Review returned file to preview the text.

If ready rows repeat a sense, propose duplicate meanings within a word, disagree about word details or fail validation, tap Needs attention to compare saved and proposed meanings. That entire word stays unchanged. Select all includes only valid proposals. Paste corrected rows after applying the rest. Older keys for updated words will be skipped. Different words can legitimately share an English translation. The separate shared translations check is still available in Files. CSV and JSON file imports remain strict.

Paste results, the Sheets inbox and returned files share one review screen. Review returned file also accepts a plain UTF-8 tab-separated results table with its original 16 or 35 column header. It goes through the same row and revision checks as pasted results.

Multiple proposals open in List. Tap a row to read the full entry or use its checkbox to include it. Select all includes every valid proposal in the current review, including off-screen entries. Clear all deselects them. Neither action writes to the dictionary. Both views share one selection and the same Proposed and Saved tabs.

In One by one, use the arrows to move one word at a time or tap the position at the top to jump to a word. Proposed and Saved show the same fields in the same order. Expand examples, usage, word families, regional notes and sources as needed. A standalone HTTPS citation shows its host and opens only on tap.

Include word selects the complete proposal for that word, across all senses. The selection survives moving between words and tabs within the open review. Apply shows the selected count and is disabled when nothing is selected. Closing discards the review selection. Keep the original table to reopen it later. The dictionary snapshot check and Undo last research import still apply.

## Dictionary and research refinement

Saved groups visible entries by personal lexicon identity. Opening the headword shows numbered meanings, compact grammatical markers and the first example. Usage, Word family and Research expand independently when populated. Editing and deletion still operate on individual records. Additional reader contexts remain local and do not replace the original passage. Emphasis uses script matching and common English inflections. It cannot infer arbitrary paraphrases or disambiguate every Thai substring.

Research opens on a vocabulary overview. The default batch excludes completed and pending senses, with marked entries first. Copying rows or a prompt, opening Share, or successfully sending to Sheets records opaque revision keys locally. Opening Share cannot prove delivery. Use Research history to release a cancelled batch. History retains the last 100 events, starting with this version. Earlier exports and standalone file exports have no pending keys. Editing an entry can invalidate outstanding keys. All allows explicit reselection.

Applying reviewed results records completed meanings. Legacy multi-sense entries with a received status use populated detail as evidence. The old status key remains compatible. Part of speech may differ by sense, while pronunciation and other shared fields must agree. The optional sense qualifier travels separately in research files and column AJ of the inbox. A dash keeps the previous value. REMOVE proposes clearing it, subject to approval. Older 35-column inboxes need a final Sense qualifier heading before sending new rows. The reader groups examples under In this passage and keeps editing and translation shortcuts in the options menu. Saved speakers play the original word. Returned changes still require approval and the last research import can be undone.

## Research results

Pasted batches, Sheets and research files share a results screen. Counts reflect approved writes. A new sense of an existing word counts as an update. Pending meanings, unchanged words, unselected proposals and issues are separate. View in Saved shows just the applied words. All saved restores the usual filters.

A duplicate meaning can be corrected and submitted for review again without resubmitting the successful words. Each approval replaces the previous import undo point. A stale key never creates a word. Only a research CSV or JSON row explicitly marked NEW in the entry field, with a blank revision and S1, can propose a new word. The language pair and spelling must be distinct from existing entries. Review and approval are still required.

## Saved words and research progress

Saved and Research count the same distinct headwords using spelling and language pair. The overview covers the whole dictionary even when Saved has filters. Expand any populated status to inspect its words. Awaiting results takes priority when any meaning has an active request. Otherwise a word is fully researched if every meaning is complete, partly researched if only some are complete, and not researched if none are complete. The progress bar tracks fully researched words.

Batch preparation still selects individual meanings within each matching entry. The unfinished filter can therefore include the outstanding meanings of a partly researched word. The history icon opens batch history. Research prompt and Exports and checks are on the overview. Updating a prompt still requires preview and confirmation.

### ChatGPT research levels

Every prepared batch opens on Standard. Quick asks for the equivalent, part of speech, definition and reading. Standard adds usage, a contrast with near synonyms, an optional sense qualifier, a comparison of how the two languages express the idea and three distinct sourced examples per meaning with readings and translations. Deep uses the full editorial instructions. For later enrichment, open the saved entry’s research action or select Researched in the batch picker, then choose Deep. Focus presets can switch to a level that supports the requested fields.

Standard checks all three original sentences, readings, translations and HTTPS links before accepting a meaning. Text matching cannot establish authenticity or sense alignment. Check the linked passages during review. The optional How the idea is expressed section uses the existing breakdown field (AH in full replies), with source wording, English wording and contrast separated by ~. Earlier sentence notes remain stored separately from the display of three-part comparisons.

Older Quick and Standard tables use 10 and 28 columns. Earlier 16- and 19-column Standard replies remain readable. Legacy Deep uses 36. Keep the supplied Q, T (formerly S) or D keys intact. They identify the same revision and sense as the original L keys used for pending batches, legacy replies and Google Sheets. The Sheets format remains unchanged. Research status tracks completion per sense, not depth. Deep preserves established meanings and populated details, keeping examples with their sources. Review proposals before applying. A scheduled pass should propose only supported missing information, flag conflicting evidence separately and leave the dictionary untouched until approval.

ChatGPT prompts omit saved equivalents and sense qualifiers by default. Enable Include saved translations per batch to provide those hints. Book excerpts remain independently optional. Local previews and Sheets keep their original values. Indistinguishable senses should return Pending. Usage, family and research notes are segmented for display without rewriting stored content.
All three levels can supply a brief, evidence-backed sense qualifier. Lingua supplies the brackets. Nine-column Quick replies remain readable.

ChatGPT owns the editorial decision. Ready supplies a verified translation, Replace corrects a sense and Remove retires an erroneous extra sense alongside a valid result for the same entry. Lingua checks exact English headword presence in Standard and Deep examples. A lexical match cannot verify semantic correspondence. Apply commits the reviewed batch with undo support.

### Thai headword readings and waiting batches

Saved entries, flashcards and research review use learner spellings for recognised Thai transcriptions. For example /jâːk/ displays as yâak. Accents show tones (a mid, à low, â falling, á high, ǎ rising). Long vowels use doubled letters. These are reading aids and cannot correct an inaccurate source. Explicit manual readings take priority. Original pronunciation data remains in the editor and exports, with converted transcriptions also available under Research in the full entry. Saved search accepts the visible reading with or without accents.

Expand Awaiting results in Research to clear the entire list after confirmation. This closes outstanding batches in local history, preserving dictionary content, previous research and batch records. A subsequent batch can include the same words again. Late replies still undergo the usual identity and revision checks.

All three example pronunciation lines use the same learner spelling in saved entries and research review. This applies to existing examples without reimporting. The original sentence, translation, source and stored transcription are unchanged.

### Forms, contrasts and visual references

In a Thai entry, use More options to show or hide romanisation across examples. Headword pronunciation stays visible. The first example has no numbered heading. Existing component analysis remains stored for compatibility.

Standard and Deep ask for attested forms appropriate to the language, three close synonyms where supported, a conventional negative and a separate lexical opposite where these exist. Each relation uses six tilde-separated parts (role, original, reading, English equivalent, distinction, HTTPS source) and double bars between records. Lingua checks structure and source addresses. Inspect the citations to assess the evidence. Older free-text entries still display. Deep can add missing relations to the same sense while retaining existing ones.

Use More options → Visual reference on a saved meaning. Choose an image, take a photo, paste an image or search Wikimedia Commons. Search starts with the original headword in its own language. You can edit it before tapping Search. Only an explicit search sends the search terms. Preview the full image or centre square before saving. Choose Add picture for another image. Use the arrows to browse, choose a main image for the entry and flashcards, or remove only the displayed image. Change the default expansion in the Visual reference menu. Saved pictures and credits stay local by default. Only a full library backup with “Include dictionary pictures and credits” checked includes them. Vocabulary exports, research and sync exclude them. Renaming the word or meaning disconnects its picture to prevent showing it on a different sense.

Free practice supports word first, meaning first, picture first, word with picture and listen first. The final three styles include only pictured meanings in the filtered set. Scheduled reviews keep their existing grading and show an available picture with the answer.

### Google Images

In Visual reference, Find on Google Images sends the original headword to Google and opens the results in Lingua. Tap a photo to preview it. Lingua looks for a larger version and can contact the image host directly. If only the thumbnail is available, the preview may be small. Check the pixel dimensions before saving. The square crop updates the size. Close the preview to keep looking. If the results stay empty, use the retry arrow or switch to Browser. Only Save picture adds a local copy to the chosen meaning.

If direct selection is unavailable, tap Browser. The editable query starts with the original headword. Open Google Images sends that query to the browser. Hold a result and choose Share image → Lingua to preview and crop it before saving. Only the open Google Images sheet accepts the shared picture. If the browser supports copying images, you can also close the tab and tap Paste copied picture. The clipboard is read only on request. A copied link will not work. If a browser offers only downloads, use Choose a downloaded picture. Google Images uses the browser’s privacy settings and may keep search history. A copied picture does not supply reliable author or licence information. Commons remains available with attribution.

## Five-word Google Sheets pilot

Open **Dictionary sync** from Research or Settings. Preview five distinct Thai to English entries, then choose **Create test sheet**. This creates a separate workbook in the selected Google account with file-specific access. It never reuses the Research inbox link. The phone remains authoritative for translations. Enable Accept usage notes from Sheets to receive nonblank plain text in column D when reopening Lingua or syncing. Undo last note import restores the previous notes while those entries remain unchanged.

Each meaning has a row. Columns A–D are Thai, Romanization, English and Usage notes. Column D contains the sense's usage guidance. The sheet also includes definition, grammar, first example with reading, translation and source, family, literal meaning, distinctions, antonyms, etymology, region and research status. Private notes, reading context, media and study history are excluded. Family shading alternates at creation based on shared headwords and explicit Thai references in saved family data. It does not infer relationships from English translations. Sorting can change the visual grouping.

Automatic sync checks for local changes while Lingua is open and on reopening. Sync now also checks an unchanged sheet. Keep the hidden identifiers with their rows when sorting. Unsupported or conflicting edits detected on the sheet, missing rows or changed family and sense counts stop writes. Avoid simultaneous edits during a sync as Sheets reads and writes are separate. If creation times out check Drive before trying again. Disconnecting leaves the workbook in Drive.

Before expanding, verify creation, repeat sync, sorting, conflicting edits and offline recovery on the Honor with disposable data. Two-way sync and whole-dictionary rollout require a successful pilot. Later ChatGPT Plus jobs are planned for marked-word research every 12 hours, dictionary audits every 84 hours and editorial review on the 1st and 15th of each month. These are not enabled by the pilot.

## Expanded Thai dictionary sync (0.1.64)

The expanded preview reuses the five selected IDs in a separate spreadsheet. After verification, Sync whole Thai dictionary creates a new workbook for the current Thai to English entries. The previous sheets remain in Drive. Only the current link syncs. Column C is the English equivalent, with role and qualifier in separate columns. Columns A–AG include the research fields and completion status. AH–AI are internal keys. Keep whole rows together when sorting.

Automatic checks run after local edits, when reopening and every minute while Lingua is open. Offline changes retry on the next check. Changes to Thai, English, role and qualifier need review via Sync now. Other supported edits can import automatically. Keep word-level values consistent across meanings. Empty replacements, formulas, protected manual readings, conflicting changes and structural changes can pause sync. Undo is limited to the last imported fields while the projection still matches. The full dictionary automatically appends newly saved Thai–English words to the same sheet after a short delay or on reopening. Each meaning gets a row. The five-word preview stays fixed. Existing rows retain their identifiers and order. If an upload loses its response, the next check verifies the new rows before retrying. New senses append automatically. Retired extra senses leave a blank row with hidden identifiers for reuse after verification. Full sync saves retired rows in Lingua archive in the same workbook and reads them back before clearing visible fields. Removed words retain their slots. A re-added word gets a new key. Empty dictionaries cannot clear the sheet. This is not a backup. Limit 500 entries and 1,500 senses.

In Ready to research, Include saved translations starts off. Check against my dictionary starts on with a linked full sheet and remembers the choice. It includes the private link in the copied or shared prompt for a read-only comparison after independent research. This can reveal previously withheld meanings to an assistant with access. Turn both off for blind research. No permissions change.

## Exploring vocabulary

Open a saved dictionary entry and choose **In your books**. Lingua checks local source text in the same language using reader boundaries, including Thai corrections. Matches are exact and case-sensitive. Each occurrence has its own highlight and reader destination. Expand a book for five results at a time. The speaker reads the excerpt. Existing translations appear for matching language pairs and belong to the paragraph. Searching does not request a new translation. Opening a result changes the current reading position.

**Vocabulary connections** groups research by family, similar words and opposites. Open a saved word with its arrow, or use the plus button to review an unsaved form before saving. Direct links preserve the research sense, pronunciation, usage distinction and source. Links from other saved words require an explicit matching form in the same language pair. Older unstructured notes remain readable. Shared English translations alone never establish a link. Back returns to the previous entry. Revisiting an open entry unwinds the intervening sheets.

Device checks include a repeated word, long and short paragraphs, a missing match, passage speech, back navigation, opening an exact occurrence in the reader, an unsaved related form and a saved reverse link.

JSON imports accept an English language name and its corresponding bare code interchangeably. Regional tags must still match exactly. Up to two independently sourced, distinct opposites can share a type when a negated form is unavailable.

## Direct research delivery

Ready to research has three independent controls. The starting translations and direct delivery are off for each new batch. Dictionary comparison starts on with a linked full sheet and remembers the choice. The information buttons describe the private link and the scope of the request. Direct delivery authorizes only the current batch in Research results, even if comparison is off. ChatGPT needs existing Drive editing access. The fallback is a JSON reply.

Lingua checks the batch identifier, submitted sense keys and level before showing a complete return in Research and history. It checks after edits, on reopening and every minute in the foreground with automatic sync and receiving enabled. A manual sync also receives results. Each row in Research results contains the batch, original headword and one JSON document with that word. Use one row per word and stay within the first 5,000 result rows and the existing bounded Sheets download. The last 100 history events are retained. Keep a copy of research if clearing the waiting list. The sheet retains delivered batches.

Review and import to commit changes, including changes to existing translations. A reciprocal correction requires an exact saved Thai headword and English meaning with supporting evidence. No related headword is created automatically. Dictionary and Lingua archive have three extra columns AH–AJ for related entries, usage distinctions and research notes. The hidden family and sense keys now occupy AK–AL. Sort complete rows only.

## Personal dictionaries by language

The language pair above the Dictionary tabs selects one personal dictionary. Opening a book follows the book’s original and translation languages. Choose languages to add a pair, or use the Sinhala and Pāli shortcuts. A new book starts with the active pair. Imported language metadata takes precedence. For unlabelled files, Lingua can suggest Thai or Sinhala from the first chapter. Select Pāli explicitly for unlabelled Pāli in any script and check the languages before saving.

Words remain in the original local store. Switching dictionaries leaves IDs, notes, contexts, study history and pictures in place. Personal, flashcards, filters, research batches, collection names and ordinary exports use the selected pair. A full backup still covers all languages. Undo checks the whole vocabulary snapshot and will refuse to overwrite intervening edits, including edits to another dictionary.

Thai → English retains the existing sync link and saved editorial standard. Other pairs start offline. To link a separate spreadsheet, save a word first and open Research → Dictionary sync. Sync checks the active pair after edits, when selected and every minute while open. Reopening a pair catches up its changes. Language-specific prompts retain the shared evidence and three-example rules. Tones and spacing tools are shown for Thai. Speech depends on installed language support.

### Selected phrases and reading checks

Select up to 300 characters in a book and choose **Save to dictionary**. A new selection opens the vocabulary editor with its original paragraph and selection offset. An exact saved match opens the existing entry. Long-press text in the entry for Copy or Look up. Interactive controls and source links keep their tap actions.

Entry type is editable. New selections use punctuation, spacing and reader segmentation as hints. Choose Compound or Idiom manually where appropriate. Older entries use a spelling-based default until edited. The local entry type filter is shared by the dictionary, practice and research. This does not add a Sheets column or create new entries from research.

For Thai, **Check pronunciations** lists saved readings that fail basic format checks. Manual tone overrides remain first. Invalid readings use a local display fallback without bulk-changing saved data. New malformed readings are rejected during research validation or treated as a conflicting edit during sheet sync. The checks do not establish pronunciation accuracy. Example emphasis matches syllable boundaries and tone marks with limited spelling variants. Ambiguous or unmatched readings may have no emphasis.

### Independent expressions in research

The chat contract accepts a separate word object with `phraseOf`, `entryType` (Compound, Expression or Idiom), the original language pair and the supplied base key on every meaning. Use Ready then Add, with three complete sourced examples per meaning. New entries get their own IDs, study records, dictionary rows and ordinary sync path. The base and its expressions can be selected separately. A repeat paste after saving the base can still import the expression if the recorded revision matches. Duplicate saved spellings need a separate correction. The phrase link and type are local metadata, not additional spreadsheet columns.

An evidenced `expandBase:true` replacement may correct a single-sense fragment in place, retaining its identity and history. It must contain the original spelling. Manual tone overrides and multi-sense entries prevent this shortcut. Verify the source material and review the renamed entry before import. Compound matching uses complete reader boundaries. Manual Thai boundary corrections and disabling compound assistance take priority. A saved expression can also be opened directly from Personal dictionary.

The level information buttons give suggested batch sizes. Standard remains selected on opening. The Custom wheel uses the current matching pool, up to 5,000 words. Results from Sheets still require import approval. Corrected related meanings belong in the import, with the prior meaning and evidence, rather than only in notes. These changes don't retroactively research existing entries.

### Usage icons
Usage notes can begin with one or two controlled English labels, for example
`[Formal] [Religious] Used in a ceremony.` The same per-meaning text travels
through research JSON, backups and the existing Sheets Usage notes column.
Unlabelled notes and unfamiliar brackets stay readable. No category is inferred
from a source or from other meanings. Tap an icon for the explanation and
sense note. Edit labels under Usage and examples. The Usage filter matches
any sense and flashcards prefer the matching sense. This is an editorial
aid, not an automatic determination of register.

### Pronunciation repair
Thai research rejects single-character debris and search citation markers.
A verified incoming reading can replace a malformed legacy value during
enrichment. Valid readings remain protected. Sync checks new rows and changed
reading cells before writing, while still accepting corrections to legacy
rows. An empty manual reading field does not lock the word. A nonempty
override for the same headword remains protected. These checks detect
malformed data, not linguistic accuracy.

### Translation fidelity
Cloud translation and research prompts prioritise the original wording,
including agency, degree, register and ambiguity. Thai guidance includes
particles and implied subjects. Offline models and cached results are unchanged.

Quick, Standard and Deep research prefer a natural expression retaining
the source image when the examples support it. A brief paraphrase can
clarify the image in brackets. When the image would mislead, explain it
in the comparison and keep the idiomatic equivalent as the heading.
Existing saved entries are not automatically retranslated.

### Grammatical uses and independent expressions
A sense may start its Grammar field with `[Function: Permission]` followed
by an explanation. Edit it via Grammatical use in Usage and examples.
These senses retain their individual research, examples and sheet rows.
The personal list shows lexical meanings plus a count. Expand Grammatical
uses in the entry for the other meanings. Purely grammatical entries keep
all senses visible. Expressions remain independent records. Research reports
group saved changes, excluding skipped proposals. A prompt can request
comprehensive coverage but cannot establish that every expression was found.

## Research receipts and reader meanings

- View results groups issues by spelling, with distinct details and individual repairs retained. Clear results closes the selected Sheets delivery locally and removes its cached reply after confirmation. It leaves other batches, the sheet, saved words and undo history alone.
- Awaiting results has separate Clear awaiting results and Recopy prompt actions. Prompts copied or shared from Ready to research are kept in private app storage for the lifetime of their history records (up to 100 events per profile). When several are active, select the batch by time. Recopy includes the full original text, including instructions and any sharing permissions. Partly completed batches require confirmation. Recopy does not create a batch or send anything.
- For older events or row exports without a prompt, the user can explicitly rebuild a prompt for remaining keys with current instructions, without book passages, saved translations or Sheets access. Standard is used when the level is missing.
- In a book, multiple personal meanings appear as individually expandable rows. Overlap with an available English translation can move a sense higher. Ties retain the stored order with the preferred meaning first. The ranking is a hint and leaves stored preferences unchanged. Other dictionaries remain accessible separately.

## Study and alphabet lessons

The tabs are Personal, Research and Study. Lookup remains in Dictionary tools, the empty vocabulary view and text selection. Study opens Flashcards with existing practice filters or Alphabet for Thai, Sinhala and Pāli. Letter progress uses the existing review scheduler with separate local keys per source language, Pāli writing system, lesson and form. No dictionary records are created. Review contains previously rated forms whose due time has passed. Learn introduces up to five new forms plus up to two due ones. Charts include uncommon spellings. The dot means a nonzero review interval. The reading exercise checks character coverage, not comprehension, and samples a bounded amount of local text. Reading examples depend on Android segmentation.

Listen uses the installed speech engine and the selected voice. A missing voice requires installation in Android settings. Pāli playback uses an explicitly labelled Sinhala approximation. Names, transliterations and silent signs are learning aids. The animated Thai tone contours are teaching diagrams tied to speech start and end, not acoustic measurements. Device testing cannot certify pronunciation. Early Android fonts may lack historical numeral glyphs.

Writing system references for maintenance: [Thai](https://r12a.github.io/scripts/thai/th), [Sinhala](https://r12a.github.io/scripts/sinh/si), [Pāli Romanization Table](https://www.loc.gov/catdir/cpso/romanization/pali.pdf).

### Starting or resuming Alphabet

The first action shows a short lesson, a due review or the next unanswered form from the last short set. After a set, due reviews come first, followed by new forms in curriculum order. Listen and choose opens listening exercises. More practice includes recognition exercises. The chart remembers its scroll position while inspecting individual letters.

Learn all includes every lesson in a continuous run, including forms previously studied, with a separate bookmark per language and script. Changing letter order affects new sets. Progress is shared between short lessons and Learn all. Leaving before grading keeps the current form unanswered. Ratings retain the existing review intervals.

Thai consonant recall asks for the initial sound. The speaker models that sound in a syllable with a long vowel. Letter name opens the traditional name and its example separately. The sound cues are approximate guides for English speakers (see the [Thai script guide](https://www.expatden.com/wlt/downloads/Thai-script-guidebook-Veradej.pdf)). A consonant class question asks for a tone class instead.

### Study and language access

The recommendation uses the current dictionary and active practice filters. The daily review goal counts up to 20 distinct entries reviewed today or still due. Reviewing the same entry twice in one day counts once. A previously reviewed word can become due again. Only scheduled ratings change word review dates. In free practice, swipe either way to reveal. Once revealed, swipe left for Again or right for Got it. The buttons work without swiping. Scheduled ratings always need a tap. Again and Hard feed a separate, ungraded retry. Tap a picture to enlarge it. Listen first works without pictures.

Letter progress shows learned, practising and new forms for each lesson. A positive review interval counts as learned. Tracing and comparing shapes never grade a form. Open Trace on a revealed card or in the chart. Ink stays in memory until the pad closes. Handwriting offers replayable demonstrations for selected Thai and Sinhala shapes, including matching forms in Pāli. Other forms use the current script as a tracing guide. A stroke demonstration shows one handwriting model. The app does not score penmanship.

The centre lines in LetterGuides are drawn for Lingua. Teaching references include [DLI Thai SOLT I, Module 1 Lesson 1, pp. 4–6](https://www.yojik.eu/languages/DLI/Thai/Thai%20Txtbk%20M1-10/Thai%20Std%20Txtbk%20M1-10/Thai%20Std%20Txtbk%20M1/THAI%20M1L1_Stu_forpdf.pdf), [Thai stroke direction and head positions](https://www.phayan.com/blog/thai-stroke-order) and the writing exercises in [FSI Sinhala, Module 1, sections I–V](https://fsi-language-courses-media.nyc3.cdn.digitaloceanspaces.com/languages/Sinhala/Basic/Module%201/FSI%20-%20Sinhala%20Basic%20Course%20-%20Module%201%20-%20Student%20Text.pdf). Compare new guides against pen direction and lifting points before enabling animation.

Study uses four choices. Flashcards, Missing word and Match share the active personal dictionary and practice filters. The two short games sample up to about 500 senses, omit duplicate answer labels, and leave review dates untouched. Missing word requires a saved translated example containing a single exact occurrence. Matching is textual and cannot guarantee semantic uniqueness. Leaving a game ends its round.

After a set, Repeat lesson retains the order. Shuffle and repeat randomises that set. Practise missed letters starts a shorter round. These repetitions do not change review intervals. Learn all includes rare forms. Sinhala has a reading guide covering vowels, consonants and signs. Research distinguishes written and spoken usage. Coverage is not a linguistic accuracy assessment.

The image button during editing opens the picker after a successful save. In a saved entry it opens immediately. In real life opens an external YouGlish or YouTube search only on request. Video search is not transcript verification.

In Settings → Speech, choose a language and preview its installed voices. Availability depends on Android. The optional separate eSpeak NG Android engine supplies synthetic male and female styles where supported. Open that engine once after installation to initialise its data. No system-wide engine change is needed. Native voice gender is only labelled if identified by name. Sinhala requires a compatible engine. Pāli playback remains approximate.

### Study and pronunciation

Study shows flashcards, missing-word practice and matching for the selected dictionary. Thai, Sinhala and Pāli include script lessons. Other languages get listening practice using the selected speech engine. In Alphabet, More practice offers an unscored lesson. Repeating or shuffling it leaves the scheduled lesson and its scores intact.

Voice names come from the installed engine. Preview a numbered voice before labelling it with the pencil. Labels are local to that voice, language and engine. Available voices depend on installed speech data. A label does not change the sound.

Gemini word lookups use one structured answer for translation, explanation and definitions across language pairs. The translation speed check uses a fixed sample for the selected language, independent of private reading material.

Sheet edits to other fields of an unchanged word and meaning can now merge with phone edits. Simultaneous changes to the same field or an incompatible meaning still pause sync. A cleared optional field requires manual review, as do changes to words and meanings. Do not edit the two ID columns. Use the research import for new entries. Sync now shows conflict details in a sheet.

Linked words can also receive additional senses from Sheets. Use the existing family and word ID with the next consecutive sense number. Sorting is supported. Repeated English glosses require a distinguishing qualifier, which is included in the local key and kept separate in Sheets. Missing meanings within one word, orphaned senses, invalid fields and missing linked rows still stop the import.

The Sheets review groups by headword, shows prior and incoming meanings and reveals changed fields when the heading is tapped. Apply all changes commits the complete verified batch.

When new linked IDs arrive from both sides, validate and review the new sheet slots first. External batches can leave gaps between new word IDs. Lingua reserves these unused numbers without creating entries or changing sheet rows. Retired slots stay reserved, and the 1,000-slot bound applies (W0 to W999, with up to 1,500 meaning rows). Unsent local words retain their identities and receive fresh slots on the next pass. Adding entirely new words replaces the last spreadsheet undo point. Individual words can be removed separately.
The active dictionary and research screens rebuild their status index on receipt and undo, without waiting for a tab switch.

Every research level asks for concise, evidence-based qualifiers beside shared translations before delivery. Research and Sheets review identify another headword with the same translation when either qualifier is missing or both match. This comparison ignores case and common hyphenation differences within the same language pair. It never invents a distinction, rewrites a saved meaning or prevents genuine synonyms from being saved. The prompt can compare unsupplied entries only when dictionary access is enabled and available.

Sheets can supply a different pronunciation for an additional meaning. Lingua keeps that reading with the sense, displays it alongside the meaning, and preserves it on sync without replacing the primary reading. A missing reading inherits the headword pronunciation. Pronunciation validation and the shared family and headword checks still apply.

### Guided batches and repeated translations

Research → Create research batch opens Select. Choose 5, 10, 20 or Custom, then Continue. The order control also selects marked words. Prepare defaults to Standard. More options contains focus, instructions, preview, sharing and spreadsheet rows. Copying puts a private prompt on the clipboard. Opening ChatGPT never sends it automatically. Research history keeps the original action alongside the current state. A received reply still needs review. Applied keys are excluded from the waiting list even if other words are outstanding.

Dictionary sync handles approved edits to a repeated English translation and its qualifier together by Sense ID. The phone moves the associated details, preferred meaning and research membership together. A missing distinction that would merge two meanings, a conflicting simultaneous edit or an invalid row still requires attention. Importing a research reply and syncing the Dictionary tab remain separate operations.

## Personal dictionary · polish phase 6

Scroll down the Personal list to put search away. Scroll up or tap the search icon beside the language selection to bring it back. The active filters and list position stay in place when an entry opens. The arrows and horizontal swipes use the same filtered, grouped order and stop at either end. Long presses remain available for text selection. Entries opened from comparisons, related words and expressions return to the previous sheet.

The list shows the saved picture when available and a small status symbol beside pronunciation controls. Open an entry for the written research state. Partial and waiting states also have a short list caption. Pictures use bounded, local previews. Expanding Visual reference loads the full image.

Sense qualifiers travel with the exact saved meaning in previews, comparison links, review, study and reading. They are display text only. No label is inferred from similar spelling, and no two words are merged because their English translations overlap. No stored headwords, meanings or review dates are rewritten by browsing.

Run EntryTextTest and EntryNavigationTest. On a populated phone compare both “far away” entries and follow their links. Check the ends of a filtered list, vertical scrolling, text selection, voice, a picture, an entry without one and the return position. Verify that a new save gives confirmation.

### List photographs and entry navigation

In Personal, the headword, pronunciation and translation share one left edge. If a picture exists, its 64dp thumbnail sits on the right. Tap the thumbnail to see a larger local preview. Tap either image to close it. Tapping the text still opens the entry. The magnifying glass stops a scrolling list and focuses search as the field reappears.

The entry viewer prepares the two neighbouring pages while idle and loads closed sections on demand. New filters, dictionary or picture updates discard prepared content. Voice, copying and entry history remain available. Check EntryExtrasTest for secondary examples, grammatical notes and shared contexts. On a phone check consecutive arrow taps, changing direction, opening a detail section after paging, tapping both image sizes and typing immediately after tapping the search icon.

## Research and dictionary sync · polish phase 8

**Dictionary → Research** opens all dictionaries. Counts group records by headword within one source and target pair. A partly researched word counts once. Words in an open batch are shown separately from the remaining queue. A cached reply and a sync decision have separate counts. Only the active pair syncs, so other dictionaries show their last local status.

On first visit, Research shows the selected pair and up to two more in alphabetical order. **Reorder** reveals drag handles. Drop to save and choose **Done** to leave reorder mode. The handles also support accessibility actions and Ctrl + Up or Down on a keyboard. New pairs append to the saved order and start under **More dictionaries** if at least three pairs are already visible.

Long-press a visible dictionary to open its options. Choose **Hide in More dictionaries** to hide it. Hidden dictionaries still open normally and **Show again** restores their place. The main list can show any number of restored pairs. **ACTIVE** follows the actual language selector, even on a hidden row. Returning to the overview opens **More dictionaries** if the selected pair is there. Neither sync nor new research moves a dictionary. Order and visibility are local display preferences keyed by the existing source and target pair ID. Large lists under More dictionaries and in action pickers offer search by language or pair code. **Add dictionary** uses the normal language picker. It can open an empty dictionary without adding sample data.

Choose a pair to open its workspace. **All dictionaries** and system Back return to the dashboard. The clock and **Scheduled AI research**, **Create batch**, **Your words**, **Import results**, **Recent batches** and **Research tools** offer a pair chooser when necessary. The workspace keeps the pairing selector, history, tools and current filters. Use Your words for status groups, awaiting lists and selection, Import results for paste, file or the separate inbox, and Recent batches for review, recopy, reopen or clearing a wait. The picker still supports marked words, sorting, sizes, manual selection and optional excerpts. Preparation retains levels, focus, saved meanings, comparison and delivery. Review includes incomplete results and corrections. Shared translations, research standards, specialist prompts, export and available undo remain accessible.

The linked dictionary uses the **Dictionary** tab. A prompt with direct delivery enabled returns through **Research results** in that workbook. Sending or importing rows uses **Research inbox** in the separately chosen research workbook. The latter may be a different file. Lingua shows the end of each linked file ID and provides a way to open the file. Linking one never implicitly links the other.

### Research home

The main action prioritises dictionary decisions, then a received research reply, then the latest open batch. With no open work, it points to reading, creating a batch or the personal dictionary. Tap the sync line for connection details and manual sync. **Your words** counts grouped headwords and opens the status lists. **Import results** takes a pasted reply, a file or the research inbox. The three-dot menu keeps batch creation, prompts, shared translations, exports and any available research undo accessible while another batch is open.

All dictionary languages share the Thai valley, which follows the device’s local clock. It grows with the active language pair’s saved headword count, including words still awaiting research. Additional senses do not advance it. The final lotus beds fill in at 3,000 words. The valley’s daylight follows local time even though Lingua’s interface stays dark. On each return to the app, the active dictionary’s index provides the count for a background render, even from another tab. Entering Dictionary and each minute inside it warm the same cached scene, including from Study and Lookup. Research rechecks local time and can reuse the previous minute during rollover while the exact frame finishes. Large clock changes discard the old light. A matching sky gradient can appear briefly if the artwork is still rendering. The local cache holds recent scenes by word count within an 8 MiB budget. Ambient motion pauses when the window loses focus, with disabled system animations or in battery saver mode. Check motion, tab return and power use on physical devices.

### Returning to a batch

After copying a prompt, continue using Lingua or open ChatGPT. Send the prompt there. Copying does not start a remote job. Return to Research at any time, including after restarting Lingua. **View batch** shows the remaining words and research level. Open **Recent batches** to switch between them. **Clear this batch** asks for confirmation and releases only that batch. To clear the full queue use **Your words → Awaiting results**. Lingua uses the existing local history of up to 100 events and matches words by revision and sense. Completion, closing a batch or clearing the waiting list removes the corresponding shortcut.

- **Manual reply** ends with Import. Paste the complete reply from the matching batch, or recopy its prompt. If a reply belongs to a different batch, Lingua offers to review it separately.
- **Direct Google Sheets delivery** ends with Review. With Automatic sync and Receive changes enabled, the next successful check for the linked dictionary picks up the reply. A dot on Research indicates that a reply is available on this phone. Use **Review changes** under **Your research is ready**, or **View results** in Recent batches while another review is open. Open Delivery help for manual recovery if ChatGPT could not write the reply. Saving changes still requires confirmation.
- **Research inbox** opens the workbook selected when the rows were sent. Older batches without that information use the currently selected research workbook.

The research prompt asks for literal meanings only when supported by the language. Research imports ignore blank labels, punctuation and placeholder values in that field. Existing empty labels stay hidden and a blank reply leaves an earlier literal gloss intact.

### Timing

The existing Automatic sync and Receive changes choices are preserved. When automatic sync is enabled, opening Lingua, returning to the foreground, entering Dictionary from another tab or regaining a network connection requests a check for the active language pair. Local edits are grouped for about 1.5 seconds. Rapid visits share a running check or wait briefly. The next foreground check is scheduled a minute after completion. Android can delay callbacks. Checks stop when the activity stops. There is no closed-app dictionary polling service. A manual check can request Google sign-in. Automatic checks never launch a sign-in dialog.

Checked records a completed comparison. Last matched records verified agreement. Those times can differ when one word needs review. With receiving off, Lingua protects changed sheet rows and can still send independent phone changes. On a connection failure, the last saved review remains available. Populated rows with missing or duplicate sense IDs, a changed schema or invalid family IDs still require repair before addressing rows safely.

### Reviewing changes

Routine compatible edits, including research details, can travel while other meanings wait. Headwords, translations, qualifiers, parts of speech, additions, cleared fields and conflicts need a decision. Open Review changes from Research or Dictionary sync.

The overview groups meanings by their dictionary record and displayed word. Filter by new meanings, edits, removals or chosen decisions. Each page shows up to 15 meanings. Tick a meaning to use the Sheets version or tap the row to compare. **Select edits** includes new meanings and leaves removals alone. The choice count includes Later and Skip. The phone and Sheets counts include removals in their respective directions. A custom edit or a split can affect both copies.

The comparison opens the first changed field. Expand more fields individually or together. **Show full context** restores omitted text on both sides. Full entries show the shared fields available in the queue. Private phone notes are never added to the comparison. **Keep mine** sends your values to Sheets. **Edit** offers only the changed fields of an eligible meaning. **Later** leaves the item in review. **Skip** hides only that version of a new meaning. Linked decisions and dependent additions retain their existing constraints. The final review lists chosen meanings and flags removals before confirmation.

Closing the review saves choices locally and applies none of them. Confirmation compares the workbook, language pair and both versions again. A changed item needs a fresh decision. The app checks row order before sending and reads the results back after sending. A concurrent edit between requests or a lost response can still interrupt a transfer. It is not a transaction across Google Sheets and Android. An interrupted append is recognised on retry by its matching row and sense ID.

Receiving edits replaces the spreadsheet undo point. Use Dictionary sync to restore prior values while the dictionary still matches that snapshot. When a transfer adds whole words, remove them individually. Research import undo is separate. Shared translations groups comparable headwords for inspection and never merges entries.

### Reviewing research removals

A research reply with status Remove must explain the decision in Definition and include a verified surviving result. The comparison pairs the original meaning and qualifier with the explanation and any research notes. Both save paths ask for confirmation if the selection includes removals. Summaries preview up to ten reasons. Open a word for full evidence. Removal evidence stays in the proposal and does not become a surviving definition.

### Removing linked entries

- In Sheets, delete the row or clear all visible dictionary fields (A–AJ) together. The next check with Receive changes enabled lists each missing or cleared meaning under Review changes. A blank headword with other fields left in place still needs repair. Messages use the actual sheet row or the stable ID of a missing row. The Word family field accepts up to 12,000 plain-text characters, with the existing formula and overall row checks.
- For an authorised Sheets removal, preserve the original row in Lingua archive. Add a cell note on the archived Sense ID (AL) with one line beginning `Removal reason: ` followed by the reason, evidence and a direct HTTPS source when available. Identify any surviving headword, meaning and Sense ID. Keep the line under 1,000 characters and preserve other notes. Verify the archived row and note before clearing Dictionary. A note alone never triggers a removal.
- Review changes shows what disappeared and why. On a missing or cleared Sheets meaning, sync reads only the five archive columns needed to match the headword, translation, qualifier, Family ID and Sense ID. Missing, unavailable and ambiguous explanations are labelled. A change in the displayed reason invalidates the choice. The app checks the explanation again before transfer.
- Tap a removal to compare the surviving copy. Choose Remove from phone, Restore in Sheets or Later. Selecting edits leaves removals alone. When multiple eligible removals exist, the Removals filter offers **Select removals without conflicts**. It chooses only undecided Sheets removals with unchanged phone fields. Confirm removals shows the count and explains that the last meaning removes its entire entry, including private notes. Dismissing the review never applies the choices. Run another sync after resolving dependent edits.
- On the phone choose Delete entry from the saved entry menu. After confirmation, the next sync archives and verifies matching linked rows in Lingua archive, then clears their visible fields. IDs stay reserved. An edited spreadsheet copy or removal of the last linked word needs review. A restored copy from Sheets only includes shared fields.
- Removing one meaning keeps the surviving slot IDs. Sync tracks physical row positions separately so sorting and blank gaps do not move edits onto adjacent words. Decisions to remove from the phone also check the local entry version. Deletions received without new word additions retain a local undo snapshot until another incoming change replaces it. Undo is refused after intervening dictionary changes. Restored entries can be sent again at the next sync.

### Separating a compound during review

References and origin sources can differ by meaning. Legacy word-level citations are used when a meaning has no override. The review shows distinct headwords separately even if their original word ID is shared. A different spelling on the last secondary meaning can be approved as an independent entry when the first spelling remains unchanged. The review explains the split before confirmation. The new entry gets a fresh word number on the same physical sheet row and retains its family ID. Lingua records the ID change before sending so a retry can recognise an interrupted transfer.

If the target spelling already exists, intervening meanings would have to be renumbered, or additional secondary rows changed at once, the linked changes stay in review with an explanation. Lingua never silently merges these records. As with other whole-word additions, a split replaces the previous spreadsheet undo point.

## Origin and regional usage in Thai entries

Open a saved Thai entry and expand **Origin & regional usage**. This section appears once for the word when there is history, a source, regional evidence or a Central Thai equivalent. A source shared by all meanings appears with the history. A source attached to only one meaning carries that meaning's label. General references remain in Research and sources. The editor keeps the existing fields under More details.

The history is saved research prose. Preserve the original form, reading, meaning, route into Thai and uncertainty where known. Regional comparisons can describe another form used in a particular area. They do not establish where the headword came from. Empty fields remain empty. A source link allows the reader to check the claim. It does not certify the claim. No origin or regional classification is inferred from spelling.

## Scheduled AI research

Open the clock in **Dictionary → Research**, select **Scheduled AI research** in a workspace, or open Settings → Research & sync. Use Dictionary sync to check the existing linked workbook or create the pair’s private sheet. Finish the legacy five-word Thai test and link the full dictionary before scheduling. The app never creates an external task or changes sharing.

1. Preview and copy the one-entry read-only trial. Select the same private workbook in an external service with Sheets access. Check its permissions, fees and schedule support. Compare the returned pair, workbook ID, headword, Family ID, Sense ID and evidence with the actual sheet. Confirm that check on the phone.
2. Choose the maximum senses per run, interval and level. Not researched always comes first. Only opt into polishing if you want researched rows revisited when the entire queue is empty. Approve any external writes separately.
3. Read the full instructions before copying. The prompt contains the private sheet link and current editorial standard. Check any custom rules for sensitive text. The app inserts no book excerpts or credentials. The task reads applicable numbered Research prompt sections when present. It must skip ambiguous or concurrently edited rows.
4. Paste the instructions and set the interval in the external service. Check the first real result. Confirmation in SerenReader is a local note. Updating the draft, disconnecting, clearing confirmation or closing the app cannot cancel or modify an external task. Manage permissions and scheduling in that service.

The recurring prompt authorizes the eligible synced senses at copy time. Stable physical Sense IDs are paired with revision-specific import keys. Rows under review, unsynced edits and outstanding batch keys are excluded. Sync and refresh the prompt after additions, edits, approvals that change revisions or editorial changes. The app cannot grant a pasted prompt future access to arbitrary entries.

- **Manual import** defaults to read-only. Paste the complete keyed reply in Import results.
- **Research results** allows append-only delivery in the linked workbook. Each listed sense has a one-use batch ID. Collect old replies before replacing the instructions. With Receive changes on, Sync now or automatic sync checks up to ten matching replies per pass. Actual returns enter the existing review flow. Invalid, duplicated or stale deliveries cannot silently replace meanings. Recover through the original JSON or refresh the task after resolving conflicting changes.
- **Dictionary** permits filling only the listed empty supporting fields. Quick has a narrower definition and grammar scope. Existing content, identifiers, translations, research flags and removals stay protected. Routine details can sync automatically with Receive changes. Review remaining keyed proposals manually. Prompt instructions do not enforce access control in a third-party service. Keep permissions as narrow as possible.

## Sinhala research and evidence by meaning

Choose the dictionary language pair before preparing a new batch. The preview, copied prompt, rebuilt batch and repair instructions follow that pair. Previously sent prompts remain historical snapshots. Sinhala uses a shared editorial standard plus a Sinhala section on form, pronunciation, grammar, spoken and written usage, and evidence. The selected target controls learner explanations. Custom instructions remain scoped to their pair. Quick focuses on the essential fields. Standard and Deep investigate both history and regional usage, and ask for three sourced examples per meaning. Deep also examines literal composition and equivalence.

**Spoken & written Sinhala** appears when a meaning has a supported classification. Conversational, literary or formal usage labels alone never create this section. The optional JSON object on a meaning is named `sinhala`. It takes `variety` (spoken, written or both), `note` and `source`. For spoken or written, include `counterpart`, `reading`, `contrast` and `counterpartSource` together when independently evidenced. The comparison travels as the last line of Usage notes in the existing workbook and file formats. The file prompt describes its order. Keep the direct HTTPS citations. The app checks structure and link syntax. Review the source passages before approving a linguistic claim. Existing notes remain available and unclassified until researched.

Word-level origin and region details remain defaults. An individual meaning can now override Etymology, Region, Regional usage and the standard equivalent, just as it could override citations. Explicit empty overrides are meaningful. Conflicting sibling histories still come to review together. Check the entries before choosing Use Sheets, then confirm the choices. Each history stays with its own Sense ID. An older warning about conflicting histories can be reviewed again without blanking cells. Headword conflicts, identity checks and manual reading protections still apply.

## Pāli form and passage

Select Pāli as the source before starting a new research batch. The built-in standard, optional focus, repair instructions and rebuilt prompts follow that language pair. Custom instructions stay with their original pair. Previously sent prompts are historical snapshots. The existing offline Digital Pāḷi Dictionary and the selected research service remain separate.

- Quick asks for a compact grammatical explanation. Standard and Deep ask for three independently sourced examples for each meaning. They ask for a cited analysis of the first passage when it can be supported. Deep also checks variants, parallels, chronology and later interpretations.
- The saved spelling stays at the top. The meaning shows the dictionary form and grammatical reading when supplied. Expand **Pāli form & passage** for the role in the clause, the text layer, the work and location, and links to the evidence. The card shows supported root, compound, sandhi, alternative analyses and commentary individually. An identical Roman reading can be hidden without changing stored text.
- Existing entries keep their data. To get a sourced analysis, select the word for Standard or Deep research and review the result. The app does not infer a case from the last letters. A dictionary form already saved on an older entry may appear on the preferred meaning without a passage analysis.
- For structured replies each meaning can have a 'pali' object with 'lemma', 'parse', 'role', 'layer', 'reference' and 'source'. Its passage URL must match example one. Use 'canon', 'commentary', 'subcommentary', 'later' or 'modern' for the layer. Optional 'root', 'compound', 'sandhi', 'alternative' and 'commentary' objects each hold a 'note' and a direct HTTPS 'source'. Unsupported fields can be omitted. The app checks structure and URLs. Readers should verify the analysis against the linked edition before approval.
- File and Dictionary sync keep the existing columns. In Usage notes, keep ordinary prose first, then a new line containing `Pāli · lemma | parse | role | layer | reference | source`. Optional lines use `Root · note | source` and the corresponding capitalised English labels. Keep this cell within 4,000 characters. The app keeps an established analysis during enrichment and fills missing optional notes only for a matching parse and passage. A proposed replacement requires review.

### Sinhala and Pāli research checks

Standard and Deep ask how to recognise the same sense in three different settings, which constructions carry it and what a close alternative would change. The first example sits with the meaning. Open **Spoken & written Sinhala** or **Pāli form & passage** immediately below it. **Usage and examples** holds the other two, the reusable grammar and practical notes. The comparison, word family, contrasts and history appear when supplied. Quick remains compact. Existing entries and previously sent prompts stay as they were.

- Keep a Pāli analysis with its first quotation and direct source. If the saved example differs, research that quotation or review a complete replacement using Replace. Enrichment preserves an established analysis and keeps extra notes from a different passage out of it.
- Sinhala example checks require the full orthographic form. Choose a clear occurrence if a particle is written together with the headword. A compatible spoken or written comparison can gain a missing counterpart without overwriting the original note. Keep structured evidence last in the usage cell.
- Use **Check pronunciations** to locate suspect saved readings. Short readings such as Pāli na are valid. The app can catch placeholders and links but cannot verify pronunciation by ear.
- For new regional claims, put the explanation and its final direct HTTPS source together in Regional usage. If evidence is inconclusive, omit the regional fields and explain the limitation in research notes. Unchanged legacy notes can still receive unrelated edits.
- Review source context before approving. Form and link checks cannot establish that a passage supports a translation or a regional claim.

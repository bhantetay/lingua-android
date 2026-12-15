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

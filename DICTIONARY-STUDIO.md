# Dictionary & AI Studio

Cumulative update based on Design Standard 1.0. The package ID, CI versioning, signing configuration and existing GitHub workflow are unchanged.

## Dictionary
- Tap a word, or use Phrase to select/copy and paste a longer expression from the paragraph.
- Meaning, Grammar and Examples tabs; additional actions under the ellipsis: Definitions, Pronunciation, Initial form, Synonyms, Etymology, Thai tones & particles, Buddhist terminology and custom actions.
- Each action is requested explicitly. Results are cached by provider, model, languages, selected text, context and action instructions. Refresh makes a new request. Results are AI-generated, not verified dictionary entries.
- Select newline-separated meanings to keep, then edit word, meaning(s), pronunciation, dictionary form, classification, notes, context and learned state. Existing entries are retained and editable.
- Switch the provider in the word sheet for one lookup without changing the default. The Android speech engine is still used for listening.

## AI profiles
Settings > Translation > Provider profiles: configure OpenAI, Gemini, Claude or DeepSeek, with a user-supplied key and model ID. Keys are encrypted via Android Keystore. Existing task-specific settings remain usable until a shared profile is selected; a legacy profile can seed the shared profile. Paragraph and word tasks can use separate model overrides. A shared profile edit affects tasks using its key. Custom actions can be created, edited or deleted (up to 30). Prompts automatically receive the selected text and nearby context. The API adapters now bound response size and request an output token limit; Claude uses the documented 2023-06-01 header.

## Offline preparation
Reader ellipsis or library book menu > Prepare offline > whole book or chapter. Choose a maximum number of new requests (0–500 per batch, default 25). Existing manual/prepared results are skipped; matching cached AI translations are copied without a new request. New results are stored atomically in app-private files independent of the temporary AI cache and can be read with no network or API key. Cancel stops after the current request. On failure the completed results remain; rerun to resume. A request limit is not a monetary spending cap; provider charges vary. The app must stay open during preparation; there is no persistent background worker or offline AI model. A request already sent may be billed. Changing the original text changes the contextual cache key. Prepared files are not removed by clearing the temporary cache.

## Reading controls
Contents shows the chapter starting page and current page marker; restart resets reading position without removing saved material. Imported books support title, author and chapter-name edits, and paragraph/manual translation editing on the current page. The built-in sample remains immutable. Chapter navigation is page-based. Phrase lookup uses a selectable passage and paste/type input, not direct drag selection inside the interactive reader. Multiword saved entries do not yet receive automatic phrase highlighting.

## Validation
JDK compiler parse phase accepted all seven Java files. Existing 1,600 alignment regression tests passed. XML and ZIP checks performed separately. Android SDK compilation, device rendering, network provider calls and offline preparation have not been tested here. Install over the existing signed app; do not uninstall it. Test old vocab migration, profile switching, all lookup actions, custom prompts, saved-word editing, offline batch cancellation/resume, airplane-mode reading, book metadata/paragraph edits, and narrow-screen/large-font layout before relying on the update.

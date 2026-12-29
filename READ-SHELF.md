# Read shelf and neutral reader palette

Cumulative update based on Native Foundation. The earlier 1508.mp4 reference was inspected: the Smart Book library uses cover-led rows with title and supporting metadata. The Read destination now uses this organizational pattern, not the exact visual styling.

## First book

An empty Library or Read screen offers **Add your first book**. This opens the same import, paste, create, free books and draft choices as the Library add button. An empty folder and a search with no matches still have their own actions.

The former built-in story is no longer inserted at startup. Books are loaded from their own files regardless of title. Upgrading leaves any words, corrections, cover preferences and reading history from that story alone. A missing last book returns to Library instead of opening another title. Read and the book preview can use the most recently opened remaining book. Deleting the last title returns to the first-book prompt.

## Changes
- The Read navigation tab opens a dedicated searchable shelf (internal screen 8). It does not invoke the reader, change reading progress or schedule AI translation. The selected navigation tab is Read. The Library retains its management/import controls and explicit book opening.
- Back from a book returns to Read. The selected reading section, search and library filters survive activity recreation.
- One-time palette migration checks both light and dark modes. Forest becomes Classic. Existing green/green-grey overrides (including custom green colours) are cleared across all seven reader colour roles; non-green overrides, fonts, spacing, books, vocabulary, and wallpaper files/preferences are retained. A custom image itself may still be green. Custom colour entry remains possible after migration. The old green theme is removed from available presets; older Forest values defensively resolve to Classic colours.
- Default learned-word colour uses slate blue; colour swatches use ivory/graphite, blue and amber. Reader lookup and speech selection use the existing blue highlight default. The original Android AppTheme's green accent and selection default are replaced. Highlight changes invalidate existing reader spans. Live appearance status/navigation bars use the same neutral chrome palette as on opening.

## Checks
- 31 JVM palette migration cases (old greens removed, neutral/blue/paper/amber colours preserved).
- All 12 JVM test suites pass, including prior dictionary, pronunciation, segmentation, backup, review and reader regressions.
- Java syntax and XML parsing pass.
- Native Android compilation, asset fetching and actual device rendering/navigation are not verified locally. Test light/dark, pre-existing Forest preferences, selection and playback highlights, Read tab, two different book positions, system back, toolbar back, rotation and search. A deliberate non-green custom palette or custom image is retained. No change to signing, package identity or persisted book schema.

## Shelf presentation

Library uses a cover grid or list, with folders, language, author and reading status filters. A book can be marked finished in its menu. Restart clears that flag. Page progress and visited paragraphs are separate measures. Books without artwork use local landscapes.

Read offers a current book, listening and progress, then recent books, bookmarks and the latest 20 words linked to books. It prefers an unfinished book when the last one is marked finished. The search button includes unread and finished titles.

Bookmark here stores an independent paragraph link. Select original text and choose Save highlight to mark a passage. Highlights use original offsets across spacing modes. In Read → Bookmarks, tapping a passage returns to its paragraph. Edited paragraphs with a changed text hash are labelled and cannot open a stale range. These markers and finished flags are local preferences.

Check narrow screens, enlarged type, imported artwork, short and long Thai titles, switching list/grid, returning from bookmarks, and both themes on device.

## Book covers

Open a book’s menu in Library and choose Add cover or Change cover. The same picker is in Book options while reading a personal book and in the new book form. Edit the proposed title and author before searching Google Images, or use Commons, an image file, the camera or a copied picture. Search is explicit. A picture tap opens a preview and only Use cover commits the choice.

Fit keeps the entire picture. Fill centres it and trims the edges. The portrait JPEG is stored offline and uses the existing book backup file format. Original artwork is retained for restoration on this device. Online image availability and resolution depend on the source.

Google Images records the visible thumbnail at touch-down. A larger preview replaces it only if its sampled colours and layout match. When verification fails, the original thumbnail may be lower resolution. Check the preview before saving the cover.

Library → Folders lists named folders and Unfiled. All books clears filters. Tap Grid or List to change layout and preview small, medium or large covers. On narrow screens or at large font scales the grid can use a single column or fall back to rows. The streak counts local calendar days the app is opened, starting on the first launch of this version. No reading activity is transmitted.

## Library and folders · polish phase 2

Books opened from Library now return to Library. Books opened from Read return to Read. The two shelves share artwork, reading position and motion. The reader and dictionary still use their existing language profiles, paragraph anchors and private storage.

- Use the collection selector to switch reading status, open Folders or see Unfiled. The plus opens Add, including free books. Library options groups layout, sort, filters and folder creation. A small flame shows active days in a row.
- The default Medium grid fits two covers on a 360dp phone. An explicit Small, Large or List preference survives updates. Cover size previews use the current matching books. Library creates rows for the viewport. Row margins and equal-height cells align metadata even with an odd last row.
- Use the on-cover menu or hold the book to move it, change artwork or mark it finished. List rows keep a separate options target so a small cover remains easy to open. Folder stacks show up to three covers. Empty folders support moving a book in, adding one or removing the empty folder after confirmation.
- Progress is the position at the start of the current paragraph, divided by the total paragraph count and rounded down. Only explicit completion gives 100%. Page one of a one-paragraph book shows 0% until marked finished. The visit count remains separate. Older page-only records fall back to the first paragraph of that page.
- Check shelf position after returning, including the case where an unread book drops out of the Unread filter. A cover transition runs only for an available matching cover with motion enabled. Cover replacement crossfades in place. Reduced motion skips snapshots and animations.

Run LibraryShelfTest for column sizing, sorting, migration of page-only anchors and completion boundaries. Verify on a populated phone in both themes with mixed scripts, filters and actual artwork.

## New reading and import · polish phase 3

Library → Add offers Import a book, Paste text, Create a book and Browse free books. Paste reads the clipboard only on an explicit tap. The composer shows one chapter at a time. Tap the language pair to override detection. File language metadata wins when present. Short, mixed or ambiguous samples may need a manual choice. An explicit Pāli profile can use multiple scripts. Tap the suggested title to edit it.

- The cover preview uses the same artwork and book ID as the saved book. Open Chapters and translation to add chapters or pair a parallel text. More options contains author, folder, paragraph splitting and encoding for chapter files. An imported text file has an encoding preview before editing.
- Clean up compares formatting locally. AI cleanup is optional for chapters up to 6,000 characters, with a separate provider confirmation. A check rejects changes to the sequence of non-formatting characters. Review spacing and line breaks before accepting. Library → book menu → Original text retains the pre-cleanup copy for cleaned chapters.
- One draft is stored locally outside Lingua backups. Return through Add → Continue draft. Saving a book or confirming draft removal clears the draft. Start reading is available when every chapter has text within the overall length limit. Unequal parallel sections still require an alignment review.
- Run BookDraftTest and check the four entry paths on a device, including process interruption, keyboard and rotation, draft recovery, parallel alignment, imported artwork, malformed files, offline reading and cleanup acceptance and cancellation. Automated checks do not test provider output.

## Read, reader and Tone Flow · polish phase 5

Read opens the current book from Continue reading or Listen. The time left is a rough estimate from the remaining paragraphs and a small text sample. The seven-day chart starts when the feature is installed. It counts newly visited paragraphs locally, without reconstructing earlier activity or measuring time spent reading.

- In Reading tools, use Bookmark, Listen or Contents. Immersive reading frees space for text. Show controls and Back restore the controls.
- Tap the paragraph speaker to listen or pause. Long-press text for sentence and selection actions, including Loop selection. The player reserves space below the text. Use its settings for voice, playback order, sentence pause and repeat.
- Speeds are independent for pronunciation, regular reading and expanded Thai Tone Flow. The latter starts with the existing reading rate. Tap the speed for presets or fine adjustment.
- Expand Tone Flow for Learning or Natural speech. Drag across the strip to replay from a word. Tap a syllable for a short replay. Word timing uses voice marks where available. Syllable boundaries are estimates, refined near quieter audio when possible. Engines without suitable audio can replay the whole word instead.
- Run LibraryShelfTest and ToneTimelineTest. On a device check both reading modes and themes, progress after restart, selection, looping, audio focus, speed changes, tap and drag replay. Check script support and listen for clipped syllables with each installed voice.

## Cover continuity · polish phase 6

Library and Read share small local previews keyed by the saved cover file. These survive eviction of the larger grid images. A custom cover no longer fades over an unrelated default illustration. A cold load uses the paper background until a preview is available. Generated artwork is for books without a cover or an unreadable local image. Check repeated tab changes, list and grid, new covers and restoring a previous cover on a device.

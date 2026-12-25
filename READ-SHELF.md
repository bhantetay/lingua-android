# Read shelf and neutral reader palette

Cumulative update based on Native Foundation. The earlier 1508.mp4 reference was inspected: the Smart Book library uses cover-led rows with title and supporting metadata. The Read destination now uses this organizational pattern, not the exact visual styling.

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

Fit keeps the entire picture. Fill centres it and trims the edges. The portrait JPEG is stored offline and uses the existing book backup file format. Original artwork is retained for restoration on this device. The bundled sample stores its selection locally without creating an extra book. Online image availability and resolution depend on the source.

Google Images records the visible thumbnail at touch-down. A larger preview replaces it only if its sampled colours and layout match. When verification fails, the original thumbnail may be lower resolution. Check the preview before saving the cover.

Library → Folders lists named folders and Unfiled. All books clears filters. Tap Grid or List to change layout and preview small, medium or large covers. On narrow screens or at large font scales the grid can use a single column or fall back to rows. The streak counts local calendar days the app is opened, starting on the first launch of this version. No reading activity is transmitted.

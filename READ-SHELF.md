# Read shelf and neutral reader palette

Cumulative update based on Native Foundation. The earlier 1508.mp4 reference was inspected: the Smart Book library uses cover-led rows with title and supporting metadata. The Read destination now uses this organizational pattern, not the exact visual styling.

## Changes
- The Read navigation tab opens a dedicated searchable shelf (internal screen 8). It does not invoke the reader, change reading progress or schedule AI translation. The selected navigation tab is Read. The Library retains its management/import controls and explicit book opening.
- Book rows show cover, title, author when present, language pair, and last page or not-started status. The most recently read book is first, then previously opened books in descending recency, then title. A row click restores the saved paragraph; system and toolbar Back return to the Read shelf. The shelf and its query survive activity recreation. If the reader itself is recreated, it restores the already-open book.
- One-time palette migration checks both light and dark modes. Forest becomes Classic. Existing green/green-grey overrides (including custom green colours) are cleared across all seven reader colour roles; non-green overrides, fonts, spacing, books, vocabulary, and wallpaper files/preferences are retained. A custom image itself may still be green. Custom colour entry remains possible after migration. The old green theme is removed from available presets; older Forest values defensively resolve to Classic colours.
- Default learned-word colour uses slate blue; colour swatches use ivory/graphite, blue and amber. Reader lookup and speech selection use the existing blue highlight default. The original Android AppTheme's green accent and selection default are replaced. Highlight changes invalidate existing reader spans. Live appearance status/navigation bars use the same neutral chrome palette as on opening.

## Checks
- 31 JVM palette migration cases (old greens removed, neutral/blue/paper/amber colours preserved).
- All 12 JVM test suites pass, including prior dictionary, pronunciation, segmentation, backup, review and reader regressions.
- Java syntax and XML parsing pass.
- Native Android compilation, asset fetching and actual device rendering/navigation are not verified locally. Test light/dark, pre-existing Forest preferences, selection and playback highlights, Read tab, two different book positions, system back, toolbar back, rotation and search. A deliberate non-green custom palette or custom image is retained. No change to signing, package identity or persisted book schema.

## Shelf presentation

Library features the current book above a thin rule. Books without imported artwork use a locally drawn landscape on both shelves. The title stays beside the image so narrow thumbnails cannot split words. A book without saved page or paragraph state shows Start reading and its page count. Saved positions use the existing page-based progress indicator. Read retains search and recency ordering. Check narrow screens, enlarged type, imported artwork and Thai titles in both themes on device.

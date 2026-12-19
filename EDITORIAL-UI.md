# Editorial UI 2.0 — acceptance checklist

1. Install over prior signed release. Open library, words, settings and book composer; verify flattened groups and new colors in both modes.
2. Open the sample book. Use Original/Parallel, Aa, change a font and color. Existing explicit reader overrides must persist; choose Classic and reset explicit colors manually if desired to inspect new defaults.
3. Tap เรียน. Inspect regular headword, inline pronunciation and tone, thin selected-tab rule, numbered meanings and inline parts of speech. Expand each sense, select a meaning and save it. Confirm saved definition and source remain intact. Switch AI, request a response, return to dictionary.
4. Drag the compact handle, close the panel and tap another word. Verify selected text and passage position remain correct; look for clipped footer or oversized gaps.
5. Open language picker in book composer. Search and select; ensure back/cancel works, keyboard does not obscure rows, and language selection is retained.
6. Test larger Android font settings, narrow widths, rotation, touch targets, custom reader appearance, speech and review. Check visual density and alignment on real screenshots.
7. If controls look wrong, capture the specific screen and font/display scale. Do not treat a successful Gradle build as visual approval.

Known limits: legacy confirmation dialogs remain, native system file and permission pickers remain, no new bundled fonts, no screenshot-based Android rendering in this environment. The update is a source implementation, not a verified finished commercial design.

### Menu and motion checks
Check short confirmations and long searchable sheets with large type. The search field stays above the scrolling results. Active filter values use a trailing check. In review navigation, Included describes batch membership and the check indicates the current word. Verify the short book zoom, lookup entrance, save confirmation and research copy feedback with animations enabled and disabled. Opening review leaves proposals unapplied.

Settings → Interface → Motion preview replays the same marks used for vocabulary saves, prompt copies and successful research review without modifying data. With Android animator duration disabled, expect an immediate filled check. Test rapid tab changes including Saved and Research after their data arrives. Book zoom must leave the paragraph anchor unchanged.

### Finding and organising items

Library, Read, Saved and long option menus offer a clear control while searching. Library folders use the same sheet pattern as other forms. Started books show progress on both shelves. Saved keeps the pronunciation with its headword and places research status below the meanings. The count row offers direct sorting. Research shows the completed word count against all words, while Flashcards distinguishes an empty set from a completed review queue. Settings includes short descriptions in English and Thai. Shared menu rows stack long values or accommodate narrow screens and enlarged text.

### Dictionary responsiveness

Switching dictionary tabs retains the app navigation and replaces only the content area. Saved, Research and the batch picker share one background calculation for the current vocabulary and batch history. Updating either input invalidates the result. A short loading indicator appears only on slow first loads. Tab, book, word panel and confirmation transitions use shorter movement and respect Android’s animation setting. Dictionary entries use the sheet transition alone to avoid a second slide inside the opening sheet.

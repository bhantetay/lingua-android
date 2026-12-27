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

## Polish phase 1 — shared interface inventory

Start with a 24sp screen title and one obvious next action. Use a 16sp section heading or a quiet 13sp group label, then 14sp rows. Use a check for the current choice and a chevron for a deeper level. Keep 20dp insets, 48dp action targets, 6dp controls and 16dp sheets. Multiline text can make a row taller. Use script fallback and avoid letter spacing on Thai. Keep light and dark geometry the same.

| Surface and entry point in MainActivity | Secondary and conditional paths | Check when returning |
| --- | --- | --- |
| Library, folder browser, Read | Search, filter and sort, grid/list preview, book actions, cover picker, bookmarks and words. Empty library offers Add a book. Empty results offer a reset. | Return to the same shelf and scroll position. Search and display choices stay intact. |
| New book and Free books | Text, file, web, chapter editor, language picker, alignment review and catalogue loading. Keep file access in the system picker. | Cancel leaves the original intact. Confirm before discarding. An unavailable catalogue offers Retry. |
| Reader and word panel | Appearance, contents, paragraph actions, selection, playback, Tone flow, personal senses, dictionaries and translation providers. Availability depends on language, resources and consent. | Back closes the active layer first. Keep the paragraph anchor and do not restart playback for cosmetic changes. |
| Personal dictionary and lookup | Search, saved filters, entry, usage, sources, connections, book matches, visual references, edit, part of speech and export. | Restore the visible headword and offset for the same language, sort and filters. No matches offers Clear filters. Skip empty or equivalent export sets. |
| Research | Overview, history, batch, paste/file/Sheets, list or single review, conflicts, receipt, repair and undo. | Show progress while the index loads. Ignore stale results. Preserve user approval, recovery and retry. Previewing a confirmation never writes anything. |
| Study and progress | Practice choices, flashcards, alphabet, exercises, replay, summary and empty queues. | Preserve lesson and review state. Distinguish a completed queue from a missing dictionary or an empty filter. |
| Settings | Language pair, downloads, Interface, Reading, Pronunciation, Translators & actions, Translation panel, AI actions, Advanced, backup, release notes and updates. | Return to the previous offset per page. Keep permission, account and installation flows native. Check unavailable voices, network and signed update paths separately. |

### Shared contracts and regression checks

- Back dismisses the current layer. Close dismisses a menu or information sheet. Done exits a completed view. Cancel abandons an unapplied form. Apply or a precise verb commits a change. Keep explicit confirmation for destructive choices. Keep the grip above menu controls.
- Test a long option list with a keyboard. Clear an unsuccessful search, select an item and reopen to check the selected state. Check expanded text, system bars, accessibility headings, selected tabs and disclosure labels.
- SharedMotion.Tabs follows actual child bounds, including scrolling strips. Rapid switches start from the current underline position. SharedMotion.fold responds to the intended state on a second tap and restores natural height after unfolding. Test a section twice mid-transition and interrupt it with Back.
- ScreenState keeps bounded scroll offsets for the current session. The dictionary uses a headword anchor so an insertion above it need not shift the view. Reader anchors, lesson progress and persisted preferences keep their own storage.
- Check Motion preview with Android animations on and off. Confirm static checks appear immediately with motion off. Later screen phases still own their individual transition and device checks.

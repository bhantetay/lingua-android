# Word inspector redesign

The reader and lookup stay mounted together. No storage migration or network request is needed to open the panel.

## Design contract
- Standard starts at 46% of the available height. Compact and Expanded start at 36% and 64%. A minimum height adapts to smaller displays. The grip resizes the panel independently of the scrolling content. The action bar stays reachable when content scrolls.
- The word, optional transcription, tone information, speech control and close action lead the panel. Dictionary and AI remain separate. A saved dictionary form appears when different from the selected spelling.
- Show the preferred personal meaning first, followed by installed evidence. Give each sense its own source and part of speech when known. Expand Other meanings for alternatives and tap a sense with a plus sign for its details. English passage overlap is a ranking hint only.
- In this passage uses sentence boundaries enclosing the original selection, with the selected text highlighted. Display an available translation at paragraph scope. Expanding the passage never starts a translation request.
- The reader source menu remembers a pack ID per ordered, canonical language pair. All sources searches matching installed packs and can use the sample glossary. Missing packs fall back to combined results with an explanation. An installed pack with no match stays selected. An error in one pack does not discard results from others.
- Save meaning adds a single local result for a new word directly. Multiple results, existing entries and AI meanings retain the inline selection step. Save merges meanings without deleting existing ones. My meaning opens the editor. More includes review, learned status, pronunciation and phrase tools. Switching sources is disabled while choosing meanings.

## Validation
ReaderLookupTest covers pair direction, scripts, fallback, personal priority, distinct source credits and quick-save eligibility. WordSensesTest covers selection and merge. Verify physical layout, drag, playback, installed packs and save flows on Android separately.

## Device acceptance
1. Open sample paragraph containing เรียน with LEXiTRON installed. Expand Other meanings and confirm source, all three senses, no expanded example until tapped. Ensure word/romanization do not overlap at system font scales.
2. Tap Save, select learn only, Save (1). Inspect vocabulary and verify correct meaning and source; verify Cancel does not change saved data.
3. Tap another word without closing panel. Switch AI and source, request an explanation, check late responses don't overwrite another word. Confirm all custom actions available and saved data retained.
4. Drag panel, rotate, switch light/dark, try long definitions and narrow screens. Check bottom system inset, reading anchor, contrast and TalkBack. More actions should remain accessible without the stock selection dialog.
5. Existing source picker and secondary menus still use custom sheets; full-app menu/editor visual redesign is outside this focused patch.

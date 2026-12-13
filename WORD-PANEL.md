# Word inspector redesign

Baseline: Universal Dictionaries cumulative source. No signing, application ID, build workflow or database changes.

## Design contract
- Default reader inspector opens at 46% of reader root height; drag to resize. The book remains visible. No extra elevation or coloured cards inside the panel.
- Neutral surface (#1c1c1e dark, #ffffff light). 16dp content inset; regular-weight 19sp headword, smaller tone-marked pronunciation alongside, 11sp tone/source metadata. Do not repeat the headword or romanization below.
- One navigation row (Dictionary, AI, Sources or current AI action). Use quiet text actions, not filled primary/secondary buttons. Maintain 48dp action hit areas; grip is a compact 26dp dedicated drag region. Dictionary meanings use 15sp regular text, 11sp grammatical labels, 13sp expandable detail, and thin separators.
- Preserve the original ordering of dictionary senses, and source attribution. Never imply that first listed sense is the correct contextual meaning. Expand Thai definitions/examples only on demand.
- Save enters selection mode inside the inspector. A single sense is preselected; multiple new senses require a choice. Existing meanings are not deleted; adding meanings merges without duplicates. Explicit editing remains available under More. No native multi-choice alert or compulsory vocabulary editor in the ordinary save flow.
- More exposes learned status, editor, full pronunciation details and original passage. These use existing custom sheet infrastructure. AI mode retains provider selection, cached answers, custom prompts, and explicit request action. Switching sources discards the current unsaved selection.

## Validation
- Java compiler parser and XML parsing passed. Pure Java tests: WordSenses selection, order, duplicate handling, attribution, no examples in saved definitions, non-destructive merge; existing tests rerun.
- Not compiled against Android SDK here. No simulated rendering or device interaction testing was performed.

## Device acceptance
1. Open sample paragraph containing เรียน with LEXiTRON installed. Confirm source, all three senses, no expanded example until tapped. Ensure word/romanization do not overlap at system font scales.
2. Tap Save, select learn only, Save (1). Inspect vocabulary and verify correct meaning and source; verify Cancel does not change saved data.
3. Tap another word without closing panel. Switch AI and source, request an explanation, check late responses don't overwrite another word. Confirm all custom actions available and saved data retained.
4. Drag panel, rotate, switch light/dark, try long definitions and narrow screens. Check bottom system inset, reading anchor, contrast and TalkBack. More actions should remain accessible without the stock selection dialog.
5. Existing source picker and secondary menus still use custom sheets; full-app menu/editor visual redesign is outside this focused patch.

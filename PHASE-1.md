# Reader Experience 2.0 — Phase 1 implementation candidate

This is a cumulative native Android source patch built from the Live Appearance update. It is not a new application. The existing application ID, signing, build workflow, version-code calculation, data and AI-provider settings are preserved. Existing release naming is retained for compatibility with the current GitHub workflow.

## Implementation

- Live dictionary panel in the same view hierarchy as the actual reader. Tap another word without dismissing the panel. Selected text is highlighted using the reader's configured highlight colour. Existing actions, provider profiles, cache, vocabulary editing and learned status remain accessible.
- Thai ICU segmentation remains the single-tap word boundary mechanism. Native long-press selection handles and the selection toolbar's Look up action provide phrase lookup (up to 300 characters in one paragraph). Existing native copy actions remain available. Taps use a movement/time threshold to distinguish scrolling and long pressing.
- Dictionary and appearance panels share a draggable grab handle. Drag upwards to expand, downwards to collapse, or below the dismissal threshold to close. Tap the handle to toggle height. System animation preference controls animated snap transitions. Android Back closes the active panel. The main book remains visible and scrollable, subject to available screen space.
- Paragraph controls are consolidated into one side-mounted overflow menu. Audio, translation and phrase options respect the existing visibility preferences. Translation status is shown inline, with a small native progress indicator. Existing translation/word AI logic is retained; automatic translation can request untranslated loaded sections if enabled.
- Continuous reading is default. Reading tools allows switching to page mode. In continuous mode, the app initially loads at most nine paragraphs and adds adjacent groups of three as scrolling approaches the edge; it retains at most 24 paragraph rows and evicts the opposite end. Existing previous/next controls remain available, including for very short paragraphs where the loaded content may not scroll. Current paragraph is saved separately from the compatible page preference. Chapter jumps target the actual chapter start. Loading adjacent sections is paused while a word is highlighted, to keep the selection visible; close the dictionary to resume extension. Progress and anchoring depend on Android layout, not only the arithmetic tests.
- Live typography reflow uses paragraph identity and a line-start character offset, restored after layout, rather than only a raw pixel offset. Translation-only mode, chapter headings and end-of-book viewport clamping may limit exact restoration. The dictionary also attempts to keep the selected line in view.
- Reusable native compact list sheets and editor sheets replace the reader tools, contents, paragraph menu, dictionary provider/action lists, common option lists and vocabulary, provider, paragraph and book-detail editors. Destructive confirmations and some specialized legacy forms remain conventional dialogs. Existing design tokens and accessibility-sized ordinary action targets are retained; the resize handle has a 40dp high gesture region with a small visual grip. Native ripple and lookup haptic feedback remain.

## Validation performed

- JDK source grammar parsing: 9 Java files.
- XML well-formedness parsing: all XML resources in the patch.
- Pure Java window arithmetic regression: 32,580 combinations of book size, position and reading mode passed. This tests range boundaries and maximum retained rows, not Android scroll gestures.
- Existing pure Java parallel alignment regression: 1,600 cases passed.
- Archive verification.

Not performed: Android SDK type/resource compilation, APK signing, real-device gestures, display, accessibility, keyboard/insets, live API testing or performance profiling. No claim of final Apple-standard quality until the real-device review is complete. Cross-paragraph native selection, full interactive navigation gestures, and a comprehensive redesign of every remaining legacy dialog are still outstanding. The dictionary stays on demand for AI calls; intelligent prefetching, improved lexical segmentation and continuous audio belong to Phase 2.

## Acceptance tests (on device)

1. Install over the previous APK; verify existing library, bookmarks, appearance, vocabulary and provider configuration are intact.
2. Open a Thai book. Scroll; tap a word, then another word while the dictionary remains open. Check selected text and meaning/provider/action changes. Test a cached result and an uncached on-demand result.
3. Long-press original text; extend handles across several words and tap Look up. Check the exact selected phrase, copy, cancel, and normal scroll.
4. Drag each panel to both snap heights; swipe down to dismiss. Test Android Back, rapid taps, and reduced-motion setting. Test large system font size and landscape; note if content gets clipped.
5. Open Aa while reading. Change source and translation font, text size, spacing, margins and colour live. Ensure the current passage stays in view and no duplicate AI requests are triggered. Close Aa and reopen.
6. Open a long imported book, scroll in both directions across window boundaries, verify there are no missing or duplicated sections, check previous/next, chapter jumps and reopen position. Test short books and very long paragraphs. Switch page and continuous modes.
7. Use the paragraph side menu for audio, translation and phrase instructions. Verify loading indication and errors. Test all three visibility switches.
8. Edit a saved word, provider settings and a paragraph, including keyboard and validation. Check dark/light contrast and screenshot library, reader, dictionary, appearance and settings.

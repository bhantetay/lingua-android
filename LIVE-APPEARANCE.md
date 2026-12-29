# Live appearance update

Cumulative patch from Lingua_Refinement_update.zip. The separate sample preview has been removed.
Appearance is now a non-modal split view of the real reading screen and a compact control panel.
No dependency or signing configuration changes relative to the refinement patch.

Validation: JDK Java source parser, XML parse, and 1,600 alignment regression cases.
Android compile and real-device tests have not been performed.

Device smoke test:
1. Open a book and scroll partway down a page. Tap Aa.
2. Confirm the same passage remains visible above the panel and can scroll.
3. Choose Fonts & languages > Thai (or the book's source language). Drag text size and spacing.
   Observe immediate reflow; select a font and verify the panel stays open.
4. Go back to Paragraph. Change independent margins, icon size, spacing, dividers and button visibility.
5. Change colours and themes and verify the actual text and background update before Done.
6. Close the panel and check navigation, reading progress, translation and saved words.
7. Relaunch and check preferences persist. Test without network and during a pending translation.
8. Test a font and wallpaper import and Android Back. Verify keyboard/landscape behavior.

Limitations: The source has not been built against the Android SDK. No independent bookmark
indicator or side-rail placement is implemented. The dictionary/editor are unchanged from the
previous refinement patch. Scroll position is not semantically anchored to a particular word
during text reflow.

## Reader controls

Reading tools opens with Scrolling and Page by page. The choice shares the Reading setting. Only pages have Previous and Next. The progress line and audio controls remain available in both modes. Current paragraph contains phrase lookup, audio and corrections. Translation groups Gemini button visibility, provider selection, parallel display, automatic requests and offline preparation.

The language icon beside each paragraph requests that paragraph alone from Gemini. The up arrow collapses the inline result. Reopening uses a separate local cache keyed by model, language pair, text and context. The book’s own translation and the configured paragraph tool are preserved. Hiding margin menus leaves Gemini available. Hide Gemini buttons independently in Reading tools → Translation.

## Match book cover

Open Aa in a book and turn on Match book cover. The reader always uses the dark profile. Day, Night and Auto controls have been retired. Legacy light overrides remain stored and are inactive. Cover matching is saved separately for each book. Switch it off to resume the existing night colours, preset and wallpaper. Clean reading preset resets the match for the current book along with its usual reset.

Choose Subtle, Balanced (default) or Immersive for each matched book. The reader samples the top, middle and bottom of the artwork, including generated illustrations. It caches small blurred copies locally for the header and page. The strength changes the visibility of the artwork without changing type size or layout. Low-colour covers use a restrained neutral palette. Photo colours are never copied straight onto text. The page, controls, selection, translation and vocabulary colours are generated together with foreground contrast checks. Editing the cover updates the matched reader without another opt-in. No cover search or network request is needed.

Device checks include comparing matched and unmatched text with both Android system themes, reopening a matched book, switching books, restoring the normal palette and checking that reading positions are retained. CoverPaletteTest checks the sampler and contrast calculations, separate from the phone checks.

## Atmospheres and book backgrounds

Settings → Appearance → Atmosphere → Advanced has separate choices for Galaxy, Fireflies and Starlight. Show while reading can exclude a book and its word panel. Keep Library intensity brings the Library strength to the Read shelf and, when reading effects are enabled, plain Classic pages. With this option off, the shelf and reader retain their quieter levels. The book's own style takes priority even at full intensity. Match book cover, wallpaper, a custom background colour or another theme suspends both the backdrop and foreground in the book. Switching back to Classic with no other background choice restores the selected atmosphere. Changing typography alone leaves it in place.

Check live Aa changes in both directions with the inspector mounted. Confirm position, highlights, margins, gesture targets and the book's own palette survive. Switch between differently styled books and verify the Read shelf still follows its own setting.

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

Open Settings → Atmosphere for the six illustrated choices and one live preview. Changes save as you go. A wide phone in landscape keeps the preview beside the controls. Reader appearance now opens from Settings → Reading. Closing the preview returns to Reading.

The small line under each atmosphere shows the probability of the first opportunity for an encounter in two active minutes on Library or Read. Tap for details. A firefly duet needs two resting neighbours, a meteor needs a clear path and twin stars need open sky. A passing draught can curl dust in The Old Library and a distant owl can cross the moonlit lake. The odds describe a fresh session. They do not reset with every tab switch. Books, previews and sheets do not advance these clocks. Stillness has a 100% chance of nothing happening.

Fireflies → Advanced has two independent options. Show wings is on initially. Follow between tabs is off initially. When enabled, the same fireflies catch up from the side of the previous tab in stages, varying with their height, pace and whether they were resting. Reversing direction replaces the unfinished journey. Opening a book, navigating within a tab and opening a sheet do not start one.

Settings → Atmosphere → Advanced has separate choices for Fireflies, Galaxy, Starlight, The Old Library and Moonlight. Show in open books can exclude a book and its word panel. Use Library intensity in Read brings the Library strength to the Read shelf and, when reading effects are enabled, plain Classic pages. With this option off, the shelf and reader retain their quieter levels. The book's own style takes priority even at full intensity. Match book cover, wallpaper, a custom background colour or another theme suspends both the backdrop and foreground in the book. Switching back to Classic with no other background choice restores the selected atmosphere. Changing typography alone leaves it in place.

Check live Aa changes in both directions with the inspector mounted. Confirm position, highlights, margins, gesture targets and the book's own palette survive. Switch between differently styled books and verify the Read shelf still follows its own setting.

The Old Library starts at 45% intensity with Dust intensity at 60%. Set Dust intensity to zero to remove the dust while keeping the lamps burning. Sunlight shifts across the shelves using the date and an approximate position for the phone’s time zone. At dusk two oil lamps take over. Open Advanced for a night preview, an Oil lamps switch and Lamp brightness (initially 70%). Switching the lamps off preserves their brightness setting. Returning to a running app eases the light to the new time over 3.6 seconds when motion is enabled. The room stays dark, works offline and never requests location access. In a plain book, the default gentler motion settles after about 25 seconds. A page turn or a moving sheet briefly stirs nearby dust. Use Library intensity in Read also keeps the currents moving as you read.


Moonlight starts at 55% intensity. Settings → Atmosphere → Moonlight shows the phase and estimated illuminated fraction. Advanced → Follow lunar phases is on by default. The phone clock drives the phase offline, with waxing light on the right and waning light on the left. No location access is needed. The moon sits in a clearing in the interface. Its placement is artistic. Turn off Follow lunar phases for a full moon all month.

Breeze starts at 60%. It controls how quickly the clouds, branches and reflections move. Zero holds the weather still while the lunar phase keeps updating. In a book the disc gives way to diffuse light so that the ink stays legible.

The moon uses offline colour and elevation maps from [NASA’s CGI Moon Kit](https://science.nasa.gov/svs/cgi-moon-kit/). Its shadow blends into the sky. On a scrolling shelf the moon uses a gap in the fixed header, leaving room for every title to pass. Overlapping ripples move faster in the foreground and stretch the reflection, ground fog moves behind the nearest trees and a handful of stars twinkle independently. On rare occasions a distant owl crosses the Library or Read shelf. There are no encounters in open books, menus or the settings preview.

### Reading colours for atmospheres

For a plain Classic page, turn on **Match text to atmosphere** in Reading appearance or Settings → Atmosphere → Advanced. Both switches change the same choice for the selected atmosphere. The default is off. Show in open books must be on. Selecting Stillness returns to the usual reader colours.

Fireflies uses ivory on a dark grove, with variants for Warm amber and Classic green. Galaxy pairs soft violet with indigo. Starlight uses cool silver on charcoal. The Old Library uses warm paper and brass. Moonlight pairs pearl text and pale blue translations with dark slate. In each, text, translations, saved and learned words, highlighting, controls and dividers are coordinated. Ink stays constant as the light moves. Reader fonts, spacing, progress and manually chosen role colours remain independent. Cover matching, custom backgrounds, wallpaper and other book themes suspend both layers. Returning to Classic restores the saved choice.

# Lingua native design standard

This is the continuing design contract for the native Android app. Inspired by the clarity and editorial quality of Apple Books and iOS settings, not a reproduction of Apple assets. No browser or WebView.

## Type and layout

Use `Design.java` as the source of shared tokens. All text uses scalable sp and layout uses dp; never reduce system accessibility font scaling to fit a layout. Use native system sans serif for UI and locale-aware system font fallback for Thai, with configurable reader fonts. UI typography is regular or medium, not gratuitously bold. Avoid all caps except compact metadata; do not use letter spacing on Thai reading content.

| Role | Default |
| --- | --- |
| Screen title | 28sp medium |
| Section | 18sp medium |
| Emphasis | 16sp medium |
| UI body / button | 15sp |
| Label | 13sp |
| Caption | 12sp |
| Navigation label | 11sp |
| Thai reading | 21sp |
| Other original text | 19sp |
| Translation | 15sp |
| Dictionary headword | 27sp |

Reader preferences override new defaults. Thai reading retains font padding and 5dp additional line spacing with 1.08 line-spacing multiplier. Other originals use 4dp, translation 3dp. Never constrain long text to a fixed-height box; ellipsize only short previews or metadata. Support larger accessibility font settings, smaller phones, and wrapping labels; verify on device.

Spacing grid: 4, 8, 12, 16, 20, 24, 32dp. Default screen inset 20dp; group internal inset 16dp; use 8–12dp between related items and 24dp between sections. Minimum interactive target 48dp even for visually small icons; settings row minimum 52dp. Use 12dp controls, 16dp groups and 24dp sheets. Thin 1px separators rather than outlines around every item. Keep elevation subtle and only where it conveys depth. Navigation icons 22dp, no oversized active capsule. Use a single clear primary action where needed; use native grouped rows for settings and secondary actions. Preserve familiar Android back and system installer behavior.

## Color and interaction

Default neutral paper, restrained forest accent, light/dark palettes shared in `Design.java`. Reader colors and wallpaper remain separately customizable. For filled primary actions choose black or white foreground based on luminance. Do not rely on color alone to convey interactive state. Keep selected states, touch feedback, accessibility names and headings; do not force vibration for every interaction. Avoid animation for its own sake; future animations must respect reduced-motion and system duration settings. No custom fonts bundled or Apple artwork used.

## Implementation in this patch

- Compact library header, continue-reading card, search, collection filter, consistent cover sizes and book rows.
- Reader uses smaller chrome, translations directly beneath originals, quieter progress and navigation. User-defined reader typography, themes, wallpaper and vocabulary colors retained.
- Smaller word-detail headword, readable contextual passage, consistent sheet dimensions; native light/dark dialog themes.
- Saved vocabulary grouped in list rows rather than repeated large cards; actions remain accessible.
- Settings reorganized into Appearance, Translation, Software update; provider setup opens separately and requires Save provider as before.
- Book composer groups metadata, languages, import options and chapters. Free-books results use compact surfaces.
- Shared palette, sizes, spacing and row helpers; not every older dialog/form has been fully migrated to tokens yet.
- No app identity, signing, build workflow, on-disk data format or network engine changes relative to the complete-features patch. This cumulative patch includes all previous complete-features code.

## Release quality gate (device verification required)

1. Inspect Library, Reader, Aa, word sheet, Words, Settings, provider configuration, book composer, free catalogue in day and night modes.
2. Test 360dp and narrower screens, portrait/landscape, enlarged Android font size and display scaling, keyboard visibility, long Thai titles, Thai combining marks, non-Latin text, screen reader focus order and touch target reachability.
3. Verify user-selected typography and wallpaper persist; original/parallel toggle, audio, AI translation, word saving, learned state, import, chapter navigation, folders and update access still work.
4. Review alignment, spacing, clipped text, scroll positions and contrast on real screenshots before declaring production-ready. Customized reader colors can reduce contrast; default palette is checked separately.
5. Do not claim Apple-quality finish until device review; animations, edge cases, remaining legacy dialogs and custom font rendering need further verification.

Validation performed here: Java 17 syntax parsing, XML parsing, alignment regression tests, default contrast calculations and ZIP integrity. Android SDK compilation and actual visual/device tests not available locally.

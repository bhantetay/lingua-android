# Lingua — Editorial design system 2.0

**Current authoritative design contract.** This section supersedes conflicting sizes, colors, and geometry in the historical implementation notes below.

## Visual identity

Lingua is an editorial reading instrument, not a dashboard or collection of tiles. Use typography, alignment, thin rules and whitespace to communicate hierarchy. No pill buttons, tinted navigation plates, nested rounded cards, or decorative shadows. Reserve a filled action for a genuinely primary commitment. No Apple artwork, assets or proprietary fonts.

| Token | Standard |
|---|---|
| Canvas light / dark | #F9F8F5 / #15171A |
| Surface light / dark | #FDFCF9 / #1D2024 |
| Ink light / dark | #222326 / #EAE9E6 |
| Secondary light / dark | #656971 / #A6ABB3 |
| Accent light / dark | #345989 / #A4C4EF |
| Screen title | 24sp regular |
| Section | 16sp medium |
| UI body | 14sp regular |
| Secondary / caption | 13 / 11sp |
| Thai reading / translation defaults | 20 / 14sp; user's saved settings win |
| Word headword | 20sp regular |
| Margin / control radius / sheet radius | 20 / 6 / 16dp |
| Touch target | 48dp for buttons and rows; compact drag grip is a dedicated gesture area |

Use native sans-serif with Thai fallback; serif reserved for Latin book display titles and typographic cover treatments. No artificial letter spacing for Thai. Respect Android text scaling. Body and controls should wrap rather than clip at larger font sizes. Use underlined text tabs rather than filled pills. Avoid chevrons on immediate commands; reserve them for rows opening another level. The app and reader use the dark tokens throughout, independent of Android’s appearance. Light values in the table are historical. Preserve explicit dark reader colours, typography, wallpaper and book-specific cover matching. Retain legacy day settings on disk.

## Interaction principles

Maintain a continuous relationship with the reading material. The reader and lookup inspector remain mounted together. Default to compact dictionary senses, with part of speech inline and optional detail expansion. Keep source attribution, explicit tones and pronunciation uncertainty visible. Select meanings inline without a modal confirmation. Secondary choices use custom sheets; destructive confirmations and OS permission/file-picker flows may still use system UI. Respect reduced motion. No settings without a consumer. Do not certify visual quality until actual phone screenshots, gestures and enlarged-text behavior are reviewed.

## This update

Shared tokens, flat group layout, smaller type scale, thin icons, underline navigation, restrained primary/secondary actions, custom language selection sheet, simplified menu rows, compact inspector typography, and neutral default reader palette. No changes to data schema, AI requests, signing or application identity. Existing old style preferences may produce a different appearance; do not reset them without consent.

Validation: 23 Java files parsed; XML parsed; all eight existing JVM test suites passed; default text contrast >=4.5:1 against both light and dark backgrounds and surfaces. Android compile, runtime rendering, gesture, large-font and device accessibility checks are not performed here.

---

# Historical design notes (superseded where inconsistent)

# Lingua native design standard

This is the continuing design contract for the native Android app. Inspired by the clarity and editorial quality of Apple Books and iOS settings, not a reproduction of Apple assets. No browser or WebView.

## Type and layout

Use `Design.java` as the source of shared tokens. All text uses scalable sp and layout uses dp; never reduce system accessibility font scaling to fit a layout. Use native system sans serif for UI and locale-aware system font fallback for Thai, with configurable reader fonts. UI typography is regular or medium, not gratuitously bold. Avoid all caps except compact metadata; do not use letter spacing on Thai reading content.

| Role | Default |
| --- | --- |
| Screen title | 25sp medium |
| Section | 17sp medium |
| Emphasis | 16sp medium |
| UI body / button | 15sp |
| Label | 13sp |
| Caption | 12sp |
| Navigation label | 11sp |
| Thai reading | 21sp |
| Other original text | 19sp |
| Translation | 15sp |
| Dictionary headword | 24sp |

Reader preferences override new defaults. Thai reading retains font padding and 5dp additional line spacing with 1.08 line-spacing multiplier. Other originals use 4dp, translation 3dp. Never constrain long text to a fixed-height box; ellipsize only short previews or metadata. Support larger accessibility font settings, smaller phones, and wrapping labels; verify on device.

Spacing grid: 4, 8, 12, 16, 20, 24, 32dp. Default screen inset 20dp; group internal inset 16dp; use 8–12dp between related items and 24dp between sections. Minimum interactive target 48dp even for visually small icons; settings row minimum 50dp. Use 10dp controls, 14dp groups and 24dp sheets. Thin 1px separators rather than outlines around every item. Keep elevation subtle and only where it conveys depth. Navigation icons 21dp, a quiet 44 × 26dp selection plate, no oversized active capsule. Use a single clear primary action where needed; use native grouped rows for settings and secondary actions. Preserve familiar Android back and system installer behavior.

## Color and interaction

Default neutral paper, restrained forest accent, light/dark palettes shared in `Design.java`. Reader colors and wallpaper remain separately customizable. For filled primary actions choose black or white foreground based on luminance. Do not rely on color alone to convey interactive state. Keep selected states, touch feedback, accessibility names and headings; do not force vibration for every interaction. Avoid animation for its own sake; animations must respect reduced-motion and system duration settings. No custom fonts bundled or Apple artwork used.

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

Validation performed for this revision: Java syntax parsing, XML parsing, alignment regression tests and ZIP integrity. Android SDK compilation and actual visual/device tests not available locally.

## Design refinement 1.1 — motion and hierarchy

- UI titles 25sp, sections 17sp, dictionary titles 24sp; no blanket downsizing of the Thai reading text. Preserve fallback line spacing and font padding for non-Latin text.
- Screen entry: 200ms eased fade/8dp movement. Reader page entry: 220ms, 16dp movement in the turn direction; do not animate same-page refreshes. Appearance subpages: 180ms with directional movement. All view motion bypassed if Android animators are disabled.
- Modal dialogs use subtle fade and scale; bottom sheets use 260ms entry and 190ms exit, rounded top corners and dimmed background. System window animation scale applies. This is entry/exit motion, not interactive drag-to-dismiss.
- Dictionary uses a fixed title/action selector and bottom action bar, with scrolling result and context. Long phrases remain readable in the body.
- The composer keeps Save book in a bottom bar; library has compact, varied matte covers; redundant vocabulary edit buttons are removed in favor of row tap and menu.
- Keep layout compact but never sacrifice accessible touch targets. Test actual screenshots and screen recordings before claiming visual quality.
- Existing data formats, app ID, signing and GitHub workflow unchanged. This revision does not change AI behavior or add language learning features.


## Live reading appearance (revision 1.2)

Appearance is an inline split view, not a modal dialog or duplicated sample.
The real reader remains in the upper portion of the screen and stays scrollable.
The lower panel uses a fixed header with back and Done, and independently scrolling controls.
The existing page, TextViews and request generation remain in place; opening, changing or closing
appearance does not enqueue translation requests. The reader's normal header/footer are hidden
while the panel is open and restored on dismissal.

Sliders apply text size, line spacing, paragraph spacing, first-line indentation and independent
margins immediately. Font selection, wallpaper, themes, colours and paragraph visibility
preferences update the actual reader. Font imports and custom wallpaper selection use Android's
document picker. Colour swatches apply immediately; hex values require Apply custom colour.
Preferences continue to use existing storage; independent margins fall back to the previous
symmetric margin value. Icon-size changes preserve the minimum touch target.

Device verification required: check landscape/keyboard insets, scroll anchoring during reflow,
all fonts including Thai, live dark/light palettes, in-flight translations, persistence after
relaunch and accessibility font scaling. No draggable panel height or side-rail layout yet.

## Phase 1 — Contextual native reader components

The book is the primary surface. Dictionary and appearance controls share inline split panels and a resize grip, keep their content scrollable, and preserve the passage above them. Compact paragraph controls use a single side overflow rather than repeating a row of large buttons under every paragraph. Native selection handles are preferred over copying text into another form. Common option menus and editing forms share native sheet layout and motion. Do not claim a rendered quality level until checked on a real device, including dark mode, larger system fonts and gesture behavior. See PHASE-1.md for acceptance tests and implementation limitations.

## Phase 3 — study and data surfaces
- Vocabulary remains a compact list, with search, small filter controls, due count and a separate contextual review screen; no oversized dashboard tiles.
- Review uses the existing reading size for context, one primary reveal action, and compact rating rows with visible next intervals. No automatic speech or AI request on reveal.
- Progress uses aligned label/value rows and honest position/visit metrics, not decorative completion scores.
- Backups and updates are accessible through grouped settings; never require clearing app data for an update. Unencrypted export privacy and Android install confirmation are explicit.
- Real-device font scale, TalkBack, dark mode, transition smoothness and layout audits are release acceptance work, not inferred from successful source parsing.

## Quality pass: Thai vocabulary and working controls

Thai spelling and pronunciation belong together in vocabulary rows; use a smaller, muted, naturally wrapping romanization beside the word and concise tone labels below. Distinguish source, ambiguity and manual/unknown readings. Never display generated guesses as verified facts. Do not hide this library information via a reader-only setting. Keep review answers hidden until reveal. Controls must have an actual state consumer, clear applicability and immediate feedback when possible; when conditional, label the condition. Maintain 48dp touch targets, interruptible motion, and preserve reading position and navigation context. See QUALITY-AUDIT.md for source mapping and pending device acceptance tests.

### Offline dictionary interface
Keep dictionary source separate from AI; label actual source, language direction, no-match and cached states. Preserve Thai pronunciation alongside the word. Do not auto-submit an AI request for a dictionary miss. Import and index on a worker; do not expose buttons for unsupported formats or claim catalogue links are integrations. Retain user-edited vocabulary and source attribution independently of installed packs.

## Compact lexical inspector (word panel)
See WORD-PANEL.md. Avoid repeating title, pronunciation, dictionary labels or context. Render actual senses individually, with details collapsed. Inline selection replaces modal meaning selection. Default inspector height 46%; no filled footer buttons. Preserve established dictionary ordering and make the distinction between lookup and contextual AI explicit.

### Thai reading aids
Word separation is optional and display-only. Preserve the original text and map lookup, selection, copying and playback offsets back to it. Use spaces, not word cards. Never claim estimated segmentation is infallible. Offer a clean reader preset explicitly rather than silently replacing a reader's saved preferences; paragraph controls hidden from the margin must remain accessible through Reading tools.

### Phases 4–6 reader refinements
The reader should prioritize the text: one toolbar row, neutral canvas, unobtrusive optional margin menus, slim typography and preserved user appearance choices. Reading mode and Auto AI live in Reading tools. Show contextual dictionary ranking as a heuristic, never as authoritative disambiguation. Reference pronunciation must disclose unknown/ambiguous words rather than invent a phonetic form. Use custom confirmation sheets for high-friction reading actions; retain accessible 48dp targets. Validate on a device before claiming visual quality.

## Native foundation: typography and icons

Use the shared `EditorialType` for text surfaces; reader typeface choices are language-specific and live. Default Thai is Noto Sans Thai Looped, with Noto Serif Thai and modern Noto Sans Thai as alternatives. Latin default is Noto Sans, editorial serif is Noto Serif. Preserve regular/medium weights, proper Thai mark clearance and Latin pronunciation diacritics. Do not hardcode unrelated font families in new screens. Use the shared Lucide vector mapping, 24-unit viewport, 1.65 stroke, 18–20dp display size and 48dp touch target; avoid arbitrary emoji and drawn icons for controls. Use mature native component behaviour where appropriate, keeping our custom editorial appearance. See NATIVE-FOUNDATION.md for scope, provenance and acceptance gates.

### Read destination and colour continuity
Read is a searchable book-selection destination, never an implicit open-book action. Explicit selection restores the saved paragraph; leaving the reader returns to the shelf. Library remains the collection management destination. Neutral graphite/ivory surfaces, blue selection and slate-blue learned words replace legacy green. Migrate old green preferences once across both modes, without deleting reading data or unrelated preferences; custom colour and wallpaper remain opt-in.

## Personal dictionary and AI review
Personal preferred sense appears before external sources; additional senses are retained, collapsed where practical. One explicit user approval per changed entry. Distinguish retrieved references, AI suggestions and user approvals; do not label AI output as independently verified. Do not accept model-invented citation URLs as references. Free-only dispatch must fail closed for unrecognized models, without silent provider fallback. All new controls need real behavior, compact native sheets and device acceptance testing.

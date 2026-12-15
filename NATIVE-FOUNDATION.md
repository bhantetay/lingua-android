# Native interface foundation — typography, icons, platform interactions

Baseline: Lingua_Phases_4_6_update.zip. Cumulative update, existing application ID, signing, data formats and GitHub workflow unchanged. No APK built here.

## Typeface system

- New `EditorialType` centralizes cached native typefaces, using Noto Sans (regular 400 / medium 500) for Latin UI and Noto Sans Thai Looped for Thai text. Noto Serif is used for editorial book titles; Thai titles can use Noto Serif Thai. A dedicated Latin typeface span keeps the romanization adjacent to Thai vocabulary headwords clean and readable. Native system fallback remains available for other scripts. Explicitly saved font selections are preserved.
- Reader > Aa > Fonts > Thai: Editorial, Noto Sans Thai Looped, Noto Serif Thai, Noto Sans Thai (modern loopless), system options, custom import. English and supported Latin-script languages: Editorial, Noto Sans, Noto Serif, system options, custom import. The picker shows rendered specimens and selected checkmarks; choosing a typeface uses the existing live reader refresh. Editorial is the default when no preference is stored; Clean reading preset now selects Editorial. Existing System selections are respected until changed.
- Font acquisition: `app/tools/visual_assets.py` resolves one Google Fonts repository revision at build time, downloads five upright TTFs and corresponding OFL notices, then records URLs and SHA-256 hashes in packaged `assets/notices/visual-assets.json`. The source archive contains the generator, not font binaries. Future clean builds can select newer Google Fonts revisions; freeze a verified revision once the first CI build succeeds. No runtime font downloads are needed. The generated assets are under app/build, not source control.

## Icon system

- Actual Lucide release 0.456.0 SVG geometry is fetched by the build generator and converted into native Android VectorDrawable XML. 23 icon assets are defined; the existing Glyph view maps navigation, library, dictionary, reader and sheet controls to this common set. Play/pause and previous/next sentence controls now also use it. One 24-unit viewport, 1.65 stroke, round joins and caps, 20dp nominal visual size, 48dp touch target. Dictionary inspector uses 18dp icons within the same touch target. Text actions such as Save and Aa remain text where clearer.
- The generator preserves upstream license notices, including Feather attribution contained in the Lucide license. Settings > Typography & icon credits provides links and packaged notice text. The provenance file records derived vector hashes. Some legacy text symbols and platform menus remain outside this first icon migration.

## Mature native components

- AndroidX RecyclerView 1.4.0 for vocabulary: one native scrolling list with a header containing review controls, search and filters. Only visible/near-visible row containers are attached; existing vocabulary row binding and all saved data remain intact. Search results are no longer limited by the old Show more pagination. A debounced filter updates the rows without rebinding the header. Performance still needs profiling on large dictionaries.
- Material Components 1.12.0 BottomSheetBehavior with CoordinatorLayout and NestedScrollView for shared option-menu sheets. Supports swipe-down dismissal and nested scrolling, retaining Lingua's own colors, typography and geometry. Existing in-reader dictionary and appearance panels remain nonmodal split views, using their prior anchoring and drag implementation. Forms and confirmation sheets have not yet been migrated to Material behavior.
- No Jetpack Compose migration, JThaiNLP, LATTE/ONNX, Readium, Room, Media3 or WorkManager integration in this release. Those need separate compatibility, data migration, licensing and performance acceptance gates. Do not present as integrated.

## Upstream sources

https://github.com/google/fonts (Noto OFL text per family); https://github.com/notofonts/thai ; https://github.com/lucide-icons/lucide/releases/tag/0.456.0 (ISC and Feather notices); https://developer.android.com/jetpack/androidx/releases/recyclerview ; https://github.com/material-components/material-components-android .

## Validation and limitations

Offline Python asset-generation fixture suite: 3 tests (all primitive conversions, rejected unsupported SVG structures, simulated five-font/23-icon output with provenance). This does NOT verify real upstream downloads, glyph coverage, official SVG compatibility, Android resource compilation or rendering. Eleven existing JVM suites passed, including segmentation, dictionaries, pronunciation, review, spacing, reader window, alignment, backup, speech and prefetch. Java syntax and XML parsed. No SDK/Gradle or external network available in the execution environment; CI will be the first live build. New dependency resolution, font shaping, drag behaviour, recycled list focus/scrolling and UI appearance require device testing.

Device acceptance: select each Thai font and Noto Sans/Serif for English and confirm actual passage changes without losing position. Check Thai tone marks, romanization diacritics and font scaling. Check glyph size/color in light/dark UI. Scroll/filter/save vocabulary, verify old data and pronunciation. Open option menus, scroll longer lists, swipe down, tap outside, and test back. Test small screens and rotation; verify the reader's live appearance and dictionary still work. Audio play/pause and sentence skip must retain behavior. Test offline launch and credits. Keep the same signing configuration.

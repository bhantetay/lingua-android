# Lingua development guide

Applies throughout this repository. Keep changes focused and preserve existing installations, offline reading and user choices. Start with git status and inspect the affected paths and their callers. Avoid broad reformatting of the densely written Java files. Keep unrelated user changes intact.

## How to interpret the project

- Use the opening **Editorial design system 2.0** section of DESIGN-STANDARD.md for visual decisions. It explicitly supersedes conflicting historical sections. Cross-check EDITORIAL-UI.md, NATIVE-FOUNDATION.md and READ-SHELF.md for implementation details.
- Use CLOUD-BUILD.md and the checked-in GitHub Actions workflow for distribution. README.md and COMPLETE-UPDATE.md contain historical setup and feature snapshots. For example, the README's TXT-only description predates BookFormats. Check source and tests before reporting current capabilities.
- Consult PHASE-1.md, PHASE-2.md, PHASE-3.md and PHASES-4-6.md for behavior and device acceptance checks. QUALITY-AUDIT.md connects settings to consumers. Treat past validation reports as scoped to their revision. Document behavior changes and remaining gaps alongside the relevant feature.
- For reader work see LIVE-APPEARANCE.md, THAI-WORD-SPACING.md and WORD-PANEL.md. For lookup and study see UNIVERSAL-DICTIONARIES.md, DICTIONARY-STUDIO.md and PERSONAL-DICTIONARY.md.

## Architecture and compatibility

- Single Android application module, Java 17, native framework Views with AndroidX and Material. Preserve org.lingua.reader, min SDK 26, compile/target 35. Check API availability on Android 8 even when code compiles on a newer SDK.
- Under app/src/main/java/org/lingua/reader, MainActivity owns programmatic screens, reader state, lifecycle, preferences and orchestration. Reuse existing view builders, sheets and theme helpers. Keep separable algorithms in small package-level Java classes with standalone tests. Avoid unrelated framework or storage migrations.
- Keep network, parsing and large file work off the UI thread. Apply results on the UI thread only if the originating book, selection, profile and screen are still relevant. Invalidate queued work on navigation and configuration changes. Release speech and other lifecycle resources.
- Preserve private book files, vocabulary JSON, preference keys, reading positions, corrections, cached translations and existing explicit style overrides. Read older records with compatible defaults. Test migrations against populated data. Keep backup imports additive and collision-safe. Preserve BackupArchive's allowlist, size and path checks and credential exclusions.
- Keep book and dictionary parsing bounded. Treat files and downloaded content as untrusted. Preserve chapter order, source text, parallel alignment and attribution. Check BookFormats, ParallelAlign, DictionaryFormats, StarDictionary and LocalDictionaries before adding formats. Preserve source licenses and language direction.

## Editorial interface

- Use Design, EditorialType and ReaderPalette. Use the dark interface throughout. Keep legacy day preferences stored but inactive. Use the shared canvas, surface, ink, muted, accent and line tokens. Apply reader-specific choices independently. Use whitespace, thin rules and typographic hierarchy. Avoid pills, nested rounded cards, decorative shadows and tinted navigation plates.
- Use 20dp screen insets, 6dp control radii, 16dp sheet radii and 48dp button/row targets. Keep the drag grip a dedicated gesture area. Use sp for text. Title 24 regular, section 16 medium, body 14, secondary 13, caption 11, headword 20. Thai and translation defaults are 20/14sp. The explicitly applied Clean preset has its own values.
- Use sans-serif UI text with Thai fallback. Reserve display serif for Latin book titles and covers. Respect script-specific reader fonts and Android font scaling. Never add Thai letter spacing. Allow wrapping and check marks above and below the baseline.
- Use underlined tabs, chevrons only for deeper navigation and filled actions sparingly for primary commitments. Prefer custom sheets for secondary choices. Preserve OS pickers, permission flows and destructive confirmations. Respect reduced motion, accessibility labels, system bars and keyboard insets. Every setting needs a working consumer.
- app/tools/visual_assets.py generates Noto fonts, Lucide vectors and notices at build time. Keep license metadata and offline runtime availability. Edit generator inputs instead of generated files. Avoid proprietary assets.

## Reading, lookup and learning

- Preserve continuous windowed rendering (ReaderWindow), original and parallel modes, and paragraph/character anchors through live reflow. Keep reader and inspector mounted together. Check progress after restart. Keep current paragraph tools reachable when margin menus are hidden.
- Natural Thai spacing is the default. Subtle and Spaced are display transformations. Use WordSpacing's UTF-16 mappings for taps, explicit copy, anchors and selection/speech highlights. Keep original text for storage, translation and queries. Preserve ICU segmentation, compound assistance, manual corrections and long-press selection. Keep ThaiReading tone, vowel length, alternatives and uncertainty visible. Avoid claiming linguistic accuracy from synthetic tests.
- Keep compact inline senses, part of speech, source credit and expandable details. Allow inline sense selection. Show the personal preferred sense first and retain alternatives and external evidence. Ranking suggests possibilities. Preserve manual readings and review scheduling.
- Use PersonalLexicon identity rules including trimmed NFC, case, script and ordered canonical language pair. Never silently merge duplicates. Preserve unrelated senses and up to 12 revisions with provenance. Invalidate review status after manual edits. Keep AI proposals editable and require explicit approval before replacing a meaning.

## Privacy, costs and updates

- Keep local reading and installed dictionaries usable offline. Protect BYOK credentials with Android Keystore and AES/GCM. Keep secrets, tokens and private texts out of logs, commits and exports. Use HTTPS and send only the context needed for the chosen action. Wiktionary evidence requests use the headword alone.
- Route AI calls through Ai.ask. Preserve separate provider profiles, consent, bounded prefetch and batch limits, cancellation and context-sensitive cache keys. Enforce Free models only at dispatch across all paths, including comparisons and background requests. Preserve the OpenRouter free allowlist and zero-price constraints. Never silently fall back to paid calls. Keep bulk review user-driven.
- Preserve update validation, private release access and browser fallback. Keep FileProvider scoped to cache/updates and installation user-controlled. Never uninstall or clear data to work around a signing mismatch.

## Build and verify

Run from the repository root with JDK 17 and Python 3. These offline checks use a temporary class directory and do not install anything.

```bash
set -e
classes=$(mktemp -d)
javac -encoding UTF-8 -d "$classes" -sourcepath app/src/main/java tests/*.java
for file in tests/*Test.java; do
  java -ea -cp "$classes" "org.lingua.reader.$(basename "$file" .java)"
done
python3 -B tests/test_visual_assets.py
```

- Add regression cases for changed logic. tests/benchmark_thai.py is a separate benchmark. Distinguish algorithm tests from corpus evaluation and Android behavior.
- For APK builds use Gradle 8.9 (no wrapper checked in), Android Gradle Plugin 8.7.3, SDK platform 35 and build-tools 34.0.0 as in CI. Provide Python 3, Git and network access for dependencies and visual assets. Run `gradle :app:assembleDebug` and `gradle :app:lintDebug` when equipped. A debug signature generally cannot update a release installation. Use an emulator or separate test device for debug builds.
- Check `adb devices -l` and select the intended serial when multiple devices are present. For UI changes inspect actual phone screenshots, gestures, dark appearance under both Android system themes, large text, rotation, insets and back behavior. Exercise Thai selection, spacing, speech with and without a voice, lookup, saving, offline reading and restart. Test affected import, backup, upgrade and AI paths with disposable data and authorized services. Report what ran and what remains unverified.
- **A push to main can publish a signed APK**, including documentation-only pushes. Manual dispatch also targets main. Keep release actions intentional. Preserve permanent PKCS12 signing, run-number versioning, apksigner verification, stale-commit protection and the Lingua.apk asset name. Never commit signing material or run setup-termux.sh as routine setup for an existing repository. Check the final diff and status before handing off.

## Owner-approved update workflow

For completed Lingua app updates requested by the owner, automatically test, build, publish and install during the task. The owner has authorized this workflow without separate confirmation for each routine update. Respect later instructions to defer release. Keep drafts, unrelated changes and standalone documentation edits out of automatic releases.

1. Review the diff and tests, check the local build, investigate new failures and disclose outstanding issues. Check origin/main before pushing the intended changes to main. Never force-push.
2. Wait for Publish Lingua APK to succeed for that exact commit. Download its signed Lingua.apk from the corresponding private release. Verify package, version increase and signer against the installed app.
3. Target the owner's connected Honor X6a explicitly by ADB serial. Install with adb install -r, preserving app data. Never uninstall, clear data, downgrade or substitute a debug APK. If unavailable or incompatible, report the pending step.
4. Launch Lingua, check installed version and activity health, and report the release link, device result and any unverified behavior.

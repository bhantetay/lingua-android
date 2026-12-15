# Phases 4–6 — Thai reader and reliability pass

Baseline: Lingua_Thai_Reading_update.zip. Cumulative patch; app ID, Gradle configuration, existing signing and release workflow unchanged. No APK produced in this environment.

## Implemented

- Offline dictionary-assisted segmentation: load distinct Thai headwords in the dictionary worker at launch and on pack install/removal; cap at 250,000 entries. Dynamic programming chooses among ICU boundaries, including conservative curated compounds and user-corrected vocabulary. Does not split an ICU token automatically. Unknown words retain ICU boundaries. This is an independent Java implementation, **not** a port of NewMM or AttaCut.
- Per-passage correction: Reading tools > Correct Thai word boundaries. Add/remove `|` markers without changing a single original character. Reject splits inside combining marks or surrogate pairs. Persist keyed by book ID and SHA-256 of original text. Restore automatic boundaries available. Full backup includes correction preferences; merge restores only new books/sample, as with reading positions. Validation is not proof of Thai linguistic validity.
- Meaning ranking: stable within dictionary source; rank by English lexical overlap with the available paragraph translation (no new network request). Original dictionary meanings remain unchanged, and label discloses method. Not semantic disambiguation. No ranking if no English translation is available.
- Phrase drill-down: existing phrase lookup stays exact; when selection spans multiple lexical ranges, More > Look up individual words. Component results are separate entries, not attributed to the phrase.
- Thai reading assistance > Reference pronunciation line: unique Wiktionary-derived readings or user-entered readings only. Missing/ambiguous words remain in Thai brackets. This is a separate paragraph-level line, not true interlinear layout. Existing vocabulary pronunciation/tone display retained.
- Reader: one-row toolbar; Original/Parallel and Auto AI moved to top of Reading tools, with consent retained. Hidden paragraph margin menus default ON for new preferences; old preferences respected. No additional rounded cards; reduced line spacing, smaller initial inspector height, flat actions. User can apply existing Clean reading preset to reset old colors. Custom confirmation sheet for automatic AI and pronunciation download/removal; custom progress sheet for dictionary indexing. Other legacy dialogs retained.
- Settings fixes: matching default for hide-margin-menu switch, explicit conditional icon-size label, refresh spans when segmentation setting changes, language-specific reader tools, nonempty contextual menus, disable Save when no dictionary/AI results (manual editing still in More). Reader's toolbar and body are restyled on initial open.
- Full backup now includes exact passage corrections. No API keys or signing data included.

## Open-source strategy and benchmark

Reuse Android ICU, AndroidX Core, jsoup, PDFBox-Android, RE2/J and established dictionary datasets already in the application. Review upstream licence and attribution before adding new code/data. PyThaiNLP (Apache-2.0 code; separate corpus terms), JThaiNLP (Apache-2.0), AttaCut and Noto Thai (OFL-1.1 fonts) are candidates. See https://github.com/PyThaiNLP/pythainlp , https://github.com/PyThaiNLP/JThaiNLP , https://github.com/PyThaiNLP/attacut and https://github.com/notofonts/thai . No new upstream code or font files are redistributed in this patch.

`tests/benchmark_thai.py` compares PyThaiNLP NewMM and optional AttaCut on a user-supplied UTF-8 gold corpus (one annotated passage per line, `|` between tokens, retain original whitespace). In a separate Python environment install `pythainlp` and optionally `attacut`, then run `python tests/benchmark_thai.py corpus.txt`. Metrics: micro boundary precision, recall, F1, runtime and failures preserving source. The external engines are not installed here, so the benchmark has not been executed; this is a harness, not a benchmark result. Need representative licensed gold Thai prose including Buddhist literature, and a device-side ICU/app export adapter to compare all engines fairly.

## Validation and acceptance gates

JVM tests: 11 suites, including 16,226 new segmentation assertions and 3 ranking assertions; previous alignment, backup archive, dictionary format, reader window, prefetch, speech, review, pronunciation, sense and spacing suites passed. All 29 Java files parsed using JavacTask.parse, XML parsed, Python benchmark syntax checked. Android types/resources not compiled; no emulator/device or live external data/API tests performed.

Phone checklist: install over Phase 3/Thai Reading; apply Clean reading preset only if desired; inspect light/dark reader; switch Original/Parallel; start/stop Auto AI; open paragraph tools and long-press phrase; install/remove dictionary pack then check changes; correct boundary, restart and reset; look up เรียน in sample third paragraph and check contextual ranking; enable reference pronunciation line before/after dictionary download; verify selected words and audio highlights track original offsets; save/edit vocabulary; export/import backup on a disposable test instance; update APK without data loss; test font scaling, rotation, TalkBack, long books, memory and offline.

## Outstanding (not complete)

Neural segmentation, independent corpus benchmark, comprehensive semantic sense ranking, full Thai pronunciation verification (especially names and Pali terms), true interlinear transliteration, font pairing on-device, screen-by-screen visual reference and implementation across all screens, spring/navigation gestures, remaining stock dialogs, playback visual audit, large-book profiling, end-to-end AI/cost, backup/update, accessibility and dark-mode tests. Do not declare phases complete until these pass. No 100% linguistic accuracy claim.

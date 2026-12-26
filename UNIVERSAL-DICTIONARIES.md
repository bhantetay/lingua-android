# Universal dictionary engine — implementation and device acceptance

Cumulative patch based on Lingua_Quality_update.zip. No changes to application ID, Gradle signing or GitHub workflow. The new SQLite files live in private app storage and are separate from saved vocabulary. Dictionaries are optional downloads, not bundled data. No API keys or AI requests are required for offline lookups.

## Sources and attribution

- LEXiTRON by NECTEC, Thai → English and English → Thai. Uses the cleaned UTF-8 XML mirror at https://github.com/brianbv/lexitron-data (telex.utf-8 / etlex.utf-8). Official dataset: https://opend-portal.nectec.or.th/en/dataset/lexitron-2-0 . Licence: https://github.com/brianbv/lexitron-data/blob/main/LICENSE.txt . The complete English licence is downloaded and stored with each installed index, and can be viewed in Source & licence. Required acknowledgement is displayed in app: “This product is created by the adaptation of LEXiTRON developed by NECTEC (http://www.nectec.or.th/).” Lingua is not endorsed by NECTEC.
- Wiktionary contributors via Kaikki/Wiktextract, Thai → English. Source https://kaikki.org/dictionary/Thai/index.html ; licence https://en.wiktionary.org/wiki/Wiktionary:Copyrights ; CC BY-SA. Source IPA is displayed as source data, not merged into the verified pronunciation system. Custom JSONL imports must use the edition whose gloss language matches the selected target.
- FreeDict, WikDict, Digital Pāḷi Dictionary, and Longdo are links to their catalogues, not bundled packs or API integrations. Review individual licence terms before import. No claims of support for every dictionary or language pair.

## Reader

Dictionary mode is the default (change under Settings → Dictionaries). Tap Sources to choose all installed matching packs or one particular pack. Lookup uses normalized exact headwords and preserves tone marks, selected language direction, separate senses, source, and available part-of-speech and lexical details. If there is no match, a saved entry or clearly marked starter glossary may appear; otherwise the panel displays the missing-entry state. AI is separate and requested explicitly. Existing Thai pronunciation display and data are preserved. Save selected meanings to existing vocabulary, with consulted-source metadata. This metadata records sources consulted, not independently verified authorship of the user's edited definition.

## Import formats

- TSV/CSV UTF-8: headword, meaning, optional POS, optional details. CSV quoted fields and line breaks supported; optional header `word,meaning,pos,details`.
- TEI/XML (including gzip): basic `entry`/`orth`/`def` and translation `cit/quote`, POS and pronunciation. External entities blocked. Complex TEI variants may need conversion; example citations are not definitions.
- Wiktionary JSONL (including gzip): `word`, `lang_code`, `pos`, `senses[].glosses`, optional usage tags and source IPA. Not an arbitrary JSON importer.
- StarDict ZIP: one pack, .ifo + .idx + .dict or .dict.dz, 32-bit offsets, single-field m/h/g. HTML/Pango rendered as plain text. No .syn aliases, images/audio, multi-field or 64-bit index support; no tar.xz, MDict/MDX support. Repackage or convert compatible downloads to ZIP or TSV externally if needed.

The custom import form requires name, source/target ISO codes and source/licence. Users retain responsibility for licensing their imports. Dictionary downloads use HTTPS and bounded input, are processed off the UI thread, and replace a pack only after a successful index build. Raw and temporary files are cleaned on normal completion/failure. Source mirrors are not version-pinned or checksum-pinned; no remote data payload has been verified in this environment. Exact lookup only; no general inflection or semantic matching. SQLite indexes are not in the current portable backup; download/import again after restore. Import progress is indeterminate and not user-cancellable yet. Large packs may take time and disk space. Up to 60 results per pack per lookup.

## Tests performed

19 JVM dictionary parser/normalization/StarDict checks on synthetic fixtures; existing 1,600 alignment, 407,875 prefetch, 1,000 speech chunks, 32,580 reader window, 14,604 review scheduling, backup and Thai reading tests passed. JDK parser checked 14 Java files; XML parsed. No Android SDK build or actual UI/network tests. Synthetic XML uses documented LEXiTRON schema; live remote files and their format compatibility still need testing.

## Acceptance on Android

1. Install signed release over current app; verify existing books, review schedules, pronunciation and API settings are intact.
2. Settings → Offline dictionaries → Thai → English → Download. Confirm installation succeeds and full licence is viewable. Repeat English → Thai and Wiktionary Thai → English.
3. In Thai sample, tap known words in airplane mode. Confirm definitions have named source, no API request, source switching works, meaning selection saves and Thai pronunciation remains next to word.
4. Create English → Thai book and check reverse lookup. Missing words must not show results from the wrong language or request AI automatically.
5. Import synthetic TSV and a compatible StarDict ZIP, verify multiple senses, remove pack and confirm saved vocabulary stays. Test failed download, corrupt import, and refresh preserving previous pack.
6. Switch AI/dictionary tabs quickly; stale results must not replace current word. Test navigation, large font, dark mode and rotation.
7. Confirm lookup default preference changes the initial panel. AI paragraph translation unchanged. Validate real-device rendering, speed and accessibility before claiming product quality.

### Finding a dictionary

Settings → Languages → Download dictionaries lists the current direction first. Browse all languages searches the included catalogue by source language. The catalogue includes Kaikki (including Sinhala, published under Sinhalese) and recommended WikDict TEI files. The catalogue is a snapshot, so live availability, coverage and pack size vary. Import a local dictionary when a direction is missing. Downloads use the same size limits, transactional indexing and source credits as existing packs. Only installed extra packs participate in offline lookups.

### Optional Pāli → English

Lingua offers a separate offline adaptation of [Digital Pāḷi Dictionary v0.4.20261124](https://github.com/digitalpalidictionary/dpd-db/releases/tag/v0.4.20261124) by Bodhirasa Bhikkhu, [DOI 10.5281/zenodo.22979413](https://doi.org/10.5281/zenodo.22979413). The adapted dictionary data is distributed under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/). Keep the attribution, non-commercial restriction, licence and change notice with redistributions.

The optional index selects English glosses, grammatical information, literal meanings, constructions and roots. It links inflected forms in Roman, Sinhala, Thai and Devanagari scripts, normalising case, joiners and ṁ/ṃ. It does not include the full DPD website, all examples or inflection tables. Personal meanings and explicit dictionary preferences remain first. For Pāli → English, DPD precedes other installed offline sources by default. Open Settings → Download dictionaries → Digital Pāḷi Dictionary to see attribution and search. The 22 MB download uses 98 MB of private storage. Removing it leaves personal vocabulary intact. The APK contains no DPD database.

In word search, inflected DPD results display a headword when it differs from the query and whenever the lemma changes. Pāli → English and pairs unsupported by the on-device translator prioritise dictionary results. For unsupported pairs, use Choose a translator to explicitly select a different provider.

Reader fallback applies only to the initial tap with automatic Gemini lookup enabled and the Translation action available. A manual return to Dictionary stays there. Pāli → English ranking uses the available word translation, parallel passage and a local cue for the teaching of the Buddha. This is a heuristic. It keeps source order, personal preferences and alternate senses. Late replies do not reorder expanded details or an active selection.

## Sinhala → English

Optional direct downloads in Settings → Download dictionaries. No data is bundled or mirrored. Open Sinhala Database (https://github.com/ipmanlk/OSDB, sn2en.json) is linked by the MIT-listed OSDB Project (https://github.com/ipmanlk/OSDB-Project). The data repository lacks a separate licence. Do not redistribute that database without clarification. The second download uses Wickramasinghe and de Silva’s filtered V2 parallel pairs (https://github.com/kasunw22/sinhala-para-dict, MIT), reversed and filtered for obvious noise. Treat these as suggestions only. Both files are version pinned and checked before indexing. Updating either requires a new hash and a parser check.

Exact lookup precedes a small set of Sinhala suffix candidates within each dictionary. A possible base form is labelled and never changes the original selection. Paired suggestions come last and only match exact forms. Homographs and base forms can still be wrong. Test SinhalaDataTest with Gson 2.11 on the classpath and optional file arguments sn2en.json and En-Si-dict-filtered-V2.tsv.

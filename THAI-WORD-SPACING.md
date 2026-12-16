# Thai word spacing and clean reader preset

Based on the Editorial UI source. No signing or build workflow changes.

- Aa > Thai word spacing: Natural (unchanged text, default for existing installations), Subtle (thin spaces), Spaced (normal spaces). Display-only spacing uses existing Android ICU segmentation, with a restricted common compound list in assisted modes. It does not implement PyThaiNLP or a neural tokenizer. Boundaries are estimates and can be wrong. Long-press selection remains available.
- WordSpacing maps UTF-16 display offsets back to original text. Lookup, selected-word highlights, scroll anchors, speech highlights and explicit Copy use that mapping. Other system selection actions may operate on displayed text. Stored books, translation input and dictionary queries remain unchanged.
- Aa > Clean reading preset: explicitly resets current reading mode colors and wallpaper, both current language fonts/sizes/alignments, and global reader spacing preferences. Sets 18dp side margins, 12dp paragraph gaps, no dividers, 18.5sp Thai/13.5sp translation, and hides repeated margin menus. Current paragraph actions remain available under Reading tools > Current paragraph tools. The margin menus can be restored under Aa > Paragraph. Does not remove books or words. Existing custom settings are unchanged until applying the preset.
- Validation: 6,000 generated spacing/offset cases plus two edge cases, Java syntax parse, XML parse. No Android SDK or device execution here. Tests do not measure linguistic segmentation accuracy. Device acceptance: toggle all modes while reading, tap multiple Thai words, select and copy phrases, check speech highlights and scroll anchoring; toggle margin menus and use Current paragraph tools; verify both appearance modes.
- Future: compare dedicated Thai tokenizers on learner texts and Dhamma passages, handle ambiguous boundaries and user corrections, integrate a suitably licensed context model on-device after measuring speed/accuracy.

## Bars

Aa → Word spacing and Settings → Thai reading assistance both offer Bars. Each eligible boundary uses the same single display position as Subtle. A short scaled rule paints over that position. Original punctuation, existing spaces, source offsets and other modes stay unchanged. The generated mapping checks cover all four modes, including boundaries beside glosses. They do not measure segmentation accuracy.

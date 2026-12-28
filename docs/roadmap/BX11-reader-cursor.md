# HayBook reading cursor
- Existing TTS onRangeStart drives the exact saved offset. The reader may cycle active range, rendered line, sentence and off. Visual start/end are separate from resume state.
- Line mode uses actual Compose text-layout line starts with safe fallback, sentence mode uses locale BreakIterator. Search hit remains exact regardless of tracking mode.
- Pause keeps the last valid position. Invalid range, surrogate-split and out-of-chunk callbacks rejected; no synthetic timestamps for engines that omit ranges.
- Profile-specific mode with transient guest, existing tracking preference compatibility. Actual TTS engine/device behavior still needs validation.

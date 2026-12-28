# PX25 — Film/dizi sahne işaretleri

The Player tools/Kütüphane, thematic film/series metadata panel and classic information dialog now open a native scene-mark dialog for the current seekable film or episode. Capture the timestamp at the button press, optionally add an 80-character note, explicitly save or cancel, seek to an existing timestamp, or confirm deletion. Up to 24 marks per media identity and 256 total. No automatic deletion at quota. A near-duplicate within one second is refused; malformed stored records are not overwritten.

Main profile only, with fresh Player-module, parental-content, controls lock, current native MediaItem ID, active stream and prepared tag checks before capture/save/delete/seek. The saved data consists of an opaque content identity digest, position, duration and user's note; no source URI, credential, raw identity or prepared token. Storage is a separate local preferences file; source/favorite export and Android auto-backup do not include this file. No network, PWA synchronization or remote publication. No claim of separate encrypted note storage.

Live TV/radio, dynamic/archive/timeshift, YouTube web engine, ephemeral shared files and recordings aren't supported. Changed duration is checked within a small tolerance, and new preparation invalidates drafts; identical-length changed editions under a reused catalog identity can't be detected. An ended movie can seek back, but marking its end is disabled. No global cross-content bookmark library/cleanup yet.

Three new source integration contracts red→green. Four pure Kotlin/JVM tests authored for identity, captured time, stale preparation, duration/seek and limits; not executed without native compiler. Full Android build and physical TV/phone, D-pad and runtime seek tests pending.

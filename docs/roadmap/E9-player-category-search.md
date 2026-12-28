# E9 — HayPlayer kategori/sezon bulucu

PX04/PX21 search usability follow-up. The old category dialog was unreachable:
no caller set categoryDialog to true. The existing content search now has a
single distinct “Kategori bul ve seç” / “Sezon bul ve seç” route, without adding
another duplicate toolbar icon. Searches visible categories against both the
translated title and original provider label, using existing Turkish diacritic
and multi-term matching. The list retains pin/season order and displays result
counts and current selection. Hidden categories remain unavailable. Selecting a
category clears the previous content query (clearly explained before selection),
updates the actual channel list and restores browsing focus. Search query remains
session-only and resets on opening, no network or new permissions.

Three new JVM policy tests (Turkish and multilingual aliases; stable order,
invisible keys and bounded literal query) passed red/green in the previous cloud
session. Actual Atlas fixture instrumentation extends real Player search interaction
and channel list verification. Physical runtime remains pending.

PX04 last-category restore is still separate and not claimed.

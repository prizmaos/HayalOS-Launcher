# E8 — Kaydırılabilir Player kategorilerini sabitleme

PX04 partial: favorite category pinning added (last-category restore remains a separate item).
Existing category visibility and category list/filtering are unchanged. Player settings >
Favoriler > Kategori görünürlüğü ve sabitleme has one star action per eligible category.
Selected categories are placed immediately after fixed All/Favorite shortcuts in every
Player layout sharing visibleCategoryItems. Unpinned order remains stable. TV, radio,
film and series catalog pins are independent; episode/season order is not changed.
Each mode remembers the newest eight pins, with explicit unpin. Hidden or missing
categories cannot be injected into the visible catalog. The stored local preference
uses SHA-256 category identity rather than raw provider names.

Tests: three new pure JVM policy tests cover priority, mode isolation, season
ordering, visibility, malformed data, max size and unpin. Existing real-content
instrumentation test extends actual Player setting flow to toggle the pin.
Native Android runtime and new screenshots require a connected/emulated Android TV.

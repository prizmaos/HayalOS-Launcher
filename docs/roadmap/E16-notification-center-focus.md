# E16 — Bildirim merkezi ve Player odak modu

NB01 (partial): the real notification center now offers live Tümü / Okunmadı / Okundu filters intersected with the existing app facet, per-facet counts, scoped “Görünenleri okundu say” and a per-item read/unread action. The state is HayalOS local read state, not Android-wide read synchronization. Filters are page-session choices; original history and global clear behavior remain unchanged. Fixed empty-state copy and distinct list focus scope for each facet.

NB09 (partial): opt-in “Player odak modu” under Bildirim ve izin merkezi suppresses HayalOS heads-up overlays while the HayPlayer route is active, including IPTV settings. Existing behavior is unchanged by default. Notifications still arrive into the center; the suppressed queue is not replayed later. This is not Android Do Not Disturb and does not prioritize critical notifications.

Queue lifecycle: hidden center/quiet player/disabled card stops collection and clears current, resume starts at the current event sequence. Active cards/queue entries are revalidated against current notification identity, read/mute status, media exclusion and listener connection/access. Only explicit local test notices are allowed without listener access. Deduplication keeps latest snapshots and caps pending notices at 20. A stale click is rechecked before app launch. This does not remove existing persisted notice history or affect phone synchronization or OS overlays.

Three source contract tests red→green, four pure JVM test cases added but not yet executable without the native toolchain. Device behavior, notification permission lifecycle, D-pad focus, size, and complete Android build remain to be verified.

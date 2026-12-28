# E10 — Son seçilen kategoriye dön

PX04 remainder, actual Player UX. Optional, default off, owner-only setting
under Player > Favorites > category visibility/pins: remember the last category
explicitly selected in each of TV, Radio, Film and Series catalogs within
the current Player session. Returning to a mode restores that category and
the first currently matching entry. A remembered category takes priority
over initial favorites when both settings are enabled. Explicit source opening,
deep-linked items, and episode/season selection retain their normal behavior.
The series catalog category is restored when returning from episodes.
Hidden/deleted/no-longer-matching categories fall back to the normal initial
catalog. Disabling, pressing clear, switching to guest/child or leaving the
Player clears the session-local memory. Only the opt-in boolean is persisted;
category names, source identity and playback details are not persisted.

Tests: three new pure JVM tests executed red then green for mode isolation,
explicit "All", hidden/missing categories, season isolation, disabled state and
clear. Actual Atlas UI fixture extended to select category via search and
switch Film -> TV to assert the restored real channel list; Android compile/run
pending from the combined E9/E10 builder. Existing source and JS checks run
separately. No release claim.

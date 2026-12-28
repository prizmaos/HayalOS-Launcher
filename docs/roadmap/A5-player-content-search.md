# A5: Content-aware local search (PX21)

Previously Player accepted literal names/category/description only and kept the old search
when switching TV/film/series/radio or opening a series, which could hide the next list.
The actual visible category now uses a single bounded Turkish multi-term search. Film and
series also match real source year, cast and director. Episodes accept provided season/episode
numbers or the existing strict title/group metadata parser; explicit "sezon 2 bölüm 3" uses
numeric equality rather than accidentally matching reversed values. S02E03/S2E3 supported
when metadata exists. No guessed actors, dates or episodes; no stream URL, token or
portal command is indexed. Results keep the chosen category/favorites/order, and do not
load or start a different stream. A new media/series scope clears the old search, including
return-to-series actions and back. The dialog shows the current type and actual result count,
with a clear button and a distinct empty-match state.

EPG title/category/description and channel+program terms, favorite list and multiview
picker use the same accent-insensitive policy without changing source/day/permission
scope. Search query limited to 100 characters, per-field normalization limited to 8192
characters. No search history or background network lookup. Existing player controls and
theme-specific layouts remain unchanged.

Three standalone JVM tests for actual policy and two red/green source integration tests;
full source/JS checks. Android Compose compile/device/D-pad, physical playback and
performance for large real catalogs are not yet verified.

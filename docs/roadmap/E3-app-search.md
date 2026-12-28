# E3: Turkish local app search (AP03 partial)

The previous HayApps filter searched literal display/package substrings; the separate Search
page searched only display labels. Both now match Turkish characters with or without accents,
and require each whitespace-separated term to match the real label, package ID or existing
app kind. Search page ranks exact names, prefixes and name matches ahead of package/type
matches. Category pages preserve the chosen ordering and filter only their existing scope.
Group editor and shortcuts use the same matching policy; eligibility and hidden/profile gates
are unchanged. Search is local, bounds query text at 100 characters, and writes no history.

This does not add a per-app nickname editor or falsely infer a new kind from a package.
Unit tests cover Turkish normalization, multi-field terms, rank and empty/punctuation cases.
Two source-contract tests check both actual entry points. Android Compose/device verification
and AP03 nickname support remain separate.

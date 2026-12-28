# E13 — HayBook yerel akıllı koleksiyon

BX05 partial. Under existing Book Filters, an actual local collection dialog
intersects selected file format, existing genre/language tags, opened/unopened
status and favorites. It reads existing library records and stored metadata only;
no remote content, inferred classification, deletion, or inferred completion.
Distinct IDs, stable Turkish title sorting, bounded six-item facet/results pages,
reset and real book opener. Filter choices are temporary to this dialog; persisted
user-defined collections, profiles, and advanced compound rules remain separate.

Two source-contract tests failed before implementation and pass afterward.
Three JVM behavior cases authored (not executed on this executor without Kotlin).
Native compilation/UI/device remain pending; no APK generated in this stage.

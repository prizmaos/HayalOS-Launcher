# SX21 backup inspection and scope
- Existing modern/legacy JSON restore is preceded by read-only structure and exact value-type validation, with size cap in UTF-8 bytes plus characters, no exposed keys/values, SHA-256 fingerprint, count by known section.
- Invalid optional section no longer converts to an empty replacement. Selected optional files excluded entirely; core (launcher/advanced/DataStore) remains a unit and is explained explicitly.
- Legacy restore is routed through modern protected-key filtering and rollback snapshots, preserving current advanced and DataStore values. Main-user gate rechecked before mutation; preview-only cannot restore. Existing safety copy retained privately.
- Scope is structural validation, not proof of authenticity or device compatibility. Background HayBook merge checks its own section type.
- Four source guards and 46 existing launcher source checks passed. Five new Android instrumentation tests authored; native compile and device run pending.

# D1 · HayBook library integrity (BX07)

Actual defect: HayBookLibrary.books filters missing files, and add/remove previously rebuilt the
persisted JSON using that filtered list, silently discarding metadata records for missing books on unrelated changes.
The visible reader still filters missing files. Record changes now preserve raw untouched JSON records (including
missing books) and reject a corrupt whole index rather than replacing it with a new list. Existing metadata, notes
and progress keys are not cleared. Hidden missing-file records can be found by a new explicit library audit.
The audit runs on device with cancellation, at most 2000 records and a 512 MiB hash budget. It reports missing or
unreadable paths, empty files, invalid recorded covers, missing author/title, and byte-identical files among
same-size candidates. It refuses paths outside the private HayBook folder, does not upload data, and never removes
or rewrites scanned files. Partial scans and limits are disclosed. It is accessible in the existing add-book dialog
and sidebar, without redesigning approved HTML layouts.
JVM file tests and Android persistence test cover actual behavior; CI required before release.

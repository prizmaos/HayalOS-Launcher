# HayBook sınav konu haritası

**Goal:** BX19: show actual per-topic correct, wrong and unanswered counts on completed exams; jump to the next missed question in each topic.

**Architecture:** A pure Kotlin topic aggregation preserves original session indices; the Compose result screen renders it only after completion. The existing source-provided explanation remains the only explanatory text.

**Constraints:** No new network/content, no stored new answer history, no changes to active exam scoring or source bank. Empty labels are Genel; mixed groups stay separate. Negative and missing answers are blank. No topic map before finishing.

- [x] Add behavioral JVM tests and source entry-point regression.
- [x] Run the source guard red before implementing.
- [x] Implement policy and result UI on existing question panel.
- [x] Run source checks, JVM tests if compiler available, document device-test boundary, save verified source.

Source regression red then green; full source/JavaScript checks passed. Pure Kotlin 2.2.10 / JUnit 4.13.2: 6 tests passed (3 new topic-map tests and 3 previous AP09 tests). Android/Compose build and device validation still pending.

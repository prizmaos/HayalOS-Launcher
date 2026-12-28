# D1 — HayBook local text search (BX14)

The library's existing search finds titles and authors. It did not search the text of an open book.
The new reader action **Metinde ara** searches only the exact locally loaded text pages, case-insensitively,
with at most 60 matches and 12 million UTF-16 code units scanned. It is cancellable on the background dispatcher
and stores or uploads neither query nor snippets. The preview is bounded and uses an exact UTF-16 offset;
opening a result invokes the existing reader jump, saves its real reader position, and highlights/scrolls
to the result even when continuous TTS tracking is disabled (without changing that preference).
Starting speech or navigating to another page clears the search focus.

These are actual reader pages, not printed edition page labels or EPUB CFI locators. Matches cannot span two
generated reader pages. Image-only PDF/CBZ/audio have no searchable text in this mode; existing text extraction
can create a separate searchable text book. No direct image OCR or ebook format support is claimed here.
R4.13 broader book map/chapter/thumbnail features and R4.11 EPUB locator remain independent.

The new source guard was red before implementation, now passes; existing launcher regression suite passes.
JVM tests cover offsets, Unicode case matching, result/scan limits, no-results and cancellation. Android compile,
JVM execution and reader/D-pad validation require the normal CI/device gates.

# Non-destructive PDF page margins
- In reader Ayar -> PDF kenarları, horizontal/vertical margin percentages may be chosen independently (0–15%) and expressly applied. Reset restores the entire rendered page.
- Uses BitmapPainter source rectangle rather than modifying the source file or allocating a second cropped image. Reading position and PDF page count unaffected; only real image-based PDF pages supported.
- Mode saved per current profile/book, guest transient. Reject stale book/profile and invalid configuration. True PDF text reflow and physical reader tests remain open.
- Group settings audit fixed exact expected row count from 423 to 425 / shelf 226 to 228 after adding 2 actual status toggles. It still tests every actual row for mutation, persistence, undo and matching search; explicit assertion for exactly 2 new rows.

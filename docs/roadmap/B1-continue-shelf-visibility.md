# B1 · Individual Continue shelf visibility (R1.03 / KI12)

Existing package-wide feed filters remain. All premium and HTML-reference layouts re-use the same
Continue content renderer; apply a view-only filter before choosing a cell, without changing geometry.
Long press on a real history card opens an item action dialog: hide from shelf, open existing appearance
editor or cancel. Retain original header/empty-card appearance shortcuts. Hidden entries can be restored
individually when still in current history, or all at once even when no longer in history. Preferences
are bounded to 500 SHA-256 identity values; main/child preference buckets independent, guest session only.
This is separate from actual watched data; no provider deletion, credentials, content or titles stored.
Does not claim the underlying history of other providers is fully profile-isolated.
Test real filtering, stable identifiers across title changes, provider distinction, persistence and
dialog actions. Require Android and signed release tests before main publication.

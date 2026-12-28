# E12 — Profil bazlı HayPlayer izleme geçmişi

P10 / SX20 privacy slice. Existing Player recent entries, last successful
entry, resume positions and watched metadata were read/written using the same
unscoped keys even for child/guest. Main preserves existing persisted data;
child now uses independent scope keys and SHA-256 identity for resume keys
(source+item length framing). Guest may use current-session recent navigation,
but has no persistent history, resume or last-success key. Profile change
creates a fresh Player session and disposes the previous composable subtree;
late recording/ready callbacks cannot write a different active profile.
Explicit watch history reads/clears/records reject a different active profile.
The continue shelf uses the matching history and resume scope; shared Android
Watch Next and mobile media history are only shown/used as recommendations for
Main, because OS-level records have no HayalOS profile identity. Detail window
resume cache is tied to the active profile. Clearing recent items affects only
that profile, not a separate resume-position reset or whole OS history.

Three pure JVM tests (legacy key compatibility, child hash separation, guest
no persistence) were run red then green. Actual Android fixture uses real
private SharedPreferences and profile transitions, checks cross-profile
read/clear/record isolation and restores original fixture state. Combined
Android build/device test pending. Existing historical Main data that may have
been recorded under previous shared behavior cannot be retrospectively
assigned to its author; no destructive migration/guessing. Profile PIN and
source access logic unchanged. No claim of full SX20 retention policy.

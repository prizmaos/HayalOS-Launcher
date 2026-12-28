# A4: Kanal bazlı EPG saat düzeltmesi (R2.13; P04/PX07 partial)
- Owner-only EPG program guide controls: ±30 min, reset, bounded ±12h. Preference key uses source ID + channel ID SHA-256; no raw source URL or credentials. Child/guest do not read or modify the owner adjustment.
- Both current/next and full channel guide calculate corrected wall-clock timestamps without mutating cached provider input; new reminders and recordings use the corrected start/end. Existing saved reminders/recordings are not changed.
- Archive catch-up availability uses corrected wall clock, but URL epoch/date/duration formatting uses original provider timestamps. No new archive endpoint or media source.
- Kotlin JVM tests cover preservation, idempotent reset, archive URL, bounds and independent hashed source/channel keys. Source integration regression checks added.
- R2.13 remains partial: automatic offset detection/timezone diagnosis and physical device focus/record/archive tests not implemented/verified. Android SDK/GitLab compute quota currently blocks running JVM and device tests on the actual platform. Source regression and Kotlin syntax inspection only.

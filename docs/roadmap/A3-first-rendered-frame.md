# A3 · Real video first-frame timing (P13, further partial)

Existing firstProgressMs measures the first second of observed progress, not a video render. Keep that separate.
Tag each native Media3 preparation with an ephemeral token and use the real AnalyticsListener.onRenderedFirstFrame
event timeline plus actual current media item's tag; stale, duplicate, impossible timestamps are rejected.
Measure elapsedRealtime from native preparation to first rendered frame (not Internet-only latency or proof of
sustained playback); unavailable for audio/image/YouTube without a native video event.
The source report has an explicit owner-only, default-off local storage toggle. Only the latest video first-frame
duration and timestamp per hashed source (not channel, URL, credentials or title), bounded to 128 sources and
30-day expiry; disabling clears stored measurements. Exclude archives, timeshift, radio and non-network sources
from persistent source metrics. Reset transient probe state by exact profile rather than an owner/nonowner boolean.
Reference: https://developer.android.com/reference/kotlin/androidx/media3/exoplayer/analytics/AnalyticsListener
and https://developer.android.com/reference/androidx/media3/common/MediaItem.Builder.
Tests: tracker stale event and duplicate/invalid timing rejection, sample expiry, actual generated local MP4
Player stats dialog, opt-in/revoke/profile persistence, 46 legacy and all new source regression checks.
Android compilation, real instrumentation, and signed runtime still required before publication.

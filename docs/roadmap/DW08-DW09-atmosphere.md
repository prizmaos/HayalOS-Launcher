# Home atmosphere and automatic night scene
- Per-theme opt-in rain, snow, stars, waves or sunset, with deterministic low-cost drawing, bounded particles and no networking.
- Motion follows the existing global decorative-motion policy, with static fallback and lifecycle-aware foreground behavior. Only home gets moving particles.
- A separate time interval darkens supported section backgrounds behind the content, never system brightness, full-screen video or reading page. Cross-midnight, adjustable shade, first/last 30 min fade, day restoration; light themes capped at 12%.
- Both default off, owner save with expected-state comparison and readback; preview is deliberately static.
- Cold compile of previous group exposed a missing android.content.Context import in TvHome; included exact import fix. Actual GPU/TV validation remains.

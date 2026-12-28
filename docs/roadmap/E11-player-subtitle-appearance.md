# E11 — HayPlayer altyazı görünüm laboratuvarı

P19 partial. Existing text-size/color support remains. The actual Media3
SubtitleView now uses configurable black background opacity, border outline/drop
shadow/none, bottom clearance for default-position cues, and normal/bold/mono
typeface. A built-in sample line uses a second real Media3 SubtitleView and the
same actual renderer configuration function; no external stream, fabricated
media metadata or generated promotional screenshot. Options update the
renderer immediately and persist normalized values. Defaults retain original
transparent background, black outline, default font and default 8% clearance.
Reset affects only these four new controls; existing text size/color are unchanged.

Caption style affects text cues, not image-only subtitles, and explicit embedded
timing/positions may override default clearance. No claim of audio/subtitle
delay shifting, multi-view or YouTube subtitle support. Existing supported
subtitle import and playback remain unchanged. Three pure JVM policy tests
cover defaults, actual ARGB/position, options and invalid preferences, with
red/green execution. Actual VOD settings instrumentation added for persisted
controls, native preview and reset. Combined Android build and physical device
test pending because recurring cloud reset interrupts cold builds.

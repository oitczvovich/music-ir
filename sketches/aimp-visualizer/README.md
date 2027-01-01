# AIMP Music FX session probe on FiiO

Question: can an ordinary separate Android app receive the AIMP audio session via the standard AudioEffect OPEN/CLOSE broadcast and observe nonzero FFT without MediaProjection? This disposable app registers a live receiver, filters the reported package to AIMP, and attempts Visualizer only after a positive event ID. The package extra is not sender authentication; this is a bounded diagnostic, not a production trust boundary. No sample storage, mic, BLE commands, or fabricated session IDs.

## Verdict: PARTIAL — no session delivered by the tested public path

FiiO M11 Plus / Android 10; installed AIMP v4.31.1752. A signed `local.music.visualprobe` had ordinary RECORD_AUDIO granted and a receiver registered for both AudioEffect actions. During the second pass AIMP playback state changed `2 → 3` (pause → play), and the native AIMP equalizer's system-effects menu opened `com.android.musicfx/.ActivityMusic` while the probe was listening. No AIMP OPEN/CLOSE event arrived in the probe, only READY. The standard panel launch is not a public broadcast. There was no legitimate session ID available to this probe, so an FFT on the specific AIMP session was not attempted; no claim that Visualizer on a valid nonzero ID is broken. Uninstalled only the diagnostic; the MusicIR projection remained active and AIMP was playing. No production changes.

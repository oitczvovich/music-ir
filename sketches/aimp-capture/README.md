# AIMP playback capture feasibility (FiiO Android 10)

Question: with AIMP already playing, does Android's consent-based AudioPlaybackCapture return nonzero PCM for the AIMP UID? This is a separate disposable package, not part of MusicIR. It requests normal Android projection consent, captures only the AIMP media UID for up to six seconds, and logs only sample count, nonzero count and peak. No file, network, microphone source or virtual display is used.

## Evidence
- FiiO audio output mix Visualizer(0) was denied by AudioFlinger despite granted normal manifest permissions. AIMP's observed active track uses USAGE_MEDIA, and its manifest does not declare a capture opt-out; effective capture is still unproven.
- The signed test APK installed and launched the SystemUI MediaProjection permission activity. Owner confirmation is required. After it, inspect `adb -s "$FIIO_SERIAL" logcat -d -s AimpProbe`. Compare playing and paused before accepting, and remove only `local.music.captureprobe` after the test. Do not retain or transmit PCM.

## Probe 2: reuse one live consent session

Independent review (`gpt-6.2-sol-900k`, frozen manifest verified): consider keeping the foreground MediaProjection session while a native lamp scene is selected, releasing the AudioRecord and emitting no reactive frames, then recreating AudioRecord only on explicit return. Explicit Stop/Off, revoke, service/process death and reboot end consent. Never persist or replay the intent. Discard stale permission results and callbacks; the production lifecycle and mode handoff require separate acceptance. [Android playback capture](https://developer.android.com/media/platform/av-capture) and [AOSP Q AudioRecord](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-10.0.0_r47/media/java/android/media/AudioRecord.java) support the experiment, not yet a verdict on this FiiO firmware.

`probe-2` replaces only the disposable probe, not the MusicIR app. One confirmation starts three separate 2-second AIMP-only read phases with 1.2-second released gaps, then tears down projection. Expect a nonzero count in all three phases, `PASS three recorders on one projection`, and `dumpsys media_projection` returning null after completion. No audio files, microphone, virtual display or lamp commands. Installed on FiiO and reached SystemUI consent. **Passed on device**: one consent, three recorders released; 190464 samples per phase, nonzero 167928 / 174071 / 167924. `PASS three recorders on one projection` observed, and `dumpsys media_projection` returned null afterward.

## Verdict (probe 1): VALIDATED for playing AIMP
After the owner approved the SystemUI prompt, the six-second probe reported `samples=555008 nonzero=538573 peak=32768` while AIMP was playing. MediaProjection was null afterward, confirming the session was released. The paired pause control and lamp response are still separate acceptance tests; this probe does not drive the lamp.

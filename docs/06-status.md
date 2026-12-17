# Implementation evidence • 18 December 2026

## Current build

- Installed the debug update on the connected Motorola Edge 70 Fusion. A prior practice session counted 23 letter contacts, 10 nearby same-key repeats and 4 suppressions. These counts cannot identify intent. The latest cross-key build needs another human comparison.
- The four-word optional lesson ignores extra contacts. [Repeated C](evidence/guided-coffee.png) leaves O highlighted. Default assistance is available before training. Undo no longer pauses the keyboard.
- On the API 35 emulator a quick M/N boundary sequence produced [one M](evidence/boundary-burst.png). The same letters at [key centers](evidence/adjacent-centers.png) stayed distinct. A [mixed-error example](evidence/mixed-misses.png) suggested hello. Earlier in this iteration a [practice phrase](evidence/phrase-rescue.png) and the [Android editor](evidence/ime-phrase.png) offered meet me. Applied and reversed that phrase in the Android editor. The example was known during development. It does not measure general accuracy.
- 53 JVM tests passed, including horizontal and vertical boundaries, mixed misspellings, real doubles, elapsed time, motion and separate adjacent centers. Debug assembly and lint completed with zero errors and 45 warnings. Verified the APK signature and empty requested permission list.
- The latest emulator run passed deliberate doubles, profile persistence, correction and Undo, literal code and numeric fields, virtual motion, explicit feedback and sensitive-field listener shutdown. The reset script opened the picker due to a stale coordinate. Changed navigation to use labels, then verified cleanup separately and passed the cluster script including suggestion and Undo. The full adaptive script was not rerun end-to-end after this script change.
- The [model](03-model.md) describes the default behavior. Prior evidence below is historical. Measure false merges, missed bounces, time to repair and latency with consenting users on new phrases. Test arbitrary names, abbreviations and non-English input separately.

## Adaptive build (historical)

- 30 JVM tests pass. Added 14 covering bounded updates, confirmation, restored gap protection, silence, motion vetoes, noisy axes, conflicting evidence, deliberate slides, sample quality and encrypted profile payload compatibility. Lint completed with 0 errors and 18 warnings. The debug APK signature verified and its permission list remains empty.
- Tested the existing synthetic calibration on API 35. The [virtual gyro at 2 rad/s](evidence/rotation.png) preserved N. At rest [the same boundary tap](evidence/feedback.png) proposed M. After Confirm and a subsequent Undo, [the restarted app](evidence/learned.png) preserved N with assistance active. Verified Restore on a rapid pair and [three explicit feedback updates](evidence/adaptive-settings.png) in a manual run.
- The automatic test uses a separate run with two updates. It checks the Android sensor service for actual listener registration, active motion and shutdown after Undo and in labeled OTP/password fields. Virtual gyroscope input tests integration only. This does not establish accuracy on real phones. The original left-shift calibration is synthetic.
- Feedback and motion are opt-in. The original eight-second sample remains separate. Feedback is an online bounded statistical update. No passive reinforcement, real-user trained classifier, character language model or automatic grip profiles. Motion can veto edits and cannot diagnose tremor. See [current model](03-model.md).
- Remaining work includes validation of learned shifts and timing with consenting participants on held-out sessions, sensor quality in different grips, battery profiling, real-device latency, TalkBack, WebView and host editing compatibility.

## Original prototype evidence

On Apple Silicon, JDK 17 and the existing Android 35 SDK, added the Android emulator and Google APIs ARM64 image. Generated a checksum-pinned Gradle wrapper. The test AVD is SteadyTouch_API35 at emulator-5580. The development APK signature verified. The built APK reports no requested permissions, including no INTERNET. It uses the Android system bind permission on the input method service.

- 16 JVM tests passed across DecoderTest and ReplayTest. Covered small samples, large outliers, repeat anchor, overlapping contacts, disabling assistance, center protection, distance, doubles, numbers and a synthetic phrase.
- :app:assembleDebug and :app:lintDebug passed. Lint reported 0 errors and 17 warnings, including localization, portrait restriction and custom touch accessibility. Review app/build/reports/lint-results-debug.html. TalkBack usability needs manual testing.
- Installed the debug APK, selected the IME on the test AVD and tested cross-application typing in Android Settings. [Settings search](evidence/settings-search.png) shows wifi entered by keyboard taps.
- Automated 60 highlights with a deliberate 28 px left shift and five double-letter pairs. [Profile](evidence/map.png) shows about −26% horizontal displacement. Restarted the app, confirmed persisted calibration, typed meet with both E contacts, tested a boundary correction and reversed it. [Undo](evidence/correction.png) shows the correction before Undo.
- The [repeat test](evidence/restore.png) produced Restore for a deliberately rapid E. In a rerun Restore inserted the omitted letter and paused intervention. Tested literal mode in password, verification hint and numeric fields. Repeated 111 survived. The scripts check host outputs. IME labels and motion feedback were checked visually.
- [Practice replay](evidence/replay.png) used a synthetic left boundary miss in meet apple coffee. The raw sequence was neet apple coffee. Aim and combined decoded the target. The fixed 100 ms filter lost intentional letters. This is one synthetic example. ADB taps can have zero duration and bypass the positive-duration bounce guard. The screen's microseconds are a single debug replay with warmup effects, unsuitable as a performance benchmark.
- [Motion](evidence/motion.png) reported stillness on both emulator sensors after eight seconds. No physical device or participant was measured.

## Original baseline implementation

Kotlin/JVM engine, Android Views and IME, calibration, three position candidates, pooled medians, per-key shrinkage, nearest-center margin and repeat rules, one-action recovery, private override, independent toggles, strength, taller keys, optional dwell, haptics, keyboard picker, encrypted aggregate profile, reset, test fields, map, five-mode replay and an opt-in motion screen. The prototype uses native button views in place of Compose so calibration and the live keyboard share touch geometry. Preferences hold settings only. A Keystore-backed AtomicFile holds the encrypted model. Both replace the initial DataStore proposal.

## Original validation backlog (adaptive changes above supersede baseline behavior)

1. Test on real phones and WebView editors. Exercise stale selection, composition failure, edits made by host apps, profile deletion, screen rotation, large fonts, TalkBack, overlapping contacts, process recreation and key loss. The current recovery guard depends on editor callbacks. Undo pauses assistance until a new editor session. Test failure cases before use with important text.
2. Record time to finish independently, breaks, false interventions and missed contacts with consenting volunteers using fictional prompts. Two minutes is a target. The calibration excludes outliers but does not guarantee a good fit. The mode is chosen on training data. Evaluate it on held-out sessions. Repeat protection is a conservative heuristic, not a validated classifier.
3. Test sensor motion against simultaneous labeled touch errors and external movement. Current analysis scans 2–12 Hz using timestamped samples. It neither predicts finger movement independently nor modifies typing.
4. Before any autonomous model training, collect confirmed labels and run the validation protocol. Current updates are explicit recalibration and session pausing after recovery. No passive learning, trained logistic model, language model, automatic posture selection, multiple grip profiles, phrase storage, additional scripts or OEM integration is shipped. Keep sensitive text out of experiments.
5. Make the screen text localizable, test additional layouts, support more advanced editing and complete accessibility review. No production signing, Play distribution, clinical validation or 10 ms performance certification has occurred.

## Reproduction

See [README](../README.md) for build and emulator commands. The synthetic profile remains on the dedicated test AVD. Delete or replace it for personal use. The SDK emulator was run headlessly. The initial baseline used an emulator only.

# Implementation evidence • 18 December 2026

## V3.1 Engine Lab

- Installed the debug APK on Motorola Edge 70 Fusion via ADB and verified the installed SHA-256 matched 9245debab5784353b6213fcb41ccd5b3638d011255b6a523b0bd8901fc20bc1e. Phone dozing. No V3.1 human results or fresh phone UI check yet. V2 remains the IME.
- 84 JVM tests passed. Debug assembly and signature verification passed. No permissions requested. Lint had 0 errors and 85 warnings.
- API 35 emulator initially exposed two errors in the first prompt with the burst adjustment. A variable timing test reproduced an E substitution at seed 47. Localizing the adjustment and excluding protected doubles passed 250 seed comparisons where the original was correct. Final five-prompt exercise on SteadyTouch_API35 had raw/V2/V3/V3.1 edits 2/0/0/0. Removing fallback cost three edits, so it remains in use. Verified aggregate fields and Home invalidation.
- [Development benchmarks](../experiments/v3/v31-results.csv) show fewer extra letters, with some additional omissions. No fresh blind evaluation. See [workflow](09-v3-workflow.md) section 10.

## Motorola V3 Engine Lab follow-up

- Installed the verified V3 debug update on the Motorola Edge 70 Fusion and monitored five foreground fictional exercises via aggregate-only ADB counters. The regular IME remains V2. The watcher exited after submission five. No training or profile update.
- Across 34 target characters, raw/V2/V3 required 61/25/29 edits. V3 had 24 extra, 5 wrong and 0 missing characters by alignment. One submitted attempt involved 13 backspaces. Excluding that attempt leaves 49/20/23 edits over 30 target characters. V3 won two of five prompts and lost three.
- This single exercise contradicts the synthetic ranking for this session. Excess output dominated. No per-contact labels or decision attribution were available. Zero omissions in alignment cannot establish intentional contact retention. Before changing defaults, compare protections and confidence fallback on the same volatile contacts and report aggregate differences.

## V3 research build

[Workflow](09-v3-workflow.md) · [Paired counts](../experiments/v3/paired-results.csv) · [Training report](../experiments/v3/synthetic-results.json)

- Engine Lab is debug-only. The IME still runs V2. No real training data. No Motorola install, phone monitoring, human evaluation or speed claim in this round.
- 80 JVM tests passed, debug assembly succeeded, lint reported 0 errors and 84 warnings. APK v2 signature verified. Manifest requested no permissions. SHA-256 e0a3d05a29c8a10bdebb0ef0a1a5bb1e0e080535d04e40b4db2d40d5137d3f8b.
- Dedicated SteadyTouch_API35 emulator, 1080 × 2400. The [first edge return](evidence/v3-initial-double.png) lost the second E. [After double protection](evidence/v3-lab.png) the output preserved both. A later scripted run lost two letters in mnmn. The rapid center test reproduced the loss. Added continuous evidence for distinct center hits. The final five scripted prompts totaled 34 characters and required 2 raw edits, 1 V2 edit and 0 V3 edits. Injection timing varies. Clear, Backspace, slider interaction, submission and Home report removal exercised. No fresh TalkBack, rotation, IME host, power or motion verification in this V3 run.
- On 384 simulated samples with 2,121 target letters the final raw/V2/V3 edit counts were 835/385/346. The center protection cost one edit on mixed examples compared with the previous iteration. V3 still produced 135 wrong letters versus V2's 124. Drift-only errors exceeded raw by two. This suite has been inspected during development. Freeze a new independent evaluation before promotion.

## Differentiation build

- 70 JVM tests passed. Debug build, signature and manifest verified with no requested permissions. Lint completed with 0 errors and 71 warnings. Review localization and accessibility before public release.
- Motorola Edge 70 Fusion, scripted ADB session. In the final three prompts raw needed zero edits, the old filter three, the current decoder zero and the trial profile zero. Three out of three target double substrings were present. Profile unchanged. The whole exercise's filter update median was 506 µs and p95 1043 µs in this one run, excluding UI and model checking. No production latency guarantee.
- On the Motorola the M/N edge return in mnmeet me was grouped to produce meet me. Kal m offered kal milte hai. Applied a correction and used Backspace to restore hello wprld. In the full sentence pad the Qwen model proposed hello world in 1791 ms and bhai kal milte hai in 1432 ms for fictional samples. These are observations from scripted cases.
- API 35 emulator completed the trial, cluster, IME recovery and literal field tests. Sensor and feedback checks passed after adding navigation retries, before the final candidate-penalty JNI change. No iQOO testing or user efficacy data. See [demo guide](07-demo.md) and [model setup](08-local-model.md).
- Orientation and drift are heuristics with session-only center adjustments. User hand identity, diagnostic tremor classification, population-trained recurrent models and generative text writing are outside this build. A broader cohort and device measurement are needed. Earlier reports below are historical.

## Sequence build

- The offline keyboard now uses IntentEngine and PathFeatures. Test my typing uses seven fictional prompts with a training and validation split. See [model](03-model.md) and [trial protocol](05-validation.md).
- 63 JVM tests passed. Debug assembly and lint completed with 0 errors and 53 warnings. Signature verified and the requested permission list was empty. No population model, LLM, clinical evaluation or latency guarantee.
- On the connected Motorola Edge 70 Fusion the first scripted run missed both doubles in coffee. Adjusted double protection. On the second run mmmap became map and coffee stayed intact. Over the final 25 target characters, raw had zero edits, the old filter had two, current and proposed had zero. No profile was saved. A separate mnmap replay at the M/N boundary produced map. Repeating at key centers preserved mnmap. ADB timing and trajectories are synthetic.
- The API 35 emulator completed all seven samples. A rapid scripted coffee still lost both doubles. [Paced doubles](evidence/trial-doubles.png) with 100 ms of extra delay survived. Boundary bursts, centered alternatives, suggestion Undo, calibration persistence, doubles, spatial Undo and literal fields passed. Motion, sensitive listener shutdown and feedback cleanup passed before the final double timing change.
- Real accuracy remains unmeasured. Further work needs consented independent traces for timing, severity, false grouping, classifier calibration and low-end device performance. The current beam only automatically revises tightly constrained return trips. Time windows and logistic starting coefficients remain experimental.

## Earlier build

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

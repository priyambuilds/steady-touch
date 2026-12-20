# Validation and release gates

See [V13 joint decoding](16-joint-decoding.md) for the current automatic pause review, model and feedback policy.

See [V12.1 sentence correction and next steps](15-sentence-window.md) for the previous sentence model and evaluation.

See [V12 runtime and validation](14-finals.md) for the current implementation. Earlier version notes below describe their respective builds.

Run ./gradlew :engine:test :app:assembleDebug and ./gradlew :app:lintDebug. Verify no INTERNET permission in the APK. Use JDK 17, Android SDK 35, a fresh dedicated Android 15 ARM64 emulator on Apple Silicon, and a physical phone for motion and latency. Never change a personal device's keyboard during automated tests.

## Emulator checks

Install the debug APK and open setup. Enable and select only on the test AVD. Exercise cold boot, practice, cancellation, saved calibration, restart, toggles, synthetic boundary mistakes, reset and keyboard switching. Check letters, shift, punctuations, repeated letters, delete, space and action. Move the cursor before Undo and switch to a different field before Restore. No stale edit may affect new text. Test password, numeric, OTP hint, multiline and unmarked plain fields. Verify airplane mode and accessibility focus. Preserve failures and report untested cases.

## Evaluation protocol

1. Ask consent, use fictional prompts only, permit breaks. Separate training from evaluation. Include meet, coffee, book, apple, achha, names and enthusiastic repeats. Include no-error controls.
2. Compare identical held-out practice traces under raw, fixed timer, spatial, rhythm and combined decoding. Compute Levenshtein distance per 100 reference characters. Report insertions, substitutions and omissions. Replay cannot model how a person reacts to visible changes.
3. Counterbalance live tests against the person's standard keyboard, record settings and posture and alternate comparable phrases. Count backspaces per 100 characters, time, accuracy and preference. Report per-user denominators, no events as unavailable, and never add separate error reductions.
4. Report confirmed bounces caught and deliberate repeats lost separately. Disable harmful settings. For speed measure warm p50/p95/p99 in release with sample count. Target p95 below 10 ms for decoding alone. Measure end-to-end latency separately.
5. Block broad distribution on unresolved destructive editing, sensitive leakage, inaccessible controls or unsupported efficacy claims. Test host apps, rotation, keyboard resizing, device restart and TalkBack. Publish actual counts and known limits.

## Adaptive regression

Run python3 scripts/adaptive_check.py with the dedicated synthetic left-bias fixture and both new settings off, zero feedback count, portrait 1080 × 2400 gesture navigation, gyro at rest. The test selects SteadyTouch, checks the host field and sensor service, changes virtual rotation, confirms and undoes boundary corrections, and verifies behavior after process restart. Its cleanup resets synthetic feedback and the gyro. Follow with python3 scripts/emulator_check.py for baseline behavior. Never use either on a personal device.

For live validation, counterbalance motion off and on under the same grip, confirm ground truth separately, compare lost intended doubles as well as rescued taps, and report missing sensor coverage. Compare a fresh calibrated profile with an adapted copy on unseen phrases. Check that unacknowledged interventions never update the model. Measure benefit after restart and after forgetting feedback.

## Two-word regression

Use the synthetic fixture in PhraseTest in both Try the keyboard and Typing check. Verify a suggestion appears, the input stays unchanged until selected and Undo restores the filtered output. Also test cursor movement, another field and a clean phrase. With coffee highlighted, repeat C three times. Only C should complete and O should remain highlighted. Use held-out prompts and measure the fraction of mistaken suggestions, deliberate doubles lost and successful fixes per attempt. Keep evaluation examples separate from phrases used to build the list.

## Live seven-prompt test

Use Test my typing, type each prompt once at normal speed, preserve errors and press Next. Disable no existing privacy protections. Leave results visible for analysis. The test compares the physical filter before suggestions or Space autocorrection. Old and current use the existing spatial profile. New uses a provisional fit on the last three checks only. Report total edits divided by target length. More grouped taps alone are not an improvement. Tiny fixed checks are susceptible to practice effects and cannot establish general efficacy. Backspace removes an observation, so avoid it during measurements.

For an authorized connected device use python3 scripts/watch_trial.py SERIAL. For a separate synthetic run, open a fresh test first and run python3 scripts/trial_check.py SERIAL. This second command actually taps the phone. Do not run it during a human test. Check the printed scores as well as completion. ADB taps are synthetic and timings vary. Compare rapid and paced inputs, and keep a clean control for every burst.

See [the demonstration checklist](07-demo.md) for the current home screen. Compare both an accidental burst and closely spaced intentional centers. Run the ranking examples with and without weights. Change editors while a result is pending and check stale responses are discarded. Verify shortcuts in a clean disposable profile and avoid saving examples on a personal device.

## V5 live correction

Run `python3 scripts/live_check.py SERIAL` from the SteadyTouch home or empty practice screen after installing the build. The script checks fictional strings in memory on the practice pad. It never selects an IME. On SteadyTouch_API35 port 5580 run `python3 scripts/sentence_check.py` to verify in-editor corrections before Space and recovery after Space. Repeat the host and cluster regressions. Compare engine/build/v31.csv against experiments/v3/sentence-results.csv after the JVM tests.

For human runs capture the initial aggregate practice and spelling counters and subtract them. Clear empties the pad and leaves the counters intact. Reopening practice starts a new set. Live, space and undone count spelling actions, including provisional decisions. A ground-truth prompt and end result are needed to measure accuracy.

### Cluster spelling stress tests

Run `./gradlew :engine:test` and inspect aggregate output in the ClusterSpellingTest JUnit report. The first 500 eligible dictionary words use centred taps 300 ms apart. Compare clean words, two extra duplicates and a duplicate plus a nearby extra. The next 500 use seed 325, irregular intervals and offsets, with zero to three extra taps per letter. This second set measures resilience under a deliberately difficult synthetic generator. Neither set represents a user's accuracy. For an ablation, disable only the ClusterSpelling call in an isolated copy and compare the printed counts. The disabled copy is expected to fail the duplicate recovery assertion.

## V6 acceptance

1. Run the engine suite, debug assembly and lint. Verify the alignment weight hash and Kotlin parity against [the training record](../experiments/v6/README.md). Keep contact classification, word recovery and human outcomes separate.
2. With the app on its home screen or an empty practice pad, run `python3 scripts/v6_check.py SERIAL`. It checks foreground ownership before injecting fictional samples and prints matches only. Inspect each result. The noisy run reports exact counts and continues after misses. Both modes use the same eight fixtures. Rapid uses ADB taps. Paced uses stationary 70 ms swipes with 50 ms extra sleep. Actual timing includes ADB overhead.
3. On the dedicated emulator run cluster_check.py, sentence_check.py and emulator_check.py. Confirm immediate and boundary recovery and editing across a period. Do not select a personal device IME.
4. Foreground practice dumps include a decoder histogram. Report the upper edge of its 100 microsecond bucket for p50 and p95. The last bucket is open-ended at 10 ms. Decoder samples exclude rendering and asynchronous scoring. The counters reset by returning home and reopening practice.
5. Before general rollout evaluate release latency, memory, battery, real-word overcorrection, multilingual text, WebView, screen readers, interrupted compositions, movement and held-out human sessions.

## Mixed-error regression

Run `./gradlew :engine:test --tests '*ConsistencyTest'`. The twelve development examples each use ten seeded variations in inter-tap interval, duration and location. Test clean words separately. For a broader check, unseenMixedErrors skips 2,500 eligible dictionary entries and uses the next 300. It changes one key to a neighbor and duplicates two other positions. Report exact recoveries, output edit distance, worsened inputs and changed clean words separately. For a paired ablation, disable only BurstVariants.repair and the single dropped-letter restoration in an isolated copy of LiveSession. The single-word test has no Space and therefore does not exercise delayed sentence repair. Neither generator estimates human accuracy.

## Full sentence stress test

Run `./gradlew :engine:test --tests '*WholeSentenceTest'`. Six development sentences use four seeds each. Ten separate evaluation sentences use six seeds each. The evaluation outputs are counted in aggregate. Every run varies press duration, tap interval and landing position. Mode 0 preserves the keys. Mode 1 corrupts each word through a duplicate burst, substitution, omission, stray neighbor or excursion. Mode 2 also injects extra contacts and may delete or duplicate spaces. The underlying targets stay out of the decoder. Count remaining Levenshtein edits over total reference characters including spaces, exact sentences and worse-than-raw results. Treat the fixed evaluation as a regression set after seeing its scores.

For authorized practice only, `python3 scripts/whole_sentence_check.py SERIAL` runs five noisy fictional sentences and one clean control, then repeats a subset with off-center short swipes and varying timing. Stay on the practice pad and do not touch it during injection. The foreground guard checks SteadyTouch. Only the last 22 raw characters can be checked on long examples. No script observes a person's typing. ADB adds overhead and gives no evidence about actual hand movement or human accuracy.

## Keypop and Silk

Use the dedicated SteadyTouch_API35 AVD, serial emulator-5580. The keyboard tools never open a personal app automatically. Test using fictional text in the built-in message preview and Typing check. Use the standard height when running the coordinate-based IME scripts.

- Run `./gradlew :engine:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`. Check `aapt dump permissions` on the resulting APK.
- From the welcome or home screen run `python3 -B scripts/keypop_check.py emulator-5580`. This checks manual progression, repeated letters, pause, resume, adaptive length and retaining the existing profile. Run `python3 -B scripts/v4_check.py emulator-5580` from home to compare a temporary left-offset map without saving.
- Check a clean install, Skip, denial or cancellation of both Android setup steps, returning to setup, already selected keyboards, and Privacy & help → Replay introduction. Restore the previous test profile after checking an improved result.
- Run `scripts/sentence_check.py`, `scripts/emulator_check.py` and `scripts/cluster_check.py` with Python 3 on their required AVD fixtures. The first two select the IME. Also check a cursor move, editor change and stale confirmation during undo. Never weaken the matching range checks to pass a test.
- With a test field, verify Shift, symbol pages, keyboard switching, private mode, resize reset and save, tools, individual holds, overlapping taps, same-row preview transfer and cancellation. Use reduced motion and a large font. Verify that passwords, private mode and numeric fields never expose a preview or quick phrases. Measure real-device timing separately.

### Silk direct manipulation checks

In a disposable emulator's fictional message preview, use the top-right resize button. Pull the top up, move the center up, and save. Reopen Keyboard size from Home. Verify the saved position. Try Reset then × and check it was discarded. Try Reset then Done and verify default positions before running coordinate fixtures. Check both handles, edge taps, maximum travel and compact rotation. With the keyboard raised, check that the space below never sends a key. Compare real and preview rows on devices with different navigation insets.

Double-tap Shift, type two letters, release Caps Lock, insert two emoji, swipe Space left and insert another letter. Check the caret and ensure no extra space. Test a small lateral wobble, clean spaces, disabled gesture, Back and cursor movement before recovery. Try the arrows and editor actions in a disposable editor containing fictional text only. Verify the tools and emoji panels scroll without moving the board. Repeat with motion disabled. Never run these fixtures on a personal device during a user session.

## Precision, comfort and input panels

From an empty built-in gesture practice in Try in a message with another IME active, run `python3 -B scripts/precision_check.py SERIAL` on an authorized, idle phone. This checks a held Space move, accent selection, hold-delete and a wobble. Hold duration is synthetic and event dispatch latency may change the resulting count. Do not change a personal phone's keyboard programmatically. The gesture practice has no spelling correction. When SteadyTouch is selected this same page exercises the real IME instead.

Use the message preview for live tests. Type abcd, hold Space until Precision mode, drag left two detents, lift, type x. Expect abxcd. Hold e, release, then choose é. Test ordinary space with a small wobble. Hold Backspace and slide away to stop. Start a fresh preview, type hi, open Edit text, tap Select, press Left once and close the panel. Press d and expect hd. Test stale-selection cancellation after a field change. Check private and numeric fields for hidden panels and unmodified taps. Test capitalized fields and multiline actions separately.

Try Keyboard size → Try a personalized layout. Copy both prompts, compare, then keep the current layout. Save only in a disposable profile. Compare the two prompts with similar lengths and the same typing method. A difference in backspaces on different prompts is not evidence of improvement. Check docking, floating position, visible navigation, number row, tool pinning and font scaling. Evaluate grip changes, real tremor, device-specific dictation availability, GIF receiving applications and switch access separately.

## V20

Use the [milestone and device guide](18-v14-v20.md) for current APK checks, disposable fields and consent protocol. Verify the selected IME before live checks. The Android V20 helpers do not select a personal keyboard. Timed typing is a feasibility exercise only. Treat scripted results, human judgments and hardware timings separately.

## V21 screen names

Use Home → Touch replay for aggregate ADB practice checks, including v13_phone.py. Try the keyboard now opens a real Android multiline field when SteadyTouch is selected. Its editor contents are excluded from practice monitoring. See [paragraph checks](19-paragraph.md).

## V22–V26 continuous writing

Read [the stage guide](20-v22-v26.md). Run scripts/stage.sh 26 and scripts/check-package.sh 26. DenseTest checks damaged words and severe passages, protected vocabulary and incomplete prefixes. DirectionalTest starts from synthetic coordinates before assigning keys. WholeSentenceTest provides the existing common comparison. Treat the short development fixtures and the larger synthetic sets separately.

For a consenting owner with the Motorola Edge 70 Fusion in portrait, 1272 × 2772, full width, no number row, pitch 69 dp and row centers 2000, 2194, 2388, 2582, open Try the keyboard with SteadyTouch already selected. Confirm an empty draft and reserve the phone for the entire run. Run `python3 -B scripts/v26_paragraphs.py SERIAL 9 10 11 6 7 8 3 4 5`. Stop if dimensions or layout differ. The script clears its fictional draft after each trial. Verify an empty draft at the end. Trials 9–11 mix severe errors, 6–8 corrupt every word, 3–5 check clean text, optional offline grammar and late context. Run 0–2 separately for lighter mixed mistakes. Compare planned and final character distance to the same target. Counts are not intent labels or percentages of tremors filtered. Timing varies across runs.

Use the isolated API 35 device and scripts/paragraph_check.py for the conditional correction, immediate Undo and blank line tests. Never change a personal phone's selected keyboard through automation.

## V27–V30

Follow [the reconstruction protocol](21-v27-v30.md). Use the same Motorola geometry and precautions as V26. With the owner-authorized device reserved for the trial, run `python3 -B scripts/v26_paragraphs.py SERIAL 9 10 11 12 13 6 3 5`. Cases 12 and 13 are additional severe passages. Compute distance before and after for each. Compare cases 9–11 directly to V26 only, keeping scheduling variation in mind. Inspect count of superseded reviews and how many completed. For personal movement use LandingsTest first. Never replace an enrolled profile with a fixture. Report manual recovery and sensitive-field coverage separately from fictional tests. The device script requires a focused, empty draft and the existing selected keyboard.

For immediate recovery on the same Motorola geometry run `python3 -B scripts/v26_paragraphs.py SERIAL 5 --undo`. This repeats the fictional delayed cue and taps the on-screen Backspace only when the correction matched its target. Confirm the reported boolean as well as successful script exit.

For every-letter displacement, see the [V30 extension and phone command](21-v27-v30.md). Keep systematic shifts, changing bursts and random directions separate. A consistent offset can be reversed geometrically. Do not pool it with random errors or infer a diagnosis. Failures to recover names, numbers, negations and planned repetitions are safety issues even if averaged edit distance improves.

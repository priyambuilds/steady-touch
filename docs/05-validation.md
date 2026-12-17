# Validation and release gates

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

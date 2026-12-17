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

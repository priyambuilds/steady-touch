# SteadyTouch

An offline Android keyboard prototype for people who experience repeated contacts or neighboring-key mistakes. It can be tried before enabling the system keyboard. The prototype uses Latin QWERTY and supports literal input in sensitive fields.

[Product decisions](docs/01-product.md) · [Android and backend](docs/02-architecture.md) · [Model](docs/03-model.md) · [Privacy](docs/04-privacy.md) · [Validation](docs/05-validation.md) · [Build status](docs/06-status.md) · [Agent guide](AGENTS.md)

## Experimental decoder

Open Engine Lab at the bottom of the debug home screen to compare raw taps, V2 and V3.1 without enabling the keyboard. Results also include the original V3 and five single-change comparisons. Home clears the run. The system keyboard still uses V2. See the [V3 workflow](docs/09-v3-workflow.md) and [paired synthetic results](experiments/v3/paired-results.csv).

## Demonstration build

[Live demo guide](docs/07-demo.md) · [Local Qwen installation and native build](docs/08-local-model.md)

On the home screen use Touch replay for live and slow-motion comparisons, Test my typing for the seven-sample impact report and Check a sentence for candidate ranking. The current APK bundles the ARM64 native library. Model weights are separate. Without the optional model the dictionary still works offline. Settings & privacy includes My quick phrases. Motion and explicit learning remain opt-in.

## Build

Set ANDROID_HOME to an SDK with platform 35, platform-tools and build-tools 35.0.0. Use JDK 17. Open this folder as a Gradle project or run the wrapper. Gradle resolves pinned plugins and testing libraries on first use.

    ./gradlew :engine:test :app:assembleDebug :app:lintDebug

The debug APK is generated under app/build/outputs/apk/debug/. To open the existing local AVD after the headless test run has stopped, use the following commands in separate terminals.

    "$ANDROID_HOME/emulator/emulator" -avd SteadyTouch_API35 -port 5580 -no-snapshot

    adb -s emulator-5580 wait-for-device
    adb -s emulator-5580 install -r app/build/outputs/apk/debug/app-debug.apk
    adb -s emulator-5580 shell am start -n dev.steadytouch/.MainActivity

## Test the touch filter

Open **Test my typing**. Copy seven samples without correcting mistakes. Tap Next after each one and See results at the end. The first four fit a temporary profile. Only the last three count toward the comparison. Fewer edits is better. The old filter uses the same taps as the updated engine. The optional Apply action replaces the previous profile only after an improvement. See [validation](docs/05-validation.md) for live monitoring and separate scripted checks.

## First use

1. Open **Try the keyboard** and type fictional examples. Compare Your taps with With SteadyTouch. Try wprld then Space. Use Undo to reverse a correction. A phrase button appears for some noisy two-word samples. Tap it to apply and tap Undo phrase to reverse.
2. For optional personalization, follow the blue letter in meet, coffee, book and smile. Extra taps do not move the target. Choose Save & try it.
3. Enable and choose SteadyTouch to type in other apps. Only select keyboards you trust. Switch opens Android’s picker. Use Private for codes in unmarked text fields.
4. Settings & privacy includes advanced options and profile deletion. Replace the synthetic emulator profile before personal testing.

The offline dictionary contains 27,476 entries derived from [wordfreq 3.1.1](https://github.com/rspeer/wordfreq) under CC BY-SA 4.0. See the header of [english.txt](app/src/main/assets/english.txt) for changes and source notices. The separate phrase list is small and hand-written.

## Adaptive prediction

Under **Settings & privacy → Advanced options**, both new switches are off by default.

- **Learn from feedback** updates the local profile after Confirm, Undo or Restore. Confirm means the correction was right. Tapping the next key without a decision teaches nothing. Turning learning off uses the original calibration. Forget feedback erases only learned changes.
- **Motion guard (beta)** checks recent phone rotation and acceleration while the calibrated keyboard is active in eligible fields. Strong movement temporarily makes input literal. Compare typing errors can replay the same practice taps with the guard enabled and disabled. Movement can come from handling the phone or riding in a vehicle.
- When testing, try a deliberate boundary tap, select Undo and try again. Check the feedback count in settings. Enter only fictional text. See [model and evidence](docs/03-model.md).

## Emulator fixture

The scripts target only the named API 35 Pixel 6 emulator at 1080 × 2400, default font and display settings, gesture navigation, standard key height. Use an isolated test AVD. On a fresh environment install the Android emulator and system-images;android-35;google_apis;arm64-v8a, then create SteadyTouch_API35 using the pixel_6 device definition. Python 3 with Pillow is needed only for the synthetic calibration helper.

- Open the first highlighted calibration prompt and run python3 scripts/calibrate_emulator.py. This replaces the test profile by tapping 28 px left of each target. Tap Save & try it at the end.
- Run python3 scripts/emulator_check.py to restart the app, select the IME and check outputs. It does not inspect real messages. The test fixture is sensitive to window geometry.
- Run python3 scripts/cluster_check.py to compare alternating taps on a boundary with deliberate center taps and verify a mixed-error suggestion and Undo.
- Run python3 scripts/adaptive_check.py on the synthetic fixture with zero feedback, both switches off and the virtual gyro at rest. It temporarily enables learning and motion, injects rotation, exercises feedback, then clears the synthetic updates.
- See [evidence](docs/06-status.md) for actual observed results and unverified cases.

This is a development build. No clinical benefit has been established.

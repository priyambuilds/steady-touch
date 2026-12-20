# SteadyTouch

An offline Android keyboard prototype for people who experience repeated contacts or neighboring-key mistakes. It can be tried before enabling the system keyboard. The prototype uses Latin QWERTY and supports literal input in sensitive fields.

[Product decisions](docs/01-product.md) · [Android and backend](docs/02-architecture.md) · [Model](docs/03-model.md) · [Privacy](docs/04-privacy.md) · [Validation](docs/05-validation.md) · [Build status](docs/06-status.md) · [Agent guide](AGENTS.md)

[V31–V40 implementation and measurements](docs/27-flow-results.md) · [Research and release criteria](docs/22-flow-roadmap.md)

## V40.1 • iQOO Builders Cup prototype

[Try the prototype and reproduce the build](docs/28-submission.md). On first launch choose **See an example** to run three synthetic contact streams through the bundled engine. No account, model import, microphone access or keyboard switch is required. Select **Try it myself** to use the practice pad.

Use an ARM64 Android device running Android 8 or newer. With JDK 17 and Android SDK 35 installed, run the following from the repository root.

    scripts/stage.sh 41
    scripts/check-package.sh 41
    scripts/judging-apk.sh

Android version code 41 identifies the 40.1 update. The last command builds a non-debuggable sideload APK using your local Android development certificate. This prototype is for evaluation only. See [known limitations](docs/06-status.md).

## V40 engine

See the [V27–V30 reconstruction guide](docs/21-v27-v30.md), [V22–V26 continuous writing guide](docs/20-v22-v26.md), [V14–V20 implementation and test guide](docs/18-v14-v20.md) and [device results](docs/06-status.md). The intermediate APKs in dist are local, cumulative snapshots. A version number alone cannot reproduce an earlier source tree.

- **Privacy & help → Timed typing check → Try a paragraph** offers fictional longer trials. **Compare my touch profile** compares the same exercise contacts. **Advanced options** controls optional offline grammar review. The keyboard layout panel offers an optional double-space period.
- Open **Keyboard size** to compare a layout or save presets. Hold Space to move the cursor. For arrow buttons, open **Keyboard tools → Edit text**.
- **Privacy & help** controls the keypad switch, high contrast, optional tools, calibration feedback and private mode. **Advanced options** includes spelling, pause review, aim, repeats, gestures and motion. Reopen the field after changing settings.
- In **Touch replay**, tap **Show changes → Replay my practice** for the last 40 practice states. Clear the pad to discard them. **Timed typing check** measures one fictional line at a time with the active system keyboard.
- **More tools** includes explicit voice entry, handwriting and glide. Speech needs an installed offline recognizer and permission. The language panels insert literal characters. Translation uses a short phrase list.

V40 keeps multiple likely key landings in memory, uses the approved profile and adds bundled models for heavily damaged text. The system can revisit earlier words inside the current draft. Advanced options → Extra paragraph review controls the additional model and second pass. The existing physical and pause filters have separate controls. Severe errors remain frequent. See [measured limitations](docs/06-status.md) before using it outside practice.

## Start typing

When SteadyTouch is selected, **Try the keyboard** opens a multiline draft with the full Android keyboard. A single line break retains context. A blank line separates paragraphs. See [V21 scope and checks](docs/19-paragraph.md). Before setup use **Touch replay**. The same [joint typing engine](docs/16-joint-decoding.md) powers the practice pad and the Android keyboard. Restore reverses a grouped tap. Spelling updates while typing. Pause briefly for an automatic sentence check. Press Backspace immediately to undo a correction. See the [test record](docs/06-status.md) for limitations.

## Optional personal touch

Choose **Learn my touch** for a three- or four-line fit, three independent checks and a dictionary-free typing preview. Apply a qualifying map to the regular keyboard only if you want to replace your existing profile. See the [V4 guide](docs/10-personal-touch.md).

## Experimental decoder

In debug builds open Developer tools → Engine Lab to compare raw taps, V2 and V3.2 without enabling the keyboard. Results also include V3.1, the original V3 and five single-change comparisons. Home clears the run. These are historical comparisons. Use Try the keyboard for the active decoder. See the [V3 workflow](docs/09-v3-workflow.md) and [paired synthetic results](experiments/v3/paired-results.csv).

## Demonstration build

[Live demo guide](docs/07-demo.md) · [Local Qwen installation and native build](docs/08-local-model.md)

Use Touch replay on the home screen for live and slow-motion comparisons. Developer tools are hidden in the judging APK. The current APK bundles the ARM64 native library. The small contact models are bundled. Optional Qwen weights are separate. Without the optional model the dictionary still works offline. Settings & privacy includes My quick phrases. Motion and explicit learning remain opt-in.

## Build

Set ANDROID_HOME to an SDK with platform 35, platform-tools and build-tools 35.0.0. Use JDK 17. Open this folder as a Gradle project or run the wrapper. Gradle resolves pinned plugins and testing libraries on first use.

    ./gradlew :engine:test :app:assembleDebug :app:lintDebug

The debug APK is generated under app/build/outputs/apk/debug/. To open the existing local AVD after the headless test run has stopped, use the following commands in separate terminals.

    "$ANDROID_HOME/emulator/emulator" -avd SteadyTouch_API35 -port 5580 -no-snapshot

    adb -s emulator-5580 wait-for-device
    adb -s emulator-5580 install -r app/build/outputs/apk/debug/app-debug.apk
    adb -s emulator-5580 shell am start -n dev.steadytouch/.MainActivity

## Test the touch filter

Open **Test my typing**. Copy seven samples without correcting mistakes. Tap Next after each one and See results at the end. The first four fit a temporary profile. Only the last three count toward the comparison. Fewer edits is better. The old filter uses the same taps as the updated engine. The optional Apply action replaces the previous profile only after an improvement. See [validation](docs/05-validation.md) for live monitoring and separate scripted checks. The V13 pause review runs on Try the keyboard and the regular IME. Developer comparison screens score synchronous passes only.

## First use

1. Open **Touch replay** and type fictional examples. Compare Your taps with With SteadyTouch. Try owrld and watch for world before Space. Try the worl is here. open the atlas to exercise earlier-word recovery.
2. For optional personalization, choose Learn my touch. Copy each line and finish the three checks. Review the results before applying the new profile.
3. Enable and choose SteadyTouch to type in other apps. Only select keyboards you trust. Switch opens Android’s picker. Use Private for codes in unmarked text fields.
4. Settings & privacy includes advanced options and profile deletion. Replace the synthetic emulator profile before personal testing.

The offline dictionary contains 27,476 entries derived from [wordfreq 3.1.1](https://github.com/rspeer/wordfreq) under CC BY-SA 4.0. See the header of [english.txt](app/src/main/assets/english.txt) for changes and source notices. The separate phrase list is small and hand-written.

## Adaptive prediction

Under **Settings & privacy → Advanced options**, both new switches are off by default.

- **Learn from feedback** updates the local profile after eligible physical Undo or Restore actions. Tapping the next key without a decision teaches nothing. Turning learning off uses the original calibration. Forget feedback erases only learned changes.
- **Motion guard (beta)** checks recent phone rotation and acceleration while the calibrated keyboard is active in eligible fields. Strong movement temporarily makes input literal. Compare typing errors can replay the same practice taps with the guard enabled and disabled. Movement can come from handling the phone or riding in a vehicle.
- When testing, try a deliberate boundary tap, select Undo and try again. Check the feedback count in settings. Enter only fictional text. See [model and evidence](docs/03-model.md).

## Emulator fixture

The scripts target only the named API 35 Pixel 6 emulator at 1080 × 2400, default font and display settings, gesture navigation, standard key height. Use an isolated test AVD. On a fresh environment install the Android emulator and system-images;android-35;google_apis;arm64-v8a, then create SteadyTouch_API35 using the pixel_6 device definition. Python 3 with Pillow is needed only for the synthetic calibration helper.

- Open the first highlighted calibration prompt and run python3 scripts/calibrate_emulator.py. This replaces the test profile by tapping 28 px left of each target. Tap Save & try it at the end.
- Run python3 scripts/emulator_check.py to restart the app, select the IME and check outputs. It does not inspect real messages. The test fixture is sensitive to window geometry.
- Run python3 scripts/cluster_check.py to compare alternating taps on a boundary with deliberate center taps and verify automatic mixed-error correction and Undo.
- Run python3 scripts/adaptive_check.py on the synthetic fixture with zero feedback, both switches off and the virtual gyro at rest. It temporarily enables learning and motion, injects rotation, exercises feedback, then clears the synthetic updates.
- See [evidence](docs/06-status.md) for actual observed results and unverified cases.

This is a development build. No clinical benefit has been established.

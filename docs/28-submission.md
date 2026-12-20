# SteadyTouch 40.1 • Prototype guide

SteadyTouch is an Android keyboard for people who struggle with repeated taps and missed keys. It combines timing, nearby key positions and optional personal calibration with offline spelling and context models. The keyboard can recover a filtered tap or undo an automatic correction. It does not diagnose a condition.

## Try it in one minute

1. Install the evaluation APK on an ARM64 phone running Android 8 or newer. Open SteadyTouch and select **See it in action** for the animated tour. Its scenes are scripted. For results computed by the engine, open **Home → See an example**.
2. Compare the simulated taps with the actual model output. **Next example** shows the effect of later context and a control with intentional doubles. The inputs are fictional. Results are computed on the phone using the standard fit.
3. Choose **Try it myself** and type a fictional message. Try a quick extra tap, then a deliberate double in coffee. Compare the results. The practice pad works before enabling the input method.
4. For system typing, use **Set up keyboard** and select SteadyTouch in Android. On Home choose **Try the keyboard** for an unsent draft. Try a single line break between related ideas. A blank line protects the previous paragraph. Tap Undo after a correction. Use Restore if a tap you meant to keep was filtered.
5. **Personalize** is optional. Hold the phone normally and type the prompts. Continue at your own pace. The app can retain the standard fit if the evidence for a change is weak. **Keyboard size** adjusts the layout separately.
6. For private writing use the shield. Switch back through **Privacy & help → Switch keyboard**. A host app still receives the text you enter. Use fictional examples only during a demonstration.

## What to evaluate

- Does the same person need fewer corrections on their own device? Measure remaining errors and unnecessary changes together. Compare the standard fit and personal fit on identical fictional prompts.
- Test cold start without an account, network or optional model. The APK has no Internet permission. Only optional voice input asks for microphone access. On-device speech depends on the Android recognizer.
- A separate verified Qwen model can rank constrained alternatives. The judging APK does not include Qwen weights. Import is optional under **Privacy & help → Advanced options**. General-purpose rewriting and reliable recovery of completely displaced text remain open problems.
- See [device evidence](06-status.md), [model evaluation](../experiments/flow/README.md) and [remaining gates](27-flow-results.md). Testing on Motorola and an Android emulator does not establish performance on iQOO hardware.

## Why mobile and how to sustain it

A system keyboard can see touch timing and geometry as someone types across compatible apps. With permission through the app's settings, motion can reduce assistance when the handset is moving. Calibration and ordinary correction run locally. An iQOO pilot would measure touch latency, sustained power use, motion reliability and one-handed reach on real devices before any hardware-specific claims.

The proposed business model keeps core assistance free. A handset manufacturer could license an integrated accessibility option and pay for per-device tuning, testing and support. The first commercial test is a small device pilot with opt-in participants. This is a business hypothesis. No OEM partnership, clinical validation or revenue is claimed.

## Build and distribution

Use JDK 17 and Android SDK 35 with build tools 35.0.0. Set ANDROID_HOME and run scripts/stage.sh 41, scripts/check-package.sh 41 and scripts/judging-apk.sh. The final file is dist/SteadyTouch/Submission/SteadyTouch-40.1.apk. The release variant disables debugging and uses the local Android development certificate for sideload evaluation. It is not a Play Store release. Rebuilding on a different machine can produce a different signing identity. Keep the original signing material private. Do not uninstall an existing keyboard to resolve a certificate mismatch without first considering saved data.

For a clean, disposable SteadyTouch_API35 emulator on port 5580, open the initial welcome screen and run python3 -B scripts/judging-check.py emulator-5580. This compares both panels for all three examples and checks entry into practice. No model weights beyond the packaged resources are required.

## Credits

- [wordfreq](https://github.com/rspeer/wordfreq) by Robyn Speer, version 3.1.1. The adapted English frequency list is distributed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). See the [embedded notices](../app/src/main/assets/english.txt).
- [Tatoeba English CC0 sentences](../experiments/context/README.md) supply public training and evaluation data.
- [llama.cpp](../app/src/main/assets/llama-license.txt) and [Phosphor icons](../app/src/main/assets/phosphor-license.txt) include MIT notices. See [optional model details](08-local-model.md).
- The participant should review [competition terms](https://iqoobuilderscup.reskilll.com/terms/) and required fields in the submission portal before uploading.

# SteadyTouch V7–V12

See [V12.1 sentence correction and next steps](15-sentence-window.md) for the current sentence model and evaluation.

This guide supersedes the earlier prototype descriptions. The [status record](06-status.md) has actual device results. The archived builds cover V7 through V12. The versioned APKs are snapshots of each working tree when the two runs finished. Setting a version property on current sources only changes metadata.

## Using V12

1. Open **Try the keyboard**. Type fictional text. Compare the raw and corrected lines. Backspace immediately after a spelling repair restores the previous spelling. Use Restore for a grouped tap.
2. Open **Learn my touch**. Copy each line once. You can pause. Three consistent training lines covering at least 20 letters and 22 samples can skip the fourth line. Three independent checks are always required. Review the map and apply only if the save gate passes. A previous distinct calibration can be restored. Reset removes both snapshots.
3. Open **Compare typing**. Type a prompt or choose **Play example**. Tap **Compare** to see the edit distances against the same reference. Press **Next example** to try a difficult phrase. The target is available only to the scorer. The physical-only comparison runs without a dictionary, which also removes dictionary double protection. Both full passes exclude the asynchronous language model. No measure here is a comparison to Gboard.
4. **Device check** displays app CPU time as a percentage of one core, Android PSS, battery state and thermal level. This is a snapshot, not an energy measurement. **Test sensors** is a one-screen opt-in exercise with a motion-disabled counterfactual. **Test chips** runs fixed artificial features on the JVM and attempts compatible NNAPI accelerators independently. The NNAPI benchmark includes execution setup and checks numerical agreement. GPU or accelerator availability does not imply an active accelerated keyboard.
5. **Time local ranking** scores two fictional candidates with Qwen. Run twice. The next run may reuse the weights. Use **Settings & privacy → Import verified model** to install the exact GGUF file documented in [local setup](08-local-model.md). The smaller models are included in every V12 installation.

## Engineering decisions

- V7 estimates short-term residual movement in three keyboard regions per orientation zone. Sustained divergence from calibration reduces reliance on the learned centers. The detector does not identify people. Opt-in persistent adaptation requires three consistent edge deletions and neighboring replacements in one session or explicit recovery feedback. Do not treat an unrejected guess as a label. Undo, learning reset and profile rollback have different scopes.
- V8 converts input uptime to the motion clock at release, compares acceleration differences and angular speed during the touch, and combines these with recent device motion, touch travel and orientation. Strong movement preserves literal taps. This conservative formula has no clinical interpretation.
- V9 adds a bidirectional GRU with a CTC decoder and a small neural candidate scorer. See [training](../experiments/v9/README.md). Candidate generation and scoring use bounded alternatives. Saved words are explicit, and a saved three-word phrase can disambiguate a nearby real word during noisy typing. No conversational history is harvested.
- V10 keeps one native weight mapping on a serial worker, evicts after 45 seconds of inactivity or memory pressure, and shares only the common token prefix within one ranking. Every request creates a fresh context. The core path runs independently while the background ranker verifies weights, is busy, is unavailable, or skips work under power, temperature or memory constraints. Only unchanged owned text is eligible for later evidence.
- V11 revises setup, calibration, pause, accessible labels, haptics and feedback. The Android IME can use a neutral profile in landscape and preserve an initial manual capital. Cursor arrows are on the secondary symbol page. Mixed case, arbitrary punctuation and third-party editor behavior remain limited. The app's own setup activity remains portrait.
- V12 adds the local comparison, sensor and performance exercises. All demo inputs are fictional and all computed outputs come from the engine. Never describe corrected characters as confirmed intentional taps.

## Validation and release

Run `./gradlew :engine:test :app:assembleDebug :app:lintDebug :app:assembleRelease`. Release signing is separate. Only on an authorized idle phone with SteadyTouch open, run `python3 scripts/finals_check.py SERIAL`, `python3 scripts/hardware_check.py SERIAL`, `python3 scripts/v4_check.py SERIAL` and `python3 scripts/whole_sentence_check.py SERIAL`. Return home before each. They use fictional prompts and do not change the system keyboard or apply profiles. The milestone installer is for a device starting below the relevant version codes. Do not uninstall to downgrade a personal device.

Before public use, test with consenting participants using unseen prompts, rotate task order and record edits, time, retries, perceived effort and false corrections with each participant's usual keyboard. Explicitly compare sensor on/off and calibrated/default conditions. Keep only aggregates. Check TalkBack, native editors, web editors, cursor movement, private mode, app switching and password fields. Test long-session energy and thermal behavior on the actual target hardware. The developer exercise does not replace this work.

### Retained milestone builds

The local delivery folder is `dist/SteadyTouch/`. It contains six debug APKs with the same application ID, an archive, `SHA256SUMS` and `regressions.csv`. Verify checksums with `shasum -a 256 -c SHA256SUMS` in that folder. Keep V12 installed on the personal phone. Use a dedicated test phone if testing an earlier version again. The optional Qwen weights are separate.

The table uses character edit distance. Mode 0 is clean input. Mode 1 corrupts each word. Mode 2 adds stray contacts and spacing damage. Each row represents 10 fictional evaluation sentences with six seeded variations each. The two runs exercise the same seeds, so do not add them together as independent evidence. The last two columns count exact sentences and sentences made worse. See [the generator](../engine/src/test/kotlin/dev/steadytouch/WholeSentenceTest.kt).

`sh scripts/milestone.sh VERSION` builds the working tree twice and saves a new APK and regression results. Only use the version belonging to those sources. `python3 scripts/archive_milestones.py` verifies and packages existing local snapshots from `build/milestones/`. This requires Android build tools 35.0.0. Gradle clean can delete the intermediate results. The APKs in the delivery folder remain. These snapshots do not contain the six source histories.

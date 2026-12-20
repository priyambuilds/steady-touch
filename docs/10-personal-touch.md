# V4 personal touch map

The first V4 experiment tests whether a person's landing pattern can recover an unfamiliar string automatically. The active Android keyboard and practice now share [TypingEngine](11-unified-typing.md). The V3.2 research comparison remains separate. No sentence generator or additional suggestion step is required.

## User journey

1. Choose Learn my touch. Copy each line naturally and tap Next once per line. Leave extra contacts in place. Backspace removes a physical contact and replays the remaining sample. Start over clears just the current line.
2. The four training lines are quick brown, fox jumps, lazy dog and six blue hats. Together they cover the Latin keyboard. The first line uses the current profile and later lines can use an in-memory provisional fit. Letters are never advanced by a tap counter.
3. The profile freezes before zvxp, coffee and kal milte hai. Both decoders process identical contacts using the same word setting. The free pad disables dictionary scoring. Scores compare only the last three checks. A missing fit keeps the current profile.
4. Try my own text opens a temporary pad. Compare arbitrary letters with the current profile and raw taps. The pad does not train or score. Use Clear to discard a sample or Back to results to return.
5. Apply new profile is available only for a fitted map that passes the checks. It replaces existing calibration and feedback. No automatic change is made to keyboard selection. Home discards an unapplied map. In other apps the SteadyTouch keyboard must be selected. Private and sensitive fields remain literal.

## Model and safeguards

- Session.kt uses monotonic dynamic programming to align fictional training phrases after submission. It permits extra contacts, missing characters and neighboring key errors. These alignments are approximate. No expected prompt goes to the live decoder.
- TouchMap.kt requires at least 16 usable labels spanning ten distinct keys after the baseline fit. It estimates 26 centers by pooling nearby keys. The same key receives twice the unit weight. Nearby keys contribute exponentially less with squared distance. Two robust passes reduce outlier influence and three pooled observations stabilize each center. Offsets are limited to 0.4 pitch.
- Separate horizontal and vertical variances shrink toward the pooled variance with six prior observations. Variance is bounded to 0.035–0.18 squared pitch. The Gaussian cost includes a normalization term so a broad distribution cannot win on distance alone. Decoder and IntentEngine share this cost. The visible keyboard is unchanged.
- Existing motor fitting estimates extra-contact weights when alignment provides enough examples. A rapid center-to-edge transition across a single raw cell can represent different intended targets. A second precise center contact without language evidence receives protection. Longer bursts can still group. These are provisional heuristics. Test against accidental pairs as well as deliberate doubles.
- Save requires active aiming, positive strength, fewer total edits than the current profile, no higher edit count on any check than current or raw, no increase in aligned missing letters against current on any check and presence of the target double substrings. These conditions cannot guarantee that every intended contact survived.
- ProfileCodec keeps older V1–V3 files readable. V4 appends two bounded variance values per key. ProfileStore uses existing encrypted app-private storage. No ordered touch samples are written. Feedback remains opt-in. Existing Undo and Restore apply to supported IME interventions. Switching back to an older APK with a V3-only reader cannot load the new format.

## Reproduce

Run the commands below from the project root. Start the test app on its home screen on the dedicated emulator first.

```sh
./gradlew --offline :engine:test :app:assembleDebug :app:lintDebug
adb -s emulator-5580 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5580 shell am start -W -n dev.steadytouch/.MainActivity
python3 scripts/v4_check.py emulator-5580
```

The script shifts training letters left by 0.28 key pitch. On the checks it shifts only X by 0.55 pitch, causing a raw Z. It verifies both output strings in the free pad and never selects Apply. ADB timing varies. Use only a synthetic emulator profile for save and restart tests. Compare actual results in [status](06-status.md).

## Next evaluation

Test unseen varying offsets, rightward and vertical movement, multiple accidental contacts with intentional doubles, and clean controls across different sessions. Compare the previous offset-only fit against the map on the same contacts. Analyze calibration failures and false replacements separately. A scripted offset is insufficient evidence for human efficacy. The next research work includes an intended-character neural model, adaptive uncertainty, and reduced-effort contextual input. These remain unimplemented in this slice.

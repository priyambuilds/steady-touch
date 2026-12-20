# SteadyTouch V3 engineering workflow

See [Unified typing](11-unified-typing.md) for the active engine and screen locations. Earlier V2 and V3 deployment notes describe historical builds.

This is the working plan for the next decoder. See [status](06-status.md) for what has run. A checkbox is a deliverable, not an accuracy claim. Read [architecture](02-architecture.md), [privacy](04-privacy.md) and [validation](05-validation.md) before changing a boundary. Preserve the existing V2 keyboard as a comparator throughout development.

## 1. Define the failure before tuning

A press can land across a boundary, one action can create a run of contacts on different keys, and two quick presses can be an intentional double. V2 makes a direct decision first and authorizes a narrow set of overrides. It can score an excellent alternative without displaying it. Touch replay also discards its evidence when the user leaves. Counting suppressions alone rewards deleting everything.

Optimize correct characters per minute and lower character error rate (CER) at the user's preferred speed. Penalize lost deliberate characters separately. Include unfamiliar names, Romanized Hindi, meaningless sequences, alternating neighboring centers and deliberate doubles. Treat a literal result as a required competing hypothesis. Never classify a person's health.

## 2. Boundaries and acceptance gates

| Stage | Deliverable | Gate to advance |
|---|---|---|
| A. Reproduce | Foreground Engine Lab, known fictional prompts and paired V2/V3 results | One input sequence feeds both decoders. The target is only read by scoring. No host text in diagnostics. |
| B. Explain | Per-step raw position, competing outputs, score gap, emitted edit and change reason | Can identify wrong key, extra contact, lost double or rejected alternative. No claimed user intent without a label. |
| C. Simulate | Seeded independent synthetic people, sessions and perturbations | Include clean and noisy controls. No fixture-specific prompt lookup. Reproduce failures by seed. |
| D. Train | Pair classifiers, causal sequence model and CTC baseline | Group split before fitting. Normalize on training data. Tune on validation only. Report untouched test results and failure strata. |
| E. Integrate | JVM sequence decoder, bounded state, model metadata, feature parity tests | No direct V2 decision in V3 path. Test missing model, corrupt input, cancellation and uncertain outcomes. |
| F. Validate | Participant-disjoint and later-session tests with consent | Review false removals, regressions, latency, privacy and recovery before changing defaults. |
| G. Release | Opt-in editor experiment, rollback path and release report | Native and WebView composition verified. Freeze artifact, split and evaluation version. No claim beyond observed evidence. |

## 3. Data flow

    Board → normalized TouchObservation → sequence search → best path and alternative
                                           ↑               ↓
                         current personal profile      reversible output
                                                           ↓
                          known prompt → evaluator ← displayed text
                                            ↑
                            frozen V2 ← same contacts

The physical decoder API takes observations, profile and options. It never receives the target, future touches or a vocabulary selected for the test. Labeling and scoring run separately. Keep dictionary and on-demand Qwen out of the first comparison. Later ablate each language layer on the same inputs. The engine module must remain runnable on a JVM without Android.

### Observation contract

- Track key, down and up using monotonic time. Normalize both axes by their key pitch. Distinguish release-to-down gap from onset-to-onset time.
- Keep start, release, path mean, path length, reversals, velocity and acceleration summaries. Treat pressure and size as device-dependent. Include missingness indicators before making them required inputs.
- Keep contact history distinct from the last hypothesized intentional contact. A dropped contact can influence recent timing without advancing an intended key.
- A boundary, cancellation, overlapping pointer or malformed input must not bridge two independent groups. Separate text fields, private mode, cursor jumps, unsupported layouts and lifecycle transitions discard provisional state. Handle Backspace explicitly. No guess may erase host text outside a verified composition.

### Privacy and participant control

Enter through the explicit lab action. Explain that samples are fictional, local and temporary. Provide a clear reset. Keep raw paths, feature vectors, scores and labels on screen or in volatile lab state. Never print keys, typed strings or ordered feature vectors in logcat, diagnostic files or ADB summaries. Allow only aggregate counters in the focused debug activity dump. No automatic model updates from this exercise. Leaving the lab discards the run.

For real training, obtain separate informed opt-in for supervised exercises. A prompt supplies a sequence label, not a label for each physical contact. Offer a review step to mark a contact intended, extra or uncertain. Skip uncertain examples for supervised classification. Do not infer consent from continuing to type. Keep research exports disabled unless a separately reviewed protocol explicitly defines fields, withdrawal, retention and deletion. Use in-memory fitting and sufficient statistics where possible.

## 4. Decoder mechanics

Maintain a small beam of paths. Each path has an intended string, its last accepted touch, a cost and group history. For each observed letter, consider emitting the geometric key, nearby alternatives and emitting nothing. A skipped contact preserves the anchor. Support several different accidental keys between two intentional actions. Use distance and elapsed time as continuous evidence. Preserve the raw interpretation even if it is pruned from the working beam.

1. Compute spatial costs against calibrated centers with pooled variance for sparse keys. Include the geometric key even for weak evidence. Keep literal when personalization is unreliable.
2. Estimate extra-contact evidence from gap, displacement, trajectory and a return toward an earlier anchor. Reduce trust under motion or conflicting features. Expose the score as a ranking cost until calibrated.
3. Accumulate negative log costs, deduplicate equivalent states and bound memory by beam width and suffix length. A suffix may be revised only while owned. Keep a stable prefix before the revisable tail.
4. Compare distinct output strings, not duplicate paths. If the best candidate barely beats a literal extension, keep the extension. Explain the choice. Only move the stable boundary forward. Avoid reinterpreting arbitrarily old characters.
5. Evaluate unknown words independently. A dictionary prior cannot be the sole reason for deleting a tap. Use explicit acceptance for sentence reconstruction, transliteration and substantial rewrites.

Guardrails for memory, ownership and invalid data remain explicit. Timing constants, learned weights and decision margins must be documented and tested separately. An attractive fixture does not justify loosening suppression globally.

## 5. Engine Lab workflow

1. Open Engine Lab on the development build. Confirm the session notice. No IME activation or private messages required.
2. Copy the prompt naturally. For each movement compare raw, V2 and V3. Preserve an unedited first attempt. Use a second pass to explore deliberate edge movement.
3. Inspect the selected contact and its predecessor. Compare raw landing offset, elapsed time, the leading and runner-up hypotheses and the reason for the displayed output. Check whether a later contact changed the provisional suffix.
4. Submit once. Evaluate edit distance against the reference, grouped count and revisions. A gain over V2 can still be worse than raw. Distinguish error insertion from wrong-key substitution and accidental deletion. Repeat the same exercise in a separate session.
5. For remote help, start the aggregate watcher before typing and keep the screen open until the final summary is read. If only aggregates are available, report the symptom and avoid guessing which physical movement caused it.
6. Convert confirmed failures into minimal synthetic regression tests. Vary timing, direction, key identity, grip and word. Always add an intentional counterpart.

## 6. Offline training and model selection

Generate independent virtual users with their own offset, tempo, noise and burst frequency. Include delayed repeats, side-to-side drift, double letters, clean fast typing, unrelated taps and overlapping timing distributions. Do not label all fast taps as errors. Split by user, then by session for personalization analysis. Derive normalizers, vocabularies and models on training data alone. Keep a second prompt set for out-of-vocabulary trials.

| Candidate | Inputs and label | Main risk |
|---|---|---|
| Logistic regression | Pair features, intended or extra | Misses nonlinear interactions |
| Gradient boosting | Same features and split | Device-specific overfit |
| Causal GRU | Time-ordered observations and verified contact labels | Treats uncertain alignment as truth |
| GRU with CTC | Sequence and intended characters | Adjacent identical labels require intervening blank frames |
| Kotlin beam | Candidate costs and calibrated spatial prior | Search pruning and premature commitment |

CTC experiments must allocate enough time steps for repeated targets. Test coffee and arbitrary doubles. Compare actual decoded CER under equivalent input assumptions. A classifier that only drops contacts cannot repair substitutions. Measure this separately. Use identical splits and seeds for comparisons. Export model version, feature order, scale, bias, weights, decision policy, training provenance and checksum. Test numerical agreement between Python and Kotlin on fixed vectors before activation. Avoid bundling a large runtime until the benefit is measured.

## 7. Metrics and release decision

CER = sum of Levenshtein distances / sum of reference lengths. Report raw, V2 and V3 on the same observations. Break out insertion, deletion and substitution counts with a deterministic tie policy. Character deletion under alignment is not a verified contact-level false suppression. With explicit labels report precision, recall, intentional contacts lost and double-letter preservation. Report denominators and uncertain labels. Count reversals, time to finish and correction effort. Keep manually corrected runs separate.

Provisional research targets are over 85% accidental recall, over 98% intended retention, over 97% real double retention, 40% relative CER reduction against raw when raw CER is positive, median under 5 ms and p95 under 10 ms for decoding. These are aspirational. Report absolute differences when baseline error is zero. Use participant-level intervals and worst-session results. Include latency on cold and warm paths and memory, heat and battery on the target hardware.

Stop promotion if clean controls regress, uncertain taps disappear, privacy checks fail or a host edit loses text. V2 remains available until real evidence supports migration. A model trained solely on generated data can be evaluated in the lab, never described as validated for human use.

## 8. Repeatable engineering loop

- Before changes, read the latest status and inspect git status. Keep unrelated work intact.
- Write a failing paired fixture. Run the engine tests, then implement the smallest general change. Rerun all scenarios and record regressions.
- Build with ./gradlew --offline :engine:test :app:assembleDebug :app:lintDebug after the first dependency setup.
- Use the isolated API 35 emulator for automation. Exercise a clean run, rapid burst, edge return, pause, reset, cancellation, rotation and a disabled setting. Confirm debug dumps contain only aggregate metrics. Avoid injecting tests into personal editors.
- Keep actual results, device and caveats in [status](06-status.md). Record which model was evaluated and which is active. Update this guide when the workflow changes.
- For a user trial ask them to type the displayed fictional text naturally once. Do not request private content. Report session-specific observations separately from synthetic scores.

## 9. Implemented research snapshot

The current prototype covers the paired lab, simulated training and JVM integration in stages A–E. It does not meet all their gates. Stages F and G are pending. No accessibility service, server, sentence LLM or live editor is involved.

| Owner | Responsibility |
|---|---|
| [train.py](../experiments/v3/train.py) | Generate simulated contacts, train four baselines, export two small models and synthetic probes |
| [V3Models.kt](../engine/src/main/kotlin/dev/steadytouch/V3Models.kt) | Verify both resources against pinned SHA-256 digests. Run 60 trees and a 12-state GRU locally. Disable comparison on load failure |
| [SequenceV3.kt](../engine/src/main/kotlin/dev/steadytouch/SequenceV3.kt) | Score alternative sequences. Own temporary recurrent memory and the four-character revision window |
| [EngineLab.kt](../engine/src/main/kotlin/dev/steadytouch/EngineLab.kt) | Replay each contact through both engines. Limit each attempt to 64 contacts. Backspace rebuilds both from retained contacts. Clear restarts the prompt |
| [LabErrors.kt](../engine/src/main/kotlin/dev/steadytouch/LabErrors.kt) | Align output to the reference. Prefer diagonal, missing, then extra in ties. Only submitted attempts enter the summary |
| [MainActivity.kt](../app/src/main/java/dev/steadytouch/MainActivity.kt) | Enter through the debug home screen, inspect contacts locally, clear on in-app Home, expose aggregate counts only when focused |
| [LabTest.kt](../engine/src/test/kotlin/dev/steadytouch/LabTest.kt) | Verify prompt independence, fast centered alternation, edge returns, double protection, undo and paired replay |

### Reproduce from the project root

The bundled artifacts suffice for Android builds. To reproduce the training run, use an isolated environment. Python 3.9.6 was used locally. Run the following in a clean checkout because export replaces model resources and synthetic fixtures.

```sh
python3 -m venv .tools/v3-env
.tools/v3-env/bin/python -m pip install -r experiments/v3/requirements.txt
.tools/v3-env/bin/python experiments/v3/train.py --export > .tools/v3-repeated.json
diff -u experiments/v3/synthetic-results.json .tools/v3-repeated.json
./gradlew --offline :engine:test :app:assembleDebug :app:lintDebug
diff -u experiments/v3/paired-results.csv engine/build/v3-comparison.csv
```

Run Gradle online once for uncached dependencies. Use a full engine test rerun if the generated CSV was removed while Gradle still considers tests current. Investigate any differences before updating pinned hashes. The tree exporter uses internal scikit-learn fields so keep its version pinned. A repeated export here produced an identical report including both hashes. Kotlin model scores matched Python probes within 0.00001. These probes check inference on the same input vector. They do not prove Android feature extraction parity.

On the dedicated 1080 × 2400 portrait SteadyTouch_API35 emulator at port 5580, use the following after boot and setup. Keep default assistance and offline words enabled. The script restarts only the test app and checks focus before injection.

```sh
adb -s emulator-5580 install -r app/build/outputs/apk/debug/app-debug.apk
python3 scripts/lab_check.py
```

For an explicitly requested supervised run, open Engine Lab and start `python3 scripts/watch_lab.py SERIAL` with the authorized serial. The watcher takes no screenshots, sends no input and accepts a fixed list of aggregate counters. It exits on completion, loss of the active report after detection, or ten minutes. The counters are cumulative except contacts, which counts the current attempt. Backspaces count only within submitted attempts. A cleared attempt is discarded. Use the slider before tapping Next since submission drops the contact history. Only the on-screen inspector can explain a particular decision. No labels or traces are exported.

### What the learned models receive

Seed 317 assigns 32 simulated typists to training, eight to validation and eight to testing. Each has two sessions of 24 sequences. Each split has its own word list and also random letters. Clean means no added bursts and normal spatial noise. Drift increases spatial spread. Bounce adds one to four contacts at selected letters. Mixed combines both. Each condition has 96 test examples. These proportions are a stress test and do not estimate real-world prevalence.

Both JVM models use release coordinates. Feature order is gap divided by 200 ms capped at 3, duration divided by 180 ms capped at 2, preceding distance capped at 3 key pitches, same-key indicator, current and preceding radial offsets capped at 1, distance to the contact two steps back capped at 3, prior normalized gap, and signed horizontal and vertical offsets clipped to half a pitch. Missing distance and gap use 3. Missing prior offset uses 0. These are physical neighbors regardless of previous suppression. The path anchor advances only on emission.

The spatial branch can separately use the calibrated point mode. Live motion is absent in the lab. The models have no pressure, size, trajectory or grip input. The synthetic replay reconstructs positions from clipped offsets and rounds durations and gaps to milliseconds. This loses some geometric information compared with direct Python evaluation.

### Hand-set assumptions remaining

The current mixture is 65% tree and 35% GRU. The prior drop cost includes 0.95 plus 0.32 per pitch. A return toward an anchor can lower that cost by up to 2.4. Distinct key centers increase it by up to 8 with a Gaussian width of 0.15 pitch. The optional V2 lexicon increases it by 4.5 for a plausible double. Neither protection can directly request a deletion. Repeats can be disabled. The beam retains at most 16 states and considers the three closest calibrated keys plus the raw key when aiming is enabled. A margin under 0.6 favors the displayed prefix plus the raw tap. The margin compares the two leading strings before fallback. Scores are uncalibrated. All these choices are provisional.

The literal extension is always available at the current step. A separate full raw history is shown in the lab. The entire raw path can still be pruned from search. Uncertain choices inside the tail may change later. Spaces reset history. The exercise has no automatic missing-character insertion. The lab supplies no safe host composition protocol yet.

### Results and next decisions

The [standalone Python comparison](../experiments/v3/synthetic-results.json) measured CER of 14.52% for logistic regression, 12.82% for trees, 13.30% for GRU and 14.29% for GRU-CTC. Trees had the lowest overall error but raised clean error from 2.19% to 2.93%. Treat that as a reason to run a matched tree-only experiment. The Python classifiers use validation-selected thresholds and different input reconstruction from the Kotlin search.

| Paired Kotlin run | Raw edits | V2 edits | V3 edits | V3 without double protection |
|---|---:|---:|---:|---:|
| Clean | 12 | 16 | 12 | 14 |
| Bounce | 382 | 130 | 124 | 113 |
| Drift | 57 | 60 | 59 | 61 |
| Mixed | 384 | 179 | 151 | 158 |
| Total | 835 | 385 | 346 | 346 |

V3 reduced extra characters from 253 to 207 and missing characters from 8 to 4 relative to V2. Wrong letters increased from 124 to 135. The double prior traded more bounce errors for fewer errors elsewhere. Its net gain on this set was zero. Do not use the five demonstration prompts to choose weights.

1. Freeze a fresh synthetic split before comparing tree-only, GRU-only and mixed scoring under the same Kotlin policy. Keep today's cases for regression. Measure each with and without the double prior. Prefer the simplest approach that satisfies retention and latency goals.
2. Diagnose drift with controlled personal offsets and unseen keys. Separate poor candidate generation from poor ranking by recording aggregate target-in-beam counts only inside synthetic evaluation. Measure whether a calibrated literal fallback reduces substitutions.
3. Add an optional review step for intended, extra and uncertain contacts. Keep labels volatile. Separate first attempts and edited attempts. Test cancellation, rotation, private mode and noisy sensor absence before supervised trials.
4. Evaluate later sessions on real devices with consent. Gate any opt-in IME experiment on ownership, restoration, privacy and retention checks in sections 2 and 7. Roll back to V2 on failure.

## 10. V3.1 experiment after the Motorola trial

The live third row and inspector now use V3.1. V3 continues to run on identical input. Next snapshots up to 64 contacts in memory for five more comparisons on a background thread. Submission waits for the scores. Navigation and generation checks prevent stale scores from entering another exercise. The target is used only by alignment. The temporary replay finishes even if the screen is closed, then its inputs are discarded. No live IME changes.

### Two independently testable changes

1. [BurstEvidence](../engine/src/main/kotlin/dev/steadytouch/BurstEvidence.kt) keeps a decaying sum of earlier model scores and effective sample size. Training extra odds are estimated as 0.5 × 0.34 × 2.2 from the simulator. Two prior observations shrink small samples toward that rate. Decay time is 600 ms. The upward log-odds adjustment is capped at 2 and scaled by current evidence above 0.5, motion and anchor distance. It fades between half a key and 1.5 pitches. Spaces, malformed boundaries, a gap of 600 ms or a displacement of at least 1.5 pitches reset history. No boost on protected doubles. This is temporary inference with hand-set assumptions. There is no persistent training on the user's input.
2. When two strings are close in score, check whether any competitive path emits a character for this tap. Only group when all paths within the 0.6 margin skip it and retaining exactly the displayed prefix is also competitive. Otherwise preserve V3's literal fallback. This avoids changing earlier text merely because several paths agree on the current contact.

### Interpreting the next run

Use the same five prompts once. Leave mistakes in place. Start the aggregate watcher only for an authorized session. Subtract consecutive counters to obtain individual sample scores. The original v3, extra, missing and wrong fields retain their meaning. Compare adaptive, aExtra, aMissing and aWrong against them. Separate attempts with undo. All five additional columns are edit counts after making just one change to original V3. Lower is better.

- If agreementOnly improves and burstOnly adds omissions, prefer agreement alone on a future independent run.
- If noFallback improves aggregate error, check intended doubles separately before weakening fallback. In the scripted clean exercise this variant lost accuracy.
- If noCenter or noDouble helps one prompt, check alternating centers or deliberate doubles respectively. A single improvement cannot justify removing a safeguard.
- If V2 still wins on dense repeats, investigate the V2 group boundaries under the same retention controls. Keep comparisons independent and avoid picking a winner after seeing the target.

### Synthetic stress suite

Run `./gradlew --offline :engine:test --tests '*BurstTest' --rerun-tasks` and compare engine/build/v31.csv with [recorded counts](../experiments/v3/v31-results.csv). The 96 seeds starting at 78421 generate eight-letter random targets per condition. The clean control has centered jitter. Other conditions add one to four nearby contacts with 68% probability per letter. Lateral allows 0.95 pitch of horizontal scatter. Delayed uses 95–219 ms gaps. These are deliberately severe development cases, not fitted to a person's trace. The previous row replays the existing 384 samples. Tree and GRU columns use one model at a time under the original Kotlin policy.

| Condition | V2 edits | V3 edits | V3.1 edits | V3 to V3.1 missing characters |
|---|---:|---:|---:|---:|
| Control | 10 | 0 | 0 | 0 → 0 |
| Dense | 20 | 52 | 41 | 3 → 5 |
| Lateral | 638 | 352 | 288 | 1 → 2 |
| Delayed | 573 | 536 | 351 | 0 → 0 |
| Previous | 385 | 346 | 292 | 4 → 5 |

Keep the lab isolated until independent retention and recovery checks pass. These counts report alignment edits only. The earlier phone trial cannot be replayed because it retained no touch history.

## 11. V3.2 neighboring-key test

The six-prompt lab displays raw, V2 and V3.2. The added final sample is “next exam”. The watcher stops after six submissions. The new aim, aimExtra, aimMissing and aimWrong counters belong to V3.2. Prior adaptive fields remain V3.1. Restore V3.1 changes the displayed prediction for this sample only. All engines are scored independently regardless of the displayed row. Clear resets display and transient state.

[SequenceV3](../engine/src/main/kotlin/dev/steadytouch/SequenceV3.kt) tests a trajectory heuristic only under AIM policy. The first point and path mean must be within 0.32 and 0.34 pitches of the same adjacent key and the release within 0.75 of that key. The mean then replaces the usual spatial observation. A full centered miss has no such evidence. [AimDecoder](../engine/src/main/kotlin/dev/steadytouch/AimDecoder.kt) independently evaluates provisional single-word repairs after physical filtering. Only unknown non-prefix tokens of 4–12 letters are considered. A candidate can substitute one neighbor and optionally remove one duplicate, or remove just a duplicate. Existing frequency and margin gates apply. Preserving recognized words and prefixes sacrifices some recall. No target is passed into either stage. The automatic repair expires on further typing if the new token no longer supports it. Space finalizes the displayed token in the lab. Clear or Backspace replays remaining contacts.

Use fictional controls. Try a light X landing with release barely across the Z boundary, deliberate Z centered, an ambiguous token like tezt, and nezt ezzam during the last exercise. Keep deliberate replacements separate from natural attempts. No actual host typing is changed. Check the no-correction controls before considering wider trials.

[AimTest](../engine/src/test/kotlin/dev/steadytouch/AimTest.kt) uses seed 83911, 300 entries selected from the first 2,000 eligible dictionary entries and center taps spaced 350 ms apart. Known controls remained intact. Of 300 neighboring substitutions 268 were repaired exactly. With the wrong key duplicated 261 of 300 were exact and one case worsened. Seven of 300 arbitrary strings were incorrectly changed. This dictionary-dependent test measures the repair path on familiar words, not human accuracy or generalization. Next test independent names, transliteration and natural timing. Consider stronger spatial requirements for ambiguous vocabulary before any IME trial.

# Calibration and decision design

See [V13 joint decoding](16-joint-decoding.md) for the current automatic pause review, model and feedback policy.

See [V12.1 sentence correction and next steps](15-sentence-window.md) for the previous sentence model and evaluation.

See [V12 runtime and validation](14-finals.md) for the current implementation. Earlier version notes below describe their respective builds.

[V6 automatic reconstruction](13-sentence-intent.md) is the active path. It supersedes the older suggestion, manual check, confirmation and short composition descriptions below.

See [Unified typing](11-unified-typing.md) for the active engine and screen locations. Earlier V2 and V3 deployment notes describe historical builds.

See [V4 personal touch](10-personal-touch.md) for the new optional regional calibration, verification and profile format.

## Two-minute target

The optional lesson uses 19 intended contacts across meet, coffee, book and smile. Hold the target until a non-overlapping contact lands within 0.7 key pitches. Ignore repeats of the prior key when a different key is requested. Require at least 110 ms between down events for same-key doubles. Advance only when the word is complete. Keep the old profile until Save. These thresholds and the two-minute target still need human testing. Without a measured repeat window the starter uses 105 ms.

## Offline text recovery

On Space, check lowercase out-of-dictionary words for adjacent substitutions, swapped letters, missing doubles and extra repeats. Use frequency and the margin over the next option to decide whether to correct. Word Undo restores the prior spelling.

PhraseRescue aligns two lower-case tokens with a short list of common phrases. Dynamic programming lets multiple contacts map to one key and discounts neighboring QWERTY hits and missed doubles. An internal period can act as a stray tap. Reject distant pairs and exact known phrases. Show the best remaining match as an explicit choice. No automatic phrase replacement. The practice pad can compare both raw and filtered taps. The IME uses only its own current composition, so results can differ. The current [sentence window](11-unified-typing.md) checks overlapping pairs and keeps earlier words available for optional repair. A word correction, unsupported character, cursor change or editor reset may break the pair.

## Spatial fitting

Collect intended target plus initial, release and trajectory coordinates normalized by key pitch. Exclude distant mistakes from fitting and count rejections. Keep geometry consistent. Learn the pooled median displacement. Estimate key-specific residuals with n/(n+lambda) shrinkage toward the shared estimate. Two examples per key do not support separate covariance estimation. If there are too few usable labels or wildly scattered observations, abstain. Protect core hits, row edges, controls, unrelated keys and ambiguous ties.

Each candidate representation is scored against leave-one-out pooled centers. Calibration uses a shared diagonal Gaussian with regularized variance per axis. Rank by w dx² + dy²/w where w = sqrt((vy + .04)/(vx + .04)), limited to 0.7–1.4. Older profiles use w=1 until recalibration. Precomputed neighboring candidates avoid filtering and sorting all centers on every tap. Margin equals runner-up distance squared minus best distance squared. Require a plausible absolute distance too. This score is not a calibrated probability. Use an independent held-out set to tune strength, margin and shrinkage.

## Cross-key contacts and mixed spelling errors

Track the last accepted release and the most recent release separately. At default strength with low motion, two contacts on different letters can share one output when the gap is at most 95 ms, the releases are within 0.38 pitch and the second press lasts at most 170 ms with little sliding. A burst can continue within 0.59 pitch and 125 ms, bounded by 10 contacts and 1.65 seconds from the anchor. Do not walk the anchor across the keyboard. Key center to adjacent key center is roughly one pitch. Offer Restore for the last suppression. Vibration follows acceptance.

For same-key contacts, use a prefix index to check if a common double can follow this prefix. For example, me can become mee. Protect such doubles from the extended pair rule. With an unlikely double and close locations the first gap may reach 155 ms. This can affect unfamiliar names or acronyms. Learned caution, weaker strength, high motion, overlap, invalid or missing data reduce intervention. A cross-key Restore is per-key feedback and does not encode the preceding key.

A separate beam search keeps up to 48 plausible dictionary prefixes per tap. Consider literal and neighboring keys, extra contacts and missing double letters. Re-rank complete words using word frequency. Offer a single explicit suggestion for eligible unknown 4–16 letter inputs. This search is independent of the small phrase list and never auto-applies its result. Profile latency and memory on low-end devices before release. Both touch grouping and spelling use engineering heuristics.

## Repeat decision

Compare consecutive distinct contacts of the same unmodified raw letter using up-to-down gap, displacement in key units, contact duration and overlap. Protect intentional doubles using a fraction of a lower quantile of intentional gaps. Do not convert a suppressed tap into the next time anchor. Skip negative gaps. A spatial replacement can anchor a burst. Conflicting evidence or overlapping timing means keep. A restored letter is strong evidence against intervention. Lack of Undo supplies no reliable label.

Future training requires participant-confirmed accidental contacts as well as intentional repeats. Split by participant and session, hold out a final test set, standardize features using training data only, compare regularized logistic regression to a timer and report false suppression. Do not ship invented model weights. A character prior must win separately on names and Romanized Hinglish. Keep the dictionary-free mode.

## Continuous adaptation

The calibrated model is immutable. Version 2 adds a separate per-key shift, margin penalty and repeat multiplier. This is online supervised adaptation. A model choice by itself never trains the next choice.

- Confirm on a replacement moves the proposed key center 9% toward the labeled point and decays the source key penalty by 25%. Undo updates the raw key instead and raises its evidence requirement by 0.34 up to 0.65. Displacements are clipped to 0.12 pitch relative to calibration.
- Restore shrinks the source letter’s repeat window to protect that gap even at maximum assistance. Confirm on a suppressed repeat recovers 10% of the distance back to the original calibrated multiplier. A zero window cannot train on automatic suppression again without a reset.
- Confirm, Undo and Restore require an active pending action in the same editor at the expected selection. A new key, hidden window, changed selection or failed host edit cannot supply a positive label. Undo clears the decision history and assistance continues on the next tap.
- Test feedback count, restart persistence, reset without losing calibration and handling of off-distribution samples. Values are heuristic engineering choices pending participant evidence. Sparse observations may overprotect a key.

## Experimental motion

Accelerometer and gyroscope observe phone translation and rotation. A phone on a table can report zero movement while fingers shake. Vehicle vibration can cause false positives. The eight-second frequency experiment remains separate from prediction. An opt-in motion guard uses short-lived energy estimates in eligible typing sessions and practice replay. Track actual timestamps, sample gaps, sensor availability, orientation and missing data. Compare touch-only vs touch plus motion on identical participants and sessions before considering default activation. Never turn a spectral peak into a diagnosis or assume an individual's tremor frequency from a condition. [Sensor definitions](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion).

LiveMotion maintains up to 400 ms of recent samples per sensor at a requested 50 Hz. At least six observations spanning 160 ms are required. Reject samples older than 120 ms and clear windows after gaps above 120 ms. Use vector RMS after removing mean acceleration, and raw vector RMS for angular rate. Scale acceleration from 0.55–3 m/s² and gyro from 0.18–1 rad/s to [0,1]. Take the larger available value. Missing evidence falls back to the touch model.

A risk r increases the spatial margin by 0.6r and shrinks the repeat window by (1−r). At r ≥ 0.8 keep the input and break the repeat chain. No sensor measurement independently proposes a letter. These limits are experimental. The replay screen holds temporary scalar scores alongside fictional practice taps and reports coverage.

## Sequence model and natural calibration

IntentEngine wraps the previous Decoder so both can replay the same contacts. Board processes historical and current MotionEvent coordinates in order, reduces the path to length, reversals, peak speed, peak acceleration and final size and pressure, then releases the path. A logistic model combines these with timing, key identity and displacement. Its starting coefficients are heuristic. They are not clinical or population estimates.

Keep the best 16 paths across up to 12 contacts. Expand up to three nearby keys plus an extra-contact transition. Spatial cost uses the personalized key center, shared variance and axis ratio. A weak dictionary-derived character bigram score favors familiar transitions. Scoring retains ambiguity. The current policy can suppress a high-margin extra and can revise one preceding character after a close departure and return. Only revise an exact suffix of the keyboard's own composition. Existing replacement and repeat rules remain active. A likely double is protected even for very short non-overlapping gaps. This may retain a genuine bounce. Suppression of faster doubles and false grouping of deliberate boundary movements remain possible. No generative model is used.

Test my typing aligns each of the first four submitted samples with its target by dynamic programming. Diagonal matches supply spatial labels, extra contacts supply inferred positive labels and adjacent aligned contacts supply negatives. Ambiguous examples may be mislabeled. Require 12 spatial labels and regularize variance. Fit bounded logistic adjustments with at least two positive and six negative examples. Otherwise retain the initial temporal prior. Three separate prompts compare the old decoder, current profile and proposed profile via edit distance. The target is never an input to live decoding. A strict total improvement over current and no regressions against current or raw on any check are required to offer Apply. Applying replaces the previous profile including explicit feedback. There is no automatic persistence of training examples or silent fitting from ordinary text.

## Recent motion and alignment

AdaptiveContext estimates recent instability from reversals and close contacts. It slightly increases support for extra-contact paths during a burst. Only stable contacts near a key contribute to small motion-conditioned aim adjustments. Separate in-memory residuals cover three drift regions and four device poses when opted into motion sensing. Pose derives from filtered acceleration, not hand identity. Motion, pause and editor lifecycle constrain adaptation. Replay draws contact paths only within dedicated practice and shows decisions rather than claiming user intent. See [language model details](08-local-model.md).

## V20 timing and personalization

SequenceV3 in unified mode now uses repeatPrior as an odds multiplier for same-key contacts with a reliable profile. Calibration needs at least 12 labels and a 65–120 ms window. Missing or starter windows are neutral. Above a faster typist’s window the multiplier can decrease to about 0.70. Only an existing dropped run can get an increase, capped at 1.10. No multiplier for neighboring keys, high sensor risk, unfamiliar context or gaps beyond 225 ms. Existing plausibility and center protection remain. GestureFit maps average calibrated horizontal and vertical spread to 15–22 dp and 31–41 dp cursor detents. Hold extensions are 0–140 ms. No silent relocation of visible keys.

SentencePace takes the median of up to nine intervals in 95–900 ms after at least four observations. Wait three median intervals, clamped to 650–1550 ms. Otherwise use 780 ms. Existing worker deadline and ownership checks remain. SentenceCase anchors capitals to punctuation in the owned text. Other mixed case remains a composition boundary. These are engineering heuristics. No new trained weights or real-user benefit claim.

## V27–V30

See [paragraph reconstruction](21-v27-v30.md). The live decision and repeat filtering remain active. A temporary spatial distribution preserves contact alternatives for joint review. The keyboard uses existing calibration and a bounded three-region moving residual. The new [severe-error GRU](../experiments/v29/README.md) uses synthetic corruption of public English text. It does not learn from messages. The original sentence network remains available for milder inputs. Neither the relative spatial weights nor a margin over alternative sentences should be reported to users as calibrated confidence. Substantial unresolved errors remain under extreme drift.

The final V30 update adds [an all-letter displacement model](../experiments/v30/README.md), coherent directional inversion and a constrained rebound search. The supplementary model is used only for high uncertainty in eligible text. It is separate from the deterministic direction detector. A high score under the train-time generator cannot justify clinical claims or unrestricted rewriting.

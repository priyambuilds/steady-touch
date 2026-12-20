# Evaluation and release plan • V31–V40

[Roadmap](22-flow-roadmap.md) · [Research](23-flow-research.md) · [Runtime](24-flow-runtime.md) · [Training](25-flow-models.md)

**Primary product question.** Can a person write what they intended with fewer manual corrections, less effort and no loss of control? The program should win by preserving the person's meaning. A prettier paragraph alone is insufficient.

## 1. Freeze the comparison

Before changing the engine, archive the exact [V30 baseline](06-status.md), SHA-256 starting 18da0072, its source state, app settings, public training manifests and model digests. Record any local source differences. The stage script builds the current sources with a version parameter. It cannot recreate an old source tree. Keep an isolated baseline checkout or archive with no profile, device captures or private files.

| Existing exercise | Final V30 evidence | Interpretation |
|---|---|---|
| 120 clean, 120 moderate, 120 severe lines | 120, 21 and 5 exactly recovered | Reused development suite. Retain as regressions. |
| 24 directional paragraphs | 1,536 input edits, 996 live, 885 after review, 0 exact | Two worsened by word distance despite aggregate character gains. |
| 30 repeated-review trials | 1,594 input edits, 1,011 live, 849 after review, 0 exact | Six prompts times five seeds, not 30 independent writers. |
| Uniform phone shift | 57 planned edits to 5 | Highly idealized shared geometry. |
| Changing phone bursts | 68 to 29 | Significant uncertainty remains. |
| Resampled direction on phone | 83 to 50 | Most errors remain. Do not pool away this result. |

These comparisons are historical, not new runs. Preserve known failures as fixtures and create a separate holdout. Real typing has no target unless supplied independently. Aggregate IME counters alone cannot establish correctness.

## 2. Attribute each missed correction

Start on fictional JVM replays. Assign evaluator-only ground truth to each intended segment after the decoder has returned. Record aggregate stage counts, never real editor strings or contact sequences. Use edit alignments with insertion, deletion, split and join support. Track ambiguous alignments separately.

| Stage | Diagnostic | If it fails |
|---|---|---|
| Raw contact evidence | Did any retained reading include the intended key or a valid omitted-contact explanation? | Revisit geometric weighting, initial filter and bounce alternatives. |
| Candidate recovery | Did any complete word or sentence in the candidate set match an accepted reference? | Improve decoder, alignment and beam diversity. Report recall at 1, 3, 5 and 8 before pruning for the verifier. |
| Ranking | Conditional on availability, did the correct reading outrank literal and alternatives? | Improve paragraph scoring, calibration and counterfactual training. |
| Safety | Did an otherwise correct reading fail a gate? | Count valid abstentions versus missed opportunities. Change a gate only with negative controls. |
| Scheduling | Was a useful result superseded, deferred or past deadline? | Improve scheduler and safe append-only merging. |
| Android write | Was the correct change applied, confirmed, stable and recoverable? | Fix ownership, host compatibility, casing and inverse operations. |
| Outcome | Did the writer accept the result and need fewer manual edits? | Reassess meaning, timing, surprise, layout and user preference. |

Report the first failing stage per error and an “unknown” bucket. Also report the frequency of **introduced** errors when the live path was already correct. Separate no-proposal, literal-won, late, unsafe and unavailable-model counts. The grammar request counter is not a census of all model calls.

## 3. Controlled experiments

Run each comparison on identical fictional input, settings and seeds. Run device conditions in randomized order, include cold and warm starts and document thermal state. Use paired estimates and intervals, clustering repeated seeds by prompt and human tasks by participant. Do not count characters as independent people. Keep a sealed final set for the release decision.

| ID | Compare | What would change the plan |
|---|---|---|
| E1 | V30 vs V31 shadow ledger | Any changed visible output with writes disabled or lost evidence blocks rollout. |
| E2 | Pause-only vs append-safe scheduling with identical deterministic proposals | Adopt only if more useful changes arrive before Send without unsafe writes or disruptive revisions. |
| E3 | V30 vs edit tagger vs generator vs combined | If top-k recall does not rise, revisit representation and data before a larger LLM. |
| E4 | Text-only vs text plus landing weights vs full movement features | Keep only incremental gains at matched false-change risk. Test missing sensors and conflicting signals. |
| E5 | Current sentence only vs ordered paragraph vs shuffled context vs unrelated context | A genuine context gain must depend on relevant evidence and generalize to new topics. |
| E6 | Frozen candidates with compact scorer, Qwen 0.5B, Qwen 1.5B and no optional model | Compare selection, added latency, memory, energy and coverage. A grammar demo cannot select a paragraph model. |
| E7 | Fixed alternatives vs one constrained second proposal pass | Require fewer missing targets and no uptick in introduced facts, unsupported substitutions or changes to already correct text. |
| E8 | Starter vs personal map vs temporary drift vs optional vocabulary, one factor at a time | Measure individual wins, ties and losses. Disable harmful adaptations for that profile. |
| E9 | Static effort vs adaptive intensity | Require better recovery at comparable stability, battery cost and clean preservation. |
| E10 | English-only vs mixed-language routing | Bilingual review must confirm intent, language choice, names and register. |
| E11 | V30, candidate build, usual keyboard and optional literal baseline | Evaluate task effort with consenting users. An improvement on synthetic distance alone is insufficient. |

### Semantic challenge set

Create at least 100 diverse context families for the pilot, each with two or more supported readings, a no-cue continuation, a distractor and a contradictory or protected case. Keep groups intact across splits. Include line-three clues, an initial real-word error, multiple simultaneous mistakes, different sentence lengths, abbreviations, Hinglish, repeated names, quotes and manually restored wording. Reuse the [vatt illustration](25-flow-models.md) only for development.

For each family, replay the exact same initial contacts. Score changes at four moments, before the clue, after the clue, after a distractor and after Undo. Track early unsupported commitments, correct delayed resolution, failure to change after disambiguation, false changes on controls, time to settle and reversals. Report both “all cases” and “physically recoverable” results. Freeze rules and remove hand-authored topic assistance in a separate pass. Use unrelated test domains and independently written prompts.

## 4. Metrics and provisional targets

These targets carry forward product ambitions. They are starting thresholds to validate, not current performance or externally established standards. Set the operating point on a calibration set before opening the final holdout.

| Metric | Definition and proposed target |
|---|---|
| Clean preservation | Exact surface preserved on at least 99.5% of already-correct inputs. Report absolute number and type of unwanted changes. |
| Character and word error rate | Total edit distance divided by total reference characters or words. Report micro totals and per-prompt median, p90 and worst group. |
| Error reduction | 1 minus final distance divided by input distance. Use only nonzero input error totals. Aim for consistent shift ≥95%, moderate ≥90%, severe ≥75%, random neighbor ≥60%. Define each generator before measurement. |
| Exact recovery | Exact full sentence and paragraph matches including whitespace and case. Also score normalized text separately. Report acceptable alternate references for free writing. |
| Edit quality | Precision, recall and precision-weighted F0.5 for supported grammar edits. Separate recovered originals from paraphrasing and unsupported fluent substitutions. |
| Meaning | Blinded judgment of intent, roles, modality, polarity, facts, timing and voice. Report harmful changes per 1,000 automated changes and per 100 tasks, with uncertainty. |
| Protected content | Zero observed changes in the locked challenge suite. A single protected failure blocks that feature path. A zero count is not a population guarantee. |
| Recovery | All eligible accepted groups reversible in tested editor states. Report unsupported states separately. Zero duplicate, lost or wrong-field writes. |
| Stability | Changed earlier characters per 100 intended, flips per sentence, p95 stabilization time, edits while reading, Undo rate and manual re-entry after Undo. |
| User effort | Compare manual corrections per 100 intended characters, correct characters per minute, task completion and rated effort. Ambition of 60% fewer manual corrections versus the usual keyboard at equal meaning quality. |
| Coverage and abstention | Report both the fraction attempted and results on all inputs. An engine that abstains everywhere cannot win. Plot harm versus coverage by operation and language. |

For a clean-preservation target of 99.5%, 120 clean lines give weak evidence about rare errors. As a rough planning bound, zero failures in 600 independent trials gives a one-sided 95% upper failure bound of about 0.5% using 1 − 0.05^(1/600). Related prompts and repeated seeds are correlated. Expand held-out users and domains rather than relying on repeated variants of one phrase. Use paired participant-level intervals and report uncertainty even if no errors occurred.

## 5. Timing, device and editing tests

| Measurement | Starting target | Instrumentation |
|---|---|---|
| Immediate input | p95 under 16 ms for contact handling. Report physical-to-visible latency separately. | Monotonic phase timing, editor receipt in a controlled host and observed frame presentation |
| Letter revision | Under 30 ms | Eligible release to rendered change |
| Word revision | Under 100 ms | Completed boundary to rendered local change |
| Sentence evaluation | 150–300 ms | Queue, inference, verification, host and visible response separately |
| Deep paragraph evaluation | 400–1,500 ms | Same breakdown, stale fraction and useful results before Send |
| Optional visual feedback | 80–150 ms, disabled for reduced motion | No blocking or movement of targets. Do not assume control over another app's text animation. |

The wait before starting a job is additional to inference. Record end-to-end totals as well as phase times. Report cold, warm and sustained p50/p95/p99, peak PSS, APK and model size, first-key delay, slow frames, power-save behavior and throttling. Use a scripted fictional typing workload with matched brightness, refresh rate, layout and duration across builds. Compare V30, immediate-only, small model and optional LLM on the Motorola and a physical target iQOO. Verify accelerator operation and fallback before an NPU claim. Never deliberately overheat the phone.

### Required editor matrix

1. JVM fake editor with a virtual clock and randomized event order. Delayed, duplicate, rejected, transformed and coalesced writes. Append during scoring. Race profile reset, Undo, selection, field switch and incoming hardware keys. Assert identical later suffix and application at most once.
2. Android test hosts with standard multiline and single-line EditText, Compose, a controlled WebView and a host rejecting composition. Verify emoji, combining characters, punctuation, RTL boundaries, mid-word cursor, select-all, pasting, autocapitalization, Enter, Send, rotation, resize and process restart.
3. Dedicated lab device or emulator with explicitly permitted disposable third-party drafts. Never inject into personal messaging fields on a user's phone. If a host transforms or silently commits composing text, disable late writes until verified.
4. Password, email, phone, numbers, OTP metadata, no-personalized-learning, unknown and private fields. Assert no model calls, no recovery content, no sensor updates and no persistence. Test generic fields containing possible codes without claiming universal detection.
5. TalkBack, Switch Access, high contrast, large text, reduced motion, narrow and tall layouts, one-handed use, precision mode, light contacts, no calibration and optional model missing. Measure whether automatic changes interrupt speech or cause confusion.

### Device workflow

Use [existing device rules](05-validation.md). Only test in an empty fictional draft after confirming owner authorization, selected keyboard, exact geometry, focus and APK hash. Keep focus guards before every injection. Stop if another app appears. Never silently select a personal keyboard, erase a profile or grant microphone permission. For V30's known Motorola geometry only, the every-letter test is

    python3 -B scripts/v26_paragraphs.py SERIAL 14 15 16 17 5 3 --undo

Run cases 9–13 separately for every-word corruption with lost spaces. Verify the actual text only in memory. Check the printed Undo result as well as process success. End with a cleared draft. Do not reuse hard-coded coordinates on another device.

## 6. Human validation

- Recruit consenting participants with a range of input patterns, vision needs, language preferences and assistive technologies. Participation does not require recording a diagnosis. Offer accessible consent, breaks, withdrawal, comfortable posture and no timed pass/fail.
- Begin with a small feasibility study to estimate within-person variation. Size a later study using the observed variability and a preselected meaningful effort reduction. A pilot does not establish population benefit.
- Counterbalance the usual keyboard, V30 and candidate. Offer comparable familiarization. Use different matched fictional prompts per condition and counterbalance order, topic and length. Include copy tasks, fictional intent tasks and a short free-composition exercise with no saved content.
- For copy tasks compute local distance and corrections. For open-ended tasks ask the participant whether intent and voice were preserved, whether any change was surprising and whether recovery was easy. Review content only on the participant's device with consent. No real draft export, videos, messages, logs or retained touch paths. Collect only separately authorized non-content study responses and aggregate scores.
- Report individual wins, ties, losses, fatigue and opt-outs. Treat worsening outcomes as actionable even if the group average improves. Stop a session for discomfort, unexpected exposure, loss of control or a serious change of meaning.

## 7. Deployment gates and rollback

- **G0 • Reproducible baseline.** Versioned sources, hashes, fixture manifests, supported fields and privacy tests. Keep the original APK.
- **G1 • Shadow only.** Run proposals without writes on fictional exercises. Demonstrate candidate coverage, no persistence and deterministic recovery under interleavings.
- **G2 • Controlled writing.** Enable only in the disposable practice host. No wrong-field, protected, irreversible or duplicated edits. Baseline touch filtering and clean controls must pass.
- **G3 • Verified editors.** Enable a narrow set of edit classes in validated ordinary editors. Record limitations and fallback. No new access to surrounding messages.
- **G4 • Opt-in evaluation.** Pass real-user effort, meaning, stability, accessibility and hardware checks. Freeze thresholds, re-run independent tests and report regressions.
- **G5 • Release.** Review packaging, signing, model provenance, dependency licenses, manifest, backup exclusions, privacy disclosures and reset. Rehearse local rollback to V30 behavior without losing settings.

Separate local feature switches for ledger writes, async merging, model family, cleanup, vocabulary, intensity and language. A verifier failure, invalid model or unsafe editor disables only the affected capability. A severe safety failure disables the entire new writing layer. The user retains the ordinary keyboard and literal bypass. Do not depend on an Internet kill switch.

### Per-stage evidence template

Record stage, source revision, APK and model checksums, settings, supported editors, languages, fixture version, device, OS, comparison conditions, denominators, uncertainty intervals, all regressions, missing evidence, recovery checks, thermal and memory observations, release decision and rollback path. Include no identifiable user content. Append observed results to [status](06-status.md) only after running the work.

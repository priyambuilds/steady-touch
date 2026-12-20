# SteadyTouch Flow • V31–V40 implementation plan

**Status — cumulative development builds exist.** See [implementation and open gates](27-flow-results.md) for measured scope. [V30 evidence](06-status.md) is the baseline. No feature below has shipped by virtue of this plan. Use this as the entry point for future work, alongside [product decisions](01-product.md), [architecture](02-architecture.md), [privacy](04-privacy.md) and [validation](05-validation.md).

| Read next | Question it answers |
|---|---|
| [23 • Research and architecture choices](23-flow-research.md) | What evidence supports the design and what remains hypothetical? |
| [24 • Runtime and editing protocol](24-flow-runtime.md) | How can a late result fix line one without losing line three? |
| [25 • Data, training and semantic evaluation](25-flow-models.md) | How will models generate missing interpretations, rank paragraphs and preserve intent? |
| [26 • Experiments and release gates](26-flow-validation.md) | Which experiments determine whether to ship, constrain or discard each component? |

## Decision in one minute

Keep the immediate V30 physical decoder. Give the keyboard a temporary record of how each visible word relates to its contacts. Train a compact model to propose competing **complete sentence interpretations** from those uncertain contacts. A second model reads the paragraph, compares interpretations and can request a new interpretation of a damaged span. Only a validated list of changes can reach the editor. Let an unchanged earlier span receive a correction while subsequent text grows. Default to the literal reading if the evidence cannot resolve competing meanings. Keep automatic behavior, a quiet keyboard and a simple recovery action. Do not add a suggestion step.

**Primary hypothesis.** At an equal clean-text and meaning-change risk, preserving alternative touch readings, training on incomplete sentences and scoring alternatives using both preceding and subsequent sentences will reduce manual edits and unresolved word errors compared with frozen V30. A larger optional LLM is one experiment. Its size alone is a poor predictor of success when the right answer is missing from its choices.

**Falsification.** Compare the same input streams with and without each stage. If human-rated meaning, correction effort or visual stability gets worse, do not enable the stage even if average character distance improves. If paragraph context brings no improvement over a matched sentence-only model on previously unseen delayed cues, keep the cheaper model and investigate the data. If a stronger scorer wins only with the correct candidate injected in evaluation, invest in candidate generation first.

## What V30 really does

Use the following source paths relative to [engine](../engine/src/main/kotlin/dev/steadytouch/) and [Android](../app/src/main/java/dev/steadytouch/). These observations describe the inspected implementation. Recheck after changes.

| Capability | Evidence and limitation | Planned improvement |
|---|---|---|
| Repeat and nearby-key filtering | TypingEngine, Landings and BurstDirection retain alternatives and suppress rebounds. Filter counts cannot establish intent. | V31 preserve discarded alternatives. V38 calibrate repeat vs deliberate doubles. V40 label errors on fictional tasks. |
| Personal touch and ergonomics | Landings uses calibrated offsets and regional estimates. V28 tied V27 on the fixed directional test. Layout changes can invalidate geometry. | V31 attach layout version. V35 and V38 compare per-person fits with the starter, reset stale offsets and default to the safer fit. |
| Motion and light contacts | Existing sensor and physical features can be unavailable or misleading. ADB cannot validate hand movement. | V38 compare identical in-memory trials with motion off, on and unavailable. Test light contact, grip and desk conditions. |
| Letter and word correction | LiveSession, SentenceWindow and spelling heuristics act while typing. Valid but unintended words are difficult to reopen. | V31 retain original readings. V33 use alignment-aware edits and copy paths. V34 evaluate valid alternatives with context. |
| Severe reconstruction | V29 and V30 GRUs score noisy keys. The directional inverse assumes idealized geometry. Changing direction remains hard. | V33 compare a touch-conditioned sentence model with the GRUs on different generators, layouts and people. |
| Missing and extra spaces | JointSentence can split and join candidates. The old tracker can lose correspondence on changed boundaries. | V31 many-to-many contact links. V33 model insertions and deletions across spaces. V37 atomic grouped Undo. |
| Sentence correction | JointSentence evaluates combinations. Its main word history keeps up to 12 words and resets at punctuation or newline. SentenceContext uses lexical associations, including world and atlas. | V33–34 learned context, alternate complete readings, unseen topic tests and a rules-disabled comparison. |
| Grammar | ParagraphLanguage proposes one constrained pronoun and verb fix on an eligible pause with an optional model. This path is skipped when joint repair returns an edit. | V36 evaluate grammar and spelling together on a common draft, including unfinished prefixes. |
| Paragraph context | 1,024 supported characters and 96 completed spans plus current input. One network processes word-aligned chunks up to 192 characters. Anchors only help particular cases. A blank line seals earlier text. | V31 stable evidence. V34 overlapping context, earlier and later evidence and explicit coverage reporting. |
| Continuous review | PauseReview interrupts on new contact. Adaptive heavy-noise boundary checks can start after 115 ms. A result can go stale while writing continues. | V32 allow safe append-only merging, coalesce jobs and measure missed application opportunities. |
| Semantic understanding | SentenceContext requests optional ranking for up to three uncertain slots on eligible boundaries within 240 characters. LocalRanker accepts two to five strings. [Native scoring](../native/rank.cpp) uses a 128-token buffer per choice and sums token scores. | V34 generate alternatives, choose a context budget by tokens, rerank complete hypotheses and reject meaning changes. |
| Personal language | SessionVocabulary protects up to 16 eligible restored spellings in the current editor with learning enabled. Shortcuts are user-provided. | V35 explicit local vocabulary and bounded feedback. No implicit message collection. |
| Writing style and formatting | Sentence capitalization, basic punctuation and optional double-space period exist. General formatting, grammatical cleanup and restart resolution are absent. | V36 add minimal, confidence-gated transformations. Preserve deliberate emphasis, dialect and voice. |
| Recovery | Immediate Backspace passed a delayed cue test after a prior failure. Pending recovery is single-step. | V31 reversible operation storage, V37 bounded undo groups and rejection locks. |
| Multilingual input | Mixed-language protection and literal language panels exist. English correction is restricted to a small alphabet. | V39 Romanized Hindi and English first. Evaluate each script separately. Preserve literal fallback. |
| Product validation | Motorola synthetic trials and JVM suites are useful engineering evidence. Human effort, usability, long sessions, battery and broad editor support remain unproven. | V40 independent validation with volunteers, real devices, accessibility and release checks. |

## End-user contract

- Open an ordinary supported field and type. Immediate filtering stays responsive. Automatic edits should be small, infrequent and reversible. There is no requirement to tap a suggestion or finish button.
- The visible text belongs to the writer. The active paragraph may be reinterpreted. Earlier sent messages, previous fields, pasted text and sealed regions are outside the correction scope.
- A word can become more certain when later words arrive. A user correction wins over model preference. A one-tap Undo reverses the relevant automatic action and preserves later literal typing where ownership is still proven.
- Treat pauses, unusual phrasing, repeated words and switching languages as potentially intentional. Never infer health, ability, age or intent from movement alone.
- Keep existing private and sensitive-field bypass. No server, accounts, Internet permission, editor history extraction, hidden logging or mandatory model download.
- The desired experience resembles the cleanup of polished dictation. The keyboard has no reliable end-of-utterance signal. Never delay Send, silently change recipients, fire editor actions or edit after a message is sent.

## Build order and exit criteria

Versions are cumulative engineering milestones. Each starts behind a local development switch and ends with a decision. Start V37 safety and V40 validation infrastructure in V31. A numbered milestone is not a requirement to ship a losing experiment.

| Stage | Implementation and dependencies | Required evidence before advancing the feature |
|---|---|---|
| **V31 • Writing memory** | Freeze V30 APK, benchmark definitions and model hashes. Add DraftLedger, contact spans, literal alternative, protected spans, versioned anchors and before/after inverse edits. Mirror existing decisions in memory only. | V30 parity with writes disabled. Split/join, revision, cursor and lifetime tests. Report true candidate coverage before larger training. |
| **V32 • Continuous review** | Add ReviewScheduler and PatchValidator over V31. Start with deterministic fake proposals. Keep one active job and one latest request. Implement append-only rebasing and bounded retry. | No lost, duplicated or stale text across randomized timing tests. Verify real Android editor behavior and direct recovery. Compare continuous and pause-only coverage at matched risk. |
| **V33 • Sentence model** | In parallel with V32 after the V31 schema freezes, implement generator, aligner, copy/edit tagger and small constrained encoder-decoder. Compare with frozen V30 proposals. | Report top-1 and oracle top-k, clean retention, miss severity, language and device cost. Export only a model that adds useful candidates within budget. |
| **V34 • Paragraph intelligence** | Combine V32–33. Build context windows, alternate sentence sets, paragraph reranker, bounded second proposal pass and meaning checks. Compare optional local Qwen with the smaller scorer. | Unseen delayed cues, contradictory cues and distractors improve at fixed risk. Remove particular topic lists during one test. Show deployment works without optional weights. |
| **V35 • Personal language** | Bind a local lexicon to the consent, erase and private controls. Learn preference only from explicit evidence. Use optional user-entered phrases and session-only rejections. | Personal vs starter comparison on identical trials. Test wrong profile, alternate grip, private entry, reset and new user. No leakage or learned self-reinforcement. |
| **V36 • Writing cleanup** | Add capitalization and punctuation, articles, prepositions, agreement and constrained restart proposals. Train on prefixes and fluent controls. Keep broader paraphrase and inferred missing facts offline-only. | Per-operation precision, intentional repetitions preserved, grammar assessed by humans and an edit scorer. No automatic deletion of unsupported content. |
| **V37 • Recovery and meaning** | Expand V31 safeguards to versioned grouped history, restore wording, rejection locks and an accessible literal escape. Red-team names, quantities, negation, actions and languages. | Every accepted change has an inverse. Zero observed protected changes, unsafe writes or failed supported recovery in the release suite. Record coverage and uncertainty. |
| **V38 • Adaptive assistance** | Estimate current input uncertainty locally. Expand search under persistent difficulty. Use hysteresis and power limits. Evaluate gyro and acceleration features separately. | Demonstrate gains by participant and condition over static settings. No jump in unsupported edits, extra prompts or thermal degradation. |
| **V39 • Hinglish and language switching** | Introduce grapheme-safe mapping, language uncertainty, local normalization alternatives, explicit names and mixed-language evaluation. Keep unsupported scripts literal. | Bilingual reviewers assess meaning and voice. No unwanted translation or name changes. Separate gates for language pairs and scripts. |
| **V40 • Independent validation** | Lock tests before tuning, sign and benchmark a candidate, compare Android editors, repeat on Motorola and target iQOO, assess user effort and accessibility, rehearse rollback. | Document supported combinations and excluded cases. No production claim until the gates in guide 26 pass. |

## First implementation cycle

1. **Reproduce** the frozen comparison without modifying the phone. Record hashes, test counts, seed lists, model availability and settings. Keep an archived V30 build. Do not regenerate an earlier version by changing only versionCode.
2. **Attribute misses** using temporary JVM hooks on fictional prompts. Determine how many targets disappear at filtering, candidate generation, ranking, review cancellation or editor application. Keep a separate metric for a plausible harmful correction.
3. **Prove the writer** with a fake delayed patch, empty and nonempty compositions, concurrent suffix typing and an Undo. Demonstrate on an isolated emulator before any real editor. No neural model required for this milestone.
4. **Run a small model comparison** on frozen splits. Include a tagger, a constrained decoder and a stronger scorer receiving the same options. Spend further training budget on the failing stage.
5. **Revisit the decision** with one table showing word errors, exact paragraphs, semantic harm, rollback success, coverage, latency and memory. If safety or device cost fails, retain V30 fallback and the shadow evaluation.

## Engineering hygiene

Before building V31, extend the current stage allowlist and verification defaults deliberately, keep minSdk unchanged, and update CI only to a passing stage. Run the [validation guide](26-flow-validation.md). Record actual outcomes in [status](06-status.md), including regressions and device model. Use versioned model manifests, fixed fixture IDs and reproducible builds. No user content belongs in reports. Keep the decoder and patch logic runnable on JVM without Android or native libraries.

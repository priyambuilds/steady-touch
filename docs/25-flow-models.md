# Model and data plan • V33–V39

[Roadmap](22-flow-roadmap.md) · [Research](23-flow-research.md) · [Runtime](24-flow-runtime.md) · [Evaluation](26-flow-validation.md)

## 1. What the model should learn

Given eligible contacts, the text displayed so far and a bounded active paragraph, recover the writer's intended wording with the smallest defensible edits. Learn to copy, correct, defer or abstain. At time t only evidence available through t may be used. During evaluation the intended target is visible only to the evaluator. The model has no editor permissions and cannot issue application actions.

| Task | Typical ambiguity | Desired response |
|---|---|---|
| Physical | Interleaved nearby contacts versus a deliberate double | Preserve both readings until timing or lexical support separates them |
| Lexical | An actual dictionary word was produced by a neighboring key | Reopen only with retained physical evidence and decisive context |
| Sentence | Several uncertain words, missing space or incorrect agreement | Compare complete sentence interpretations rather than greedily committing each word |
| Paragraph | A later sentence resolves an earlier reference | Use evidence in either direction within the current paragraph, keep uncertainty when the clue is absent |
| Formatting | The writer left an unpunctuated fragment | Preserve unfinished text. Format a closed clause only when the operation qualifies. |
| Intent | A fluent alternative would alter a person, action or quantity | Keep the original even if the alternative scores higher |

### A falsifiable semantic test

Use the same fictional first sentence and exactly the same physical events for the ambiguous word in all variants. Keep related word lists disabled in one comparison. An example for development is `i saw a vatt by the window.` On QWERTY, V sits between C and B. An extra final tap leaves at least two plausible readings. A third possibility is the literal word “vat” with a bounce. Treat these as hypotheses and test candidate coverage first.

| Later text | Evaluation expectation |
|---|---|
| “It purred and curled up on the sofa.” | Prefer “cat” when physical support suffices. |
| “It folded its wings and hung upside down.” | Prefer “bat” under the same condition. |
| “There is still a lot of liquid in it.” | Consider “vat” even when a more common word has a higher prior. |
| “It is still there.” | Defer if alternatives remain close. |
| A blank line followed by a new topic | No change to the sealed first paragraph. |

Validate that each target is physically reachable before using the item as a ranking test. If the intended key is absent, record a generation failure. Include a no-cue case, misleading cue, duplicated phrase, quoted text, a name and a manually rejected alternative. Have reviewers reject forced or unnatural examples. Never count a familiar demo phrase as the independent semantic benchmark.

## 2. Training corpus

### Lineage and splits

1. Begin with the pinned [public corpus and V29 recipe](../experiments/v29/README.md) for reproducibility and [V30 corruption generator](../experiments/v30/README.md) for a baseline. The 21,527 training clauses cannot by themselves provide coherent long conversations. Randomly concatenating unrelated clauses is not a paragraph corpus.
2. Obtain appropriately licensed continuous prose and short conversational passages. Include everyday scheduling, transport, work, family, errands and unfamiliar topics. Use artificial names, locations and quantities. Record provenance, permitted uses, attribution, privacy review, language and redistribution conditions for every source. Keep test-only sources out of training.
3. Split by source document, author or speaker where available, template family and semantic topic before adding noise. Deduplicate normalized text and near-duplicate passages across splits. Reserve separate training, tuning, score-calibration and frozen test sets. Keep one independent corruption implementation and seeds hidden from tuning. Do not train on the test scripts.
4. For real exercises obtain explicit consent and provide fictional prompts. Under the current project rules no participant messages, typed sequences, motion paths, touch traces or surrounding editor content leave memory. On-device evaluation may compute approved aggregate results. Do not create a raw participant training set. Do not infer a diagnosis.
5. Produce a dataset card with source counts, unique clean paragraphs, corruption counts, exclusions, split hashes for **public fictional datasets only**, known biases and licensing. Never hash or log a user's draft.

### Pilot and scale

Start with 25,000–50,000 generated examples to check learning curves, alignment and the copy baseline. If the pilot improves true candidate recall without excessive clean edits, evaluate 100k, 500k, 1M and up to 2M examples. These are proposed batch totals, not unique human sentences. Count unique sources and report saturation. Never scale merely because local reconstruction loss falls.

| Starting share | Example family | Critical counterexamples |
|---:|---|---|
| 25% | Clean or acceptable text, slang, dialect, personal vocabulary, punctuation, small partial prefixes | Preserve uncommon valid words, emphatic doubles, “no no”, “very very”, “I can I can”, fragments |
| 20% | Local letter slips, transpositions, omissions, accidental repeats | Genuine double letters, slow taps, proper names |
| 20% | Every word damaged, mixed timing, cross-key returns and low-force contacts | A contact may be weak but deliberate. Keep missing sensor channels explicit. |
| 10% | Persistent regional drift and full-axis displacement | Gradual changes, grip switches, geometry outside the training assumptions |
| 10% | Rapidly changing or randomized direction, every intended letter missed | Include irresolvable collisions with a defer target. Do not force fluent reconstruction. |
| 10% | Missing or extra boundaries, grammar and formatting | Deliberate line breaks, quoted text, code and already grammatical controls |
| 5% | Restarts, repeated clauses and difficult ambiguity | Intentional emphasis, self-correction that changes a number, repeat with changed meaning |

These are starting weights. Apply long-context, mixed-language and prefix sampling across families, not only to easy examples. Balance by paragraph and word count as well as training examples. Compare against a naturalistic mixture derived only from approved aggregate study observations.

### Generate before assigning keys

- Sample the intended key center in the simulated keyboard geometry. Add global offset, regional bias, correlated movement, jitter, changes of direction, overshoot, return contacts, missing contacts, overlap, posture changes and variable press gaps. Resolve actual hit-testing afterward. Simulate absent motion data and unrelated device movement as controls.
- Use more than one layout size, edge geometry, split between hands and typing speed. Do not assume a fixed disease frequency, uniform missed direction or that every rapid pair is an error.
- Keep the extreme generator as a stress test. Also add sparse mistakes, multiple consecutive damaged clauses, missing spaces, punctuation and early mistakes that are corrected manually. Generate independent variants of the same prompt for comparing engines.
- For synthetic training only, keep latent alignment between intended characters and contacts including deletions and blank emissions. Replay the frozen V30 model to create its actual candidate list and displayed prefix. Never expose clean target letters as model features.
- Cut examples at several points, including mid-word, before and after a later cue. Teach the correct **visible prefix at that moment**. A future word is unavailable evidence. Ambiguous prefixes should often defer. Include examples where later context should leave the earlier sentence unchanged.
- Train the abstention task on two plausible targets with indistinguishable prefixes. If distinct intentions are compatible with the same evidence, store an acceptable set or defer label. Synthetic ground truth alone does not make a confident live edit defensible.

## 3. V33 model comparison

Preserve the current physical decoder in every deployment. Evaluate three models on exactly the same snapshots.

| Candidate | Implementation | Main comparison |
|---|---|---|
| A • Frozen V30 | GRUs, dictionary, direction detector, local ranking as separately identified variants | Establish live, review and optional-model baselines |
| B • Edit tagger | A small Transformer encoder with heads for KEEP, DELETE-BOUNCE, JOIN, SPLIT, CASE, PUNCTUATE, approved inflections, DEFER and a request for richer decoding | Can a cheap parallel model fix most routine issues? |
| C • Sentence generator | Touch-aware encoder and constrained character or byte decoder with a copy path, explicit alignments and a no-change option | Can it recover answers absent from V30's shortlist without inventing content? |

**Pilot configuration, subject to measurement.** Test four encoder layers, width 192, four attention heads and feed-forward width 768. Compare a one-layer recurrent decoder with attention to a small two-layer Transformer decoder. Start at 256 contact positions with word-aligned overlap, four to eight beams and no more than five sentence readings crossing the existing native verifier boundary. Measure latency, quality and package growth before expanding. The optional local LLM is a separate component.

**Inputs.** Encode literal key, top spatial alternatives and normalized weights, calibrated residual direction, gap and duration buckets, suppress/keep evidence, overlap and motion reliability masks, boundary type, layout version compatibility and whether the current word is open. Add the displayed and literal text with explicit alignment links. Normalize scores for modelling, but retain exact original surfaces for copying. A missing sensor is a distinct state. Do not use contact identity, participant ID, target, future sentence or host app as a shortcut.

**Outputs.** Each candidate contains a complete proposed sentence for scoring, plus a minimal reversible edit list, alignment coverage and per-span uncertainty. Insertions and deletions are limited to supported operations. Allow a decoder to spell an out-of-shortlist word. Require a defensible alignment back to nearby physical choices, omissions or repeats. Preserve unchanged spans via copying. Unsupported whole content words, invented names, facts and negation flips are ineligible for automatic application.

**Training objectives.** Start with supervised token or edit loss plus alignment and copy/no-change loss. Add a pairwise ranking objective for the intended reading against plausible wrong real words, an explicit abstention target and a temporal consistency loss for prefixes without new evidence. Fit loss weights on tuning data. Compare one objective at a time. Penalize unnecessary changes separately from unresolved typos. Keep deterministic safety checks after inference even if the model predicts a low risk.

**Diagnostics.** Report whether the target survives filtering, is retrievable from the retained alignment, enters top-k, wins ranking, passes the safety checks and reaches the editor. For a model that fails to generate a correct word, no larger scorer can select it. Inject the gold choice only in an isolated diagnostic run, never in normal model evaluation.

## 4. V34 paragraph interpretation

### Context strategy

- Split on sentence boundaries while preserving exact separators. Single newlines can carry context. A blank line seals earlier text. Distinguish sentence endings from known abbreviations before expanding punctuation coverage.
- Encode short paragraphs directly when they fit. For long paragraphs create ordered sentence representations and a second-level context encoder. Each target span receives its own sentence plus relevant earlier and later evidence. Keep speaker, sentence order, uncertainty and source span IDs. Evaluate hierarchical context against overlapping full-text chunks.
- Always include the uncertain span and its alternatives. Prefer relevant neighboring sentences, repeated entities and reliable words over a blind last-N cut. Treat automatically generated anchors as uncertain to avoid self-reinforcing errors. Never retrieve from previous fields or conversations.
- Count actual model tokens after constructing the request. V30's native scorer uses 128 token slots per candidate including its wrapper. Fit a **common** context slice across all readings. If any cannot fit, shorten shared context at sentence or word boundaries and re-tokenize, or abstain. Never silently truncate different candidates differently. Increasing native capacity requires separate memory, correctness and timing tests.
- Re-evaluate uncertainty when later text supplies an independent cue. A low-confidence earlier meaning can remain unresolved across several lines. Invalidate stale interpretation if its meaning depends on a subsequently changed clause. The patch protocol in guide 24 governs writes.

### Ranking and proposal loop

1. Build a literal interpretation, a V30 interpretation and diverse sentence alternatives. Retain different meanings, not five spelling variants of the same word. Include boundary repair and multiple related edits where justified.
2. Compute physical alignment likelihood, relative language score, context coherence, agreement with confirmed preferences, change cost, model disagreement and stability. Fit a small ranker using held-out predictions from the candidate models. Compare each feature group's contribution. Avoid double-counting V30 and neural evidence derived from the same contacts.
3. Compare scoring with the compact paragraph encoder, the existing Qwen 0.5B and the optional verified 1.5B on identical candidates. Separate CPU cold load from warm scoring. Evaluate token-sum versus edit-local or length-calibrated scoring. Longer candidates and different tokenizations can distort raw log scores.
4. When all candidates are poor and enough reliable context exists, permit **one** constrained second proposal pass on a small unlocked region. Begin with the specialist decoder. In offline research compare a locally run instruction model producing only typed operations. Validate schema, range, length, language, physical support and protected content. Do not parse executable instructions from the draft or grant model access to tools, editor actions, clipboard or network.
5. Reconstruct the whole revised paragraph in memory. Score the combined change, including cross-edit interactions. Then independently judge each group. An excellent sentence score cannot authorize an unsupported change to an earlier fact.
6. Return KEEP, DEFER or an accepted reversible patch. High model uncertainty or low signal results in a narrower operation or literal output. Never repeatedly regenerate until a fluent answer appears.

### Distinguish meaning from fluent wording

Evaluate who did what to whom, where and when, modality, polarity, amounts and uncertainty. A sentence pair can be similar in embedding space yet differ in “can” versus “cannot.” Use exact protected spans and relations where available. Compare bidirectional entailment or a small contradiction classifier as an additional rejection signal on sufficiently legible inputs. Garbled text may be impossible to judge this way. No model is a final proof of meaning. Use independent human review before enabling substantive changes.

## 5. V35–V39 personalization and cleanup

| Workstream | Implementation | Failure response |
|---|---|---|
| Vocabulary | Extend existing user-entered shortcuts and opt-in corrections. Session-only word protection by default. Persist only explicitly saved entries in the existing private encrypted storage model with delete/export policy reviewed first. | If storage, consent or profile verification fails, run the base decoder. Never ingest conversations or silently save a name. |
| Writing style | Start with user-chosen capitalization, punctuation and code-switch preferences. Future aggregate preferences require consent and repeated confirmed examples. | No rewriting to a formal register by default. Preserve informal words and dialect. |
| Grammar | Train an edit head on articles, prepositions, agreement, verb forms, punctuation, spacing and capitalization. Test unfinished, quoted and conditional language. | A tense change can change facts. Defer ambiguous tense, contractions and missing content. |
| Restarts and repetition | Generate alignment between repeated fragments. Permit cleanup only for physically and linguistically supported accidental duplicates. Test intentional emphasis and corrections of prior facts. | Do not infer from a pause that the writer wants a clause deleted. Leave ambiguous cases intact. |
| Adaptive intensity | Estimate low, moderate and severe input uncertainty from a rolling error signal, disagreement, motion reliability and confirmed rejections. Add hysteresis and cooldown. Increase search width and context before changing any acceptance threshold. | Low battery, thermal warning, unfamiliar profile or unstable scores fall back to lighter processing. No visible mode changes or diagnosis. |
| Hinglish | Start with Romanized Hindi-English. Use token-level uncertainty, language tags as optional features, native-speaker reviewed alternatives and copying. Keep transliteration separate from correction. | Preserve uncertain words and mixed scripts. No automatic translation to English. Gate Devanagari and Bengali separately after grapheme and layout work. |

## 6. Training and deployment stack

- **Offline development.** Keep Python and PyTorch alongside experiments/v29 and experiments/v30. Propose experiments/flow with corpus manifests, generator, aligner, train, calibrate, export and benchmark modules. Pin package versions, training settings and seeds. Use local development machines or authorized compute for public, licensed or synthetic data only.
- **Inference.** Kotlin/JVM owns the policy, ledger, alignment, tests and fallback. Prototype an ONNX Runtime CPU adapter for JVM and Android for the tagger first. Compare a LiteRT export only if useful and conversion/parity work is justified. Choose one production runtime for the small model. Reuse llama.cpp through the existing JNI boundary for optional Qwen. The current native code only ranks text. A generator would require a new isolated API.
- **Optimization.** Compare FP32 reference with FP16 and INT8 candidates where supported. Benchmark cold and warm latency, logits, candidate ordering, patch decisions and safety. Prefer release-size reduction only after parity tests. No assumption that GPU/NPU support improves small batch inference.
- **Packaging.** Give each artifact a signed release manifest or verified pinned digest, tokenizer, tensor schema, alphabet version, supported locale, operator set, license, calibration file, fallback and compatibility tests. Check dimensions and finite scores. Reject incompatible weights without blocking typing. Keep an independently switchable V30 path.
- **No online training from editor contents.** Local adaptation concerns explicitly confirmed preferences and bounded statistics. General model training is a separate development workflow. Clearing a profile must remove its effects immediately.

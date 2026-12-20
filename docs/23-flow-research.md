# Research brief • What should reconstruct a damaged message?

[Roadmap](22-flow-roadmap.md) · [Runtime](24-flow-runtime.md) · [Models](25-flow-models.md) · [Validation](26-flow-validation.md)

These studies and engineering references inform design choices. None validates SteadyTouch for a medical condition. Treat the reported tasks, target populations, hardware and editing interfaces as separate from our own. The strongest evidence of a V30 failure is still a paired, reproducible test of this keyboard.

## Evidence and implications

### 1. Joint physical and language decoding

[Google's description of Gboard's decoding engine](https://research.google/blog/the-machine-intelligence-behind-gboard/) separates a spatial model of uncertain touches from a finite-state search over likely word sequences. [Sivek and Riley, Spatial model personalization in Gboard](https://research.google/pubs/spatial-model-personalization-in-gboard/) studied adapting key centers and optional covariance to individuals in a real keyboard.

**Decision.** Keep the visual key layout stable. Pass multiple physical alternatives, a blank for an extra contact, timing and profile uncertainty into the sentence model. Trial pooled key centers against the starter and current regional drift. Preserve intentional doubles and repeat alternatives. The published results do not justify assuming a phone's motion sensors improve every user's typing. Run the sensor ablation in guide 26.

### 2. Correcting incomplete text on a handset

[Google Research, Grammar Correction as You Type](https://research.google/blog/grammar-correction-as-you-type-on-pixel-6/) describes training a sequence model on sentences and unfinished prefixes with an identity target for correct input. Its published architecture combines a Transformer encoder and LSTM decoder. Gboard's described feature suggests changes. SteadyTouch would automatically apply qualifying edits, so an incorrect change has a higher cost.

**Decision.** Include unfinished prefixes and already correct text during training. Distinguish a complete word from a partially written one. Train the model to leave uncertain fragments open. Compare a compact encoder plus recurrent decoder with a parallel edit tagger before selecting an Android runtime. No speed or memory claim transfers to our devices.

### 3. Efficient editing versus generating a new sentence

[Omelianchuk et al., GECToR](https://aclanthology.org/2020.bea-1.16/) frames grammar correction as learned token operations and combines synthetic training with correct and incorrect examples. [Xue et al., ByT5](https://aclanthology.org/2022.tacl-1.17/) reports advantages for noisy text and spelling-sensitive tasks with byte inputs. Byte sequences can be long. [Hotate et al.](https://aclanthology.org/P19-2020/) studied controlling the amount of editing.

**Decision.** A compact tagger should handle high-confidence punctuation, casing, joins and common agreement changes. A second constrained decoder can produce new readings for corrupted spans that a finite edit vocabulary cannot express. Compare bytes, Unicode characters and a hybrid with word summaries. Use ByT5 as evidence for a representation experiment, not as an APK size estimate. Estimate noise independently from the number of edits allowed. Expand the search before relaxing any acceptance condition.

### 4. Full-document context and semantic understanding

[Yuan and Bryant, Document-level grammatical error correction](https://aclanthology.org/2021.bea-1.8/) explores document context and staged sentence-to-document training to resolve ambiguities and inconsistencies. It motivates evaluating later evidence. It cannot tell us whether a particular writer meant one of several plausible words.

**Decision.** Train on groups of consecutive sentences with turn boundaries, same-input/different-context pairs and an explicit unresolved class. The correct interpretation must follow relevant context, survive irrelevant distractors and remain unchanged when evidence is insufficient. Compare a model reading only the damaged sentence, the same model with paragraph context and the same model with shuffled context. If the shuffled condition performs equally well, do not claim semantic understanding.

### 5. Larger language models and excessive editing

[Park, Do and Lee, Leveraging What's Overfixed](https://aclanthology.org/2025.emnlp-main.1431/) examines complementary weaknesses of smaller supervised systems and larger language models on grammar correction. [Asano, Mizumoto and Inui](https://aclanthology.org/I17-2058/) examined grammaticality, fluency and meaning preservation together. Language likelihood is useful for choosing between readings but rewards plausible prose even if it changes the writer's message.

**Decision.** Give the language model two jobs to compare independently. Rank a fixed set of supported sentences, then in a separate experiment propose bounded repairs for missing candidates. It never has the ability to write to an editor. Score harm by independent human review of meaning, including polarity, subject, action, recipient and timing. Fluency or embedding similarity alone is insufficient.

### 6. Continuous revision and visible instability

[Arivazhagan et al., Re-translation versus Streaming](https://aclanthology.org/2020.iwslt-1.27/) studies the latency, quality and stability of revising partial output in a translation setting. The relevant analogy is that a stream of changing hypotheses can be hard to read even if the final output is excellent.

**Decision.** Let the model revise its internal hypotheses frequently, while changing visible words only when new evidence justifies it. Penalize flip-flops. Track earlier visible characters changed per 100 intended characters, time to stable text, and changes people reverse. Unlike translation, an IME also has cursor, composing-region and host-ownership constraints.

### 7. Confidence and abstention

[Guo et al., On Calibration of Modern Neural Networks](https://proceedings.mlr.press/v70/guo17a) finds modern neural confidence may require calibration, and investigates temperature scaling. The paper does not establish any particular threshold for typing.

**Decision.** Fit confidence on an independent calibration set using edit correctness and semantic safety labels. Compare temperature scaling for model logits with a separate edit-level estimator. Plot risk versus coverage by language, error severity and edit family. Confidence on an artificial distribution is provisional. A new user or unfamiliar layout should increase uncertainty.

### 8. Measuring grammar and code switching

[Bryant, Felice and Briscoe, ERRANT](https://aclanthology.org/P17-1074/) provides a framework for extracting and classifying grammar edits. [Makhija et al., hinglishNorm](https://aclanthology.org/2020.coling-industry.13/) describes aligned Hindi-English normalization examples.

**Decision.** Use edit type metrics for English and bilingual reviewers for Hinglish. Treat normalization as one possible target. Preserve code switching, idioms, names and acceptable spellings. A translation into fluent English can be a failure. Review corpus and model licensing, privacy, redistribution rights, duplicates and permitted uses before acquiring or training on any additional data. Citation is not permission.

### 9. Product comparison

[Wispr Flow's public feature descriptions](https://try.wisprflow.ai/) describe punctuation, formatting, backtracking and dictionary behavior in dictation. They are product claims and do not reveal the underlying algorithms. [Google's account of Gboard vocabulary work](https://research.google/blog/improving-gboard-language-models-via-private-federated-analytics/) describes sophisticated privacy infrastructure for discovering out-of-vocabulary words.

**Decision.** Borrow the low-effort experience and test it for touch input. A pause or repeated word on a keyboard is not evidence of an unwanted spoken filler. Keep personal vocabulary local and user-controlled. The proposed app has no collection backend or federated analytics.

### 10. Android feasibility, performance and privacy

[InputConnection](https://developer.android.com/reference/android/view/inputmethod/InputConnection) documents replacement of the active composition and batch edits. [InputMethodService](https://developer.android.com/reference/android/inputmethodservice/InputMethodService) documents input lifecycle and selection callbacks. [EditorInfoCompat](https://developer.android.com/reference/androidx/core/view/inputmethod/EditorInfoCompat) documents the request to refrain from personalized learning. SteadyTouch deliberately applies a stricter literal policy in these fields. Host behavior and connection availability vary.

**Decision.** Treat composition ownership as a revocable capability. An API success alone does not prove that a later asynchronous edit is safe. No assumed atomic compare-and-swap, cursor teleport, whole-document scraping or deletion of surrounding text. Test the handling of delayed and transformed writes on devices.

[ONNX Runtime's mobile usability checker](https://onnxruntime.ai/docs/tutorials/mobile/helpers/model-usability-checker.html) helps inspect deployment candidates. [Android Macrobenchmark metrics](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics) describes measuring frame timing and other aspects of app performance.

**Decision.** Start with an offline JVM adapter and an Android CPU baseline for an exported small model. Profile the real graph, memory and frame timing before trying vendor execution. Verify supported operators and numerical parity. Report app timings separately from IME-service and editor timings. No assumed NPU acceleration on iQOO.

## Which architecture wins?

| Alternative | Can recover missing candidate? | Evidence used | Main failure | Decision |
|---|---|---|---|---|
| Keep tuning V30 rules | Only patterns covered | Physical and narrow lexical cues | Topic examples can pass without general reasoning | Preserve as control and fallback |
| Bigger Qwen rescoring only | No | Provided text alternatives | Candidate absent, context truncated, memory and latency | Benchmark on identical alternatives |
| Always rewrite with a general LLM | Yes | Usually mostly text | Unsupported fluent changes, instability, missed deadlines | Offline research comparator on fictional data only |
| Edit tagger only | Within operation vocabulary | Words and context | Unseen or severely mangled spellings | Fast candidate for local grammar |
| Hybrid touch-conditioned decoder plus paragraph verification | Yes, within supported alignment | Touch, language, paragraph and explicit preferences | Complexity and possible correlated model errors | Primary hypothesis, earn rollout through ablations |

## Evidence standard for the interview and roadmap

Show identical fictional input under V30 and the experimental model. Publish planned input, resulting text, timing, Undo and at least one failure. Keep the demonstration separate from blinded evaluation. The defensible claim is that the design combines personal touch evidence with reversible contextual editing. General semantic recovery, medical benefit, exclusivity, competitive superiority and hardware acceleration require their own evidence.

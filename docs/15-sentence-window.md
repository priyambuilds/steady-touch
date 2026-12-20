# V12.1 sentence correction and next steps

See [V13 joint decoding](16-joint-decoding.md) for the current automatic pause review, model and feedback policy.

## The product decision

Keep the fast physical filter. Update uncertain words automatically when new letters or words supply enough evidence. Keep Backspace as immediate recovery. A sentence can contain a mixture of repeated taps, neighbor errors and missing letters. A valid phrase such as “at the inn the food is good” must stay intact. Do not force formality or rewrite meaning.

## What the V12 phone session established

During live monitoring on a Motorola Edge 70 Fusion, the last continuous sample had 238 letter contacts. The practice counters showed 88 same-key pairs within 350 ms, 55 suppressions or revisions including four across different keys, one direct replacement, 20 live spelling actions, two separator actions and two spelling undos. The decoder took under 3.6 ms for 95% of 278 samples. Zero native rankings completed in that interval.

These counts overlap. A suppression may revise multiple letters. An intentional double is a repeat too. There is no defensible accuracy percentage from these counts. The user described a problem with a meeting sentence. That example is the target for new synthetic cases. No raw device transcript or trace is retained.

## Why earlier errors persist

1. SequenceV3 strongly protects possible doubles and limits how far the displayed spelling can change. LiveSession separately holds a filtered path and a visible approximation. After the current word, many alternatives become a single string.
2. The V12 composition can already span up to 512 characters. SentenceRepair prunes its local options after five later words, scores adjacent pairs, and usually freezes known spellings. SentenceContext can reach across a period but relies heavily on selected topics, bigrams and a small candidate list. An accidental real word such as “inn” can therefore survive.
3. The optional Qwen verifier gets at most five alternatives. It needs a word boundary, three words, a pending choice and at most 240 active characters. The V12 shortlist generally changed one word per candidate. A damaged phrase may need two changes before either one reads naturally. A busy worker, private mode, power state, stale prediction or missing candidates can all prevent a useful edit. Zero completions alone cannot identify which one happened.
4. Native evidence is consumed on a later matching keyboard event. Waiting after the final letter cannot force an asynchronous edit. This matters for messages without a final space. Keep ownership checks even when a faster demo seems attractive.

## Research decisions

- [Mobile Keyboard Input Decoding with Finite-State Transducers](https://arxiv.org/abs/1704.03987) describes streaming post-correction. Keep multiple plausible histories and preserve a literal interpretation. The current implementation uses bounded word alternatives and two scoring passes. It does not implement a complete weighted finite-state transducer.
- [PhraseFlow](https://drustz.com/assets/pdfs/phraseflow.pdf) examines how later input can help repair an earlier interpretation. Score both directions, and test a correct word that must survive the same cue. Measure the disruption caused by revisions.
- [Google Research on grammar correction while typing](https://research.google/blog/grammar-correction-as-you-type-on-pixel-6/) explains why a model trained solely on complete sentences misses the needs of active typing. Include valid unfinished prefixes in training and regression tests. Evaluate before the final space as well as after it.
- [Gboard Proofread](https://aclanthology.org/2024.acl-demos.27/) addresses longer rewrites through an explicit action. SteadyTouch requires automatic behavior, so apply a stricter gate for edits to earlier words and keep candidate generation tied to contact evidence.
- [Tatoeba downloads](https://tatoeba.org/en/downloads) includes a CC0 subset. The [English CC0 file](https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences_CC0.tsv.bz2) supplied aggregate language evidence for this prototype. It is a general English corpus, with limited representation of text messages, regional speech and code switching.

## What changed in V12.1

1. **Keep the contact decoder.** Preserve touch filtering, sensor safeguards, personalization and the local neural models. When a literal, common word with a double survives in contact evidence, check whether a shorter, less frequent guess displaced it. This addressed clean “glass” and “address” failures.
2. **Store competing spellings in RAM.** SentenceWindow keeps up to 16 uncertain positions with eight alternatives each, within the active two sentences. It accepts a completed observed token only when the visible spelling matches the evidence. This means some earlier wrong guesses are still outside its reach. It drops changed, rejected and expired positions. Clear, field loss and recovery reset it.
3. **Use actual English context.** ContextCounts loads a 1,509,801-byte resource off the Android UI thread during dictionary preparation. Word pairs, three-word sequences and more distant associations supply evidence. Word order matters for pairs and triples. Long-range associations use co-occurrence. The table contains 20,231 vocabulary items and 128,018 aggregate entries. A missing resource disables this pass.
4. **Compare alternatives with leaving the text alone.** Use candidate costs and the margin over the next interpretation. Re-evaluate right to left and left to right. A later word can resolve an earlier error before the sentence ends. Keep two-letter and rare real-word changes behind stronger context checks, including a completed word on both sides. Avoid saved vocabulary and protected terms. This is a limited statistical model. It cannot reason generally about meaning.
5. **Give Qwen better choices.** Reserve the original text and allow a candidate containing two simultaneous repairs. Cover more than one uncertain word before spending remaining slots on alternatives for the same word. Allow bounded contact candidates for unresolved complex errors. The verifier may still abstain and the local pass works independently.
6. **Keep changes reversible.** Only touch the active composition. If the restored physical spelling differs from what the user saw, preserve the visible spelling for recovery. No remote calls, editor-history reads, suggestion buttons or new permissions.
7. **Improve observability.** Debug practice adds aggregate earlier-word edit counts and verifier requests, immediate skips and selected alternatives. Selected means the worker returned an alternative within its deadline. It does not mean a later event applied it. The practice preview can display the longer owned text and scroll to the latest line.

## Paired evaluation

Use `./gradlew :engine:test :app:assembleDebug :app:lintDebug :app:assembleRelease`. The focused regression is [SentenceWindowTest](../engine/src/test/kotlin/dev/steadytouch/SentenceWindowTest.kt). The broad test is [WholeSentenceTest](../engine/src/test/kotlin/dev/steadytouch/WholeSentenceTest.kt). The test target is used solely for scoring.

| Input | Comparison | Revised | Exact before → after |
|---|---:|---:|---:|
| Targeted development, 72 replays | V12, 49 edits | 1 edit | 29 → 71 |
| Missing letters, 90 replays | V12.1 without counts, 252 | 225 | 3 → 8 |
| Mixed errors, 90 replays | V12.1 without counts, 269 | 257 | 6 → 7 |
| Clean, same 90 replays | V12.1 without counts, 0 | 0 | 90 → 90 |
| Existing every-word corruption, 60 | V12, 170 | 167 | 3 → 3 |
| Existing extra taps and damaged spaces, 60 | V12, 367 | 367 | 1 → 1 |

The targeted set has five meeting variants and seven other inputs, each at six timing/position settings. The 90-replay groups have 15 fictional sentences and six seeds each. First evaluation identified two clean failures across these 90 controls. After the literal-double change they passed. The updated cases are now development controls. Nine missing-letter replays were still worse than the original input. No claims of representative user accuracy or live Qwen quality follow from these JVM tests.

For a single-component comparison use `./gradlew -I experiments/context/without-counts.gradle :engine:test --tests '*SentenceWindowTest.freshPhrases'`. Then run the regular suite. The comparison excludes the context resource only from the test runtime. For the model build see [experiments/context](../experiments/context/README.md).

For a physical test use an authorized idle phone, the debug APK and an empty practice screen. Run `python3 -Bu scripts/context_check.py SERIAL`. Check the status record for runs actually completed. Test the IME separately on a dedicated device with consenting users.

## Next implementation plan

### 1. Measure the missing candidates

In a voluntary practice trial, align fictional prompts with the full contact sequence only after decoding. Report the percentage of intended tokens found anywhere in the alternatives at each boundary. Break down errors into missing candidate, candidate lost to ranking, edit withheld, stale model output and editor rejection. Retain aggregate counts only. Include missing spaces, deliberate doubles, repeated neighbors and names. If candidate recall is low, prioritize alignment before changing the LLM.

### 2. Preserve the evidence across word boundaries

Replace the early single-word commitment with a bounded set of paths. Each path tracks word and contact spans, touch cost, provisional display and protected ranges. Include paths with merged and split spaces, omitted letters, repetitions and same-length neighbor substitutions. Keep the unchanged path separately. Share prefixes and prune near-duplicates after every key. Keep eight to sixteen diverse paths initially and measure CPU before changing the limit. Do not allow corrections across an undo, selection change or unowned text.

### 3. Train on noisy context and incomplete sentences

Create whole-sentence corruptions with varied offsets, slow and rapid repeats, missing spaces and legitimate doubles. Use consented practice distributions only in aggregate. Hold out prompts, people and sessions separately. Train a compact bidirectional model to score supported spans with corrupted words on both sides. Include unchanged examples, names, Hinglish and valid sentence prefixes. Compare against the counts-only pass and the optional Qwen reranker with identical input. Only advance if fewer edits remain on broad mixed and spacing cases without more clean changes.

### 4. Verify when later evidence can safely apply

Count candidates generated, jobs queued, busy skips, deadline misses, unchanged winners, stale versions and actual edits independently. Evaluate a short idle-time check for the last word. Apply only if field generation, composing region, cursor, active text version, focus and privacy state all still match. Cancel on typing, cursor movement, undo, app switch or Send. Do not delay a user action or rewrite committed history.

### 5. Decide whether to ship

Compare V12, V12.1 and the next design on identical unseen prompts. Report character edits, exact sentences, clean words damaged, deliberate doubles lost, undos and edits appearing several words later. Measure p95 key-to-render time, worker timing and thermal impact on physical Motorola and iQOO devices. Require strong recovery and private-field tests before enabling further automatic edits. Compare effort and trust with each participant's regular keyboard. A high score on meeting examples alone is insufficient.

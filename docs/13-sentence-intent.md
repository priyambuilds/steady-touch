# V6 automatic sentence reconstruction

See [V12 runtime and validation](14-finals.md) for the current implementation. Earlier version notes below describe their respective builds.

## Recovering multiple noisy words

SentenceRepair holds up to six recent word positions in the active composition. Two uncertain or changed words among the last four activate joint checking. At separators it scores up to six alternatives per position against both neighboring words and their strongest alternate spellings. The costs use dictionary frequency, nearby keys, repeated runs, missing letters and transpositions. A 24-path prefix search can skip multiple nearby contacts. Live typing can use a shorter high-confidence path before Space. The ordinary motor filter continues to run.

A unique split into two common words can recover a missing space. A second space following sustained noise can be grouped, except after a period. Two literal spaces also remain valid in the composition so a missed grouping need not reset the sentence. Backspace uses the existing recovery record. Three spaces, unsupported characters and changes of ownership can still break context. The engine continues to miss valid-word mistakes, merged noisy words and unknown vocabulary. A different exposure to noise changes which candidates survive.

## Mixed errors and delayed corrections

The physical decoder still runs first. The spelling layer can independently group the original contacts when at least two runs repeat. It checks one neighboring substitution or transposition in the compressed word, considers possible double letters and requires a unique dictionary match. Long stretches, unsafe contact evidence, known words and plausible prefixes can veto the change. A second check can restore a single dropped letter when the complete taps form a known word without adjacent repeats.

At a word boundary, retain up to 12 uncertain spans inside the existing two-sentence window. Keep the compressed evidence across an automatic boundary replacement only when that replacement was already a supported candidate. Compare alternate spellings against local phrase pairs, saved pairs, earlier sequences, repeated terms and topic associations. Search in the other direction too, checking whether a contextually supported word could explain the observed spelling with a neighboring substitution plus a missing letter, or a stray adjacent letter. Tied contextual scores stay unchanged. An exact known word typed literally is ineligible for this new contextual search. A word the user restored remains protected.

This is a bounded English spelling search. Sparse associations will miss unfamiliar topics. The optional native ranker remains a secondary check. It cannot reliably finish by the next key or generate missing candidates. Real-world false edits and timing differences between users still require separate measurement.

## Implemented debug path

- V6.0 and V6.1 retain up to 60 contacts per word in a bounded sequence search alongside the existing physical filter. Suppressed contacts can contribute to the spelling decision. One high-confidence transposition or duplicate can resolve before Space. Different-length alternatives and contextual two-key substitutions are eligible.
- V6.2 through V6.4 use the current and preceding sentence in a bounded 512-character owned composition. SentenceContext retains uncertain spellings by word position. Earlier and later words, stored phrase pairs and a small association vocabulary can resolve an earlier span. The optional existing Qwen file can verify up to five alternatives in the background for eligible segments up to 240 characters. It has no direct editor access. Results require an unchanged prefix, a matching generation and a later typing event. The dictionary path runs without Qwen.
- V6.5 uses the [trained GRU and JVM decoder](../experiments/v6/README.md). Training uses supervised synthetic contact alignment. No human training data or CTC model was used.
- V6.6 removes suggestion, confirmation, completion and manual check actions from ordinary typing. Backspace immediately after an automatic word correction restores the previous spelling. Undo and Restore remain accessible. Only explicit feedback can affect opt-in learning.
- Boundaries remain conservative. The keyboard handles lowercase Latin typing, spaces and simple sentence punctuation. Unsupported layouts, composition loss and the size cap can end context. Previously committed host text is never read back or rewritten. The model cannot freely paraphrase or reliably disambiguate arbitrary real words. Native ranking reloads its model for each accepted request and skips concurrent work. No semantic score is guaranteed before the next key.

The remainder records design goals and evaluation criteria. The planned comparison with a bidirectional language model, full history caching, subword budgeting, host-specific rolling commits and user-calibrated confidence still need validation or implementation. See [current results](06-status.md).

## Experience

Show a letter immediately. Let the next contact clarify uncertain letters, and let later words clarify the entire active sentence. No suggestions, Check button, confirmations or completion choices in normal typing. Keep the keyboard still. Apply a confident change as one composing edit. Abstain silently otherwise. Immediate Backspace reverses the last automatic edit as a unit and protects that spelling for the occurrence. Preserve an accessible restore action for a suppressed contact. Keep diagnostic comparisons in the lab.

Distinguish evidence of a motor slip from evidence that a sentence is uncommon. Respect repetition, questions, tone, slang, names, mixed languages, negation and numbers. Never invent a continuation, summarize, or remove hesitation words solely because they seem redundant. Punctuation and casing restoration require separate evaluation. Preserve explicit punctuation by default.

## Worked example

The user types “For the geography quiz I drew a map of the worl”. At the beginning of the last word keep alternatives such as world, work and would. The early subject and the intervening phrase help score world. If the final contact is missing, require evidence for an omission and enough separation from competing words before inserting d. Compare “After the shift I still have two hours of worl”. A slip from k to l can support work. Test the two cases together. A fixed replacement of worl fails one of them.

When two sentences are still composed, “The atlas is open. Find the wprld map” can use both. Once the first sentence is committed, it may supply context within the same session but cannot be edited. An ambiguous standalone ow remains ow until more evidence arrives.

## Why change the architecture

The V5 physical path returns early on a suppression and passes equal-length paths to LiveSession. Spelling can lose evidence of both a repeat and an intended double. The 72-character, 12-token composition, short phrase priors and hand-picked alternatives constrain long-range repair. Qwen currently ranks a shortlist on request. It cannot choose a missing candidate.

Synthetic JVM probes on the V5 source used the starter profile, centred contacts, 70 ms press duration, and 125, 195 and 300 ms between down events. These are regression examples, not measured user inputs.

| Input | V5 observation | V6 target |
| --- | --- | --- |
| owrld, wrold, woorld, worrld | Correct only on Space at all three speeds | Recover world at the last distinguishing letter when unambiguous |
| help mmee | Fastest pace left help mee even after Space | Preserve suppressed evidence and recover help me across speeds |
| hheelllooo | Fastest pace gave heelo then help on Space, slower paces gave hello | Keep hello available and prevent Space from worsening it |
| worl | Space chose work at all speeds | Compare work, world and literal using context |
| ow, would, meet, book | Preserved before Space | Protect literal controls |

## One joint decoder with two update rates

1. **Contact evidence.** Before suppression, add transient contact features to a bounded JVM sequence. Include normalized position, duration, interval, trajectory, optional motion, calibration uncertainty and the V3 path scores. Extend SequenceV3 to return alternate alignments, including different lengths. Retain the physical winner, literal input and plausible grouped paths. Carry spans from contacts to characters, including skipped contacts. Continue to use the existing physical filter as the immediate fallback.
2. **Per-contact search.** Extend an incremental beam over letters and word prefixes. Permit emission, a supported repeat, a nearby substitution, a transposition, or a tightly penalized omission. Keep an open-vocabulary literal path. Score the existing character transition once. Use contact support to distinguish a genuine double from bounce. Do not restart from the displayed guess. Keep competing histories when lengths differ. Bound compute by pruning to diverse paths and merging equivalent states. Target p95 under 5 ms on the Motorola for this stage, to be measured.
3. **Full sentence context.** Replace the short WordBuffer sentence limit with a session-scoped structure for the active and previous sentence. Maintain original and displayed spans, word alternatives and scores, punctuation, ownership and frozen boundaries. Start by benchmarking a 512-character composition budget and a 256-subword context budget. Measure actual host limits. Preserve whole sentences within those bounds, including across spaces and periods. When the budget is exhausted, commit the oldest safe prefix and freeze it. Record context truncation as a count. Never fetch surrounding editor text.
4. **Incremental sentence scoring.** Use a small local word or subword language model with a cached state per surviving history. On each word boundary or a materially changed prefix, rescore hypotheses across the whole available sentence. Earlier uncertain words stay in the search. For each alternate span, replay the suffix from the nearest cached state so later words contribute evidence. Do not enumerate a Cartesian product of word choices. Keep the unchanged sentence, highest-scoring joint paths and competing paths with independent earlier changes. Include both speech-like repetitions and deliberate emphatic repetitions in evaluation.
5. **Background contextual verification.** Evaluate the existing offline Qwen scorer against a small bidirectional error-correction model over the full sentence and the alternative spans. A bidirectional model sees context before and after an earlier mistake. Compare length-normalized language likelihoods, touch evidence and changes to the visible text. Cancel obsolete work and cache unchanged prefixes. Use only aligned candidates supported by the decoder. An unconstrained rewrite must never go directly to the editor. If no model is available or a deadline expires, continue locally. Avoid rereading the entire sentence on the UI thread.
6. **One decision and recovery policy.** Compare the chosen edit with leaving the display alone and the next distinct interpretation. Calibrate thresholds by error type, device and user-held-out results. Require stronger evidence for earlier words, valid words, insertions or deletions. Penalize flicker and repeated changes. A later token may justify revisiting any uncertain earlier span still owned, including in the previous sentence. Apply only the necessary changes as one validated composition update. Never rewrite arbitrary committed history.

## Android execution

- LiveSession owns physical history, visible composition, undo and candidate alignment. Practice, replay and SteadyIME consume the same decisions. Phrase and Check controls leave the normal path once the automatic path passes the release checks.
- Bind every asynchronous computation to field generation, composition version, cursor and policy. Apply only at a safe event with a matching state. Do not apply stale results after a pause, cursor move, undo, selection, mode change, app switch, Send or blur. At a final boundary apply an already verified correction or keep the existing text. Never delay Send for inference.
- Verify the current composing region and cursor using the existing IME ownership checks. On failure discard speculation and preserve literal input. Never force a rewrite with deleteSurroundingText. Discard both sentence buffers on ownership loss or field change. Sensitive, private and unsupported fields remain literal. Keep traces and text in memory only. No network calls or persistent typing history.
- Immediate Backspace restores the pre-edit visible content plus any newly intended literal input. Rebase the physical alignment and invalidate affected model caches. Keep explicit rejection protected through the occurrence. Never treat generated corrections as evidence of intent.

## Training and evaluation

First measure candidate coverage with the existing physical model. If intended paths are absent, train a small streaming touch encoder with an alignment loss on synthetic variable-rate sequences and consented, labelled practice under the privacy guide. Include an explicit representation of true doubles and variable-length groupings. Compare against the V3 fallback. Train or distill language scoring separately on appropriately licensed text. Use an additional error model only for errors the motor model does not already score. Keep user-specific adaptation to approved aggregate statistics.

| Stage | Deliverable | Decision criterion |
| --- | --- | --- |
| A | Shadow replay with retained suppressed paths, transpositions and pre-Space fixes | Measure correct candidate presence, exact recovery by contact and genuine doubles lost |
| B | Whole-sentence scoring with a real-word and literal baseline | Compare identical noisy endings under different early contexts and suffixes, including sentences beyond 72 characters |
| C | Two-sentence ownership and automatic UI | Verify cross-period context, safe edits, no suggestion controls, Undo, undo persistence, stale callbacks, privacy and host rejection |
| D | Phone comparison and model selection | Measure edits per 100 intended characters, correct words changed, revisions per word, p50/p95 key-to-render time, battery, memory and manual corrections |

Replay identical synthetic contacts with physical only, V5, retained paths, sentence scoring and combined decoding. Disaggregate missing candidates, ranking errors, policy abstentions and editor failures. Evaluate at multiple speeds and offsets, with names, English, Hinglish, intentional doubles, partial words and out-of-vocabulary controls. Include counterexamples with the same last two words but different meanings established earlier. Keep targets outside inference. Release only when the candidate improves paired results without degrading clean typing, intended doubles, recovery or privacy. The reference to voice dictation describes the desired experience and makes no claim about another product's internals.

# Live correction architecture

V5.0–5.3 implementation • 19 December 2026

## Automatic recovery of extra letters

ClusterSpelling runs inside LiveSession before the ordinary single-letter ranker when repeat help is enabled. It groups equal letters into runs and searches up to 32 vocabulary prefixes at each step. A run can represent one or two intentional letters. Repeated neighbouring alternation can justify skipping a landing. A compressed repeat can support one nearby extra contact. Context or physical alternatives must support a substituted key. A valid reconstruction using run compression takes priority over deleting another distinct letter. A close tie abstains.

The search bypasses known words, valid prefixes, isolated long stretches, deliberately spaced repeats and unsupported text. It works on the current word only. It preserves the physical spelling separately even when the visible length changes. The same composition ownership and Undo rules apply. The new search uses dictionary frequencies, limited phrase evidence and constraints. It does not train or invoke Qwen.

## Current build

- V5.0 retains the unified V3 physical path and exposes relative scores from its surviving beam to LiveSession. Original lab policies remain separate. Only equal-length paths inform live spelling. Existing timing, grouping and double protection still decide which contacts count.
- V5.1 scores nearby alternatives in the last four characters on each eligible landing. It uses the existing vocabulary prefix index, frequency costs, character transitions in SequenceV3 and up to 16 physical alternatives. A valid prefix needs close physical support before a substitution. Unknown prefixes can also get a unique high-margin dictionary repair.
- V5.2 separates the physical spelling from the displayed current word. The next landing can retract a provisional edit. Space reconciles the physical pair and existing word rules. Immediate Backspace or Undo restores the previous spelling. Rejecting a correction blocks it for that occurrence while the restored prefix is intact.
- V5.3 checks overlapping pairs in the last three words and holds the last two provisional boundary choices. Matching prior sequences in the active segment and bundled phrases influence ranking using up to three preceding words. No new words are inserted automatically. Longer completion and explicit Qwen checks are still optional.
- The same TypingEngine path runs in practice, the IME and unified replay. The bounded lowercase input and privacy rules still apply. The practice dump reports cumulative live and boundary spelling events and reversals separately from physical actions. A provisional edit may be superseded. These are action counts only.
- The sections below describe the design and further work. Full contact alignment across arbitrary edits, trained n-gram probabilities, calibrated thresholds, and background Qwen scoring remain future work. The measured comparison is in [status](06-status.md).

## Interaction contract

Show the filtered key on the normal input event. When joint evidence is strong, emit the corrected spelling in that same update. When ambiguous, show the literal letter and reconsider after the next landing or Space. Never wait on a timer, flash competing spellings in succession, or block a key on model inference. Leave the keyboard height and key positions fixed. A quiet Undo affordance can occupy the existing strip. The user can keep typing without it.

Preserve grouping, drift, release-slip handling and intended doubles from the unified V3 path. Keep historical V3.1 and V3.2 policies frozen for comparison. Run one physical filter per stream. Two cascaded filters can erase a real second letter.

## Why this change

The current SequenceV3 already carries multiple paths, but LabFrame exposes a chosen spelling and one alternative. TypingEngine also has a separate return-group rule. SentenceAssist sees the chosen string, checks a short pair on Space, and can return early after a partial repair. Language.completion requires an exact prefix of a stored phrase. LocalRanker can choose among at most five strings from Language.candidates. Installing a bigger ranker alone cannot recover a missing candidate.

## Design and remaining JVM work

1. Expose a read-only view of the surviving SequenceV3 paths before pruning to the displayed prefix. Include relative cost, per-letter contact alignment, anchors and grouping operations. Keep today's chosen path, literal extension and return-group proposal as explicit options. Deduplicate identical text for margin comparisons while retaining different anchors for the next tap. Keep the default decision path unchanged in shadow mode.
2. Introduce a LiveSession shared by practice, replay and SteadyIME. Own two separate buffers, the physical decoder output and the visible composition. Keep a mapping from displayed offsets to physical spans. Pass physical history to TypingEngine so a language edit cannot accidentally reset its stream. Preserve aligned evidence for unchanged letters on either side of an edit. Drop volatile state on reset.
3. Incrementally traverse a compact prefix trie from the existing vocabulary for each surviving path. Add a literal unknown-word path at every step. For a first prototype, bound search to 16 distinct prefixes, four revisable letters, and two completed words with retained alternatives. These are tuning budgets. Read up to the existing 72 characters and 12 tokens of owned context. Keep older words stable. During typing, allow substitutions supported by nearby landings and grouping supported by timing. At a boundary also consider one missing letter or transposition. Never treat an arbitrary unknown word as a mistake.
4. Rank by physical cost plus weighted prefix and contextual language costs plus penalties for changing visible text. Replace or subtract the existing weak transition term when evaluating a stronger character model. Charge for a dropped contact once. Start with smoothed character and word n-grams from licensed offline data, with backoff for names and Hinglish. Keep the vocabulary and data provenance versioned. Measure candidate recall before training a new ranker.
5. At Space combine alternatives across recent words, including simultaneous repairs. Use the previous word's alternatives while the next letters arrive. A later word can resolve an earlier ambiguity. Keep full sentence completion separate from correcting typed material. Never silently insert an untyped continuation. Optional Qwen can pre-score bounded alternatives asynchronously for a subsequent event. Discard stale results by editor, composition revision and cursor. Never apply a late rewrite while the user is idle.
6. Put one commit policy after scoring. Compare the best distinct output with both the runner-up and unchanged filtered output. Require physical support and a validated margin per edit type. Require more evidence to revise an older word. Preserve valid alternatives, names, shortcuts and deliberate doubles when uncertain. Freeze a corrected span against repeated flips. Tune thresholds on held-out users and sessions. A raw cost margin is not a probability.
7. Return a single edit with expected old suffix, replacement, revision, alignment and recovery value. Validate field policy, composition ownership, expected cursor and suffix against local state. Use one setComposingText update per changed event. On a rejected write, discard speculative state and avoid duplicate input. If ownership is lost, abandon correction. Never delete surrounding host text to force a match.
8. Immediate Backspace after a correction restores the pre-language spelling including any Space. Block the same change for that occurrence. Later Backspace edits normally. Preserve existing physical recovery separately. Treat Undo as rejection of that edit only. Never train on automatic output as ground truth. Retain only approved aggregate personalization. No private field processing, stored typing, traces or network calls.

## How to test

Run the same fictional prompts through frozen V3.2, current unified, and live shadow paths on identical contacts in memory. Keep targets outside the decoder. With consent collect only aggregate counts. Compare raw, physical, best available candidate and displayed error against intended text. Distinguish candidate absence, poor ranking, policy abstention and editor failure. Measure false edits on correct typing, genuine double loss, extra taps retained, words repaired before Space, revisions per word, Undo success and p50/p95 key-to-display time. Start with a proposed p95 budget of 5 ms for local scoring and measure rendering separately on Motorola.

| Fictional fixture | Expected behavior |
| --- | --- |
| Rapid local y-u-o-u-u versus five deliberate isolated taps | Keep the grouping option for the burst and preserve deliberate input |
| coffee, book, meet, cool | Retain intended doubles at different speeds |
| can you please help ne | Include the full correct candidate when landing evidence supports m |
| can youu please help ne | Include simultaneous repair of both words and measure its rank |
| today i will re | Permit a completion hint and never insert the rest automatically |
| Names, Hinglish, novel words, centered valid words | Measure unwanted changes, including real-word substitutions |
| Undo, moved cursor, host rejection, password, stale model callback | Recover once or bypass without a stale edit |

Ship in stages. First demonstrate identical physical decisions with the observer enabled. Then evaluate letter edits in practice, followed by word and previous-word corrections. Enable each in the IME only after paired evidence improves edits without regressing clean typing or double retention, and after the validation guide's JVM, Android, privacy and recovery checks pass.

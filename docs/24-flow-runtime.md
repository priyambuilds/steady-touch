# Runtime design • Live reconstruction without losing new typing

[Roadmap](22-flow-roadmap.md) · [Evidence](23-flow-research.md) · [Model contract](25-flow-models.md) · [Test protocol](26-flow-validation.md)

This is a proposed engineering contract for V31, V32 and V37, with integration points for the other stages. Class names below are proposed unless identified as existing. The defining invariant is that the writer's latest input always survives a background correction. When the keyboard cannot prove this, discard the proposal.

## 1. Architecture

~~~mermaid
flowchart TD
    A[Contact in eligible editor] --> B[V30 immediate decoder]
    B --> C[Versioned active draft]
    C --> D[Normal composing write]
    C --> E[Snapshot of uncertain spans and context]
    E --> F[Touch-conditioned sentence alternatives]
    F --> G[Paragraph interpretation and scoring]
    G --> H[Meaning and confidence checks]
    H --> I[Validate against latest draft]
    I -->|Same evidence or safe append| J[Apply one reversible group]
    I -->|Conflict or lost ownership| K[Discard or rescore latest snapshot]
    J --> C
    K --> E
~~~

The diagram's rescore arrow is conditional on new input or a changed dependency. Applying an edit does not create a new touch or an automatic training label. There is no recurring generation loop. Private and unsupported fields bypass this entire graph and use the existing literal path.

| Owner | Existing integration | Proposed additions |
|---|---|---|
| JVM engine | TypingEngine, LiveSession, SentenceTrack, JointSentence, Landings | DraftLedger, AlignmentMap, ReviewWindow, CandidateSet, EditPolicy, PatchValidator, RecoveryJournal |
| Android IME | SteadyIME, PauseReview, Editing, selection acknowledgements and field policy | ReviewScheduler, EditorSession, ComposingWriter, bounded work queue, cancellation and resource policy |
| In-app practice | MainActivity, marked draft and aggregate test counters | Same ledger and validator in a fake or owned editor. A separate evaluator receives the fictional target only after decoding. |
| Inference | SequenceRepair, LocalRanker, native/rank.cpp | Pure JVM model interfaces and deterministic test doubles. Android-local inference adapters plus fallback to V30. |
| Development tools | experiments, scripts and JVM tests | Corpus generator, forced timing simulator, score calibration, exporter, parity fixtures and aggregate reports |

### Important integration constraint

Currently multiple correction paths can propose edits to the same word. Do not register a second writer alongside them. Initially mirror V30 changes into the ledger. Then give all automatic replacements one validator and one writer. Keep the physical decoder synchronous. The worker receives an immutable snapshot and has no Android InputConnection.

## 2. V31 memory model

Use monotonic identifiers scoped to a single eligible editor session. A new session creates a fresh identity even when the same app and field are reopened. This is an in-memory structure only. Never store it in a database, saved UI state, logs or crash metadata.

| Record | Essential fields | Rule |
|---|---|---|
| EditorSession | session ID, field epoch, composition start, confirmed caret, input connection identity, layout epoch, policy epoch | Android-only references stay on UI thread |
| ContactEvidence | transient ID, bounded likely keys and relative weights, literal key, bounce alternative, timing class, movement uncertainty and reliability | No raw trajectories or sensor samples, no absolute timestamps in model records |
| DraftSpan | stable ID, revision, contact range or ranges, literal surface, displayed surface, current alternatives, provenance, lock state | Model-created punctuation has no physical evidence. It cannot become an anchor solely because it looks correct. |
| AlignmentMap | ordered links between contact IDs, grapheme boundaries, rendered UTF-16 ranges and normalized model tokens | Support many-to-one repeats, one-to-many repairs, blank emissions, joins and splits |
| ReviewSnapshot | editor epoch, generation, paragraph ID, model and vocabulary versions, immutable span copies, touched and read-only dependency IDs | A snapshot owns no editor handle |
| PatchGroup | proposal ID, source epoch, dependency revisions, target IDs, expected old spans, replacement text, edit classes, evidence references and risk scores | All edits evaluated together. Reject invalid ordering, overlaps or unknown IDs. |
| RecoveryGroup | before and after spans, stable neighbors, inverse mapping, version and job provenance | Retain a small number of groups only in the active composition. Delete on seal or loss of ownership. |

**Initial bounds.** Retain V30's 1,024-character supported region and 96 completed spans plus active input. Start with four nearby alternatives plus the literal per contact, at most eight word readings, three undo groups and two outstanding snapshots including pending work. Cap events independently of text length because a burst may emit no letters. Start with 2,048 compact events and a 2 MiB ledger budget, then measure allocations. Seal older spans at a safe boundary under pressure. If a protected region or Android composing boundary prevents safe rolling, finish only the confirmed composition and start a fresh one. Never reopen committed text to simulate infinite memory. Reject oversized model operations and fall back to immediate typing.

**Representation.** For V31 stay within the current supported Latin surface and exact punctuation set. Preserve casing and separators outside model normalization. Add explicit apostrophe, comma and other punctuation ownership tests before V36 expands the supported alphabet. UTF-16 editor offsets, grapheme indices, byte offsets and model tokens differ. Build one reversible mapping per snapshot. Never use a byte offset directly in Kotlin string replacement. Preserve combining marks, emoji sequences and scripts as locked literal ranges until coverage exists.

### Rules for updating the ledger

1. Record each eligible contact once before filtering, including a likely suppressed bounce. For commands, update editor state without pretending they were letter events. Caret movement or an unowned replacement ends eligibility.
2. Run V30 and attach the visible result to the original contact IDs. A suppression emits a blank. An intentional second letter remains a live alternative.
3. Preserve the original contact links across a correction, including words whose visible spelling changed. An alternative scored by one model is never treated as a new tap. Record whether a word is provisional, confirmed by explicit user action, or entirely generated.
4. A join unions the contact ranges of both words and records the intervening separator. A split keeps child spans with an explicit alignment. If the division is ambiguous, retain one grouped parent and allow only atomic recovery.
5. After a manual edit, lock the affected interpretation against automatic replacement. An explicit Undo applies the inverse, locks the rejected edit in this composition and invalidates dependent jobs.
6. Keep a separate display version from the original contact version. Appending an unrelated word increments the draft version without changing untouched span revisions. A blank line revokes earlier write access. A cursor move, app switch, changed profile, changed privacy settings, rotation with new geometry or lost confirmation cancels affected jobs.

## 3. V32 work scheduling

The existing PauseReview invalidates all work on new touches. Separate cancellation of an obsolete **write** from cancellation of useful **inference**.

- **Immediate path.** Per eligible contact run V30 and a small ledger update. Never wait for a neural worker. Display the best current literal or already supported correction.
- **Boundary path.** At completed words, combine the closed word with nearby uncertain spans. If the worker is busy, remember the newest dirty region. Coalesce intervening updates. Do not enqueue every historical draft.
- **Continuous path.** Under sustained typing, schedule one snapshot of a closed prefix when at least two words have accumulated or an earlier uncertainty just gained a cue. Start experiments with a 350 ms minimum between jobs and a 750 ms maximum wait for dirty closed text when resources permit. A finger still down postpones UI application. Neither delay is a measured guarantee.
- **Deep path.** At punctuation, newline, or a natural pause, request the paragraph scorer if ambiguity remains. Prioritize useful conflicts and severe uncertainty. Skip on power or memory pressure. Flush pending work on an explicit action without waiting or modifying sent text.
- **Backpressure.** Keep one active inference and one latest pending request. Share a budget with optional Qwen. Expose aggregate counters for issued, superseded, finished, invalid, late, safe-rebased, refused and applied jobs in test builds only. A late decision never forces a synchronous retry.
- **Stability.** Prefer the last accepted interpretation in near ties. Require two independent observations or a strong later cue for a visible earlier-word reversal. Initially permit at most one automatic reversal per word before explicit input. Never oscillate between two corrections. A rejected interpretation cannot return on the next tick.

Start with separate deadlines for the small model and optional slow scorer. Use the current 650 ms review and 2,200 ms grammar ceilings as comparison points. Tune against actual device p95, stale rate, applied benefit and power. Keep at most one retry for worker contention. A deadline expires regardless of when the result arrives.

## 4. Patch acceptance and append-only merge

### Worked example

At generation 18 the draft reads `i will meet yoi at the staton `. The model proposes replacing the spans corresponding to `yoi` and `staton`. At generation 24 the writer has appended `after my class`. All old spans, separators and dependency versions still match. The proposal is a local spelling repair independent of the extra clause.

The writer reconstructs the **latest** composition with those two replacements and preserves the exact appended suffix. The result is `i will meet you at the station after my class`. Immediate Undo can restore the two original spellings while retaining `after my class`.

If the appended text changes the meaning, a semantic rewrite needs re-evaluation. An unchanged target string alone cannot validate a context-sensitive decision. For example, a continuation identifying a person called May could invalidate an earlier interpretation as a month. A model allowed to read the whole paragraph must declare that dependency.

### Conservative algorithm

~~~text
onResult(group):
  require same editor, connection, composing start, language and policy epochs
  require visible eligible field, collapsed confirmed caret at composition end
  require no pending ambiguous writes, active touch, selection or host conflict
  require all referenced IDs resolve exactly once and old surfaces match
  require original contact revisions and read dependencies unchanged
  if draft advanced:
      require append-only lineage with no sealing or protected boundary
      require group is local and independent of the new suffix
      otherwise rescore once using the newest context or drop
  require fresh deadline, valid mappings and calibrated acceptance
  reject creates-new-fact, crosses-lock, repeated rejection or unsafe class
  map ranges into current display, sorted from right to left
  build new visible composition and inverse in memory
  require suffix byte-for-byte preserved and output fits ownership limits
  issue a single composing update on the UI thread
  publish recovery only on successful write and reconcile host confirmation
~~~

Default to all-or-nothing for one dependent group. Disjoint edits can be separate proposals only if their eligibility is independent. Use original stable IDs to distinguish repeated strings. Global find-and-replace is forbidden. Two edits that change the same phrase compete under a single ranking decision.

### Android details

Use [InputConnection.setComposingText](https://developer.android.com/reference/android/view/inputmethod/InputConnection#setComposingText%28java.lang.CharSequence,%20int%29) only for the currently owned region. A positive cursor position of 1 targets the end, which is why initial deployment requires an end caret. Preserve the existing rendering and sentence-case mapping. Group related host calls with balanced batch boundaries if required. A batch does not establish atomicity. Do not send Delete sequences, read an entire editor, select earlier committed text or issue Send.

Track expected write acknowledgments using [InputMethodService.onUpdateSelection](https://developer.android.com/reference/android/inputmethodservice/InputMethodService). Android can coalesce callbacks. A host can transform or reject composing text. If exact identity or contents cannot be established with permitted signals, disable late automatic rewriting in that session. Matching cursor offsets cannot detect every same-length external change. Restrict initial late writes to the controlled draft and explicitly tested editor implementations. Other editors keep the immediate path. On rejection discard stale recovery, reconcile only what is confirmed and never retry blindly.

## 5. V37 recovery and meaning

- **Immediate Undo** restores the most recent automatic group if compatible with the current draft. Retain the current Backspace shortcut only during its documented eligible interval. Otherwise Backspace deletes normally.
- **Older recovery** lives behind the existing keyboard tools. Offer Restore last change and Restore original sentence for still-owned groups. Preflight the inverse against the latest draft. If conflicts exist, disable the action instead of losing user edits.
- **Literal escape** should be one accessible action. Pause assistance temporarily while preserving the current text. Do not force calibration or present a suggestion carousel.
- **Meaning locks** cover negation, quantities, dates, prices, recipients, names, identifiers, quotes, links, code, medicines and emergency wording. Protect their relations as well as their spelling. Reordering two names can change who is being asked to do something. When recognition is uncertain, abstain from the higher-risk rewrite.
- **Minimal display changes** preserve scroll and caret, avoid flashes and avoid moving the key layout. Respect reduced motion and screen readers. During TalkBack testing measure interruptions and duplicate announcements. Default to limited or literal mode if an editor cannot make a late edit accessible.

## 6. Failure injections for implementation review

| Injected event | Required response |
|---|---|
| Wrong candidate arrives after Undo | Reject by generation and lock |
| Two copies of the same word in one sentence | Only the intended ID may change |
| Separator removed during an outstanding job | Reject dependent edits |
| Same-length host rewrite or incompatible composition | Treat ownership as unproven and stop late writing |
| Newline within same paragraph | Prior spans may remain eligible |
| Blank line, Enter action or switch to another field | Seal or destroy old draft and ignore replies |
| Phone rotates, keyboard resized or profile swapped | Invalidate geometry-dependent evidence |
| Profile disabled or private mode enabled during scoring | Discard jobs and transient data, restore policy before any further processing |
| Busy, unavailable or invalid native model | Continue typing locally, no blocked input |
| Rejected update or lost callback | No speculative deletion or duplicate insertion |
| High confidence but opposite meaning | Reject regardless of language score |
| New suffix extends an earlier unfinished word | Invalidate the affected boundary and rescore |

Add these as JVM state-machine tests and as instrumented tests where Android behavior matters. Test rapid interaction and delayed callbacks using a deterministic scheduler. The shipping gate is in [guide 26](26-flow-validation.md).

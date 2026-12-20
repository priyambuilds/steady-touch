# Flow development builds • V31 through V40

[Roadmap](22-flow-roadmap.md) · [Runtime proposal](24-flow-runtime.md) · [Model card and comparison](../experiments/flow/README.md) · [Release criteria](26-flow-validation.md) · [Status](06-status.md)

## Decision

Use V40 for supervised trials in the unsent writing pad. Keep V30 as the historical comparison. Automatic recovery works best when many contacts share a stable direction. Approval for general release remains open. This keyboard cannot reliably reconstruct arbitrary damaged paragraphs or infer what a writer meant when multiple messages fit the same taps.

## Stage record

Each cumulative source change was followed by a fresh engine and Android JVM suite, debug assembly, Android lint, signature, alignment, package version and permission checks. Each row identifies an actual local debug artifact by its first twelve SHA-256 digits. The stage script builds the working tree. Setting an older version code on current sources cannot reproduce an intermediate change.

| Stage | APK digest prefix | What ran | Remaining gap |
|---|---|---|---|
| V31 | e1a231977bbc | DraftLedger tracks bounded contact groups, alternative readings and span revisions in memory. Split and join operations share evidence. | Evidence starts at SentenceTrack, after some earlier filters. Per-layout identity and every discarded contact are incomplete. |
| V32 | c94f0c52aed2 | PauseReview coalesces delayed requests, checks freshness and can rebase one redundant letter run over an appended suffix in a measured practice draft. | General editors use strict cancellation. Meaning-sensitive proposals always need fresh context. |
| V33 | c755fc524004 | Trained and exported a two-layer aligned edit model. JVM inference supplies candidates to the existing constrained sentence search. | No independent generative encoder-decoder, no full multimodal training or typed-corpus personalization. |
| V34 | 9cf5ca47af4b | ParagraphReview compares later unmodified occurrences, alternate readings and aggregate co-occurrence. A narrow echo can resolve automatically. Optional Qwen compares literal and alternate slices for less certain proposals. | Bounded slices, one secondary edit and no general paragraph generator. No verified open-domain semantic improvement. |
| V35 | fcd551fb7be1 | Reuses encrypted, explicitly saved phrases with learning enabled to remove one extra tap in an unambiguous triple. Session rejections remain transient. | Personal benefit across users, grips and layouts needs evidence. |
| V36 | 5e86aec00a94 | Constrained article and preposition pairs extend the existing agreement verifier. Existing capitalization and punctuation remain. | English inventory is small. Requires the optional model. Grammar follows an abstention from the main repair. No speculative restart deletion. |
| V37 | 15cf0d14eace | Keeps up to three compatible pause repair inverses on the same owned composition. Checks protected terms, punctuation and sealed prefix. | Other live edits still use immediate Undo. A word list cannot guarantee semantic preservation. |
| V38 | f1c793026691 | Sustained rapid or uncertain input changes boundary timing with hysteresis. Power saving, low-RAM classification and elevated thermal status limit extra work. | No validated accelerometer vs gyro effect, grip classifier or sustained power study. |
| V39 | 213c15a29584 | Selected Romanized Hindi cues suppress English pause rewriting. A repeated-letter variant needs an exact corroborating occurrence. Unsupported scripts stay outside this path. | No learned bilingual correction or general grapheme remapping. |
| V40 | 28896a61f34a | Reuses original evidence for a consistent multi-line displacement. Added deterministic cancellation, safety, echo, paired paragraph tests, Android stress fixtures, CI and model hash checks. | Debug candidate only. No production signing, independent clinical or accessibility validation, iQOO measurements or third-party editor certification. |

## Runtime boundaries

The real-time decoder remains on the existing path. The extra model runs on the pause worker, with a maximum input of 192 characters for a single proposal. The longer draft remains bounded by 1,024 supported characters and up to 96 closed spans plus the open word. A blank line seals earlier text. Existing app, editor, composition length, focus, private mode and selection checks stay in place. No suggestion tap is necessary.

A word aligned across an automatic change can keep its original contact string. The direction solver can pool supporting words across lines after at least eight words and 75 percent unknown originals. A per-line result takes precedence. Split spans with uncertain identity cannot supply that evidence. Simultaneous edits, unknown ownership and unsupported text can still prevent an automatic change. Jobs exceeding the current deadline are discarded.

The extra review switch turns off new model proposals, personal triple fixes, optional echo review, adaptive acceleration and practice rebasing. Existing safety rules, language protection, base spelling, earlier context features and the separate grammar setting remain. Turning off pause review disables that background path. Private mode bypasses help. No app network permission was added.

## Reproduction and safeguards

From the repository root, run the following for the current candidate.

    scripts/stage.sh 40
    scripts/check-package.sh 40
    .tools/v3-env/bin/python -B experiments/flow/compare.py

Use an empty, unsent Try the keyboard draft only. Confirm SteadyTouch is already selected. The device runner assumes the recorded full-width portrait geometry. A change of layout invalidates that geometry. It checks focus and keyboard visibility and compares in memory. No raw editor text or traces belong in artifacts. Run with Python assertions enabled.

    python3 -B scripts/v26_paragraphs.py SERIAL 18 19 20 14 15 16 5 3 17 --undo

Cases 18–20 use three additional fictional passages. Cases 14–16 repeat the V30 benchmark. Each emitted letter, including added rebounds, differs from its intended source. Spaces, periods and line breaks are retained. Jittered short swipes vary landing and duration. ADB does not reproduce a person's hand or diagnose a condition. Incoming error counts compare the generated sequence with the goal. They cannot guarantee each physical event was delivered to the planned key.

## JVM outcomes

| Condition | Planned distance | V30 or initial V40 remaining | Final V40 remaining | Exact paragraphs |
|---|---:|---:|---:|---:|
| Six left shifts | 350 | 49 | 33 | 2 |
| Six right shifts | 348 | 46 | 30 | 3 |
| Six up shifts | 351 | 74 | 35 | 1 |
| Six down shifts | 351 | 36 | 22 | 1 |
| Six changing bursts | 499 | 259 | 259 | 0 |
| Six random directions | 485 | 307 | 307 | 0 |
| Three additional down shifts | 168 | 108 | 108 | 0 |
| Three additional changing bursts | 238 | 162 | 162 | 0 |
| Three additional random directions | 223 | 152 | 152 | 0 |

The first six rows use AxisStressTest, a reused suite whose inverse and generator share keyboard geometry. The final three compare HeldOutFlowTest with the new model and global direction pass disabled versus enabled with the safety check. They are synthetic development examples. No independent split was certified for user-facing performance. The extra three rows and phone cases share target text but use different generators.

On 24 mixed directional trials, 996 live edits fell to 885 reviewed. Word errors fell from 343 to 307 over 388 words with two cases worse and six clean controls intact. Thirty repeated-review trials had 1,011 live and 849 reviewed edits. The totals tie the earlier baseline. The 100 dictionary-derived echo cases passed the direct proposal check, missing cue, distractor and protected controls. These use a shared template and an exact later spelling. They cannot stand in for the proposed 100 independent semantic families. The 1,200 seeded suffix tests exercise the merge function and cancellation tokens without simulating Android thread scheduling.

## Android comparison

The first V40 candidate had digest prefix 3742cba91c64. The cross-device comparison package SHA-256 was 96a3a552b9571819013ca9108e65fd698f03b5d961353adb148d42d1283a4e25. Installed package hashes matched on API 35 and Android 17. The emulator was an isolated read-only SteadyTouch_API35 instance with SteadyTouch selected there for the test. The Motorola already used SteadyTouch. Its settings and saved profile were preserved.

| Additional passage | Planned | Emulator first | Emulator 96a3 | Motorola 96a3 |
|---|---:|---:|---:|---:|
| Stable right | 60 | 30 | 30 | 30 |
| Changing bursts | 73 | 40 | 40 | 40 |
| Random | 76 | 46 | 44 | 42 |

No exact passages. On the 96a3 emulator run the three cases had 7 applied pause repairs and 12 stale trials, with a peak worker duration of 97 ms. On the phone the same cases had 13 applied repairs across 21 spans and one stale trial. The maximum worker duration was 136 ms. Most residual damage here survived a completed review. Faster scheduling alone is unlikely to close that gap. The emulator passed delayed revision, immediate Backspace and the clean control on both candidates. One run per condition gives no reliable estimate of timing variance.

## Failure log and next evidence

- Initial V33 parity failed. Correcting the attention projection and residual restored the reference scores. V34 failed compilation on a candidate-map accessor. V36 failed an article test because a word boundary was incorrectly encoded. Each affected stage was rerun after the fix.
- The aggressive score fusion experiment was removed following measured regressions. See the [model comparison](../experiments/flow/README.md). The global directional pass improved fixed synthetic axes while leaving the additional comparisons unchanged.
- Measure complete candidate recall under independently authored mixed-direction prompts before investing in a larger scorer. Compare candidate coverage including the literal path, physical alternatives and the second pass. Treat entirely ambiguous strings as abstention cases. Review unrequested edits with users.
- The [validation plan](26-flow-validation.md) is still required. Every release claim needs scoped device, field, consent and participant evidence. The APK is debug signed. Production rollout, third-party editors, broad language coverage and human benefit have no release decision here.

## Motorola investigation after cross-device comparison

The earlier 96a3 run reached the correct delayed-cue target but pressing Backspace deleted the last letter on the first trial. A later manual recheck restored the draft after a longer pause. Two automated repetitions deleted the last character. The clean text, deliberate repetition and grammar cases passed. One simultaneous UI inspection interrupted a read. The harness now retries incomplete reads and checks app focus before continuing.

A follow-up candidate d60260c6c4dd preserved a separate inverse while appending literal letters to the same word. One immediate reversal succeeded and one failed. The latter had no pending correction while the composition was still owned. Checking the fixture a line at a time exposed the distinction. The correction had already appeared before the line-three clue. In a second stepped replay it appeared between the third word and the end of the first line. Reversing it after several unrelated words would have been unsafe.

The final build 28896a61f34a adds a guard to SentenceContext. A delayed optional vote for an older ambiguous short prefix now requires independent evidence with a lead over the competing reading. The deterministic context path can still resolve the word from a later clue. JVM fixtures cover competing office and atlas continuations. New aggregate practice counters cover the live verifier, recovery availability and lost ownership. A rank selection can be ignored by the guard. It is not proof of an edit.

Two stepped Motorola replays preserved the literal text after each of lines one and two, changed the earlier word correctly after line three, and restored the exact original text on immediate Backspace. Both had zero ownership resets. The probe makes pauses longer. This test has a known topic association and does not establish general semantic reasoning.

    python3 -B scripts/v26_paragraphs.py SERIAL 5 5 18 19 20 4 3 --probe --undo

The installed Motorola package matched 28896a61f34a7e620fd8c5021a0cfb2ba04ea8ca5cc153e38f329beab3cdb82f. The three additional extreme tests again left 30, 40 and 42 edits. The additional live counters showed zero rank requests there. The grammar case made one request, selected a correction and matched the target. The clean control stayed exact, including intentional doubles. The runner cleared the unsent draft after each test and verified it was empty. Only the earlier comparison build ran on the emulator.

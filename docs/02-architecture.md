# App and local backend

See [V13 joint decoding](16-joint-decoding.md) for the current automatic pause review, model and feedback policy.

See [V12.1 sentence correction and next steps](15-sentence-window.md) for the previous sentence model and evaluation.

See [V12 runtime and validation](14-finals.md) for the current implementation. Earlier version notes below describe their respective builds.

[V6 automatic reconstruction](13-sentence-intent.md) is the active path. It supersedes the older suggestion, manual check, confirmation and short composition descriptions below.

See [Unified typing](11-unified-typing.md) for the active engine and screen locations. Earlier V2 and V3 deployment notes describe historical builds.

## Boundaries

The backend runs entirely on the handset. A network service would expose input to extra parties and introduce a dependency on connectivity without improving local hit testing. No server, authentication, billing, database or external model is required.

    Activity → setup / practice / settings / evaluation
                   ↓ shared keyboard surface          ↓
    InputMethodService → field policy → touch event → JVM engine
           ↓                                      ↓
    InputConnection ← recovery guard ← Keep / Replace / Suppress
                                         ↑
                           immutable profile snapshot
                                         ↑
                      encrypted aggregate storage

Use Kotlin with a native Android View hierarchy. Real key buttons expose accessible labels and actions. Reuse the exact same row geometry for calibration and the IME. Avoid two renderers with different insets, font metrics and touch semantics. Use no AccessibilityService or screen overlay. The IME owns only its own window. The activity can run before enablement. Keep the activity and service in one process.

## Text recovery

OfflineWords loads a local frequency list and builds prefix and double-letter indexes on a worker. Decoder groups taps by physical position before word ranking. WordBuffer holds at most 12 lowercase words and 72 characters. Space checks the last two tokens. SentenceAssist can propose a repair of earlier words within the same owned composition. Explicit word and phrase replacements use the owned composition and expose one Undo. Invalidate on changed selection or lost ownership. The practice pad has its own temporary before and after buffers.

## Responsibilities

- engine has no Android imports. Input is a normalized point, raw key, duration, interval, overlap state, profile and preferences. Output is a decision. No storage, clock calls, sensor registration or UI in scoring.
- app owns pointer IDs, coordinates, hit testing, settings, vibration, editor metadata, motion capture and system integration. Use monotonic event times. A pointer index can change during a gesture. Never keep a recycled MotionEvent.
- Storage owns schema validation, authenticated encryption, and invalidation on reset. Load snapshots outside the touch path. A corrupt record must cause literal typing.
- Preview and replay consume the production model. Synthetic evidence belongs in an explicitly labeled test path.

## Lifecycle and recovery

1. Bind through the system-protected IME service. Enable via Android settings and select with the system picker.
2. On every new or restarted session, forget pending actions, pointer history and old editor policy. Evaluate metadata again. On view creation allocate fresh controls for the currently active editor.
3. At touch start capture pointer and preview. On release resolve target. Cancel off-board releases. For overlapping contacts bypass timing suppression. Accessible click actions always select the announced key directly.
4. Keep commands outside prediction. Respect editor action vs multiline newline. Preserve composed Unicode when deleting. For replacement use an owned composition, finish it before the next edit. For suppression retain only a one-use insertion. Invalidate either on selection changes, editor replacement, hide and unexpected host edits. Never erase arbitrary surrounding host text to implement Undo.
5. If the editor cannot support safe correction, keep literal input. Test host behavior in native, WebView and third-party editors independently.
6. Unregister sensors when leaving measurement. A backgrounded setup session must never continue sampling.

Reference APIs [IME](https://developer.android.com/develop/ui/views/touch-and-input/creating-input-method), [InputConnection](https://developer.android.com/reference/android/view/inputmethod/InputConnection), [MotionEvent](https://developer.android.com/reference/android/view/MotionEvent).

## Sequence integration

Board streams historical motion samples through PathFeatures. IntentEngine combines the direct decoder with bounded path search. A Revision is an owned suffix substitution and must expose full pre-change recovery. ContactStream feeds the same model for the natural trial. Trial evaluates before spelling, suggestions or manual intervention. CalibrationFit consumes only submitted training samples. ProfileCodec v3 remains compatible with v1 and v2. Watchers consume aggregate debug reports only.

## Keypop presentation and Silk keyboard

KeypopActivity holds setup and page routing. MainActivity owns practice, the V13 typing session, Trial, motion and pause review. KeyArt draws local illustrations. Practice and the IME use the same Board. Key pitch and legend size are local settings. Resizing updates both the row height and touch normalization without changing the ten-column grid. A short landscape window keeps the compact pitch.

SilkKey is a native Button with its own face. SilkPreview is a single drawable in the board parent's overlay. Neither changes pointer ownership. The input decision still runs on release without waiting for an animation. Private and bypassed fields suppress previews and the tools surface. No prediction strip or demo text is injected into a host editor.

ImeConfirmations keeps a bounded list of unconfirmed caret ends in memory for one owned composition. A delayed acknowledgement of an earlier sent end with the exact same start and a matching collapsed caret can wait up to 64 ms for the latest confirmation. Uncertainty disables pause review and undo. Up to four letter or space releases may wait in memory during this window. Confirmation releases them in order. Timeout abandons the previous composition before dispatch. Commands do not wait. A mismatched selection or field change discards held input rather than writing it at a new caret. Cursor moves, selection ranges, different spans and field changes remain invalidations. No editor text is requested.

## Silk sizing and editor controls

See [keyboard interaction decisions](17-keyboard-ux.md). SilkHost measures the grid before overlay panels so a large emoji or phrase list scrolls within the keyboard. SilkResize uses raw screen Y relative to the beginning of a drag. KeyboardFit constrains four equal rows and the space below the keys. The app preview and IME use the same sizing view. Only Done saves height and lift, and the previous keyPitch is still honored. Embedded practice and calibration boards apply lift below the rows. A short window has independent limits and preferences.

Board owns horizontal cursor gestures on Space in eligible editors only. Cursor moves retire the composition and recovery before sending a direction to the host. The editing panel delegates Select all, Copy and Paste to the active editor. It does not read the clipboard. No changes to the JVM filtering or correction algorithms are required.

## Silk Precision

Board owns hold cancellation, character palettes, number-free normalized letter coordinates, space scrubbing and the two-dimensional trackpad. The optional number row is a sibling so the normalized letter Y axis is unchanged. TrackMotion resolves motion in dp and caps per-event movement. The IME owns the current connection. Selection extension follows a host-reported caret after a directional command. No surrounding characters are fetched. The short wait is cleared on a field change. InkPanel runs single-stroke comparison on a worker inside explicit modes. These paths do not train the JVM decoder.

Comfort.propose starts from the current pitch, lift, legend size and key face gap. It offers a bounded trial using available vertical spread, bias and repair count. The user decides. This is a heuristic, not an accuracy prediction. Offsets stay in the existing profile. A side dock narrows the letter span. Floating margins are constrained within the IME and do not grant an overlay permission. The unselected-IME message preview exercises Board with a local editor to teach gestures. The selected-IME preview uses an actual Android text field.

## V30 review path

The [reconstruction guide](21-v27-v30.md) describes how SentenceTrack retains bounded landing weights in the eligible editor, how JointSentence selects the bundled specialist on dense input and how PauseReview retries one busy worker. The UI thread owns the editor. Worker results remain conditional on epoch, unchanged profile and settings, visibility, editor identity and current composing range. The existing local optional language ranker is separate from the bundled severe-error GRU.

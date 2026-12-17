# App and local backend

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

OfflineWords loads a local frequency list and builds prefix and double-letter indexes on a worker. Decoder groups taps by physical position before word ranking. WordBuffer bounds the active IME composition to two tokens. Space checks the final token. Explicit word and phrase replacements use the owned composition and expose one Undo. Invalidate on changed selection or lost ownership. The practice pad has its own temporary before and after buffers.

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

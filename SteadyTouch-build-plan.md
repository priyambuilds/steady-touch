# SteadyTouch engineering plan

Planning date 17 December 2026 • Proposed design for the Android prototype • No user outcomes measured yet

## The decision to test

Can a user who frequently hits a neighboring key or accidentally taps twice finish a short message with fewer corrections, without having to slow down or fight the keyboard? Treat these as two separate hypotheses. One person may benefit from aim assistance alone. A person whose main issue is missed touches may benefit from neither.

Start with portrait Latin QWERTY, including Romanized Hinglish. Keep space, return, backspace, shift, digits and punctuation literal. Include keyboard switching, assistance off, profile reset, independent aim/repeat settings and a large, stable Undo target. Skip word prediction, glide typing, additional scripts, continuous sensors and account setup. Make no diagnostic claims.

## Three parallel workstreams

| Owner | First working result | Integration check |
|---|---|---|
| Android input | Enable and select the IME, type a sentence, switch back | Test two unrelated apps, password, search action, cursor move and keyboard dismissal |
| Decoder | Pure Kotlin function with deterministic test cases and replay | Same model and geometry in calibration, replay and IME |
| Setup and evaluation | Compose setup, practice prompts, plain field test screen, results | Complete setup on a clean phone, compare held-out prompts, record video with fictional data |

Use one Android app module and a Kotlin/JVM engine module. Agree on the following data at the start. Keep all live events ephemeral.

- Layout contains a version, orientation, dimensions, exact hit rectangles including gaps, key centers, local pitch and neighbor lists. Pitch means center-to-center distance.
- Tap contains pointer ID, down/up positions in keyboard coordinates, event times, movement and an overlap flag. Use the same representative position in training and inference. Start with down position and commit on up. Ignore canceled gestures.
- Profile contains version, layout signature, counts, pooled offsets, optional key residuals, shared spread, intentional double timing summary and settings. Load before decoding. If absent, stale or invalid, use literal typing.
- Decision is Keep(raw), Replace(raw, proposed) or Suppress(raw). Return a reason code and score margin to the practice evaluator only. Avoid logging objects containing real input.
- A pending correction belongs to one editor session and one cursor state. Store only the minimum needed for immediate reversal. Discard at the next unrelated edit, selection change, restart, hide or focus change.

## Android wiring

1. Register a service extending InputMethodService, exported for system binding, protected by android.permission.BIND_INPUT_METHOD, with the android.view.InputMethod action and android.view.im metadata pointing to the input-method XML. Provide a launcher activity with links to Settings.ACTION_INPUT_METHOD_SETTINGS and InputMethodManager.showInputMethodPicker(). The user chooses the IME.
2. In onCreateInputView return a custom keyboard View with an assistance strip. Host that same View with AndroidView in Compose practice. Match width, height and insets. Expose virtual key nodes, labels, bounds and click actions via ExploreByTouchHelper. Accessible click actions should insert the requested key directly. Test TalkBack and larger text.
3. In onStartInput and onStartInputView clear stale state, classify the editor and choose the layout. Mask inputType by class and variation separately. Bypass assistance and learning for text, visible, web and numeric password variants, numbers, phone, dates, unknown editors and private mode. Honor IME_FLAG_NO_PERSONALIZED_LEARNING. Start with plain text only. A generic text field can still contain a code. Never guarantee OTP detection.
4. In onTouchEvent use stable pointer IDs, handle ACTION_POINTER_DOWN/UP as well as DOWN/UP, and discard ACTION_CANCEL. Never classify overlapping fingers as a bounce. Reject drags off the keyboard. No waiting for the next tap.
5. Use currentInputConnection.commitText for literal output. For an assisted letter, use setComposingText where supported, then finishComposingText on acceptance. Undo replaces only a verified active composition with the raw letter. For a suppressed tap, Restore inserts the omitted letter once at the unchanged cursor. Watch onUpdateSelection for unexpected edits. If composition or selection tracking is unreliable, use suggestions or literal mode. Never blindly delete the previous character.
6. Clear temporary state in onFinishInputView and onFinishInput. Persist only calibration summaries asynchronously. Keep Internet permission, analytics, third-party crash capture and sensitive logs out of the merged build. Exclude profiles from backup and transfer. Use a Keystore-backed AES-GCM key with a fresh nonce per encrypted write if persisting. DataStore alone does not provide that encryption. A session-only profile is a reasonable first demo.

## Calibration and decoding

A starting exercise is two shuffled passes over A–Z plus eight extra prompts around frequent boundary errors. Offer skip, retry, pause and a normal typing fallback. Allow extra time. Follow with natural typing of single and double contrasts such as me/meet, hop/hopping, coffee, apple, book, achha and repeated names. Measure actual setup duration. A highlighted-key exercise may underestimate errors during natural typing.

For every labeled point, compute residuals (tap minus intended center) divided by horizontal and vertical pitch. Reject obvious wrong-prompt outliers from fitting, count them and offer retry. Estimate the pooled bias with coordinate medians. Start with a shared spread estimated from pooled residuals and a positive lower bound. Use no personal correction if data are inconsistent. Once there is sufficient evidence, allow local offsets with shrinkage.

    bias_k = pooledBias + n_k / (n_k + lambda) * (meanResidual_k - pooledBias)
    predictedCenter_k = nominalCenter_k + bias_k       [all in pitch units]
    score_k = -0.5 * ((dx_k / sx)^2 + (dy_k / sy)^2)

Here dx and dy are distances from the predicted center. The shared diagonal variance and uniform key prior make the normalization constant identical across candidates. With key-specific variance later, include the Gaussian log determinant. Tune lambda, spread floors, boundary width and decision margin on development prompts only. A margin is a ranking signal, not a calibrated probability.

Compare the raw key with direct letter neighbors only. Require proximity to a shared boundary, good absolute fit, and a sufficient margin above the runner-up. Protect the center of every key. When uncertain keep the literal input. A global bias can only repair systematic drift. Random dispersion alone contains little evidence of intent.

For repeated raw letters compare current down time minus previous up time, normalized distance, duration, movement and overlap. Require two separate contacts. Avoid suppression when a spatial replacement is also plausible. Start in observation mode. Intentional doubles teach what to protect. They do not supply labeled accidental taps. In a controlled exercise confirm accidental extra contacts with the participant. If the two distributions overlap, keep the tap or offer an explicit removal. Try logistic regression later only with both classes and a held-out session. Do not treat a missing Undo as proof of intent. In V1 Undo can temporarily reduce intervention without retraining.

## Test matrix and go/no-go

| Scenario | Required result |
|---|---|
| No profile, reset, changed geometry | Literal typing until a compatible profile is available |
| Center hit, uncertain edge, deliberate fast double, overlapping thumbs | No unwanted change |
| Supported boundary miss | Correct once, Undo recovers raw letter |
| Confirmed bounce | Suppress only if enabled and sufficiently supported, Restore adds one letter |
| Switch fields, rotate, move cursor, host modifies text | Stale Undo cannot touch unrelated text |
| Password variants, number, generic text OTP, private flag | Verify bypass where signaled and demonstrate manual off for ambiguous fields |
| Airplane mode, process restart, reset | Normal typing works, reset removes profile, no message history |
| TalkBack, large font, slow hand movement | Every key and control is discoverable and usable |

For offline replay record only consenting practice sessions with fictional prompted text. Never record ordinary app typing. Keep raw traces local and out of the submission. Use a separate held-out phrase set. Run identical traces through literal geometry, a fixed repeat timer, aim only, repeat only and both. Compare final strings against prompts by edit distance. Report insertions, deletions, substitutions and total edits per 100 reference characters. Exclude manual editing from this replay or evaluate it separately. A simulated trace tests code paths only.

For live testing alternate condition order across participants, use comparable different prompts, keep posture and device consistent and allow breaks. Include the participant's normal keyboard with settings documented. Record completion time, backspaces per 100 reference characters, final error rate, false corrections, intentional doubles lost, Undo uses and user preference. Show per-person paired results and denominators. For repeated taps, report confirmed bounces caught / all confirmed bounces and deliberate doubles suppressed / all deliberate doubles. If no events occurred report unavailable. Avoid inferring clinical efficacy from a small pilot.

Measure warm decoder p50/p95/p99 on a release build with a monotonic clock around the pure function. Report device, sample count and cold start separately. Under 10 ms is a target for computation only. Evaluate display responsiveness separately. If a feature worsens errors or loses intended repeats, disable it by default and report the tradeoff.

## References

- [Android IME guide](https://developer.android.com/develop/ui/views/touch-and-input/creating-input-method), [MotionEvent](https://developer.android.com/reference/android/view/MotionEvent), [InputConnection](https://developer.android.com/reference/android/view/inputmethod/InputConnection), [EditorInfo](https://developer.android.com/reference/android/view/inputmethod/EditorInfo), [ExploreByTouchHelper](https://developer.android.com/reference/androidx/customview/widget/ExploreByTouchHelper)
- [Android Keystore](https://developer.android.com/privacy-and-security/keystore), [backup controls](https://developer.android.com/identity/data/autobackup), [OTP autofill hints](https://developer.android.com/reference/kotlin/androidx/autofill/HintConstants)
- [Gboard personalization](https://research.google/pubs/spatial-model-personalization-in-gboard/), [Nicolau and Jorge touchscreen study](https://web.ist.utl.pt/hugo.nicolau/publications/2012/Nicolau-ASSETS-2012.pdf), [Parkinson's touchscreen study](https://pmc.ncbi.nlm.nih.gov/articles/PMC8088105/)
- [Competition rubric](https://iqoobuilderscup.reskilll.com/), [submission terms](https://iqoobuilderscup.reskilll.com/terms/)

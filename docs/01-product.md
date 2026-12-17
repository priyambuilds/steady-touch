# Product decisions and order of work

Success means fewer edits and less effort at a person's own typing speed. Begin with a portrait Latin keyboard for English, names and Romanized Hinglish. Make the same layout available for private offline practice before the user enables any system keyboard. Preserve the option to switch back at all times.

## Evidence and decisions

| Reference | Publicly documented approach | Decision for SteadyTouch |
|---|---|---|
| [BiggerKeys](https://apps.apple.com/uz/app/biggerkeys-large-key-typing/id6778718065) | Lift selection, debounce, dwell, larger targets | Adopt lift and preview. Offer deliberate hold separately because speed costs vary. |
| [Parkinson Delay](https://play.google.com/store/apps/details?id=de.c3cad.pkb) | Configurable input delay | Benchmark fixed delay. Avoid a global cooldown that drops the next different letter. |
| [Apple](https://support.apple.com/guide/iphone/adjust-how-iphone-responds-to-your-touch-iph77bcdd132/ios) | Initial or final touch | Compare initial, final and trajectory center during practice. |
| [Gboard](https://arxiv.org/pdf/2209.11311) and [SwiftKey](https://support.microsoft.com/en-us/swiftkey-keyboard/microsoft-swiftkey-keyboard-sharing-your-typing-data-faq) | Both adapt touch locations. Google describes pooling keys and Gaussian centers. | Share offset information when labels are scarce. Learned covariance had little incremental value in Google's tests. |
| [LatinIME](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/HEAD/java/src/com/android/inputmethod/keyboard/ProximityInfo.java) | Corrected centers and proximity grid | Reuse the principle of separate visual and inferred centers. Score the small alphabet directly. |
| [Nicolau and Jorge §5](https://web.ist.utl.pt/hugo.nicolau/publications/2012/Nicolau-ASSETS-2012.pdf) | Individual thresholds and centroids in retrospective evaluation of 15 older participants | Compare both components separately on unseen prompts. Participants weren't screened for tremor. |
| [Per-control debounce disclosure](https://www.tdcommons.org/dpubs_series/11329/) | Anchor the interval at the accepted activation | Suppressed taps must never extend the window. Frequency alone cannot label intention. |

App listings describe behaviors only. No commercial code was inspected or copied. The novelty hypothesis is a measurable improvement over these baselines for people who experience repeated contacts and drift.

## Delivery sequence

1. Ensure ordinary typing, keyboard switching, capital letters, punctuation, digits, deletion and editor actions work across two editors. Fail closed to literal input.
2. Add private guided practice, encrypted statistics, aim and repeat controls, reversible interventions. Test interrupted setup, restart and reset.
3. Compare configurations on identical traces. Test timing at both sides of each threshold and record per-user tradeoffs. Disable harmful components.
4. Validate with consent on real devices, including iQOO, using natural posture, two thumbs, phone on table and walking only where safe. Offer breaks and no timed failure.
5. Only after evidence, evaluate contextual prediction, multiple grip profiles, learned repeat classification, richer scripts, phrase shortcuts and OEM integration. Require explicit consent for any phrase storage. Never use a financial field as a correction demo.

The submission should show selecting the IME, real cross-app typing, a preserved double, recovery, private mode and measured results. Check the [rubric](https://iqoobuilderscup.reskilll.com/) and [terms](https://iqoobuilderscup.reskilll.com/terms/) before submitting. Do not claim a first invention, guaranteed code detection, clinical benefit or measured accuracy from simulations.

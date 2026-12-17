# Threat model and field policy

Protect the text people type, authentication codes, identifiers and behavioral profiles. Hosts control editor metadata and may omit or mislabel it. Physical access to an unlocked device and malicious host applications are outside the guarantee. A keyboard necessarily handles characters transiently.

| Situation | Policy |
|---|---|
| Password, visible or web password, numeric, phone, date, unknown | Literal only. Disable prediction, recovery content, sampling and learning. |
| Code hints, no personalized learning, sensitive identifiers, email, URI | Same conservative bypass. Inspect metadata locally. |
| Generic text field secretly containing OTP | Cannot be reliably recognized. Offer persistent private mode and keep digits literal everywhere. |
| Ordinary letters | Use calibration and opted-in aggregate feedback. Motion samples stay in RAM only during eligible opt-in sessions. No persistent event history or cloud call. |
| Dedicated training | Store only statistical profile. Clear temporary samples on exit. |

Treat [EditorInfo](https://developer.android.com/reference/android/view/inputmethod/EditorInfo) as advisory. [Autofill OTP hints](https://developer.android.com/reference/kotlin/androidx/autofill/HintConstants) may never reach the IME. Never request SMS access, clipboard monitoring or screen inspection to guess secrets.

Encrypt profile statistics using a fresh random IV per AES-GCM write and a non-exportable [Keystore](https://developer.android.com/privacy-and-security/keystore) key. Use app-private storage with backup disabled and no data transfer. Keep raw coordinates, sensor traces, debug text and pending recoveries out of persisted state. Check the merged manifest and any added SDK. Test tamper, key loss, uninstall and profile reset. Reset must immediately disable any cached profile. Provide a persistent private override and a visible status for automatic bypass.

The encrypted profile codec accepts v1 and v2. V2 is fixed length and contains per-key aggregate shifts, caution and repeat scaling, an update count and axis weighting. These statistics are sensitive. No editor content, event sequence, raw sensor sample or timestamp goes into the profile. The worker writes full snapshots serially. Forget feedback restores baseline statistics. Delete profile removes the encrypted file and Keystore entry. Turning off feedback leaves saved adjustments dormant. Private and recognized sensitive fields bypass both learning and live sensor registration.

## Offline text handling

For eligible typing the IME keeps at most two composing tokens of 20 letters or periods each and one separator, plus transient recovery text. It never reads surrounding editor text to recover a phrase. Cursor changes and loss of composition cancel the offer. Private and sensitive fields bypass these features. Phrase choices are never learned. Practice uses temporary text for comparison and may report aggregate timing and counts through the debug activity dump. Keep practice examples fictional.

## Guided trial

Test my typing is an explicit practice exercise even if system assistance is private. Only synthetic prompts belong here. Temporary contact features and inferred training pairs are held in RAM. Version 3 of the encrypted profile adds the logistic weights and variance. Older profiles use the prior. Only Apply saves these parameters. The foreground debug activity exposes aggregate per-prompt counts through dumpsys, with no input strings, coordinates or motion samples. The optional watcher exits after the seventh submission or ten minutes and has no file output. Returning Home releases the trial.

## Optional phrases and language checks

My quick phrases stores only deliberately saved entries, encrypted separately via the Android Keystore. Delete these entries from that screen. Clearing the touch profile does not delete them. Full-sentence checking runs on a dedicated temporary pad. IME checking uses the current short composition only, on request. The native model runs without network access. Touch replay holds capped paths in memory only for its own screen.

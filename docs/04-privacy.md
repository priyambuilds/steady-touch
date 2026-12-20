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

Eligible typing retains at most 512 characters of active composition, temporary recovery text and a bounded current word contact search. Scoring uses the latest two sentences. No surrounding editor reads. The optional on-device Qwen worker can score a bounded set of alternatives automatically. A pending computation may finish after a field change but cannot edit the field or persist its contents. Private and sensitive fields bypass prediction. The practice preview is local and the visible input and output are temporary. Practice uses temporary text for comparison and may report aggregate timing and counts through the debug activity dump. Keep practice examples fictional.

## Guided trial

Test my typing is an explicit practice exercise even if system assistance is private. Only synthetic prompts belong here. Temporary contact features and inferred training pairs are held in RAM. Version 3 of the encrypted profile adds the logistic weights and variance. Older profiles use the prior. Only Apply saves these parameters. The foreground debug activity exposes aggregate per-prompt counts through dumpsys, with no input strings, coordinates or motion samples. The optional watcher exits after the seventh submission or ten minutes and has no file output. Returning Home releases the trial.

## Optional phrases and language checks

My quick phrases stores only deliberately saved entries, encrypted separately via the Android Keystore. Delete these entries from that screen. Clearing the touch profile does not delete them. Saved word pairs can influence automatic spelling within the owned composition. The native model runs without network access. Touch replay holds capped paths in memory only for its own screen.

## V7–V12 data lifetime

- With feedback enabled and an eligible profile, the keyboard can count a literal edge tap that the user immediately erases and replaces with a nearby key. Three matching manual corrections are required for this signal. Counts stay in the active session. A field switch, a cursor move or ineligible input clears the temporary evidence. The saved profile holds aggregate adjustments. An automatic spelling choice never becomes a training label by itself.
- Replacing a saved profile with different offsets keeps one previous encrypted snapshot in private, backup-excluded storage. Restoring it clears its learning component. Forgetting feedback resets current learning. Deleting the profile removes both snapshots and the key. Explicitly saved vocabulary uses separate storage.
- The optional model importer checks length and SHA-256 before replacing the active weights. The model file is separate from the profile and is kept across profile resets. Native inference may reuse weights between calls and is scheduled to unload after 45 idle seconds. Shared prompt tokens are limited to candidates within one request. No prompt cache is persisted.
- Device check uses synthetic inputs for timing. Test sensors starts a temporary motion exercise separate from system typing. Compare typing scores an in-memory replay. Use only fictional text in these exercises. The developer scripts require an explicitly selected phone and SteadyTouch in the foreground. Do not export UI dumps, save screenshots of user text or run automation concurrently with personal use.

## V13 pause review and contextual feedback

SentenceTrack holds a bounded set of temporary letter sequences and alternatives inside the active session. The pause worker gets an immutable snapshot. No host editor history, target prompts, saved motion traces or network service participate. New touches invalidate pending results. Selection changes, screen changes and input lifecycle events clear or retire the active state. Work in progress can finish in memory after cancellation but its output is discarded. Debug practice exposes aggregate counts of attempts, proposals, applied edits, stale results and maximum worker duration.

Feedback is off by default. When enabled with a profile, the IME can save bounded confidence adjustments for four error classes after explicit rejection of a pause change or repeated manual neighbor correction. A newly approved calibration can initialize these adjustments from repeated error types on its training lines. The encrypted profile format reads versions 1–5. Version 5 adds the spread presence flag and four signed counters in the range −3 to 8. A profile with no contextual adjustments still uses the compatible v3 or v4 layout. These statistics contain no text, word hashes, history or timestamps. The profile and feedback reset controls retain their earlier meaning. Never train on a user simply continuing to type.

## Silk Precision

Microphone access is optional. Android 12 or later with an available on-device recognizer is required. Privacy & help → Offline voice typing is the only permission request. Opening Voice does not start recognition. Start uses Android's on-device recognizer and the user explicitly taps Insert. Panel closure destroys the recognizer. No audio file, cloud fallback, microphone automation or network permission. On-device availability depends on the installed recognizer and language packs. Do not grant permission on behalf of the tester.

The emoji search and handwriting or glide samples are transient. The keyboard never queries clipboard history. Cut, copy and paste are explicit editor actions. The non-exported reactions provider grants a receiving editor read access to a bundled GIF selected by the user. No other files are mapped. Translation is a local curated phrase list. Keyboard size, docking, theme and control preferences are separate from encrypted touch statistics. Comfort check discards text on exit. Only an explicit layout choice writes the size preferences. Neither practice flow sends a message.

## V20 additions

The pace estimate uses up to nine gaps in the active composition. Layout presets save dimensions, spacing and docking only. The practice replay is bounded to 40 pairs of 64-character suffixes in memory, disabled in private mode, and reset on Clear. Navigating away detaches that practice screen. This is a practice aid, never a recording of the live IME. The timed check uses an unsent local Android field with view-state saving and autofill disabled. It uses the currently selected keyboard and its own policy applies. Prompts are fictional. Finish clears the field and shows aggregate performance on the current screen. No export. Hiding Voice hides the tool and does not revoke Android microphone permission.

## V22–V26 continuous writing

Only uninterrupted, owned composition is eligible, bounded to 1,024 supported characters and a rolling window of 96 completed spans plus the active word. A blank line seals earlier text. Candidate generation and optional native ranking stay local. A grammar decision must still match the original draft and review generation. The optional ranker accepts verified weights only. User-rejected spellings can be protected in a bounded in-memory session vocabulary when learning is on. Hiding or changing the input clears it.

The debug build can expose aggregate counts and timing for our own marked, non-private practice draft. Never log editor text, rejected spellings, keystrokes, UI dumps, model requests or touch paths. The Motorola script reads a disposable fictional draft in memory and prints distances and counts only. Use a dedicated empty draft, never another app or a personal message. Stop if focus changes. Do not persist screen captures or redirect raw UI output to disk.

## V27–V30

A small distribution over nearby keys is retained for each eligible tap in bounded, transient paragraph state. Treat these derived scores as sensitive. Never serialize them or emit them to debug output. In the movement estimator only three regional aggregates and recent timing are needed. They are discarded on reset. Existing encrypted calibration is read through the active profile. No new profile files, consent flow, telemetry or server are introduced. The specialist is trained offline on public text with simulated contacts. It never updates from real messages. Production and test builds must not print input strings or ranking candidates from the keyboard.

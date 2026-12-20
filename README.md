<div align="center">

# SteadyTouch

### Shaky taps in. Clear words out.

An Android keyboard for people whose taps land twice, slip onto the next key or arrive in bursts.<br>
It reads every touch and the sentence around it, and fixes text while you type. Everything runs on the phone.

[![Download APK](https://img.shields.io/badge/Download-APK%2040.1-141416?style=for-the-badge&logo=android&logoColor=white)](https://github.com/priyambuilds/steady-touch/releases/latest)
[![Watch demo](https://img.shields.io/badge/Watch-74s%20demo-FF8976?style=for-the-badge&logo=youtube&logoColor=white)](docs/media/steadytouch-demo.mp4)

![Android 8+](https://img.shields.io/badge/Android-8%2B-97DAFF?style=flat-square)
![Offline](https://img.shields.io/badge/works-offline-FFDE77?style=flat-square)
![No internet permission](https://img.shields.io/badge/internet%20permission-none-FFB7D3?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-JVM%20engine-141416?style=flat-square)
![Tests](https://img.shields.io/badge/tests-214%20passing-97DAFF?style=flat-square)

**Built for the iQOO Builders Cup**

<img src="docs/media/hero.gif" alt="SteadyTouch onboarding: unsteady taps on the keyboard are repaired into a clean sentence, then a clue on the second line fixes a word on the first" width="880">

<sub>Onboarding tour, recorded on an API 35 emulator. ▶ <a href="docs/media/steadytouch-demo.mp4">Full 74-second demo (MP4)</a></sub>

</div>

---

## The problem

Phone keyboards assume a steady finger. They expect one clean tap per letter, near the middle of the key.

For many people with tremor, weak grip or reduced fine motor control, a tap looks different. It lands twice. It drags across two keys. It lands a key to the left because that hand always drifts left. The text that comes out (`hhwy cccnn wwe meeeet`) is hard for autocorrect to fix: autocorrect only sees letters, and here most of the letters are wrong.

**SteadyTouch starts from the touch, not the letter.** It knows where each finger landed, how long it stayed down, how far it slid and how soon the next tap came. A double tap 40 ms apart is not the same as a deliberate "ee". A press that lands between G and H is not a confident G. That evidence goes into the language models, so the keyboard can tell a slip from an intended letter.

## Not another autocorrect

| | Typical autocorrect | SteadyTouch |
|---|---|---|
| Input it reads | Finished letters | Every contact: position, duration, slide, gap, overlap |
| Repeated taps | Spells them as letters | Filters accidental repeats and keeps real doubles like "meet" |
| Scope | The current word | The current word, the sentence, and earlier lines of the draft |
| When it fixes | When you press Space | As the next keys land, plus a review when you pause |
| Your hand | One model for everyone | An optional 2-minute calibration learns where *your* taps land |
| Privacy | Often cloud-assisted | Fully offline. The APK requests no internet permission |
| Mistakes | Hard to reverse | Every fix can be undone with Backspace. Password fields stay literal |

## See it

<img src="docs/media/screens.png" alt="Four SteadyTouch screens: welcome, live sentence repair, paragraph memory and the real keyboard" width="100%">

<table>
<tr>
<td align="center" width="33%"><img src="docs/media/tour-sentence.gif" width="220" alt="Sentence repair scene"><br><b>Sentence repair</b><br><sub>Repeats and slips cleaned up mid-word</sub></td>
<td align="center" width="33%"><img src="docs/media/tour-paragraph.gif" width="220" alt="Paragraph memory scene"><br><b>Paragraph memory</b><br><sub>A later line repairs an earlier word</sub></td>
<td align="center" width="33%"><img src="docs/media/keyboard-live.gif" width="220" alt="Real keyboard typing noisy taps"><br><b>The real keyboard</b><br><sub>Shipped engine, fictional noisy taps, 1.5×</sub></td>
</tr>
</table>

> The first two clips come from the onboarding tour. Its scenes are scripted animations that play on the real keyboard view, showing the experience we are building toward. The third clip is the shipped keyboard and engine decoding taps injected over ADB. See [what ships today](#what-ships-today-and-what-is-next).

## How it works

```mermaid
flowchart TB
    T["👆 Each touch: position, press time, slide, gap, overlap"] --> F
    F["<b>1 · Touch layer</b><br/>repeat filter · neighbour-key grouping · personal key map"] --> J
    J["<b>2 · Joint decoder</b><br/>beam search over possible key readings + 27k-word lexicon"] --> S
    S["<b>3 · Sentence & paragraph memory</b><br/>draft ledger · alternate readings · later-line clues"] --> N
    N["<b>4 · Bundled neural models</b><br/>aligned Transformer + GRU specialists, under 2 MB"] --> G
    G["<b>6 · Safety gate</b><br/>margin checks · literal private fields · Undo for every edit"] --> E["✍️ Text in any app"]
    Q["<b>5 · Optional Qwen 2.5 0.5B</b><br/>llama.cpp, on device"] -. "ranks 2–5 candidates" .-> S
    classDef core fill:#FFF3C4,stroke:#141416,color:#141416
    classDef opt fill:#FFE0EA,stroke:#575960,color:#141416,stroke-dasharray:4 3
    classDef io fill:#D6F0FF,stroke:#141416,color:#141416
    class F,J,S,N,G core
    class Q opt
    class T,E io
```

**1. Touch layer.** The IME records each contact's normalised position, press duration, slide distance, gap to the previous tap and whether two fingers overlapped. A repeat filter compares consecutive same-key contacts against your measured timing and keeps likely doubles (it checks a prefix index, so "me" can still become "mee"). Taps that land across two neighbouring keys within about 95 ms are grouped into one intended press. If you calibrate, a personal key map fits the median offset of your taps, with per-key shrinkage toward that shared offset.

**2. Joint decoder.** Rather than committing to one letter per tap, the decoder keeps several readings of each contact (the literal key, its neighbours, "this was an extra tap", "a double letter was missed"). A beam search scores them against a 27,476-word offline dictionary with spatial cost, word frequency and a character bigram prior. The word only gets fixed when the evidence settles.

**3. Sentence and paragraph memory.** A draft ledger keeps contact groups, alternate readings and span history for the current draft, up to 1,024 characters across 96 spans. When a later word or line makes an earlier reading more likely, the keyboard can revise the earlier word inside its own composition. A pause review coalesces requests, checks that nothing changed underneath it, and keeps up to three undo steps.

**4. Bundled neural models.** These ship inside the APK and run on the JVM:

| Model | Size | Job |
|---|---:|---|
| `flow33.bin`: aligned Transformer, 2 attention blocks, 3 heads | 168 KB | For each contact, predicts the intended letter, space or deletion, plus an extra-emission head |
| `all-v30.bin`, `drift-v29.bin`, `sequence-v9.bin`, `context-gru.bin`: GRUs | 80 KB each | Specialists for severe displacement, drifting direction, sequence repair and sentence context |
| `context-en.bin`: English word statistics | 1.5 MB | Unigram, pair and triple counts used to judge which reading fits the sentence |

The models and statistics were built from the public CC0 Tatoeba English export, with synthetic corruption (shifts, rebounds, omissions, repeated and missing spaces, changing displacement). No user data was used. The training scripts are in [`experiments/`](experiments).

**5. Optional local LLM.** Advanced users can import Qwen 2.5 0.5B (GGUF, about 490 MB) into the app's private storage. It runs on the phone through llama.cpp (`libsteady.so`, ARM64) and only *ranks* 2–5 candidates the decoder already produced, plus a few agreement fixes ("they is" → "they are"). It is not bundled and never downloaded automatically. See the [local model guide](docs/08-local-model.md).

**6. Safety gate.** Every automatic change needs enough margin over the runner-up. It only edits text the keyboard itself typed, and Backspace right after a change undoes it. Password, number and other sensitive fields get literal input. When the intent is unclear, SteadyTouch keeps what you tapped.

## Measured on a real phone

Measured on a Motorola Edge 70 Fusion (Android 17) with the real SteadyTouch IME, typing fictional three-line paragraphs injected over ADB:

- **Live decoder latency:** p95 of 5.8–6.3 ms per contact. Pause review work peaked at 122 ms, off the touch path.
- **Consistent drift:** a paragraph where every tap landed one key to the right went from 57 character errors to 5. The first two lines came out exact.
- **Clue reaching back:** the keyboard kept an ambiguous word literal for two lines, fixed it when a third-line clue arrived, and restored the original on Backspace.
- **Clean typing stays clean:** a control paragraph with seven rapid intentional repeats came through unchanged.
- **Tests:** 190 engine tests and 24 Android JVM tests pass. Lint reports 0 errors. CI rebuilds and verifies the package on every push.

Heavily scrambled text is still hard. With mixed burst and random displacement, about half the errors remain. Full numbers and failure notes are in the [status log](docs/06-status.md) and the [V31–V40 results](docs/27-flow-results.md).

## What ships today and what is next

| Shipped in 40.1 | Shown in the onboarding tour, in progress |
|---|---|
| System keyboard (IME) with the touch layer, joint decoder and bundled models | Open-ended reconstruction of almost unreadable sentences (tour scene 3) |
| Repeat filtering, neighbour-key grouping, optional personal calibration | Rewriting a whole paragraph on every keystroke |
| Earlier-word repair from later context in the current draft | Learned multilingual correction (Romanized Hindi is detected but not rewritten) |
| Pause review with multi-step Undo | Validation with participants, iQOO power and thermal measurements |
| Practice pad, Touch replay, offline examples, size presets, private mode | Production signing and Play Store release |

The onboarding tour is a scripted animation with fixed, fictional text. **Home → See an example** runs three synthetic tap streams through the bundled engine.

## Try it

1. Download **[SteadyTouch-40.1.apk](https://github.com/priyambuilds/steady-touch/releases/latest)** onto an ARM64 phone running Android 8 or newer, and allow installing from your browser or file manager.
2. Open SteadyTouch and tap **See it in action** for the tour, or **Try it myself** for the practice pad. You don't need to switch keyboards for either.
3. To type in other apps, follow **Setup** to turn on SteadyTouch and select it as your keyboard.
4. Optional: **Personalize** runs the 2-minute calibration. **Privacy & help** has private mode, high contrast and advanced options.

This APK is signed with a development certificate for evaluation. Treat it as a prototype, use fictional text when testing, and see the [known limitations](docs/06-status.md).

## Build from source

Requirements: JDK 17, Android SDK platform 35 and build-tools 35.0.0, with `ANDROID_HOME` set.

```bash
./gradlew :engine:test :app:testDebugUnitTest :app:assembleDebug
```

```bash
scripts/judging-apk.sh
```

The second command builds, tests, lints and signs the non-debuggable sideload APK into `dist/SteadyTouch/Submission/`, then verifies its permissions, alignment and model hash. Emulator checks and fixtures are described in the [validation guide](docs/05-validation.md) and [feature guide](docs/29-feature-guide.md).

## Project layout

```
engine/        Pure Kotlin/JVM decoder: touch model, beam search, sentence and paragraph review, model inference
app/           Android app and InputMethodService: keyboard UI, onboarding, practice, calibration, settings
experiments/   Training and evaluation scripts for the bundled models (PyTorch, CPU)
scripts/       Build, packaging and emulator/device verification
docs/          Design, model, privacy, validation and status records
```

The engine has no Android imports, so the decoder can be tested on a laptop with `./gradlew :engine:test`.

## Privacy

- No account, no server, no analytics, and no `INTERNET` permission. The only permission requested is microphone access, and only when you choose voice entry.
- Calibration stores aggregate geometry, encrypted on the device. Raw keystrokes and editor contents are never written to files or logs.
- Sensitive fields get literal input, and private mode turns assistance off.

More in the [privacy design](docs/04-privacy.md).

## Docs

[Product decisions](docs/01-product.md) · [Architecture](docs/02-architecture.md) · [Model](docs/03-model.md) · [Privacy](docs/04-privacy.md) · [Validation](docs/05-validation.md) · [Status and evidence](docs/06-status.md) · [Submission guide](docs/28-submission.md) · [Feature guide](docs/29-feature-guide.md) · [Roadmap](docs/22-flow-roadmap.md)

---

<sub>SteadyTouch is a research prototype. It does not diagnose any condition, and no clinical benefit has been established. The offline dictionary is derived from <a href="https://github.com/rspeer/wordfreq">wordfreq 3.1.1</a> (CC BY-SA 4.0). See <a href="app/src/main/assets/english.txt">english.txt</a> for notices.</sub>

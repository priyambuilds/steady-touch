# V21 • Paragraph editing

## User contract

When selected, Try the keyboard opens an unsent multiline Android field using the real IME. Touch replay remains a separate embedded diagnostic surface. It has no clipboard, microphone, panel or external editor. Embedded boards fill the available width and shrink row pitch together when height is constrained. A manually docked or floating live keyboard retains the user's preference.

A single newline retains context in an eligible multiline editor with newline Enter behavior. A blank line seals the preceding paragraph against future inference. Send and action keys retain their Android behavior. Sensitive fields remain literal. Undo operates on the current owned correction. Never rewrite by deleting surrounding editor text.

## Engine

The live contextual candidate and word association windows now use the active paragraph, still bounded by 512 characters of uninterrupted composition. The pause worker holds up to 96 completed tokens and an unfinished token. Its recurrent model runs in word-aligned chunks of at most 192 input characters. Beam ranking spans the chunks. No token may be merged across a newline. Pause review retains the previous ownership and staleness checks. This extends existing weights and rules. There is no new generative model.

## Validation

Run scripts/stage.sh 21 and scripts/check-package.sh 21. V6Test and SentenceWindowTest supersede two earlier expiry expectations with positive later-cue tests and explicit blank-line isolation. PauseTest checks a repaired first line in a draft over 192 characters. On the isolated API 35 emulator with the default keyboard size, select SteadyTouch, open Try the keyboard and run python3 -B scripts/paragraph_check.py emulator-5580.

## Remaining gates

- Editor cursor changes, mixed-case words, unsupported punctuation and exceeded limits can end composition. Check across Android editors before release. A wrapped line is not a newline.
- A wrong real word, off-topic idea or name is not sufficient evidence for rewriting. Evaluate a local paragraph ranker on held-out noisy drafts with a literal competitor, protected names, numbers, negation and one-action recovery. Track meaning-changing edits separately.
- Add aggregate cancellation reasons and compare raw, standard and personal outputs against a known target in practice. Use consented tests of natural typing before claiming an accuracy gain.

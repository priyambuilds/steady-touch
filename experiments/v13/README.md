# Bidirectional repair model

Run from the project root with CPU PyTorch 2.5.1 and the [same public English CC0 export](../context/README.md) as the V12.1 count model.

    .tools/v3-env/bin/python -u experiments/v13/train.py
    ./gradlew :engine:test --tests '*JointSentenceTest'

The generator checks the source digest. The exported model is already in the repo workspace. Retraining overwrites it. No real device input, test phrases or personal data are used by the trainer.

## Dataset and network

A deterministic split of unique lower-case clauses gave 21,527 training and 1,000 held-out clauses. The trainer truncates a subset to incomplete prefixes. For each batch it independently samples clean input or synthetic edits including repeated letters, adjacent replacements, excursions to adjacent keys, omissions and damaged spaces. It trains 2,200 batches of 48 samples with AdamW. This is a synthetic error distribution, with no clinical interpretation.

A 20-dimensional embedding feeds a forward and backward GRU with 40 units each. The two output heads each have 28 possible symbols, including a blank, a space and the English alphabet. The first predicts the character corresponding to the contact or a blank for an extra contact. The second predicts a missing character after the first. Weighted cross entropy makes the second head sensitive to uncommon insertions. The search can use its proposed letter or missing space. The model never writes text to Android.

The binary starts with ST13 followed by big-endian floats in PyTorch parameter order. The Kotlin implementation shares the GRU computation with the older word-only CTC model. It uses separate weights and output interpretation. The JVM test compares two raw logits on a fixed synthetic string to PyTorch within 0.0001. The packaged SHA-256 is `4a1e9e454b01d7ba5111a179f65e69ce54967c1c6e443444b8e1ddc51d6e2b58`.

## Evaluation

In the final sampled held-out batch series, the aligned first head made 2,380 mistakes over 38,335 contact slots. Passing the raw character through produced 8,666 mistakes. This measurement excludes insertions from the second head and downstream decisions. It is neither a sentence score nor proof of benefit for a person. The count model uses the wider public corpus, so the held-out clause split applies to GRU training only. See the [phone and replay evidence](../../docs/06-status.md) for the integrated engine.

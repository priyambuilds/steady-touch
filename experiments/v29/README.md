# Severe English contact reconstruction

Reproduce from the project root with CPU PyTorch 2.5.1 and the pinned public English CC0 export described in [context](../context/README.md). The trainer checks its digest. No phone input, saved practice or benchmark files are loaded.

    .tools/v3-env/bin/python -u experiments/v29/train.py
    shasum -a 256 .tools/drift-v29.bin
    cp .tools/drift-v29.bin engine/src/main/resources/
    ./gradlew :engine:test --tests '*SevereTest' --tests '*DirectionalTest'

Training uses 21,527 distinct clauses and 1,000 reserved clauses. Random seed 9117 generates mixed displacement, local rebounds, duplicate contacts, omissions and dropped or repeated separators. The simulated stream contains key identities, not coordinates. The separate spatial scorer supplies landing weights during decoding. As in V13, an embedding feeds a bidirectional GRU with 40 units per direction. Two aligned heads estimate the character or blank and a possible additional character. The file uses the same ST13 format as the existing model.

Measured over 50,589 reserved first-slot decisions, raw mismatch count 24,629 and trained argmax mismatches 5,801. This excludes the second head and does not measure word accuracy. The shipped weights have SHA-256 08c575bce9944455028d44659f1a15b0b1cde035c028700d6b509869a6ce6744. Retraining on another runtime can vary. Update parity tests only after comparing exported scores and full regression results.

# V6 alignment model

Run `.tools/v3-env/bin/python experiments/v6/train.py` from the project root using PyTorch 2.5.1 CPU. Seed 603. This overwrites engine/src/main/resources/v6-alignment.txt. The tested file has SHA-256 06e6059c8b31302b70f223342c5206e11890c153947d77fd2e4aa797256cc93b. See the data attribution in app/src/main/assets/english.txt. No device recordings enter training.

A 16-unit causal GRU predicts an extra-contact probability using time since release, dwell, travel, key equality, distance between key centers, offset from center and a start flag. The training generator labels the first contact for each intended character as an emission and later contacts as extras. This supervised alignment loss uses known synthetic paths. The GRU does not generate text by itself. ContactBeam performs constrained prefix search over the original landings in parallel with the V3 filter. Kotlin inference has a numerical parity test against PyTorch. Missing or invalid weights disable the new beam.

The vocabulary is shuffled before reserving 2,000 words. Training draws 48,000 synthetic sequences with replacement. On 1,500 generated sequences from reserved words the classifier matched 15,948 of 17,254 contact labels. Predicting the majority class gave 10,445 correct. This tests contact labels in simulation only.

## Development replay

Run `./gradlew :engine:test`. [Paired results](results.csv) come from engine/build/v31.csv, column unified. The named historical columns remain baseline comparators. The ClusterSpellingTest XML contains the independent stress counters for this run. Those fixtures may include training vocabulary. They do not constitute an unseen participant study.

| Comparison | V5 | V6 with constant probability | V6 |
| --- | ---: | ---: | ---: |
| Paired previous set, remaining edits, 384 samples | 222 | 143 | 152 |
| Clean final words changed out of 500 | 0 | 0 | 0 |
| Two duplicate insertions, exact out of 500 | 500 | 500 | 500 |
| Duplicate and adjacent insertion, exact out of 500 | 459 | 486 | 468 |
| Varied contacts, exact out of 500 | 110 | 410 | 424 |
| Varied contacts, remaining edits | 1608 | 304 | 197 |
| Varied contacts, worse than raw | 0 | 2 | 0 |

[Constant probability](constant-probability.csv) replaces only the predicted probability with 0.5 in an isolated engine copy. Most of the gain here came from retaining alternative paths. Learned scores helped on irregular timing, at a cost on two other sets. Keep both comparisons for future model selection. Priority for the debug build is irregular contact recovery. Test field latency, battery and unintended corrections before rollout.

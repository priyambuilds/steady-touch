# V9 synthetic training

Run from the repository root with Python and CPU PyTorch 2.5.1. Only shipped word frequencies, built-in phrases and seeded synthetic corruption are used. The dictionary is derived from wordfreq 3.1.1 by Robyn Speer. See app/src/main/assets/english.txt for full attribution and licensing.

    STEADY_TRAIN=1 ./gradlew :engine:test --tests '*TrainingFixtures' --rerun-tasks
    .tools/v3-env/bin/python experiments/v9/train.py
    .tools/v3-env/bin/python experiments/v9/sequence.py
    ./gradlew :engine:test

The first network scores 14 numeric features including candidate cost, partial agreement, competing scores, and phrase support on both sides. The 24/8 hidden-unit network trained on 47,943 candidates from the first 10,500 generated six-word sequences. On 6,935 candidates from 1,500 further sequences it classified 93.96% correctly at threshold 0.5 against a 60.27% majority baseline. Grammar and vocabulary overlap. This is binary candidate classification only. The Kotlin scorer applies a bounded adjustment and retains ambiguity thresholds.

The second network uses 20-dimensional character embeddings, a 40-unit GRU in each direction and two CTC frames per input character. It trained for 1,150 batches of 64 noisy three-word strings. The 640 held-out artificial strings use a different vocabulary slice. On 14,916 reference characters it reduced 7,813 edits to 2,377 with only 23 exact sequences. It sometimes removes intentional doubles. The app therefore runs it on selected unresolved tokens at boundaries and requires nearby physical evidence for every deletion and a dictionary match. It does not write arbitrary generated sentences. These numbers are independent of the full keyboard evaluation.

The JVM suite checks PyTorch parity, explicit vocabulary, calibration and regression scores. The fixed evaluation sentences are now development regressions. Use new users and previously unseen phrases for effectiveness claims.

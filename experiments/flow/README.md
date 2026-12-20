# V33 aligned Transformer

Use the pinned [public CC0 source](../context/README.md) in the V29 Python environment from the project root. CPU PyTorch only. The trainer requires the exact compressed input digest. No Android input, replay records or device files are used.

    .tools/v3-env/bin/python -B experiments/flow/train.py
    shasum -a 256 .tools/flow33.bin
    .tools/v3-env/bin/python -B experiments/flow/compare.py
    ./gradlew :engine:test --tests '*FlowTest*' --tests '*EchoTest*'

The trainer writes to .tools. The comparison evaluates the packaged resources. Review a new export, numerical parity, end-to-end fixtures and changes in risk before replacing a packaged model. The current ST33 binary is 168,036 bytes, big-endian float32 with digest d28287bb8f3cde8d37c92807c177117383465129b79f8032bf72eb3303f0d9a6. The package check verifies this asset for V33 onward.

Two attention blocks with three 16-dimensional heads use relative positional biases. One output per observed position predicts a letter, space or deletion. The other predicts an extra emission or blank. A blank avoids adding text. The standalone model sees key identities. The JVM decoder combines candidate spellings with its own physical evidence. The transformer does not consume motion directly.

Seed 9117 shuffles 22,527 deduplicated clauses into 21,527 training and 1,000 held-out clauses. Training samples 1,600 batches of 32 with replacement, including unfinished prefixes, literal copies, rebounds, omissions, missing and repeated spaces and changing displacement. First-slot mismatches on the trainer's reserved sample fell from 25,460 raw to 5,949 of 42,510. Both 28-way heads have parity assertions on selected logits. The initial port failed because the output projection and residual used the wrong inputs. The corrected port passed.

## Standalone comparison

compare.py uses fresh corruption seed 940203 on the same reserved clauses. Rows include 1,000 examples each. Exact counts require both heads combined to reproduce the aligned target. The oracle picks the better of the raw reading and model output using the target in evaluation only.

| Sample | Standalone model | First-slot errors | Target outside first-slot top four | Exact | Exact with literal oracle |
|---|---|---:|---:|---:|---:|
| Mixed, 42,173 slots | V30 displacement GRU | 8,361 | 284 | 13 | 223 |
| Mixed | V33 | 5,907 | 142 | 168 | 224 |
| Clean, 35,436 slots | V30 displacement GRU | 7,347 | 145 | 6 | 1,000 |
| Clean | V33 | 302 | 1 | 763 | 1,000 |

The GRU is a severe-noise specialist. The ordinary keyboard does not run that specialist unconditionally on clean input. The small change in mixed oracle coverage shows that most additional exact outputs are copies. Improving the first prediction per contact is insufficient to reconstruct a damaged clause. Top four per slot is distinct from top four complete sentences.

V40 allows a bounded known-word proposal when the predicted word alignment is compatible. Existing protection, dictionary and edit limits still apply. A trial mixing 28 percent Transformer logits with the specialist improved the fixed changing-direction benchmark from 259 to 244 remaining edits but worsened a separate changing-direction comparison from 162 to 167 and a repeated review benchmark from 849 to 860. This blend was discarded. Keep the exported asset separate from claims of human benefit.

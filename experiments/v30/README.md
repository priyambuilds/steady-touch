# All-letter displacement experiment

Start from the bundled V29 weights. Use the same pinned public corpus and CPU environment as [V29](../v29/README.md). From the repository root run

    .tools/v3-env/bin/python -u experiments/v30/train.py
    shasum -a 256 .tools/all-v30.bin
    cp .tools/all-v30.bin engine/src/main/resources/
    ./gradlew :engine:test --tests '*DisplacementTest' --tests '*DirectionalTest'

For each clause the trainer samples an all-missed regime with probability 0.58. In that regime every intended letter is either omitted or replaced with a physically nearby letter. Additional contacts are also different from the intended source. The direction can persist across the clause or be resampled with probability 0.12, 0.5 or 1 per letter. The remaining clauses use mixed noise. Separators can disappear or repeat. This synthetic distribution describes stress conditions only. There are no patient labels and no recordings. The model maps observed keys to likely letters and possible additional emissions. It has no objective to delete intentional repetition or change a person's meaning.

Training used 2,200 additional optimizer steps with 48 clauses per batch. Validation compared first-slot mismatches on the 1,000 reserved clauses from the same corpus. The input had 37,817 mismatches in 51,455 aligned positions. Argmax had 9,505. This mixed validation includes inferred blanks, excludes second-slot omissions and does not estimate message recovery. Do not compare these numbers to V29's easier validation distribution. End-to-end tests are recorded in [status](../../docs/06-status.md).

The weight digest is 1e966b6912f75026b9ef1605cbc08dcfbddb7fb8d311c81b0e6add7af3b521c9. The two parity values in DisplacementTest refer to this exact artifact.

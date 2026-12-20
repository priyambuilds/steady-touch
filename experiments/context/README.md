# Offline English context counts

The compiled resource uses the [Tatoeba English CC0 export](https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences_CC0.tsv.bz2). See [download information](https://tatoeba.org/en/downloads) and [CC0](https://creativecommons.org/publicdomain/zero/1.0/). The weekly export changes. Obtain the matching snapshot before rebuilding. The app uses the included resource without a network connection.

From the project root run `python3 experiments/context/build.py .tools/cc0-en.bz2`. Source SHA-256 is `5f618742ccf2485934b2f56573d6b4f61bc7a6ccc6e87e0c12ddb6a47f554cfa`. The 41,516 lines produced 69,967 eligible clauses. The resource SHA-256 is `294999422edba0c7cb7779373cfcc88161772f1739b1d67d1fed5128d700127f`. An updated corpus requires a fresh evaluation.

The file contains a sorted vocabulary, unigram counts and sorted numeric keys for ordered pairs, triples and associated content words. Counts saturate at 65,535. The resource contains aggregate statistics only. The generator never consumes personal typing or device data. Numeric thresholds and decision rules are prototype choices. See [validation](../../docs/15-sentence-window.md).

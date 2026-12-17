# Local ranking

The arm64 debug APK includes a JNI library built from [llama.cpp b5046](https://github.com/ggml-org/llama.cpp/tree/b5046) under MIT. See app/src/main/assets/llama-license.txt. The optional [Qwen2.5 0.5B Instruct Q4_K_M weights](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF) are distributed separately under Apache 2.0. See native/Qwen-LICENSE. No network permission is requested. The app does not download weights.

## Reproduce

Install the debug APK on a trusted ARM64 Android test device. From the project root run the following with the serial from adb devices.

    sh scripts/install_model.sh SERIAL

The helper downloads 491,400,032 bytes to the development computer, checks the pinned SHA-256, streams the file to the debug app with run-as and verifies it before activation. Reinstalling the same signed APK with -r preserves the private copy. Without weights the checker reports a dictionary fallback. Use a separate deployment mechanism for a signed production app.

To rebuild the bundled library use Android NDK 26.1.10909125 and SDK CMake 3.22.1. Set ANDROID_HOME first.

    mkdir -p .tools
    curl -fLsS https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/tags/b5046 -o .tools/llama.tgz
    echo '694c69e7975a5950797e068d896c1fbafc45269c03164a64ae49754273eb5e4d  .tools/llama.tgz' | shasum -a 256 -c -
    tar -xzf .tools/llama.tgz -C .tools
    sh scripts/build_ranker.sh
    ./gradlew :engine:test :app:assembleDebug :app:lintDebug

## Limits

Check is explicit. The IME only uses its owned two-token composition. The full sentence pad permits 72 lowercase ASCII characters and 12 tokens. Unknown punctuation, numbers and uppercase inputs are preserved. Repairs keep token count and are shortlisted by dictionary, neighboring keys and repeats. Word-level spatial penalties from available contact positions reduce unsupported substitutions. A model on a serial worker scores the original and up to three alternatives using token log likelihood with a preference for leaving the text alone. The model cannot introduce free-form output. Responses are discarded after editor or composition changes. Native inference releases the model after each request. The first call can take seconds.

Hinglish and name protection use a limited vocabulary. Completion uses built-in phrases and explicit shortcuts, not generative predictions. Settings lets a person save up to eight encrypted phrases. Ordinary messages are never mined. A displayed completion is a suggestion and may be wrong.

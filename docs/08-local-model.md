# Local ranking

See [V12 runtime and validation](14-finals.md) for the current implementation. Earlier version notes below describe their respective builds.

The arm64 debug APK includes a JNI library built from [llama.cpp b5046](https://github.com/ggml-org/llama.cpp/tree/b5046) under MIT. See app/src/main/assets/llama-license.txt. The optional [Qwen2.5 0.5B Instruct Q4_K_M weights](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF) are distributed separately under Apache 2.0. See native/Qwen-LICENSE. No network permission is requested. The app does not download weights.

## Reproduce

Install the debug APK on a trusted ARM64 Android test device. From the project root run the following with the serial from adb devices.

    sh scripts/install_model.sh SERIAL

The helper downloads 491,400,032 bytes to the development computer, checks the pinned SHA-256, streams the file to the debug app with run-as and verifies it before activation. Reinstalling the same signed APK with -r preserves the private copy. Without weights the keyboard continues with local contact and dictionary scoring. Use a separate deployment mechanism for a signed production app.

To rebuild the bundled library use Android NDK 26.1.10909125 and SDK CMake 3.22.1. Set ANDROID_HOME first.

    mkdir -p .tools
    curl -fLsS https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/tags/b5046 -o .tools/llama.tgz
    echo '694c69e7975a5950797e068d896c1fbafc45269c03164a64ae49754273eb5e4d  .tools/llama.tgz' | shasum -a 256 -c -
    tar -xzf .tools/llama.tgz -C .tools
    sh scripts/build_ranker.sh
    ./gradlew :engine:test :app:assembleDebug :app:lintDebug

## V6 runtime limits

The Android keyboard and practice pad automatically request contextual verification for eligible ambiguous boundaries with at least three tokens in the active segment. The worker considers the current and previous sentence, up to 240 characters in total. Native tokenization has a separate 128-token buffer. The candidate set contains the original and up to four dictionary alternatives with a conservative penalty for changing text. The native model cannot supply free-form text. Only the next eligible event with a matching prefix and generation may consume its output. The worker skips simultaneous requests and results older than four seconds. Reopening weights on each request can take seconds. Basic spelling and filtering work throughout.

Only the foreground debug practice screen exposes aggregate counts of native scores and unavailable results. A score does not prove that a change was accepted. Saved phrases support local contextual spelling. No phrase completion or model controls appear while typing.

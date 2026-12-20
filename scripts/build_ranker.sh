#!/bin/sh
set -eu
sdk="${ANDROID_HOME:?}"
cm="$sdk/cmake/3.22.1/bin"
ndk="$sdk/ndk/26.1.10909125"
"$cm/cmake" -S native -B .tools/android-rank -G Ninja -DCMAKE_MAKE_PROGRAM="$cm/ninja" \
 -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a \
 -DANDROID_PLATFORM=android-26 -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=OFF \
 -DGGML_NATIVE=OFF -DGGML_OPENMP=OFF -DGGML_LLAMAFILE=OFF -DGGML_CPU_ARM_ARCH=armv8-a \
 -DLLAMA_BUILD_EXAMPLES=OFF -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_SERVER=OFF -DLLAMA_CURL=OFF
"$cm/cmake" --build .tools/android-rank --target steady -j 5
mkdir -p app/src/main/jniLibs/arm64-v8a
cp .tools/android-rank/libsteady.so app/src/main/jniLibs/arm64-v8a/
cp .tools/llama.cpp-b5046/LICENSE app/src/main/assets/llama-license.txt
for compiler in "$ndk"/toolchains/llvm/prebuilt/*/bin/aarch64-linux-android29-clang++; do
    "$compiler" -std=c++17 -shared -fPIC -O2 -static-libstdc++ -Wl,-z,max-page-size=16384 \
      native/probe.cpp -lneuralnetworks -o app/src/main/jniLibs/arm64-v8a/libprobe.so
done

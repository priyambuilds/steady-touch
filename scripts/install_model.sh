#!/bin/sh
set -eu
serial="${1:?Pass the device serial}"
model=.tools/qwen.gguf
hash=74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db
mkdir -p .tools
if [ ! -f "$model" ]; then
  curl -fLsS --retry 2 'https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/9217f5db79a29953eb74d5343926648285ec7e67/qwen2.5-0.5b-instruct-q4_k_m.gguf' -o "$model"
fi
echo "$hash  $model" | shasum -a 256 -c -
adb -s "$serial" shell -T run-as dev.steadytouch sh -c "'mkdir -p no_backup && cat > no_backup/qwen.tmp && echo $hash  no_backup/qwen.tmp | sha256sum -c - && mv no_backup/qwen.tmp no_backup/qwen.gguf'" < "$model"

#!/bin/bash
# Builds the AArch64 emulator tests and the qemu-aarch64 reference executables: t8 (compiled code, intrinsics and
# assembly) and f8 (FUZZ_COUNT random data-processing, floating-point and SIMD instructions, see fuzzgen.py).
#   tests/arm64/build.sh   -> build/{t8,f8}.so and build/{t8,f8}.qemu
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
F=(--target=aarch64-linux-android29 -O2 -ffreestanding -fno-math-errno -fno-builtin -Wall -Wno-unused-function)
clang "${F[@]}" -fPIC -shared -nostdlib -fuse-ld=lld -Wl,-soname,libt8.so -o build/t8.so t8.c
clang "${F[@]}" -static -nostdlib -fuse-ld=lld -o build/t8.qemu t8.c t8_qemu.c
python3 fuzzgen.py "${FUZZ_COUNT:-40000}" "${FUZZ_SEED:-1}" build/f8.S build/f8.lst
clang "${F[@]}" -fPIC -shared -nostdlib -fuse-ld=lld -Wl,-soname,libf8.so -o build/f8.so f8.c f8_run.S build/f8.S
clang "${F[@]}" -static -nostdlib -fuse-ld=lld -o build/f8.qemu f8.c f8_run.S build/f8.S t8_qemu.c
ls -la build

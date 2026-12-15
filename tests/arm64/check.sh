#!/bin/bash
# Runs the AArch64 instruction test under qemu-aarch64 and in the emulator, and compares the results word for word.
#   tests/arm64/check.sh [emulator dir, default native/prebuilt]   (needs clang with the AArch64 target, lld, qemu-aarch64, node)
set -euo pipefail
cd "$(dirname "$0")"
[ -f build/t8.so ] && [ -f build/f8.so ] || ./build.sh
emu=${1:-../../native/prebuilt}
status=0
for t in t8 f8; do
  qemu-aarch64 -cpu cortex-a76 "build/$t.qemu" > "build/$t.ref"
  node ../armv7/run.mjs --a64 "$emu" "build/$t.so" > "build/$t.out"
  if cmp -s "build/$t.ref" "build/$t.out"; then
    echo "$t: same as qemu ($(wc -l < "build/$t.ref") results)"
  else
    echo "$t: differs from qemu"; python3 compare.py "build/$t.ref" "build/$t.out" build/f8.lst 30; status=1
  fi
done
exit $status

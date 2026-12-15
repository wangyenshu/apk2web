#!/bin/bash
# Builds the host libc runtime test (rt.c) as ARMv7 and as AArch64 code and runs both in the emulator: every check
# must pass for both ABIs (also with packed relocations).
#   tests/arm64/rtcheck.sh [emulator dir, default native/prebuilt]   (needs clang with the ARM and AArch64 targets, lld, node)
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
W=(-O2 -fPIC -shared -nostdlib -fuse-ld=lld -ffreestanding -Wall -Wno-unused-function)
# (ELF TLS as Android 10's NDK makes it: not emulated)
clang --target=armv7a-linux-androideabi29 -mthumb -mfloat-abi=softfp -mfpu=neon "${W[@]}" -Wl,-soname,rt-arm.so -o build/rt-arm.so rt.c
clang --target=armv7a-linux-androideabi29 -mthumb -mfloat-abi=softfp -mfpu=neon "${W[@]}" -Wl,--pack-dyn-relocs=android+relr \
  -Wl,-soname,rt-armp.so -o build/rt-armp.so rt.c
clang --target=aarch64-linux-android29 "${W[@]}" -Wl,-soname,rt-a64.so -o build/rt-a64.so rt.c
# (and both with Android's packed relocations, APS2 and RELR, as the NDK's linker writes them)
clang --target=aarch64-linux-android29 "${W[@]}" -Wl,--pack-dyn-relocs=android+relr -Wl,-soname,rt-a64p.so -o build/rt-a64p.so rt.c
emu=${1:-../../native/prebuilt}
status=0
for abi in arm armp a64 a64p; do
  flag=(); [ "${abi#a64}" != "$abi" ] && flag=(--a64)
  if node ../armv7/run.mjs "${flag[@]}" --str rt_main "$emu" "build/rt-$abi.so" > "build/rt-$abi.out" 2> "build/rt-$abi.err"; then :; fi
  if grep -q '^0 failed$' "build/rt-$abi.out"; then echo "rt $abi: $(grep -c '^PASS' "build/rt-$abi.out") checks pass"
  else echo "rt $abi: failures"; grep -v '^PASS' "build/rt-$abi.out" | head -20; grep -E 'FATAL|unresolved|not provide' "build/rt-$abi.err" | head -5; status=1; fi
done
exit $status

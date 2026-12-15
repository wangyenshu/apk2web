#!/bin/bash
# Builds libandroid: the NDK's libandroid as ARM and AArch64 code the emulator loads before an app's libraries
# (android.c).
#   native/libandroid/build.sh               -> liba2wandroid.so (32-bit ARM) and liba2wandroid64.so (AArch64), the
#                                               prebuilts, and their SOURCE_HASH
#   native/libandroid/build.sh OUT.so [arm64] -> OUT.so (32-bit ARM, or AArch64 with arm64)
# Needs clang with the ARM and AArch64 targets and lld, and a JDK (for jni.h). The host's libc is all it links against.
set -euo pipefail
cd "$(dirname "$0")"
JH=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
build() {   # OUT ABI
  local target=(--target=armv7a-linux-androideabi -marm -mfloat-abi=softfp -mfpu=vfpv3-d16)
  [ "$2" = arm64 ] && target=(--target=aarch64-linux-android21)
  clang "${target[@]}" -O2 -fPIC -shared -nostdlib \
    -fuse-ld=lld -ffreestanding -nostdlibinc -isystem include -I"$JH/include" -I"$JH/include/linux" -fvisibility=hidden \
    -Wall -Wextra -Wno-unused-parameter -Wl,-soname,libandroid.so -Wl,--strip-all -Wl,--build-id=none -o "$1" android.c
  ls -la "$1"
}
if [ $# -eq 0 ]; then
  build liba2wandroid.so arm
  build liba2wandroid64.so arm64
  python3 -c 'import sys; sys.path.insert(0, "../.."); import apk2web; print(apk2web.libandroid_hash())' > SOURCE_HASH
else
  build "$1" "${2:-arm}"
fi

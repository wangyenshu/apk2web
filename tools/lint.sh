#!/bin/bash
# Static checks of the repository's own code. Each tool is optional (a missing one is skipped, with a note):
#   Python      ruff: pyflakes (F), bugbear (B, without B905), syntax (E9)   pip install ruff
#   shell       shellcheck                                                   pip install shellcheck-py
#   JavaScript  ESLint 9, the recommended rules, browser and Emscripten globals: ESLINT_DIR names a folder where
#               `npm install eslint@9 globals` was run (the page scripts are checked from a copy there)
#   C           clang -fsyntax-only -Wall -Wextra: the emulator (native/, against a stand-in for emscripten.h) and
#               libandroid (for ARM, as native/libandroid/build.sh builds it)
#   Java        javac -Xlint over the framework, the categories that point at bugs (fallthrough, finally,
#               lossy-conversions, overrides, divzero, empty, try); ported AOSP code keeps AOSP's (MediaRouter's
#               return in finally, equals without hashCode where the platform has the same)
#   tools/lint.sh [--no-java]
# Exit status 1 when ruff, shellcheck or ESLint report problems or C does not compile; clang's warnings and the Java
# categories are listed for review.
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1
fail=0
note() { printf '== %s\n' "$*"; }
files() { git ls-files -co --exclude-standard "$@"; }

note "Python (ruff)"
if command -v ruff >/dev/null; then
  mapfile -t PY < <(files '*.py')
  ruff check --select E9,F,B --ignore B905 --output-format concise "${PY[@]}" || fail=1
else echo "ruff not installed: skipped"; fi

note "shell (shellcheck)"
if command -v shellcheck >/dev/null; then
  mapfile -t SH < <(files '*.sh')
  shellcheck -f gcc "${SH[@]}" && echo "no findings" || fail=1
else echo "shellcheck not installed: skipped"; fi

note "JavaScript (ESLint)"
if [ -n "${ESLINT_DIR:-}" ] && [ -x "$ESLINT_DIR/node_modules/.bin/eslint" ]; then
  W="$ESLINT_DIR/a2w-lint"
  rm -rf "$W" && mkdir -p "$W/module" "$W/emscripten"
  cp runtime/site/hw.js runtime/site/gles.js tests/jnitest/run.mjs "$W/module/"
  cp native/library_*.js "$W/emscripten/"
  cat > "$ESLINT_DIR/eslint.config.mjs" <<'EOF'
import js from '@eslint/js';
import globals from 'globals';
const emscripten = Object.fromEntries(['Module', 'UTF8ToString', 'stringToUTF8', 'lengthBytesUTF8', 'HEAP8', 'HEAPU8', 'HEAP16',
  'HEAPU16', 'HEAP32', 'HEAPU32', 'HEAPF32', 'HEAPF64', '_malloc', '_free', 'addToLibrary', 'mergeInto', 'LibraryManager', 'GLN',
  'JNI', 'GLTABLE'].map((k) => [k, 'writable']));
export default [
  js.configs.recommended,
  { languageOptions: { ecmaVersion: 2024, sourceType: 'module', globals: { ...globals.browser, ...globals.node } },
    rules: { 'no-unused-vars': ['warn', { args: 'none', caughtErrors: 'none' }], 'no-empty': 'off' } },
  { files: ['a2w-lint/emscripten/*.js'], languageOptions: { sourceType: 'script', globals: emscripten } },
];
EOF
  (cd "$ESLINT_DIR" && node_modules/.bin/eslint --max-warnings 0 a2w-lint) && echo "no findings" || fail=1
else echo "ESLINT_DIR not set: skipped"; fi

note "C (clang -fsyntax-only)"
if command -v clang >/dev/null; then
  STUB=$(mktemp -d)
  cat > "$STUB/emscripten.h" <<'EOF'
#pragma once
#define EMSCRIPTEN_KEEPALIVE __attribute__((used))
#define EM_ASM(code, ...) ((void)0)
#define EM_ASM_INT(code, ...) 0
#define EM_JS(ret, name, params, ...) ret name params;
double emscripten_get_now(void);
void emscripten_force_exit(int status) __attribute__((noreturn));
EOF
  # (the host's pointers are 64-bit, the emulator's wasm32 ones 32-bit: int-to-pointer casts are not findings)
  (cd native && clang -fsyntax-only -Wall -Wextra -Wno-unused-parameter -Wno-sign-compare -Wno-int-to-pointer-cast \
    -I"$STUB" -Izlib -DHAVE_UNISTD_H cpu.c a64.c elf.c host.c softfloat.c gl.c jni.c main.c) || fail=1
  JH=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
  (cd native/libandroid && clang --target=armv7a-linux-androideabi -marm -mfloat-abi=softfp -mfpu=vfpv3-d16 -fsyntax-only \
    -ffreestanding -nostdlibinc -isystem include -I"$JH/include" -I"$JH/include/linux" -Wall -Wextra -Wno-unused-parameter android.c) || fail=1
  (cd native/libandroid && clang --target=aarch64-linux-android21 -fsyntax-only \
    -ffreestanding -nostdlibinc -isystem include -I"$JH/include" -I"$JH/include/linux" -Wall -Wextra -Wno-unused-parameter android.c) || fail=1
  rm -rf "$STUB"
else echo "clang not installed: skipped"; fi

if [ "${1:-}" != "--no-java" ]; then
  note "Java (javac -Xlint over the framework)"
  T=$(mktemp -d)
  mvn -B -q -ntp -f runtime/deps.pom.xml dependency:build-classpath -Dmdep.outputFile="$T/cp.txt" >/dev/null
  find runtime/framework runtime/framework-gen runtime/gen-placeholder -name '*.java' > "$T/src.txt"
  javac -encoding UTF-8 --release 21 -J-Xmx2g -Xlint:all -Xmaxwarns 100000 -cp "$(cat "$T/cp.txt")" -d "$T/out" @"$T/src.txt" 2>&1 \
    | grep -E 'warning: \[(fallthrough|finally|lossy-conversions|overrides|divzero|empty|try)\]' || true
  rm -rf "$T"
fi
exit $fail

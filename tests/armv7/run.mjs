// Runs a test library's run_all() in the apk2web ARM emulator and prints the result words (one hex word per line).
//   node run.mjs [--a64] [--str SYMBOL] <emulator dir with emu.mjs> <lib.so>   (--a64: an arm64-v8a library, tests/arm64;
//   --str: call SYMBOL() instead, which returns a C string to print)
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';
import path from 'node:path';
const argv = process.argv.slice(2);
const a64 = argv[0] === '--a64';
if (a64) argv.shift();
const strSym = argv[0] === '--str' ? argv[1] : null;
if (strSym) argv.splice(0, 2);
const [dir, so] = argv;
const createEmu = (await import(pathToFileURL(path.resolve(dir, 'emu.mjs')).href)).default;
const M = await createEmu({
  log: (s) => process.stderr.write('log: ' + s + '\n'),
  onFatal: (s) => { process.stderr.write('FATAL: ' + s + '\n'); process.exit(2); },
  locateFile: (p) => path.resolve(dir, p),
  needLibrary: () => null,
});
// system properties, as the page gives them (__system_property_get)
M.systemProperty = (name) => ({ 'ro.product.cpu.abi': a64 ? 'arm64-v8a' : 'armeabi-v7a', 'ro.build.version.sdk': '29' })[name] || null;
if (a64) M._emu_set_a64(1);
M._emu_init();
const bytes = readFileSync(so);
const p = M._malloc(bytes.length), name = M._malloc(64);
M.HEAPU8.set(bytes, p);
M.stringToUTF8(path.basename(so), name, 64);
M._emu_load_lib(p, bytes.length, name);
const sym = M._malloc(64);
M.stringToUTF8(strSym || 'run_all', sym, 64);
const fn = M._emu_sym(sym);
if (strSym) {
  const t0 = Date.now();
  const p = M._emu_call(fn, 0, 0);
  process.stdout.write(M.UTF8ToString(p));
  process.stderr.write(`${M._emu_icount()} instructions, ${Date.now() - t0} ms\n`);
  process.exit(0);
}
const out = M._malloc(4 << 20), args = M._malloc(16);
M.HEAP32[args >> 2] = out;
const t0 = Date.now();
const n = M._emu_call(fn, 1, args);
const lines = [];
for (let i = 0; i < n; i++) lines.push((M.HEAP32[(out >> 2) + i] >>> 0).toString(16).padStart(8, '0'));
process.stdout.write(lines.join('\n') + '\n');
process.stderr.write(`${n} words, ${M._emu_icount()} instructions, ${Date.now() - t0} ms\n`);

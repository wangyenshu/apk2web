# Compares a test's qemu reference with the emulator's output and prints the first differences: for t8 with the
# test id (marker words 0x7E58xxxx) and the word's offset, for f8 with the instruction (from build/f8.lst) and the
# registers whose results differ.
#   python3 compare.py <ref> <out> [f8.lst] [how many]
import sys

ref = [int(x, 16) for x in open(sys.argv[1]).read().split()]
out = [int(x, 16) for x in open(sys.argv[2]).read().split()]
lst = {}
if len(sys.argv) > 3 and 'f8' in sys.argv[1]:
    for line in open(sys.argv[3]):
        i, w, asm = line.rstrip('\n').split('\t')
        lst[int(i)] = f'{w} {asm}'
limit = int(sys.argv[4]) if len(sys.argv) > 4 else 30


def reg(i):
    if i < 31:
        return f'x{i}'
    if i == 31:
        return 'nzcv'
    if i < 96:
        return f'v{(i - 32) // 2}.d[{(i - 32) % 2}]'
    return 'fpsr'


def records(words):
    recs, p = {}, 0
    while p + 1 < len(words):
        t, n = words[p], words[p + 1]
        recs[t] = {words[p + 2 + 3 * k]: words[p + 3 + 3 * k] | words[p + 4 + 3 * k] << 32 for k in range(n)}
        p += 2 + 3 * n
    return recs


shown = 0
if lst:
    r, o = records(ref), records(out)
    bad = 0
    for t in sorted(r):
        if r[t] != o.get(t):
            bad += 1
            if shown < limit:
                shown += 1
                oo = o.get(t, {})
                diffs = [f'{reg(k)} ref {r[t].get(k, "same"):x} emu {oo[k]:x}' if k in oo and k in r[t] else
                         f'{reg(k)} ref {r[t][k]:x} emu unchanged' if k in r[t] else f'{reg(k)} ref unchanged emu {oo[k]:x}'
                         for k in sorted(set(r[t]) | set(oo)) if r[t].get(k) != oo.get(k)] if t in o else ['missing']
                print(f'#{t} {lst.get(t, "?")}: ' + '; '.join(diffs))
    print(f'{bad} of {len(r)} instructions differ')
else:
    test, start, bad = 0, 0, {}
    for i in range(max(len(ref), len(out))):
        a = ref[i] if i < len(ref) else None
        b = out[i] if i < len(out) else None
        if a is not None and a >> 16 == 0x7E58 and a == b:
            test, start = a & 0xFFFF, i
        if a != b:
            bad[test] = bad.get(test, 0) + 1
            if shown < limit:
                shown += 1
                print(f'test {test} +{i - start}: ref {a if a is None else f"{a:08x}"} emu {b if b is None else f"{b:08x}"}')
    print('differences per test:', bad)

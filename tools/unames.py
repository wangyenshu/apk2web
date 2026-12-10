#!/usr/bin/env python3
"""Writes runtime/framework/a2w/UnicodeNames.java: the Unicode character names (and their correction aliases) of
ICU's preparsed Unicode Character Database (ppucd.txt of ICU release ICU_TAG, the ICU Android 15 carries), for
Character.getName/codePointOf and UCharacter's name methods.

Names are words from a dictionary, one char per word; a run of code points named PREFIX-<hex code point> is a range,
as are ICU's algorithmic ranges (CJK unified and Tangut ideographs) and the Hangul syllables.

Usage: tools/unames.py [ppucd.txt] (without the file it is fetched from GitHub).
"""
import os, sys, unicodedata, urllib.request
from collections import Counter

ICU_TAG = 'release-74-2'
URL = 'https://raw.githubusercontent.com/unicode-org/icu/%s/icu4c/source/data/unidata/ppucd.txt' % ICU_TAG
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'runtime', 'framework', 'a2w', 'UnicodeNames.java')
MAX = 0x110000
CHUNK = 20000   # chars per string constant (a class file constant holds 65535 bytes of modified UTF-8)


def rng(s):
    a, _, b = s.partition('..')
    return int(a, 16), int(b or a, 16) + 1


def esc(units):
    """a string literal's text: letters, digits, punctuation and symbols as themselves (the source is UTF-8), anything
    else (controls, format and bidi characters, separators, marks, surrogates, private use) escaped"""
    m = {0x0a: '\\n', 0x0d: '\\r', 0x22: '\\"', 0x5c: '\\\\'}
    out = []
    for u in units:
        if u in m: out.append(m[u])
        elif 0x20 <= u < 0x7f: out.append(chr(u))
        elif u >= 0xa1 and not 0xd800 <= u < 0xe000 and unicodedata.category(chr(u))[0] in 'LNPS': out.append(chr(u))
        else: out.append('\\u%04x' % u)
    return ''.join(out)


def chunks(units):
    return ['"%s"' % esc(units[i:i + CHUNK]) for i in range(0, len(units), CHUNK)] or ['""']


def hexname(cp):
    return '%04X' % cp


def main():
    text = open(sys.argv[1], encoding='utf-8').read() if len(sys.argv) > 1 else urllib.request.urlopen(URL).read().decode('utf-8')
    names, aliases, unassigned, algorithmic, hangul = {}, {}, [], [], None
    block_names = []
    for line in text.splitlines():
        if not line or line.startswith('#'): continue
        f = line.split(';')
        kind = f[0]
        if kind == 'algnamesrange':
            lo, hi = rng(f[1])
            if f[2] == 'hangul': hangul = (lo, hi)
            else: algorithmic.append((lo, hi, f[3]))
            continue
        if kind not in ('block', 'cp', 'unassigned'): continue
        lo, hi = rng(f[1])
        if kind == 'unassigned':
            unassigned.append((lo, hi))
            continue
        for item in f[2:]:
            if item.startswith('na='):
                if kind == 'block': block_names.append((lo, hi, item[3:]))
                else:
                    for cp in range(lo, hi): names[cp] = item[3:]
            elif item.startswith('Name_Alias='):
                for a in item[len('Name_Alias='):].split(','):
                    t, _, n = a.partition('=')
                    if t == 'correction':
                        for cp in range(lo, hi): aliases[cp] = n
    # a block's name holds for its code points that are not unassigned and have none of their own
    gaps = set()
    for lo, hi in unassigned: gaps.update(range(lo, hi))
    for lo, hi, n in block_names:
        for cp in range(lo, hi):
            if cp not in names and cp not in gaps: names[cp] = n

    # runs of PREFIX-<hex> names become ranges
    ranges = []   # (start, end exclusive, prefix, lenient)
    for lo, hi, prefix in algorithmic: ranges.append((lo, hi, prefix, 1))
    cps = sorted(names)
    i = 0
    while i < len(cps):
        cp, n = cps[i], names[cps[i]]
        h = hexname(cp)
        if n.endswith('-' + h):
            prefix = n[:-len(h)]
            j = i
            while j + 1 < len(cps) and cps[j + 1] == cps[j] + 1 and names[cps[j + 1]] == prefix + hexname(cps[j + 1]): j += 1
            if j > i:
                ranges.append((cp, cps[j] + 1, prefix, 0))
                for k in range(i, j + 1): del names[cps[k]]
                i = j + 1
                continue
        i += 1
    ranges.sort()

    words = Counter()
    for n in names.values(): words.update(n.split(' '))
    for n in aliases.values(): words.update(n.split(' '))
    vocab = [w for w, _ in sorted(words.items(), key=lambda x: (-x[1], x[0]))]
    assert 0x21 + len(vocab) < 0xd800
    index = {w: 0x21 + k for k, w in enumerate(vocab)}

    def encode(n):
        return [index[w] for w in n.split(' ')] + [0x20]

    cps = sorted(names)
    name_units, cp_units, prev = [], [], -1
    for cp in cps:
        name_units += encode(names[cp])
        d = cp - prev
        if d < 0xffff: cp_units.append(d)
        else: cp_units += [0xffff, cp >> 16, cp & 0xffff]
        prev = cp
    alias_cps = sorted(aliases)
    alias_units = []
    for cp in alias_cps: alias_units += [cp >> 16, cp & 0xffff] + encode(aliases[cp])
    word_units = [ord(c) for c in ' '.join(vocab)]

    def strings(units):
        return 'new String[] {\n      ' + ',\n      '.join(chunks(units)) + '}'

    rs = ',\n      '.join('{0x%X, 0x%X, %d}' % (lo, hi, lenient) for lo, hi, _, lenient in ranges)
    ps = ', '.join('"%s"' % p for _, _, p, _ in ranges)
    src = '''package a2w;

/**
 * Unicode character names and correction aliases (ICU %s's ppucd.txt; generated by tools/unames.py): words from
 * WORDS, one char each (the n-th word as 0x20 + n), each name ended by a space; NAMED holds the code points as deltas (0xFFFF then the code
 * point in two chars for a long jump); ALIASES holds code point (two chars) and name. RANGES are names PREFIX-<hex>
 * (lenient: ICU's algorithmic ranges, whose hex digits it parses), and HANGUL the syllables.
 */
final class UnicodeNames {
  private UnicodeNames() {}
  static final String[] WORDS = %s;
  static final String[] NAMES = %s;
  static final String[] NAMED = %s;
  static final String[] ALIASES = %s;
  static final int[][] RANGES = {
      %s};
  static final String[] RANGE_PREFIXES = {%s};
  static final int HANGUL_START = 0x%X, HANGUL_END = 0x%X;
}
''' % (ICU_TAG, strings(word_units), strings(name_units), strings(cp_units), strings(alias_units), rs, ps, hangul[0], hangul[1])
    with open(OUT, 'w', encoding='utf-8') as f: f.write(src)
    print('%d names, %d words, %d ranges, %d aliases -> %s (%d bytes)' % (len(cps), len(vocab), len(ranges), len(aliases), OUT, len(src)))


if __name__ == '__main__':
    main()

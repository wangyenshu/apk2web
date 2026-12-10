#!/usr/bin/env python3
"""Writes runtime/framework/a2w/PropertyAliases.java: the names of Unicode properties and of their values, from ICU's
preparsed UCD (icu4c/source/data/unidata/ppucd.txt, AOSP's external/icu at the pinned commit of tools/aosp.py), with
the numbers android.icu gives them (the constants of android.icu.lang.UProperty, UScript, UCharacter.UnicodeBlock and
UCharacter's enumerations, read from the SDK's android.jar with javap).

Usage: tools/propaliases.py path/to/android.jar
"""
import os, re, subprocess, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import aosp

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAR = sys.argv[1]


def constants(cls):
    out = subprocess.run(['javap', '-constants', '-cp', JAR, cls], capture_output=True, text=True).stdout
    return {m.group(1): int(m.group(2)) for m in re.finditer(r'static final int (\w+) = (-?\d+);', out)}


UPROPERTY = constants('android.icu.lang.UProperty')
ENUMS = {
    'ea': 'EastAsianWidth', 'lb': 'LineBreak', 'jt': 'JoiningType', 'jg': 'JoiningGroup', 'hst': 'HangulSyllableType',
    'nt': 'NumericType', 'dt': 'DecompositionType', 'GCB': 'GraphemeClusterBreak', 'WB': 'WordBreak',
    'SB': 'SentenceBreak', 'InPC': 'IndicPositionalCategory', 'InSC': 'IndicSyllabicCategory',
    'vo': 'VerticalOrientation', 'bpt': 'BidiPairedBracketType',
}
ENUM_CONSTANTS = {k: constants('android.icu.lang.UCharacter$' + v) for k, v in ENUMS.items()}
SCRIPTS = constants('android.icu.lang.UScript')
BLOCKS = constants('android.icu.lang.UCharacter$UnicodeBlock')
GC = dict(Cn=0, Lu=1, Ll=2, Lt=3, Lm=4, Lo=5, Mn=6, Me=7, Mc=8, Nd=9, Nl=10, No=11, Zs=12, Zl=13, Zp=14, Cc=15,
          Cf=16, Co=17, Cs=18, Pd=19, Ps=20, Pe=21, Pc=22, Po=23, Sm=24, Sc=25, Sk=26, So=27, Pi=28, Pf=29)
GC_GROUPS = {'C': 'Cc Cf Cn Co Cs', 'L': 'Lu Ll Lt Lm Lo', 'LC': 'Lu Ll Lt', 'M': 'Mn Me Mc', 'N': 'Nd Nl No',
             'P': 'Pd Ps Pe Pc Po Pi Pf', 'S': 'Sm Sc Sk So', 'Z': 'Zs Zl Zp'}
BC = dict(L=0, R=1, EN=2, ES=3, ET=4, AN=5, CS=6, B=7, S=8, WS=9, ON=10, LRE=11, LRO=12, AL=13, RLE=14, RLO=15,
          PDF=16, NSM=17, BN=18, FSI=19, LRI=20, RLI=21, PDI=22)
QC = dict(N=0, Y=1, M=2)
# script codes whose UScript constants are not their names
SC_EXTRA = dict(Afak='AFAKA', Blis='BLISSYMBOLS', Cirt='CIRTH', Cyrs='OLD_CHURCH_SLAVONIC_CYRILLIC',
                Egyd='DEMOTIC_EGYPTIAN', Egyh='HIERATIC_EGYPTIAN', Geok='KHUTSURI', Hanb='HAN_WITH_BOPOMOFO',
                Hans='SIMPLIFIED_HAN', Hant='TRADITIONAL_HAN', Inds='HARAPPAN_INDUS', Jpan='JAPANESE', Jurc='JURCHEN',
                Kore='KOREAN', Kpel='KPELLE', Lana='LANNA', Latf='LATIN_FRAKTUR', Latg='LATIN_GAELIC',
                Maya='MAYAN_HIEROGLYPHS', Mend='MENDE', Mtei='MEITEI_MAYEK', Nkgb='NAKHI_GEBA', Orkh='ORKHON',
                Phlv='BOOK_PAHLAVI', Roro='RONGORONGO', Sara='SARATI', Sgnw='SIGN_WRITING', Syre='ESTRANGELO_SYRIAC',
                Syrj='WESTERN_SYRIAC', Syrn='EASTERN_SYRIAC', Teng='TENGWAR', Visp='VISIBLE_SPEECH', Wole='WOLEAI',
                Zmth='MATHEMATICAL_NOTATION', Zsye='SYMBOLS_EMOJI', Zsym='SYMBOLS', Zxxx='UNWRITTEN_LANGUAGES',
                Aran='ARABIC_NASTALIQ')
ENUM_EXTRA = {('GCB', 'SM'): 'SPACING_MARK'}
POSIX = {'STerm': 'S_TERM', 'alnum': 'POSIX_ALNUM', 'blank': 'POSIX_BLANK', 'graph': 'POSIX_GRAPH', 'print': 'POSIX_PRINT',
         'xdigit': 'POSIX_XDIGIT'}

src = aosp.fetch('platform/external/icu', 'icu4c/source/data/unidata/ppucd.txt')
lines = [l.split(';') for l in src.split('\n') if l.startswith(('property;', 'value;'))]

props = {}       # short name -> (enum, names)
for f in lines:
    if f[0] != 'property': continue
    kind, names = f[1], [n for n in f[2:] if n]
    const = None
    for n in names:
        c = POSIX.get(n) or n.upper().replace('-', '_')
        if c in UPROPERTY:
            const = c
            break
    if const is None: continue
    short = f[2] or f[3]
    # the short name first, then the long name, then other aliases (ICU's order)
    props[short] = (UPROPERTY[const], [f[2] or f[3], f[3]] + f[4:])


def value_number(prop, names):
    short = names[0]
    if prop in ('gc',): return GC.get(short)
    if prop == 'gcm':
        if short in GC: return 1 << GC[short]
        if short in GC_GROUPS: return sum(1 << GC[c] for c in GC_GROUPS[short].split())
        return None
    if prop == 'bc': return BC.get(short)
    if prop in ('ccc', 'lccc', 'tccc'): return int(short)
    if prop.endswith('_QC'): return QC.get(short)
    if prop == 'sc':
        if SC_EXTRA.get(short) in SCRIPTS: return SCRIPTS[SC_EXTRA[short]]
        for n in names:
            if n.upper() in SCRIPTS: return SCRIPTS[n.upper()]
        return None
    if prop == 'blk':
        if short == 'NB': return 0
        for n in names:
            c = n.upper().replace('-', '_') + '_ID'
            if c in BLOCKS: return BLOCKS[c]
        return None
    if prop in ENUM_CONSTANTS:
        if (prop, short) in ENUM_EXTRA: return ENUM_CONSTANTS[prop][ENUM_EXTRA[(prop, short)]]
        for n in names:
            c = n.upper().replace('-', '_')
            if c in ENUM_CONSTANTS[prop]: return ENUM_CONSTANTS[prop][c]
        return None
    return None


values = {}
missing = {}
for f in lines:
    if f[0] != 'value' or f[1] not in props: continue
    prop, names = f[1], [n for n in f[2:] if n]
    if prop in ('ccc', 'lccc', 'tccc'): names = names[1:]   # the number is the value; names are short, long
    v = value_number(prop, [f[2]] + names if prop in ('ccc', 'lccc', 'tccc') else names)
    if v is None:
        missing.setdefault(prop, []).append(names[0])
        continue
    values.setdefault(prop, []).append((v, names))

if 'gc' in values:
    # General_Category's groups are only values of its mask
    values['gc'] = [(v, n) for v, n in values['gc'] if n[0] in GC]


# Properties by code point: a block line gives its values to every code point of the block, and the code point and
# unassigned lines inside it override them (unassigned ranges have values of their own, e.g. lb=ID)
sc_codes = {}
for v, names in values.get('sc', []):
    for n in names: sc_codes[n] = v
defaults = {}
for l in src.split('\n'):
    if l.startswith('defaults;'):
        defaults = dict(a.split('=', 1) for a in l.split(';')[2:] if '=' in a)
RANGE_PROPS = ['GCB', 'WB', 'SB', 'lb', 'jt', 'jg', 'InPC', 'InSC', 'vo']


def value_of(prop, name):
    for v, names in values.get(prop, []):
        if name in names: return v
    raise ValueError('%s=%s' % (prop, name))


N = 0x110000
codes = {p: bytearray([value_of(p, defaults[p])]) * N for p in RANGE_PROPS}
age = [None] * N
scx = [None] * N
block = None
for l in src.split('\n'):
    if not l.startswith(('block;', 'cp;', 'unassigned;')): continue
    f = l.split(';')
    r = f[1].split('..')
    start, end = int(r[0], 16), int(r[-1], 16)
    attrs = dict(a.split('=', 1) for a in f[2:] if '=' in a)
    if f[0] == 'block':
        block = (start, end, attrs)
        merged = attrs
    else:
        inherited = block[2] if block and block[0] <= start <= block[1] else {}
        merged = dict(inherited)
        merged.update(attrs)
    for prop in RANGE_PROPS:
        v = value_of(prop, merged.get(prop, defaults[prop]))
        codes[prop][start:end + 1] = bytes([v]) * (end - start + 1)
    a = merged.get('age') if f[0] != 'unassigned' else None
    if a == 'NA': a = None
    sx = merged.get('scx') if f[0] != 'unassigned' else None
    sxc = ' '.join(str(sc_codes[c]) for c in sx.split() if c in sc_codes) if sx else None
    for cp in range(start, end + 1):
        age[cp] = a
        scx[cp] = sxc or None


def runs(arr):
    out = []
    start = 0
    for cp in range(1, N + 1):
        if cp == N or arr[cp] != arr[start]:
            out.append((start, cp - 1, arr[start]))
            start = cp
    return out


ages = [(a, b, v) for a, b, v in runs(age) if v is not None]
scxr = [(a, b, v) for a, b, v in runs(scx) if v is not None]
age_entries = ';'.join('%x-%x=%s' % (a, b, v) for a, b, v in ages)
scx_entries = ';'.join('%x-%x=%s' % (a, b, v) for a, b, v in scxr)


def base36(n):
    d = '0123456789abcdefghijklmnopqrstuvwxyz'
    out = ''
    while True:
        out = d[n % 36] + out
        n //= 36
        if n == 0: return out


range_entries = ['%d=%s' % (props[p][0], ','.join('%s:%s' % (base36(a), base36(v)) for a, b, v in runs(codes[p])))
                 for p in RANGE_PROPS]


def esc(s):
    return s.replace('\\', '\\\\').replace('"', '\\"')


prop_entries = ';'.join('%d:%s' % (e, ':'.join(names)) for _, (e, names) in sorted(props.items(), key=lambda kv: kv[1][0]))
value_entries = '|'.join('%d=%s' % (props[p][0], ';'.join('%d:%s' % (v, ':'.join(n)) for v, n in sorted(vs)))
                         for p, vs in sorted(values.items(), key=lambda kv: props[kv[0]][0]))


def chunks(s, n=110):
    return '\n'.join('      + "%s"' % esc(s[i:i + n]) for i in range(0, len(s), n))


out = '''// Generated by tools/propaliases.py from ICU's ppucd.txt and the SDK's android.icu constants. Do not edit.
package a2w;

/** The names of Unicode properties and their values, with android.icu's numbers for them. */
public final class PropertyAliases {
  private PropertyAliases() {}
  /** property:short name:long name:other aliases, ';' between properties */
  public static final String PROPERTIES = ""
%s;
  /** property=value:short name:long name:other aliases;... ('|' between properties) */
  public static final String VALUES = ""
%s;
  /** start-end=Unicode version of the code points assigned in the range (hexadecimal ranges; others are unassigned) */
  public static final String AGES = ""
%s;
  /** start-end=Script_Extensions (UScript codes) of the code points whose extensions differ from their script */
  public static final String SCRIPT_EXTENSIONS = ""
%s;
  /** property=start:value,... (base 36; each value holds up to the next start): Grapheme_Cluster_Break, Word_Break,
   * Sentence_Break, Line_Break, Joining_Type, Joining_Group, Indic_Positional_Category, Indic_Syllabic_Category,
   * Vertical_Orientation */
  public static final String[] RANGES = {
%s
  };
}
''' % (chunks(prop_entries), chunks(value_entries), chunks(age_entries), chunks(scx_entries), ',\n'.join('    ""\n' + chunks(e) for e in range_entries))
open(os.path.join(ROOT, 'runtime', 'framework', 'a2w', 'PropertyAliases.java'), 'w').write(out)
print('%d age ranges, %d script extension ranges' % (len(ages), len(scxr)))
print('%d properties, %d with values; unmatched values: %s' % (len(props), len(values),
      {k: (len(v) if len(v) > 3 and k != 'sc' else v) for k, v in missing.items()}))

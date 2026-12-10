#!/usr/bin/env python3
"""Writes runtime/framework/a2w/IcuBundles.java: ICU resource bundles for the runtime's android.icu.impl
.ICUResourceBundleReader, from ICU's resource sources (icu4c/source/data, AOSP's external/icu at the pinned commit
of tools/aosp.py). The runtime carries English (root, en and its English sublocales; others fall back to the default
locale, then root, as ICU does for locales without data) and the supplemental bundles the ported formatters read.

A bundle is one string: a value is a table (\\1 key \\3 value ... \\2), an array (\\4 values \\2), a string
(\\5 text \\6), an alias (\\7 path \\6), an integer (\\16 digits \\6) or an integer vector (\\17 digits,... \\6);
a table's keys are sorted as ICU sorts them (by their ASCII codes).

Usage: tools/icubundles.py
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import aosp, icures

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def load(path):
    src = aosp.fetch('platform/external/icu', 'icu4c/source/data/' + path)
    name, node = icures.parse_typed(src)
    nofallback = '(nofallback)' in src.split('{', 1)[0]
    return node, nofallback


def drop(*keys):
    def f(node):
        return ('T', {k: v for k, v in node[1].items() if k not in keys})
    return f


def keep(*keys):
    def f(node):
        return ('T', {k: v for k, v in node[1].items() if k in keys})
    return f


def locale_filter(node):
    t = dict(drop('personNames', 'characterLabel')(node)[1])
    ne = t.get('NumberElements')
    if ne:
        # the Latin digits' symbols and patterns, and the keys that are not numbering systems
        t['NumberElements'] = ('T', {k: v for k, v in ne[1].items() if k == 'latn' or v[0] != 'T' or k == 'minimalPairs'})
    return ('T', t)


ENGLISH = ['en', 'en_001', 'en_150', 'en_AU', 'en_CA', 'en_GB', 'en_IE', 'en_IN', 'en_NZ', 'en_US', 'en_US_POSIX', 'en_ZA']


def day_periods(node):
    t = node[1]
    sets = {}
    out = {}
    for table in ('locales', 'locales_selection'):
        m = {k: v for k, v in t[table][1].items() if k in ('root', 'en') or k.startswith('en_')}
        for v in m.values(): sets[v[1]] = True
        out[table] = ('T', m)
    out['rules'] = ('T', {k: v for k, v in t['rules'][1].items() if k in sets})
    return ('T', out)


# (source, bundle name: tree/locale, or the supplemental bundle's name in the base tree, filter)
BUNDLES = [('locales/root.txt', 'root', locale_filter)]
BUNDLES += [('locales/%s.txt' % l, l, locale_filter) for l in ENGLISH]
for tree in ('zone', 'rbnf', 'lang', 'region', 'curr', 'unit'):
    BUNDLES += [('%s/root.txt' % tree, tree + '/root', None)] + [('%s/%s.txt' % (tree, l), tree + '/' + l, None) for l in ENGLISH]
BUNDLES += [
    ('misc/metaZones.txt', 'metaZones', None),
    ('misc/supplementalData.txt', 'supplementalData', keep('calendarPreferenceData', 'cldrVersion', 'codeMappings',
                                                           'codeMappingsCurrency', 'measurementData', 'parentLocales',
                                                           'timeData', 'weekData', 'weekOfPreference')),
    ('misc/dayPeriods.txt', 'dayPeriods', day_periods),
    ('misc/pluralRanges.txt', 'pluralRanges', None),
    ('misc/timezoneTypes.txt', 'timezoneTypes', None),
    ('misc/keyTypeData.txt', 'keyTypeData', None),
    ('zone/tzdbNames.txt', 'zone/tzdbNames', None),
    ('misc/units.txt', 'units', None),
    ('misc/currencyNumericCodes.txt', 'currencyNumericCodes', None),
    ('misc/grammaticalFeatures.txt', 'grammaticalFeatures', None),
]


def encode(node, out):
    typ, v = node
    if typ == 'T':
        out.append('\x01')
        for k in sorted(v, key=lambda k: k.encode('utf-8')):
            out.append(k)
            out.append('\x03')
            encode(v[k], out)
        out.append('\x02')
    elif typ == 'A':
        out.append('\x04')
        for x in v: encode(x, out)
        out.append('\x02')
    elif typ == 'S':
        if any(ord(c) < 8 for c in v): raise ValueError('control character in %r' % v)
        out.append('\x05' + v + '\x06')
    elif typ == 'L':
        out.append('\x07' + v + '\x06')
    elif typ == 'I':
        out.append('\x0e%d\x06' % v)
    elif typ == 'V':
        out.append('\x0f' + ','.join(map(str, v)) + '\x06')
    elif typ == 'B':
        out.append('\x05\x06')   # binaries are not carried
    else:
        raise ValueError(typ)


def esc(t):
    out = []
    for c in t:
        o = ord(c)
        if 32 <= o < 127 and c not in '\\"': out.append(c)
        elif c == '\\': out.append('\\\\')
        elif c == '"': out.append('\\"')
        elif o < 0x10000: out.append('\\u%04x' % o)
        else:
            o -= 0x10000
            out.append('\\u%04x\\u%04x' % (0xD800 + (o >> 10), 0xDC00 + (o & 0x3FF)))
    return ''.join(out)


def java_chunks(s, n=4000):
    parts = []
    i = 0
    while i < len(s):
        j = min(len(s), i + n)
        # never split a surrogate pair
        if j < len(s) and 0xD800 <= ord(s[j - 1]) < 0xDC00: j -= 1
        parts.append('"%s"' % esc(s[i:j]))
        i = j
    return parts


cases = []
nofallbacks = []
trees = {}
total = 0
for src, name, flt in BUNDLES:
    try:
        node, nofallback = load(src)
    except Exception as e:
        if src.startswith(('locales/', 'zone/', 'rbnf/', 'lang/', 'region/', 'curr/', 'unit/')):
            continue   # an English sublocale without data in this tree
        raise
    if flt: node = flt(node)
    out = []
    encode(node, out)
    data = ''.join(out)
    total += len(data)
    if nofallback: nofallbacks.append(name)
    tree, loc = name.rsplit('/', 1) if '/' in name else ('', name)
    if src.startswith(('locales/', 'zone/', 'rbnf/', 'lang/', 'region/', 'curr/', 'unit/')) and loc != 'root':
        trees.setdefault(tree, []).append(loc)
    cases.append('      case "%s": return join(%s);' % (name, ',\n          '.join(java_chunks(data))))

# res_index: the installed locales of each tree
for tree, locs in sorted(trees.items()):
    node = ('T', {'InstalledLocales': ('T', {l: ('S', '') for l in locs})})
    out = []
    encode(node, out)
    name = (tree + '/' if tree else '') + 'res_index'
    nofallbacks.append(name)
    cases.append('      case "%s": return join(%s);' % (name, ', '.join(java_chunks(''.join(out)))))

src = '''// Generated by tools/icubundles.py from ICU's resource sources (icu4c/source/data). Do not edit.
package a2w;

/** ICU resource bundles, encoded for android.icu.impl.ICUResourceBundleReader (see tools/icubundles.py). */
public final class IcuBundles {
  private IcuBundles() {}

  /** bundles whose tables do not fall back to their parents' (table(nofallback)) */
  public static final String NO_FALLBACK = "%s";

  private static String join(String... parts) {
    StringBuilder sb = new StringBuilder();
    for (String p : parts) sb.append(p);
    return sb.toString();
  }

  /** the encoded bundle: name is tree/locale (or the locale, in the main tree), or null if it is not carried */
  public static String get(String name) {
    switch (name) {
%s
      default: return null;
    }
  }
}
''' % (','.join(nofallbacks), '\n'.join(cases))
open(os.path.join(ROOT, 'runtime', 'framework', 'a2w', 'IcuBundles.java'), 'w').write(src)
print('%d bundles, %d chars' % (len(cases), total))

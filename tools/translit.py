#!/usr/bin/env python3
"""Writes runtime/framework/a2w/IcuTranslit.java: ICU's transliteration data (icu4c/source/data/translit, AOSP's
external/icu at the pinned commit of tools/aosp.py) for android.icu.text.Transliterator.

The translit tree's bundles (root, with RuleBasedTransliteratorIDs, and the en and el bundles) are encoded as
tools/icubundles.py encodes the main tree's, for android.icu.impl.ICUResourceBundleReader. The rule files the root
bundle names (resource:process(transliterator)) are stripped as genrb strips them (utrans_stripRules: comments,
line breaks and the spaces around them, \\u escapes of characters that are not spaces, controls or punctuation),
then deflated and base64-encoded each on its own; IcuTranslit.rules(file) inflates one when a transliterator first
needs it.

Usage: tools/translit.py
"""
import base64, os, re, sys, unicodedata, zlib
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import aosp, icures

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPO = 'platform/external/icu'
TREE = 'icu4c/source/data/translit/'


def strip_rules(src):
    """genrb's preprocessing of a transliterator rule file (ICU4C's utrans_stripRules)."""
    src = src.lstrip('﻿')
    out = []
    i, n = 0, len(src)
    quoted = False
    while i < n:
        c = src[i]
        i += 1
        if c == "'":
            quoted = not quoted
        elif not quoted:
            if c == '#':
                # skip the comment and the spaces before it
                while out and out[-1] == ' ': out.pop()
                c = None
                while i < n:
                    c = src[i]
                    i += 1
                    if c in '\r\n': break
                else:
                    c = None
                if c is None: break
            elif c == '\\' and i < n:
                c2 = src[i]
                if c2 in '\r\n':
                    i += 1      # a backslash at the end of a line
                    continue
                if c2 == 'u' and i + 5 < n:
                    hexd = src[i + 1:i + 5]
                    if not re.fullmatch(r'[0-9A-Fa-f]{4}', hexd): raise ValueError('bad escape at %d' % i)
                    u = chr(int(hexd, 16))
                    cat = unicodedata.category(u)
                    white = u in '\t\n\x0b\x0c\r \x85‎‏  '
                    if not white and cat not in ('Cc', 'Cf', 'Zl', 'Zp') and not cat.startswith('P'):   # u_iscntrl, u_ispunct
                        i += 5
                        c = u
                elif c2 == "'":
                    quoted = not quoted
        if c in ('\r', '\n'):
            quoted = False
            while i < n and src[i] in '\r\n ': i += 1
            continue
        out.append(c)
    return ''.join(out)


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
        if j < len(s) and 0xD800 <= ord(s[j - 1]) < 0xDC00: j -= 1
        parts.append('"%s"' % esc(s[i:j]))
        i = j
    return parts


def bundle(name):
    src = aosp.fetch(REPO, TREE + name + '.txt')
    _, node = icures.parse_typed(src)
    return node


bundles = {}
root = bundle('root')
files = []
for tid, entry in root[1]['RuleBasedTransliteratorIDs'][1].items():
    for kind, e in entry[1].items():
        if kind in ('file', 'internal'):
            res = e[1]['resource']
            assert res[0] == 'S', (tid, res)
            if res[1] not in files: files.append(res[1])
for loc in ('root', 'el', 'en'):
    out = []
    encode(root if loc == 'root' else bundle(loc), out)
    bundles['translit/' + loc] = ''.join(out)
out = []
encode(('T', {'InstalledLocales': ('T', {'el': ('S', ''), 'en': ('S', '')})}), out)
bundles['translit/res_index'] = ''.join(out)

rules = []
raw = packed = 0
for f in sorted(files):
    text = strip_rules(aosp.fetch(REPO, TREE + f))
    data = zlib.compress(text.encode('utf-8'), 9)
    raw += len(text)
    packed += len(data)
    rules.append('      case "%s": return inflate(%s);' % (esc(f), ', '.join(java_chunks(base64.b64encode(data).decode('ascii')))))

src = '''// Generated by tools/translit.py from ICU's transliteration data (icu4c/source/data/translit). Do not edit.
package a2w;

/**
 * ICU's transliteration data: the translit tree's bundles, encoded for android.icu.impl.ICUResourceBundleReader, and
 * the rules of the files the root bundle names, deflated (see tools/translit.py).
 */
public final class IcuTranslit {
  private IcuTranslit() {}

  private static String join(String... parts) {
    StringBuilder sb = new StringBuilder();
    for (String p : parts) sb.append(p);
    return sb.toString();
  }

  /** the encoded bundle (translit/LOCALE), or null if there is none */
  public static String get(String name) {
    switch (name) {
%s
      default: return null;
    }
  }

  /** the rules of a file the root bundle names, as genrb leaves them; null for an unknown file */
  public static String rules(String file) {
    switch (file) {
%s
      default: return null;
    }
  }

  private static String inflate(String... base64) {
    byte[] data = decode(join(base64));
    java.util.zip.Inflater inf = new java.util.zip.Inflater();
    inf.setInput(data);
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(data.length * 4);
    byte[] buf = new byte[16384];
    try {
      while (!inf.finished()) {
        int n = inf.inflate(buf);
        if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
        out.write(buf, 0, n);
      }
    } catch (java.util.zip.DataFormatException e) {
      throw new IllegalStateException(e);
    } finally {
      inf.end();
    }
    return new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
  }

  private static byte[] decode(String s) {
    int n = s.length(), pad = n > 0 && s.charAt(n - 1) == '=' ? (n > 1 && s.charAt(n - 2) == '=' ? 2 : 1) : 0;
    byte[] out = new byte[n / 4 * 3 - pad];
    int o = 0;
    for (int i = 0; i < n; i += 4) {
      int v = 0;
      for (int j = 0; j < 4; j++) v = v << 6 | value(s.charAt(i + j));
      if (o < out.length) out[o++] = (byte) (v >> 16);
      if (o < out.length) out[o++] = (byte) (v >> 8);
      if (o < out.length) out[o++] = (byte) v;
    }
    return out;
  }

  private static int value(char c) {
    return c >= 'A' && c <= 'Z' ? c - 'A' : c >= 'a' && c <= 'z' ? c - 'a' + 26 : c >= '0' && c <= '9' ? c - '0' + 52
        : c == '+' ? 62 : c == '/' ? 63 : 0;
  }
}
''' % ('\n'.join('      case "%s": return join(%s);' % (k, ',\n          '.join(java_chunks(v))) for k, v in bundles.items()),
       '\n'.join(rules))
open(os.path.join(ROOT, 'runtime', 'framework', 'a2w', 'IcuTranslit.java'), 'w').write(src)
print('%d bundles, %d rule files: %d chars of rules, %d bytes deflated' % (len(bundles), len(rules), raw, packed))

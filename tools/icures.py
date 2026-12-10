"""Reads ICU's resource bundle text format (icu4c/source/data/*/*.txt in AOSP's external/icu): tables become dicts
(keys without their :type suffix), arrays and vectors lists, strings and integers themselves."""
import re

_TOKEN = re.compile(r'\s*(?:(//[^\n]*)|(/\*.*?\*/)|("(?:[^"\\]|\\.)*")|([{},])|([^\s{},"]+))', re.S)


def tokens(src):
    src = src.lstrip('\ufeff')
    pos = 0
    out = []
    while pos < len(src):
        m = _TOKEN.match(src, pos)
        if not m or m.end() == pos:
            if src[pos:].strip() == '': break
            raise ValueError('bad input at %d: %r' % (pos, src[pos:pos + 40]))
        pos = m.end()
        if m.group(1) or m.group(2): continue
        if m.group(3) is not None: out.append(('s', bytes(m.group(3)[1:-1], 'utf-8').decode('unicode_escape') if '\\' in m.group(3) else m.group(3)[1:-1]))
        elif m.group(4): out.append((m.group(4), None))
        elif m.group(5): out.append(('w', m.group(5)))
    return out


def parse(src):
    t = tokens(src)
    i = 0

    def value(i):
        # after '{': a table (key '{' ...), or a list of strings/words
        if t[i][0] in ('w', 's') and i + 1 < len(t) and t[i + 1][0] == '{':
            table = {}
            while t[i][0] != '}':
                key = t[i][1] if t[i][0] == 's' else t[i][1].split(':')[0]
                v, i = value(i + 2)
                table[key] = v
            return table, i + 1
        items = []
        while t[i][0] != '}':
            kind, v = t[i]
            if kind == 's':
                # adjacent strings concatenate
                while t[i + 1][0] == 's':
                    i += 1
                    v += t[i][1]
                items.append(v)
            elif kind == 'w':
                items.append(int(v) if re.fullmatch(r'-?\d+', v) else v)
            elif kind == '{':
                sub, i = value(i + 1)
                items.append(sub)
                continue
            i += 1
        return (items[0] if len(items) == 1 and isinstance(items[0], str) else items), i + 1

    name = t[0][1].split(':')[0]
    v, _ = value(2)
    return name, v


def parse_typed(src):
    """Like parse, keeping ICU's resource types: a node is (type, value) with type 'T' (a table: dict of key to
    node), 'A' (an array: list of nodes), 'S' (a string), 'L' (an alias path), 'I' (an integer), 'V' (an integer
    vector) or 'B' (binary, hex digits)."""
    t = tokens(src)

    def body(i, typ):
        # after '{' of a resource of type typ (None: untyped); returns (node, index after '}')
        if typ is not None and '(' in typ: typ = typ[:typ.index('(')] or None
        if typ in ('int', 'intvector', 'bin', 'alias', 'string', 'import', 'include'):
            words = []
            while t[i][0] != '}':
                if t[i][0] in ('w', 's'): words.append(t[i][1])
                i += 1
            if typ == 'int': return ('I', int(words[0], 0)), i + 1
            if typ == 'intvector': return ('V', [int(w, 0) for w in words]), i + 1
            if typ == 'bin': return ('B', ''.join(words)), i + 1
            if typ == 'alias': return ('L', ''.join(words)), i + 1
            return ('S', ''.join(words)), i + 1
        if typ == 'table' or (typ is None and t[i][0] in ('w', 's') and t[i + 1][0] == '{') or (typ is None and t[i][0] == '}'):
            table = {}
            while t[i][0] != '}':
                kind, word = t[i]
                key, sub = (word, None) if kind == 's' else (word.split(':', 1) + [None])[:2]
                v, i = body(i + 2, sub)
                table[key] = v
            return ('T', table), i + 1
        # an array, or a string
        items, commas = [], 0
        while t[i][0] != '}':
            kind, v = t[i]
            if kind in ('s', 'w'):
                s = v
                while t[i + 1][0] == 's':
                    i += 1
                    s += t[i][1]
                items.append(('S', s))
                i += 1
            elif kind == '{':
                sub, i = body(i + 1, None)
                items.append(sub)
            elif kind == ',':
                commas += 1
                i += 1
            elif kind == 'w' and v.startswith(':'):
                i += 1
            else:
                raise ValueError('unexpected %r' % (t[i],))
        if typ != 'array' and len(items) == 1 and commas == 0 and items[0][0] == 'S':
            return items[0], i + 1
        return ('A', items), i + 1

    kind, word = t[0]
    name, typ = (word, None) if kind == 's' else (word.split(':', 1) + [None])[:2]
    node, _ = body(2, typ)
    return name, node

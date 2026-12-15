#!/usr/bin/env python3
"""Writes AOSP AIDL interfaces as Java for the runtime's in-process binders: the interface (extending IInterface,
its methods throwing RemoteException, its constants) and an abstract Stub whose asInterface gives the local object.
Parcelable declarations (`parcelable X;`) need no Java and are skipped. Run it on .aidl files fetched with
tools/aosp.py (which writes them like Java sources):

  python3 -I tools/aidl.py --header 'platform/packages/modules/Wifi@63706364976a' OUT_DIR FILE.aidl...
"""
import argparse, os, re


def strip_comments(s):
    s = re.sub(r'/\*.*?\*/', ' ', s, flags=re.S)
    return re.sub(r'//[^\n]*', '', s)


def strip_annotations(s):
    return re.sub(r'@\w+(\s*\((?:[^()]|\([^()]*\))*\))?', ' ', s)


def convert(src, origin):
    s = strip_annotations(strip_comments(src))
    pkg = re.search(r'\bpackage\s+([\w.]+)\s*;', s).group(1)
    imports = re.findall(r'\bimport\s+([\w.]+)\s*;', s)
    m = re.search(r'\b(oneway\s+)?interface\s+(\w+)\s*\{(.*)\}', s, re.S)
    if not m:
        return None
    name, body = m.group(2), m.group(3)   # (oneway: the Java interface is the same)
    consts, methods = [], []
    for member in body.split(';'):
        member = ' '.join(member.split())
        if not member:
            continue
        c = re.fullmatch(r'const\s+([\w.<>\[\]]+)\s+(\w+)\s*=\s*(.+)', member)
        if c:
            consts.append('  %s %s = %s;' % (c.group(1), c.group(2), c.group(3)))
            continue
        f = re.fullmatch(r'(oneway\s+)?([\w.<>\[\], ]+?)\s+(\w+)\s*\((.*)\)\s*(?:=\s*\d+)?', member)
        if not f:
            raise ValueError('%s: can\'t read %r' % (name, member))
        params = []
        for p in split_params(f.group(4)):
            p = re.sub(r'^(in|out|inout)\s+', '', p.strip())
            if p:
                params.append(p)
        methods.append('  %s %s(%s) throws RemoteException;' % (f.group(2).replace(' ,', ','), f.group(3), ', '.join(params)))
    # generic arguments are boxed (AndroidFuture<int> is AndroidFuture<Integer>)
    box = {'int': 'Integer', 'long': 'Long', 'boolean': 'Boolean', 'float': 'Float', 'double': 'Double', 'byte': 'Byte',
           'char': 'Character', 'short': 'Short'}
    methods = [re.sub(r'<(\w+)>', lambda m: '<%s>' % box.get(m.group(1), m.group(1)), m) for m in methods]
    # a type the AIDL compiler finds without an import
    if any('ParcelFileDescriptor' in m for m in methods) and not any(i.endswith('.ParcelFileDescriptor') for i in imports):
        imports.append('android.os.ParcelFileDescriptor')
    lines = ['// Ported from AOSP %s (Apache License 2.0): the AIDL interface as Java, for in-process binders' % origin,
             '// (Stub.asInterface returns the local object); written by tools/aidl.py.',
             'package %s;' % pkg, '']
    base = ['android.os.IBinder', 'android.os.RemoteException', 'java.util.List', 'java.util.Map']
    for i in sorted(set(imports) | set(base)):
        lines.append('import %s;' % i)
    lines += ['', '/** @hide */', 'public interface %s extends android.os.IInterface {' % name]
    lines += consts
    lines += methods
    lines += ['',
              '  /** (in process) the service side: asInterface gives the local object */',
              '  abstract class Stub extends android.os.Binder implements %s {' % name,
              '    public static final String DESCRIPTOR = "%s.%s";' % (pkg, name),
              '    public Stub() { attachInterface(this, DESCRIPTOR); }',
              '    public static %s asInterface(IBinder obj) {' % name,
              '      if (obj == null) return null;',
              '      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);',
              '      return i instanceof %s ? (%s) i : null;' % (name, name),
              '    }',
              '    @Override public IBinder asBinder() { return this; }',
              '  }', '}', '']
    return pkg, name, '\n'.join(lines)


def split_params(s):
    out, depth, cur = [], 0, ''
    for ch in s:
        if ch == '<': depth += 1
        elif ch == '>': depth -= 1
        if ch == ',' and depth == 0:
            out.append(cur); cur = ''
        else:
            cur += ch
    out.append(cur)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--header', required=True, help='repo@commit for the header')
    ap.add_argument('out')
    ap.add_argument('files', nargs='+')
    a = ap.parse_args()
    n = 0
    for f in a.files:
        src = open(f, encoding='utf-8').read()
        rel = re.search(r'(?:Ported from AOSP \S+ )(\S+)', src)
        origin = '%s %s' % (a.header, rel.group(1) if rel else os.path.basename(f))
        r = convert(src, origin)
        if r is None:
            continue
        pkg, name, java = r
        d = os.path.join(a.out, *pkg.split('.'))
        os.makedirs(d, exist_ok=True)
        with open(os.path.join(d, name + '.java'), 'w', encoding='utf-8') as o:
            o.write(java)
        n += 1
    print('%d interfaces' % n)


if __name__ == '__main__':
    main()

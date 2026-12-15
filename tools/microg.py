#!/usr/bin/env python3
"""Ports sources from microG GmsCore (Apache License 2.0) into runtime/framework.

  tools/microg.py SRC-PATH... [--to runtime/framework] [--rename OLD.PACKAGE=NEW.PACKAGE]...
  tools/microg.py --show SRC-PATH        (prints a file at the pin, e.g. an AIDL file to follow)

The repository is cloned at the pinned tag (shallow, cached in .cache/microg) and its commit checked; then each file:
  - is renamed into the packages --rename gives (the runtime keeps microG's GmsCore side under a2w.gms, since an app
    bundles its own copies of Google's client classes, whose names must stay the app's);
  - gets a header naming the source (tag, commit, path).
The result usually needs hand edits; those are made in runtime/framework and listed in the file's header.
"""
import argparse, os, re, subprocess, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPO = 'https://github.com/microg/GmsCore'
TAG = 'v0.3.18.252432'
COMMIT = 'f686900c68aa84d1605b52304f6615f3593c6f50'
CACHE = os.path.join(ROOT, '.cache', 'microg', 'GmsCore')


def checkout():
    """the pinned tree (a shallow clone of the tag, its commit verified)"""
    if not os.path.isdir(os.path.join(CACHE, '.git')):
        os.makedirs(os.path.dirname(CACHE), exist_ok=True)
        subprocess.run(['git', '-c', 'gc.auto=0', 'clone', '-q', '--depth', '1', '--branch', TAG, REPO, CACHE], check=True)
    head = subprocess.run(['git', '-C', CACHE, 'rev-parse', 'HEAD'], check=True, capture_output=True, text=True).stdout.strip()
    if head != COMMIT:
        raise SystemExit('%s is at %s, not the pinned %s (%s): remove it to clone again' % (CACHE, head, COMMIT, TAG))
    return CACHE


def show(path):
    return subprocess.run(['git', '-C', checkout(), 'show', COMMIT + ':' + path], check=True, capture_output=True).stdout.decode('utf-8')


def port(path, to, renames):
    src = show(path)
    for old, new in renames:
        src = re.sub(r'\b' + re.escape(old) + r'\b', new, src)
    m = re.search(r'^package ([\w.]+);', src, re.M)
    if not m: raise SystemExit(path + ': no package')
    name = os.path.splitext(os.path.basename(path))[0] + '.java'
    dest = os.path.join(to, *m.group(1).split('.'), name)
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    head = '// Ported from microG GmsCore %s (%s) %s (Apache License 2.0)' % (TAG, COMMIT[:12], path)
    if renames: head += '; packages renamed: ' + ', '.join('%s -> %s' % r for r in renames)
    with open(dest, 'w') as f: f.write(head + '.\n' + src)
    return dest


def main():
    p = argparse.ArgumentParser(description='port microG GmsCore sources into the framework')
    p.add_argument('paths', nargs='+')
    p.add_argument('--to', default=os.path.join(ROOT, 'runtime', 'framework'))
    p.add_argument('--rename', action='append', default=[], help='OLD.PACKAGE=NEW.PACKAGE')
    p.add_argument('--show', action='store_true', help='print the files instead')
    a = p.parse_args()
    if a.show:
        for path in a.paths: sys.stdout.write(show(path))
        return
    renames = [tuple(r.split('=', 1)) for r in a.rename]
    for path in a.paths: print(port(path, a.to, renames))


if __name__ == '__main__':
    main()

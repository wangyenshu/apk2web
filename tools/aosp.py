#!/usr/bin/env python3
"""Ports Java sources from AOSP (Apache License 2.0; external/icu: the Unicode license) into runtime/framework.

  tools/aosp.py SRC-PATH... [--repo platform/frameworks/base] [--to runtime/framework]

Each file is fetched at the pinned commit of its repository (cached in .cache/aosp), then:
  - annotations from android.annotation, android.compat.annotation, dalvik.annotation, com.android.internal.annotations
    and androidx.annotation are removed (with their imports): they have no effect on behaviour;
  - a header names the source (repository, commit, path).
The result usually needs hand edits (native methods, hidden dependencies); those are made in runtime/framework and
listed in the file's header.
"""
import argparse, base64, os, re, time, urllib.error, urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PINS = {   # repository -> commit
    'platform/frameworks/base': 'cc8bb19595c661f5cf42f330457000e643c67d1b',   # android15-release, 2024-09-30
    'platform/external/icu': 'cf305aeb6df416fa81cfc98bd73d913ee781175d',      # android15-release, 2024-06-15 (ICU 74)
    'platform/frameworks/av': '1863cb0ea5a9e1340f11a435618ff863e017da29',    # android15-release, 2024-07-25
    'platform/system/media': '0287f16fc74c607c04a9570ee3ae914e1285cd2c',     # android15-release, 2024-06-15
    'platform/packages/providers/MediaProvider': '1dd3a03eae6dbf5c979e946c0ebae9b7196c23d0',   # android15-release, 2024-09-20
    'platform/packages/providers/DownloadProvider': '898a97c966275417e11f3d6bba476fce300ec669',   # android15-release, 2024-07-12
    'platform/libcore': 'a996d969fdd17c6707b84544e5d1c35e0c25b5cb',   # android15-release, 2024-07-09 (luni only: Apache License 2.0)
    'platform/frameworks/libs/modules-utils': '810bd8c57bb39c232cad66e5aa007839dd4e55e3',   # android15-release, 2024-06-06
    'platform/frameworks/native': '9224694e64b2464dcdc03fe42740d06c08b27a88',   # android15-release, 2024-09-20
    # mainline modules (Apache License 2.0), at their android15-release heads
    'platform/packages/modules/AppSearch': '5776d8d321cc3525886ff4b507eb7b448b865951',   # 2024-06-15
    'platform/packages/modules/Wifi': '63706364976a853d17fade3ca0340f56f3e0503d',   # 2024-09-20
    'platform/packages/modules/IPsec': '46aaa93155c50ceac2840703cbf42201e20394d7',   # 2024-06-11
    'platform/packages/modules/HealthFitness': '37f52da6d15b630868ff4338652a9f9e225e2bc6',   # 2024-08-06
    'platform/packages/modules/Connectivity': '355670c19612b43b73d496fee4b4fc7d4c13bf01',   # 2024-08-06
    'platform/packages/modules/OnDevicePersonalization': '3195f6b6babad2ab7c63bc7b28f9876c58e245ef',   # 2024-06-15
    'platform/packages/modules/AdServices': '563c714668050f1f628f74ac14e8655dbd391cbe',   # 2024-08-06
    'platform/packages/modules/Uwb': '01ad2a49e395348e7bcbe7f932860702fbaaff6b',   # 2024-08-28
    'platform/packages/modules/Bluetooth': '888558ec2d589a8193886140d9dd17b19b54b5b6',   # 2024-10-08
    'platform/packages/modules/Permission': 'd7374497d3ac1a1257af7df777e7fdf5a4a46501',   # 2024-08-09
    # libphonenumber 8.13.39 as AOSP repackages it (com.android.i18n.phonenumbers; Apache License 2.0)
    'platform/frameworks/opt/net/voip': '92e8eaa7ff670e584a61efbc7cac81360d7e1a80',   # android15-release, 2023-10-07
    'platform/external/apache-http': '1e5fcc92ec9a335c8e6bae67630278988e5f0662',   # android15-release, 2024-04-30 (Apache License 2.0)
    'platform/external/libphonenumber': '5096f223825860ab38a488496efd6fb37a15c388',   # android15-release, 2024-06-15
    'platform/ndk': '99de7583356a3ae1af2686e0659b646bdacb88c7',   # ndk-r27-release, 2025-06-25 (native_app_glue)
}
LICENSES = {'platform/external/icu': 'Unicode license (ICU)'}
STRIP_PACKAGES = ('android.annotation.', 'android.compat.annotation.', 'dalvik.annotation.', 'com.android.internal.annotations.',
                  'androidx.annotation.', 'android.ravenwood.annotation.')
STRIP_ALWAYS = {'UnsupportedAppUsage', 'FlaggedApi', 'SystemApi', 'TestApi', 'NonNull', 'Nullable', 'IntDef', 'LongDef',
                'StringDef', 'IntRange', 'FloatRange', 'Size', 'ColorInt', 'ColorLong', 'HalfFloat', 'AnyThread', 'Px',
                'SuppressAutoDoc', 'CallSuper', 'MainThread', 'WorkerThread', 'UiThread', 'BinderThread', 'RequiresPermission',
                'SuppressLint', 'VisibleForTesting', 'GuardedBy', 'CriticalNative', 'FastNative', 'DrawableRes', 'StringRes',
                'IdRes', 'LayoutRes', 'AttrRes', 'StyleRes', 'ColorRes', 'DimenRes', 'AnimRes', 'AnimatorRes', 'XmlRes', 'RawRes',
                'MenuRes', 'BoolRes', 'IntegerRes', 'ArrayRes', 'PluralsRes', 'FractionRes', 'AnyRes', 'StyleableRes', 'Dimension',
                'CurrentTimeMillisLong', 'ElapsedRealtimeLong', 'DurationMillisLong', 'BytesLong', 'CheckResult',
                'Keep', 'NonUiContext', 'UiContext', 'DisplayContext', 'SdkConstant', 'Widget', 'RequiresFeature', 'SystemService',
                'ChangeId', 'EnabledAfter', 'EnabledSince', 'Disabled', 'Overridable', 'CallbackExecutor', 'MinSdkVersion',
                'Hide', 'KeepForWeakReference', 'PermissionManuallyEnforced', 'RequiresNoPermission',
                'EnforcePermission', 'SuppressWarnings_', 'RavenwoodKeepWholeClass', 'RavenwoodKeep', 'IgnoreUnderRavenwood',
                'RemotableViewMethod', 'InspectableProperty', 'ViewDebug.ExportedProperty', 'ExportedProperty', 'ViewDebug.CapturedViewProperty',
                'CapturedViewProperty', 'ViewDebug.IntToString', 'ViewDebug.FlagToString', 'Column'}


def fetch(repo, path):
    commit = PINS[repo]
    cache = os.path.join(ROOT, '.cache', 'aosp', repo.replace('/', '_'), commit, path)
    if not os.path.exists(cache):
        url = 'https://android.googlesource.com/%s/+/%s/%s?format=TEXT' % (repo, commit, path)
        for attempt in range(6):
            try:
                data = base64.b64decode(urllib.request.urlopen(url).read())
                break
            except urllib.error.HTTPError as e:
                # googlesource answers 429/503 when it is busy: wait and ask again
                if e.code not in (429, 500, 502, 503) or attempt == 5: raise
                time.sleep(5 * (attempt + 1))
        os.makedirs(os.path.dirname(cache), exist_ok=True)
        open(cache, 'wb').write(data)
    return open(cache, encoding='utf-8').read()


def strip_annotations(src):
    names = set(STRIP_ALWAYS)
    out = []
    for line in src.split('\n'):
        m = re.match(r'\s*import\s+(static\s+)?([\w.]+)\s*;', line)
        if m and m.group(2).startswith(STRIP_PACKAGES):
            names.add(m.group(2).rsplit('.', 1)[1])
            continue
        out.append(line)
    src = '\n'.join(out)
    # imports of types used only as annotations (an @IntDef nested in a class, say)
    kept = []
    for line in src.split('\n'):
        m = re.match(r'\s*import\s+([\w.]+)\.(\w+)\s*;', line)
        if m:
            n = m.group(2)
            uses = [u.start() for u in re.finditer(r'(?<![\w.])' + n + r'\b', src)]
            body = [u for u in uses if src[u - 1:u] == '@' or not src[src.rfind('\n', 0, u) + 1:u].lstrip().startswith('import')]
            if body and all(src[u - 1:u] == '@' for u in body):
                names.add(n)
                continue
        kept.append(line)
    src = '\n'.join(kept)
    res, i = [], 0
    pat = re.compile(r'@(?:[\w.]+\.)?(\w+)')
    while True:
        m = pat.search(src, i)
        if not m:
            res.append(src[i:]); break
        # inside comments/javadoc: keep
        line_start = src.rfind('\n', 0, m.start()) + 1
        prefix = src[line_start:m.start()].lstrip()
        qual = src[m.start() + 1:m.end()]
        if (m.group(1) not in names and not (qual + '.').startswith(STRIP_PACKAGES)) or prefix.startswith(('*', '//')) or src[m.start() - 1:m.start()] == '{':
            res.append(src[i:m.end()]); i = m.end(); continue
        res.append(src[i:m.start()])
        j = m.end()
        k = j
        while k < len(src) and src[k] in ' \t': k += 1
        if k < len(src) and src[k] == '(':
            depth, k2 = 0, k
            while k2 < len(src):
                ch = src[k2]
                if ch == '"':
                    k2 += 1
                    while src[k2] != '"': k2 += 2 if src[k2] == '\\' else 1
                elif ch == '(': depth += 1
                elif ch == ')':
                    depth -= 1
                    if depth == 0: break
                k2 += 1
            j = k2 + 1
        while j < len(src) and src[j] in ' \t': j += 1
        i = j
    return ''.join(res)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('paths', nargs='+')
    ap.add_argument('--repo', default='platform/frameworks/base')
    ap.add_argument('--to', default=os.path.join(ROOT, 'runtime', 'framework'))
    ap.add_argument('--strip-prefix', default=None, help='source path prefix before the package (default: up to /java/)')
    a = ap.parse_args()
    for p in a.paths:
        src = strip_annotations(fetch(a.repo, p))
        rel = p.split('/java/', 1)[1] if a.strip_prefix is None and '/java/' in p else p[len(a.strip_prefix or ''):]
        dst = os.path.join(a.to, rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        header = '// Ported from AOSP %s@%s %s (%s); annotations removed.\n' % (a.repo, PINS[a.repo][:12], p,
                                                                                 LICENSES.get(a.repo, 'Apache License 2.0'))
        open(dst, 'w', encoding='utf-8').write(header + src)
        print(dst)


if __name__ == '__main__':
    main()

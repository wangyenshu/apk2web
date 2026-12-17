// Host side of apk2web: everything the TeaVM-compiled Android framework (HW.* in @JSBody scripts) and the ARM
// emulator running the app's native libraries need from the browser. The app is described by config.json.
import createEmu from './emu.js';
import { load as loadTeaVM } from './wasm-gc-module-runtime.js';
import { createGLES } from './gles.js';

let W = 800, H = 480;            // the device screen in pixels (config.screen)
let PKG = 'app', APK_PATH = '/data/app/app.apk', LABEL = 'The app';
let CONFIG = {};
const HW = (globalThis.HW = {});
HW.config = { versionName: '', versionCode: 0, debug: false };
const LOG_LEVELS = ['', '', 'V', 'D', 'I', 'W', 'E', 'A'];
HW.verbose = /[?&]log/.test(location.search);

const SYNC_LOG = /[?&]synclog/.test(location.search);   // debugging: each line also POSTed at once (seen while a native call runs)
HW.log = (l, s) => {
  if (SYNC_LOG && l >= 4) { try { const x = new XMLHttpRequest(); x.open('POST', '__log', false); x.send(String(s)); } catch {} }
  if (FAKE_FRAME.test(s)) { symbolized(s).then((t) => HW.log(l, t)); return; }
  if (l >= 6) console.error(s);
  else if (l >= 5) console.warn(s);
  else if (HW.verbose || l >= 4) console.log(LOG_LEVELS[l] + ' ' + s);
};
// Java stack frames: TeaVM gives code offsets in app.wasm; symbols.txt (from the build) names the method at each
const FAKE_FRAME = /at java\.lang\.Throwable\$FakeClass\.fakeMethod\(Throwable\.java:(\d+)\)/;
let symbolTable = null;
function symbolized(text) {
  symbolTable ??= fetch('symbols.txt').then((r) => (r.ok ? r.text() : '')).catch(() => '').then((t) => {
    const starts = [], names = [];
    let at = 0;
    for (const line of t.split('\n')) {
      const tab = line.indexOf('\t');
      if (tab < 0) continue;
      at += parseInt(line.slice(0, tab), 36);   // offsets are delta-coded
      starts.push(at); names.push(line.slice(tab + 1));
    }
    return { starts, names };
  });
  return symbolTable.then(({ starts, names }) => text.replace(new RegExp(FAKE_FRAME.source, 'g'), (all, off) => {
    let lo = 0, hi = starts.length - 1, k = -1;
    while (lo <= hi) { const mid = (lo + hi) >> 1; if (starts[mid] <= +off) { k = mid; lo = mid + 1; } else hi = mid - 1; }
    if (k < 0) return all;
    const n = names[k], c = n.indexOf('::');
    return 'at ' + (c < 0 ? n : n.slice(0, c) + '.' + n.slice(c + 2)) + '(app.wasm:' + off + ')';
  }));
}
HW.fatal = (s) => { console.error('FATAL ' + s); showMessage(LABEL + ' stopped: ' + String(s).split('\n')[0]); };
HW.exitApp = () => { HW.exited = true; showMessage(LABEL + ' has closed. Click to start it again.', () => location.reload()); };
HW.openUrl = (u) => { try { window.open(u, '_blank', 'noopener'); } catch (e) { console.warn(e); } };
// ACTION_SEND with nothing in the app to take it: the browser's share sheet, else the clipboard
HW.share = (text, title) => {
  if (navigator.share) navigator.share({ text, title: title || undefined }).catch(() => {});
  else if (navigator.clipboard) navigator.clipboard.writeText(text).catch(() => {});
};
HW.deviceId = () => {
  let id = null;
  const key = 'apk2web.deviceId.' + PKG;
  try { id = localStorage.getItem(key); } catch {}
  if (!id) {
    const b = new Uint8Array(8); crypto.getRandomValues(b);
    id = Array.from(b, (x) => x.toString(16).padStart(2, '0')).join('');
    try { localStorage.setItem(key, id); } catch {}
  }
  return id;
};

/** per-app settings the platform keeps for an app (its locales, its night mode): in localStorage, read before the app starts */
HW.appSetting = (k) => { try { return localStorage.getItem('apk2web.' + k + '.' + PKG) || ''; } catch { return ''; } };
HW.setAppSetting = (k, v) => {
  try { if (v) localStorage.setItem('apk2web.' + k + '.' + PKG, v); else localStorage.removeItem('apk2web.' + k + '.' + PKG); } catch {}
};
/** the browser's languages (LocaleManager.getSystemLocales) */
HW.systemLocales = () => (navigator.languages && navigator.languages.length ? navigator.languages : [navigator.language || 'en-US']).join(',');
/** LocaleManager.setApplicationLocales: the app's resource locale and Java locale for its locales (empty: the browser's) */
HW.setAppLocales = (tags) => {
  HW.setAppSetting('appLocales', tags);
  const loc = pickLocale(CONFIG.locales || [], tags);
  HW.locale = loc.res;
  HW.config.locale = loc.java;
  return loc.java;
};
/** the browser's contrast preference as UiModeManager's contrast: -1 (less) to 1 (more), 0 standard */
HW.contrast = () => {
  try { return matchMedia('(prefers-contrast: more)').matches ? 1 : matchMedia('(prefers-contrast: less)').matches ? -1 : 0; } catch { return 0; }
};
HW.onContrast = (cb) => {
  try { for (const q of ['(prefers-contrast: more)', '(prefers-contrast: less)']) matchMedia(q).addEventListener('change', () => cb(HW.contrast())); } catch {}
};

let overlay;
function showMessage(text, onClick) {
  if (!overlay) {
    overlay = document.createElement('div');
    overlay.style.cssText = 'position:fixed;inset:0;display:flex;align-items:center;justify-content:center;color:#ccc;' +
      'font:16px sans-serif;background:rgba(0,0,0,.85);z-index:10;text-align:center;padding:2em;white-space:pre-wrap';
    document.body.appendChild(overlay);
  }
  overlay.textContent = text;
  overlay.onclick = onClick || null;
  overlay.style.cursor = onClick ? 'pointer' : 'default';
}

// ------------------------------------------------------------------ screen
const stage = document.getElementById('stage');
const glCanvas = document.getElementById('gl');
const uiCanvas = document.getElementById('ui');
const ui = uiCanvas.getContext('2d');
let cssScale = 1, backing = 1;
ui.__base = [1, 0, 0, 1, 0, 0];

function layout() {
  const vw = window.innerWidth, vh = window.innerHeight;
  cssScale = Math.min(vw / W, vh / H);
  const cw = Math.floor(W * cssScale), ch = Math.floor(H * cssScale);
  stage.style.width = cw + 'px'; stage.style.height = ch + 'px';
  stage.style.left = Math.floor((vw - cw) / 2) + 'px'; stage.style.top = Math.floor((vh - ch) / 2) + 'px';
  const dpr = window.devicePixelRatio || 1;
  backing = Math.max(1, Math.min(4, (cw * dpr) / W));
  const bw = Math.round(W * backing), bh = Math.round(H * backing);
  if (uiCanvas.width !== bw || uiCanvas.height !== bh) { uiCanvas.width = bw; uiCanvas.height = bh; }
  ui.__base = [bw / W, 0, 0, bh / H, 0, 0];
  ui.setTransform(...ui.__base);
  placeGL();
  for (const f of overlaysToPlace) f();
  if (HW.java) HW.java.onResize();
}
const overlaysToPlace = new Set();
window.addEventListener('resize', layout);

HW.screen = () => ui;
HW.clearScreen = () => {
  ui.setTransform(1, 0, 0, 1, 0, 0);
  ui.clearRect(0, 0, uiCanvas.width, uiCanvas.height);
  ui.setTransform(...ui.__base);
};
let glShown = false;
HW.showGL = (on) => { if (on !== glShown) { glShown = on; glCanvas.style.visibility = on ? 'visible' : 'hidden'; } };
let glRect = [0, 0, W, H];
function placeGL() {
  const [x, y, w, h] = glRect;
  Object.assign(glCanvas.style, { left: x * cssScale + 'px', top: y * cssScale + 'px', width: w * cssScale + 'px', height: h * cssScale + 'px' });
}
HW.gl = {
  /** the GL canvas over a surface's place on the screen; its buffers bw x bh (the place's size unless a native
   *  window set its buffers' size) */
  place(x, y, w, h, bw, bh) {
    glRect = [x, y, w, h];
    bw = bw || w; bh = bh || h;
    if (glCanvas.width !== bw || glCanvas.height !== bh) { glCanvas.width = bw; glCanvas.height = bh; }
    placeGL();
  },
};
let frameRequested = false;
HW.requestFrame = () => {
  if (frameRequested) return;
  frameRequested = true;
  const run = () => { frameRequested = false; HW.java.onFrame(); HW.tickNative(); };
  // hidden pages get no animation frames; keep layout (and the work waiting on it) going slowly
  if (document.hidden) setTimeout(run, 100); else requestAnimationFrame(run);
};

// ------------------------------------------------------------------ APK (zip) access
let apk;          // Uint8Array of the whole APK
const apkEntries = new Map();
function parseZip(u8, prefix = '') {
  const dv = new DataView(u8.buffer, u8.byteOffset, u8.byteLength);
  let eocd = -1;
  for (let i = u8.length - 22; i >= Math.max(0, u8.length - 65557); i--) if (dv.getUint32(i, true) === 0x06054b50) { eocd = i; break; }
  if (eocd < 0) throw new Error('zip: no end of central directory');
  const count = dv.getUint16(eocd + 10, true);
  let p = dv.getUint32(eocd + 16, true);
  const dec = new TextDecoder();
  for (let i = 0; i < count; i++) {
    if (dv.getUint32(p, true) !== 0x02014b50) throw new Error('zip: bad central directory');
    const method = dv.getUint16(p + 10, true), csize = dv.getUint32(p + 20, true), usize = dv.getUint32(p + 24, true);
    const nlen = dv.getUint16(p + 28, true), xlen = dv.getUint16(p + 30, true), clen = dv.getUint16(p + 32, true);
    const lho = dv.getUint32(p + 42, true);
    const name = dec.decode(u8.subarray(p + 46, p + 46 + nlen));
    apkEntries.set(prefix + name, { method, csize, usize, lho, data: -1, src: u8 });
    p += 46 + nlen + xlen + clen;
  }
}
function entryData(e) {
  if (e.data < 0) {
    const dv = new DataView(e.src.buffer, e.src.byteOffset);
    e.data = e.lho + 30 + dv.getUint16(e.lho + 26, true) + dv.getUint16(e.lho + 28, true);
  }
  return e.data;
}
HW.apk = {
  entry: (n) => apkEntries.get(n) || null,
  /** where an entry's data starts in the APK file (-1: no such entry in the APK itself) */
  offset(n) { const e = apkEntries.get(n); return e && e.src === apk ? entryData(e) : -1; },
  raw(n) {
    const e = apkEntries.get(n);
    if (!e) return null;
    const o = entryData(e);
    return new Int8Array(e.src.buffer, e.src.byteOffset + o, e.csize);
  },
  /** names directly under a directory prefix ("assets/x/"), files and subdirectories, newline-separated */
  list(prefix) {
    const out = new Set();
    for (const n of apkEntries.keys()) {
      if (!n.startsWith(prefix) || n.length === prefix.length) continue;
      const rest = n.slice(prefix.length), k = rest.indexOf('/');
      out.add(k < 0 ? rest : rest.slice(0, k));
    }
    return [...out].join('\n');
  },
  async bytes(n) {
    const e = apkEntries.get(n);
    if (!e) return null;
    const raw = new Uint8Array(e.src.buffer, e.src.byteOffset + entryData(e), e.csize);
    if (e.method === 0) return raw;
    const ds = new Blob([raw]).stream().pipeThrough(new DecompressionStream('deflate-raw'));
    return new Uint8Array(await new Response(ds).arrayBuffer());
  },
};

// ------------------------------------------------------------------ resources
HW.resStr = (id) => {
  const loc = HW.locale && HW.res.locales[HW.locale];
  if (loc && loc.strings && id in loc.strings) return loc.strings[id];
  const v = HW.res.strings[id];
  return v == null ? null : v;
};
HW.resArr = (id) => {
  const loc = HW.locale && HW.res.locales[HW.locale];
  const v = loc && loc.arrays && id in loc.arrays ? loc.arrays[id] : HW.res.arrays[id];
  return v == null ? null : v;
};
HW.resPlural = (id) => {
  const loc = HW.locale && HW.res.locales[HW.locale];
  const v = loc && loc.plurals && id in loc.plurals ? loc.plurals[id] : HW.res.plurals && HW.res.plurals[id];
  return v == null ? null : v;
};
let resIds;
HW.resId = (t, n) => {
  if (!resIds) {
    resIds = new Map();
    for (const [id, [ty, nm]] of Object.entries(HW.res.names)) resIds.set(ty + '/' + nm, id | 0);
  }
  return resIds.get(t + '/' + n) || 0;
};

// ------------------------------------------------------------------ intents: manifest intent filters (IntentFilter.match)
function componentsOf(kind) {
  return kind === 'activities' ? HW.res.activities || [] : (HW.res.components && HW.res.components[kind]) || [];
}
const mimeMatch = (want, have) => {
  if (!want || !have) return false;
  const [wt, ws] = want.split('/'), [ht, hs] = have.split('/');
  return (ht === '*' || wt === '*' || ht === wt) && (hs === '*' || ws === '*' || hs === ws);
};
function filterMatches(f, action, cats, scheme, host, type) {
  if (action ? !f.a.includes(action) : !f.a.length) return false;
  for (const c of cats) if (c && c !== 'android.intent.category.DEFAULT' && !f.c.includes(c)) return false;
  if (type) {
    if (!f.t.some((t) => mimeMatch(type, t))) return false;
    if (scheme && f.s.length && !f.s.includes(scheme)) return false;
    if (scheme && !f.s.length && scheme !== 'content' && scheme !== 'file') return false;
    return true;
  }
  if (f.t.length) return false;
  if (scheme) return f.s.includes(scheme) && (!f.h.length || f.h.includes(host) || f.h.includes('*'));
  return !f.s.length;
}
// "<class>\u0001..." of the components whose filters accept the intent (no explicit component)
HW.resolveIntent = (kind, action, cats, scheme, host, type) => {
  const cs = cats ? cats.split('\u0001') : [];
  return componentsOf(kind).filter((c) => c.enabled !== false && (c.filters || []).some((f) => filterMatches(f, action, cs, scheme, host, type)))
    .map((c) => c.name).join('\u0001');
};
// the web hosts of the activities' link filters (VIEW, BROWSABLE, http or https): "host\u0002verify" joined by \u0001
HW.webHosts = () => {
  const out = new Map();
  for (const c of componentsOf('activities')) for (const f of (c.filters || [])) {
    if (!f.a.includes('android.intent.action.VIEW') || !f.c.includes('android.intent.category.BROWSABLE')) continue;
    if (!f.s.some((s) => s === 'http' || s === 'https')) continue;
    for (const h of f.h) out.set(h, (out.get(h) || false) || !!f.v);
  }
  return [...out].map(([h, v]) => h + '\u0002' + (v ? '1' : '0')).join('\u0001');
};
// a component's class by its manifest name (activity-alias names map to their target)
HW.componentClass = (kind, name) => {
  for (const c of componentsOf(kind)) if (c.name === name || (c.aliases && c.aliases.includes(name))) return c.name;
  return null;
};

// ------------------------------------------------------------------ user verification (a2w.AuthService)
// The browser's user-verifying platform authenticator (Touch ID, Windows Hello, a phone's screen lock) through WebAuthn:
// BiometricPrompt's sensor and the device's screen lock. The first verification makes a credential of the page's own
// (its ID kept in localStorage); later ones assert it. Either way the user must be verified (the UV flag).
HW.uvpa = false;
async function uvProbe() {
  try {
    const host = location.hostname;
    if (!window.isSecureContext || !window.PublicKeyCredential || !navigator.credentials) return;
    if (/^[0-9.]+$/.test(host) || host.includes(':') || host.startsWith('[')) return;   // an address can't be a relying party
    const t = new Promise((res) => setTimeout(() => res(false), 3000));
    HW.uvpa = !!(await Promise.race([PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable(), t]));
  } catch { HW.uvpa = false; }
}
const uvRuns = new Map();
const b64url = (b) => btoa(String.fromCharCode(...b)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const unb64url = (s) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));
// verifies the user: cb(0) verified, cb(1) not allowed (cancelled, timed out, not verified), cb(2) aborted, cb(3) failed
HW.uvVerify = (id, rpName, cb) => {
  const key = 'apk2web.uvCredential.' + PKG;
  const ac = new AbortController();
  uvRuns.set(id, ac);
  let stored = null;
  try { stored = localStorage.getItem(key); } catch {}
  const challenge = crypto.getRandomValues(new Uint8Array(32));
  const publicKey = stored
    ? { challenge, allowCredentials: [{ type: 'public-key', id: unb64url(stored), transports: ['internal'] }], userVerification: 'required', timeout: 120000 }
    : { challenge, rp: { name: rpName || PKG }, user: { id: crypto.getRandomValues(new Uint8Array(16)), name: rpName || PKG, displayName: rpName || PKG },
        pubKeyCredParams: [{ type: 'public-key', alg: -7 }, { type: 'public-key', alg: -257 }],
        authenticatorSelection: { authenticatorAttachment: 'platform', userVerification: 'required', residentKey: 'discouraged' },
        attestation: 'none', timeout: 120000 };
  const done = (code) => { if (uvRuns.get(id) !== ac) return; uvRuns.delete(id); cb(code); };
  (stored ? navigator.credentials.get({ publicKey, signal: ac.signal }) : navigator.credentials.create({ publicKey, signal: ac.signal })).then((cred) => {
    if (!cred) return done(1);
    const r = cred.response;
    const ad = new Uint8Array(stored ? r.authenticatorData : r.getAuthenticatorData());
    const cd = JSON.parse(new TextDecoder().decode(r.clientDataJSON));
    const ok = ad.length > 32 && (ad[32] & 5) === 5 && cd.challenge === b64url(challenge) && cd.type === (stored ? 'webauthn.get' : 'webauthn.create');
    if (ok && !stored) { try { localStorage.setItem(key, b64url(new Uint8Array(cred.rawId))); } catch {} }
    done(ok ? 0 : 1);
  }, (e) => {
    const n = e && e.name;
    if (n !== 'AbortError' && n !== 'NotAllowedError') HW.log(5, 'W/AuthService: verification: ' + e);
    done(n === 'AbortError' ? 2 : n === 'NotAllowedError' ? 1 : 3);
  });
};
HW.uvAbort = (id) => { const ac = uvRuns.get(id); if (ac) ac.abort(); };

// ------------------------------------------------------------------ credentials (a2w.CredentialService)
// The browser as Credential Manager's system provider: passkeys (WebAuthn, with androidx.credentials' JSON both ways) and
// its password manager where it has one (PasswordCredential).
HW.credPasskeys = () => !!(window.isSecureContext && window.PublicKeyCredential && navigator.credentials);
HW.credPasswords = () => typeof PasswordCredential !== 'undefined' && !!navigator.credentials;
HW.credPreventSilent = () => { try { navigator.credentials.preventSilentAccess().catch(() => {}); } catch {} };
const credRuns = new Map();
const pkCreation = (j) => {
  if (PublicKeyCredential.parseCreationOptionsFromJSON) return PublicKeyCredential.parseCreationOptionsFromJSON(j);
  const o = { ...j, challenge: unb64url(j.challenge), user: { ...j.user, id: unb64url(j.user.id) } };
  if (j.excludeCredentials) o.excludeCredentials = j.excludeCredentials.map((c) => ({ ...c, id: unb64url(c.id) }));
  return o;
};
const pkRequest = (j) => {
  if (PublicKeyCredential.parseRequestOptionsFromJSON) return PublicKeyCredential.parseRequestOptionsFromJSON(j);
  const o = { ...j, challenge: unb64url(j.challenge) };
  if (j.allowCredentials) o.allowCredentials = j.allowCredentials.map((c) => ({ ...c, id: unb64url(c.id) }));
  return o;
};
const pkJSON = (c) => {
  if (c.toJSON) return c.toJSON();
  const r = c.response, e = (b) => b64url(new Uint8Array(b));
  const resp = { clientDataJSON: e(r.clientDataJSON) };
  if (r.attestationObject) {
    resp.attestationObject = e(r.attestationObject);
    resp.transports = r.getTransports ? r.getTransports() : [];
    if (r.getAuthenticatorData) resp.authenticatorData = e(r.getAuthenticatorData());
    if (r.getPublicKey && r.getPublicKey()) resp.publicKey = e(r.getPublicKey());
    if (r.getPublicKeyAlgorithm) resp.publicKeyAlgorithm = r.getPublicKeyAlgorithm();
  } else {
    resp.authenticatorData = e(r.authenticatorData);
    resp.signature = e(r.signature);
    if (r.userHandle) resp.userHandle = e(r.userHandle);
  }
  const out = { id: c.id, rawId: e(c.rawId), type: c.type, response: resp, clientExtensionResults: c.getClientExtensionResults ? c.getClientExtensionResults() : {} };
  if (c.authenticatorAttachment) out.authenticatorAttachment = c.authenticatorAttachment;
  return out;
};
// cb(code, result): 0 done (the response's JSON, or "id\npassword"), 1 not allowed, 2 aborted, 3 invalid state,
// 4 security, 5 failed (result: the message), 6 none
const credRun = (id, start, cb) => {
  const ac = new AbortController();
  credRuns.set(id, ac);
  const done = (code, r) => { if (credRuns.get(id) !== ac) return; credRuns.delete(id); cb(code, r == null ? '' : String(r)); };
  let p;
  try { p = start(ac.signal); } catch (e) { p = Promise.reject(e); }
  p.then((r) => (r == null ? done(6, '') : done(0, r)), (e) => {
    const n = e && e.name;
    done(n === 'NotAllowedError' ? 1 : n === 'AbortError' ? 2 : n === 'InvalidStateError' ? 3 : n === 'SecurityError' ? 4 : 5, (e && e.message) || String(e));
  });
};
HW.credGet = (id, kind, json, cb) => credRun(id, (signal) => (kind === 'publicKey'
  ? navigator.credentials.get({ publicKey: pkRequest(JSON.parse(json)), signal }).then((c) => (c ? JSON.stringify(pkJSON(c)) : null))
  : navigator.credentials.get({ password: true, mediation: 'optional', signal }).then((c) => (c && c.type === 'password' ? c.id + '\n' + c.password : null))), cb);
HW.credCreate = (id, kind, arg, cb) => credRun(id, (signal) => {
  if (kind === 'publicKey') return navigator.credentials.create({ publicKey: pkCreation(JSON.parse(arg)), signal }).then((c) => (c ? JSON.stringify(pkJSON(c)) : null));
  const nl = arg.indexOf('\n');
  return navigator.credentials.store(new PasswordCredential({ id: arg.slice(0, nl), password: arg.slice(nl + 1) })).then(() => 'stored');
}, cb);
HW.credAbort = (id) => { const ac = credRuns.get(id); if (ac) ac.abort(); };
// ------------------------------------------------------------------ Web MIDI: the ports as MidiManager devices
// (a2w.WebMidi groups them); messages from inputs go to Java with their time, sends go out at theirs (0: now)
let midiAccess = null;
HW.midiOpen = (onPorts, onMessage) => {
  const list = () => {
    const out = [];
    const add = (p) => out.push({ id: p.id, type: p.type, name: p.name || '', manufacturer: p.manufacturer || '',
      version: p.version || '', state: p.state });
    midiAccess.inputs.forEach((p) => {
      add(p);
      p.onmidimessage = (e) => onMessage(p.id, new Int8Array(e.data.buffer, e.data.byteOffset, e.data.byteLength), e.timeStamp);
    });
    midiAccess.outputs.forEach(add);
    onPorts(JSON.stringify(out));
  };
  navigator.requestMIDIAccess({ sysex: false }).then((access) => {
    midiAccess = access;
    access.onstatechange = list;
    list();
  }, (e) => console.log('apk2web: Web MIDI unavailable: ' + e));
};
// android.media.FaceDetector: the Shape Detection API's FaceDetector over an ARGB bitmap's pixels
HW.detectFaces = async (px, w, h, max) => {
  const rgba = new Uint8ClampedArray(w * h * 4);
  for (let i = 0; i < w * h; i++) {
    const c = px[i];
    rgba[4 * i] = (c >> 16) & 255; rgba[4 * i + 1] = (c >> 8) & 255; rgba[4 * i + 2] = c & 255; rgba[4 * i + 3] = 255;
  }
  const image = await createImageBitmap(new ImageData(rgba, w, h));
  if (typeof globalThis.FaceDetector !== 'function') return '[]';   // (browsers without the Shape Detection API)
  const faces = await new globalThis.FaceDetector({ maxDetectedFaces: max, fastMode: false }).detect(image);
  return JSON.stringify(faces.map((f) => {
    const eyes = (f.landmarks || []).filter((l) => l.type === 'eye').map((l) => {
      const pts = l.locations || [];
      const sx = pts.reduce((a, p) => a + p.x, 0), sy = pts.reduce((a, p) => a + p.y, 0);
      return pts.length ? [sx / pts.length, sy / pts.length] : null;
    }).filter((e) => e);
    const b = f.boundingBox;
    return { x: b.x, y: b.y, w: b.width, h: b.height, eyes: eyes.length >= 2 ? [...eyes[0], ...eyes[1]] : null };
  }));
};
HW.midiSend = (port, data, timeMs) => {
  const out = midiAccess && midiAccess.outputs.get(port);
  if (!out) return;
  try { out.send(new Uint8Array(data.buffer, data.byteOffset, data.byteLength), timeMs || undefined); }
  catch (e) { console.log('apk2web: MIDI send: ' + e); }
};

// ------------------------------------------------------------------ files: the emulator's MEMFS, persisted in IndexedDB
let FS;   // Emscripten FS of the emulator; Java (a2w.Vfs) and the native libraries share it
const PERSIST = ['/data/data/', '/sdcard/', '/data/system_ce/'];   // the app's files, storage, and the system's data of the user (AppSearch)
const persisted = (p) => PERSIST.some((r) => p.startsWith(r)) && !p.startsWith('/sdcard/Android/obb/');   // (expansion files come with the page)
let db;
function idb(mode) { return db.transaction('files', mode).objectStore('files'); }
async function openDB() {
  db = await new Promise((res, rej) => {
    const r = indexedDB.open('apk2web:' + PKG, 1);
    r.onupgradeneeded = () => r.result.createObjectStore('files');
    r.onsuccess = () => res(r.result);
    r.onerror = () => rej(r.error);
  });
  const all = await new Promise((res, rej) => {
    const out = [];
    const c = idb('readonly').openCursor();
    c.onsuccess = () => { const cur = c.result; if (!cur) return res(out); out.push([cur.key, cur.value]); cur.continue(); };
    c.onerror = () => rej(c.error);
  });
  return all;
}
const known = new Map();   // persisted path -> mtime written to IndexedDB (-1 for directories)
function restoreFiles(all) {
  all.sort((a, b) => a[0].length - b[0].length);
  for (const [p, v] of all) {
    try {
      if (v.dir) { FS.mkdirTree(p); known.set(p, -1); }
      else {
        FS.mkdirTree(p.slice(0, p.lastIndexOf('/')) || '/');
        FS.writeFile(p, v.data);
        if (v.mtime) FS.utime(p, v.mtime, v.mtime);
        known.set(p, FS.stat(p).mtime.getTime());
      }
    } catch (e) { console.warn('restore ' + p, e); }
  }
}
function walk(dir, out) {
  let names;
  try { names = FS.readdir(dir); } catch { return; }
  for (const n of names) {
    if (n === '.' || n === '..') continue;
    const p = dir + '/' + n;
    let st;
    try { st = FS.stat(p); } catch { continue; }
    if (FS.isDir(st.mode)) { out.set(p, -1); walk(p, out); } else out.set(p, st.mtime.getTime());
  }
}
let flushing = false;
async function flushFiles() {
  if (!db || flushing) return;
  flushing = true;
  try {
    const now = new Map();
    for (const r of PERSIST) walk(r.slice(0, -1), now);
    const store = idb('readwrite');
    for (const [p, m] of now) {
      if (known.get(p) === m) continue;
      if (m === -1) store.put({ dir: true }, p);
      else store.put({ data: FS.readFile(p), mtime: m }, p);
      known.set(p, m);
    }
    for (const p of [...known.keys()]) if (!now.has(p)) { store.delete(p); known.delete(p); }
    await new Promise((res) => { store.transaction.oncomplete = res; store.transaction.onerror = res; });
  } catch (e) { console.warn('save failed', e); }
  flushing = false;
}
let flushTimer = 0;
function scheduleFlush() { if (!flushTimer) flushTimer = setTimeout(() => { flushTimer = 0; flushFiles(); }, 400); }
setInterval(flushFiles, 5000);
window.addEventListener('pagehide', flushFiles);

const norm = (p) => { p = String(p).replace(/\/+/g, '/'); return p.length > 1 && p.endsWith('/') ? p.slice(0, -1) : p; };
function stat(p) { try { return FS.stat(norm(p)); } catch { return null; } }
HW.fs = {
  isFile: (p) => { const s = stat(p); return !!s && FS.isFile(s.mode); },
  isDir: (p) => { const s = stat(p); return !!s && FS.isDir(s.mode); },
  size: (p) => { const s = stat(p); return s && FS.isFile(s.mode) ? s.size : 0; },
  mtime: (p) => { const s = stat(p); return s ? s.mtime.getTime() : 0; },
  utime: (p, ms) => { try { FS.utime(norm(p), ms, ms); if (persisted(p)) scheduleFlush(); return true; } catch { return false; } },
  rm: (p) => { try { FS.unlink(norm(p)); if (persisted(p)) scheduleFlush(); } catch {} },
  rmdir: (p) => { try { FS.rmdir(norm(p)); if (persisted(p)) scheduleFlush(); } catch {} },
  mkdir: (p) => { try { FS.mkdir(norm(p)); if (persisted(p)) scheduleFlush(); } catch {} },
  list: (p) => { try { return FS.readdir(norm(p)).filter((n) => n !== '.' && n !== '..').join('\n'); } catch { return ''; } },
  read: (p) => { try { const d = FS.readFile(norm(p)); return new Int8Array(d.buffer, d.byteOffset, d.byteLength); } catch { return null; } },
  write(p, d, append) {
    p = norm(p);
    const bytes = d ? new Uint8Array(d.buffer, d.byteOffset, d.byteLength) : new Uint8Array(0);
    try {
      if (append && HW.fs.isFile(p)) {
        const s = FS.open(p, 'a'); FS.write(s, bytes, 0, bytes.length); FS.close(s);
      } else FS.writeFile(p, bytes);
    } catch (e) { console.warn('write ' + p, e); }
    if (persisted(p)) scheduleFlush();
  },
  prefs(name) {
    const d = HW.fs.read('/data/data/' + PKG + '/shared_prefs/' + name + '.json');
    return d ? new TextDecoder().decode(d) : null;
  },
  setPrefs(name, json) {
    FS.mkdirTree('/data/data/' + PKG + '/shared_prefs');
    const b = new TextEncoder().encode(json);
    HW.fs.write('/data/data/' + PKG + '/shared_prefs/' + name + '.json', new Int8Array(b.buffer), false);
  },
};

// ------------------------------------------------------------------ SQLite (sql.js), database files on the shared FS
// Java (android.database.sqlite) runs statements here; a database's file is rewritten from sqlite's image after
// changes, once no transaction is open, so it persists with the app's other files.
let SQL = null;
const sqlDbs = new Map();   // handle -> { db, path, dirty, tx }
const sqlStmts = new Map();   // statement id -> { d, st, sql, started, row, cols }
let sqlNext = 1, sqlTimer = 0;
function sqlFlush() {
  sqlTimer = 0;
  for (const d of sqlDbs.values()) {
    if (!d.dirty || d.tx > 0 || !d.path) continue;
    try {
      const bytes = d.db.export();
      FS.mkdirTree(d.path.slice(0, d.path.lastIndexOf('/')) || '/');
      FS.writeFile(d.path, bytes);
      d.dirty = false;
      if (persisted(d.path)) scheduleFlush();
    } catch (e) { console.warn('sqlite save ' + d.path, e); }
  }
}
const sqlChanged = (d) => { d.dirty = true; if (!sqlTimer) sqlTimer = setTimeout(sqlFlush, 250); };
window.addEventListener('pagehide', sqlFlush, { capture: true });
document.addEventListener('visibilitychange', () => { if (document.hidden) sqlFlush(); });
HW.sql = {
  available: () => !!SQL,
  // a database file (null/'' path: in memory); returns a handle, or a negative SQLite error code
  open(path, create) {
    if (!SQL) return -1;
    let bytes = null;
    if (path) {
      try { bytes = FS.readFile(norm(path)); } catch { if (!create) return -14; }   // SQLITE_CANTOPEN
    }
    try {
      const db = new SQL.Database(bytes && bytes.length ? bytes : undefined);
      const h = sqlNext++;
      sqlDbs.set(h, { db, path: path ? norm(path) : null, dirty: !bytes && !!path, tx: 0 });
      if (!bytes && path) sqlFlush();
      return h;
    } catch (e) { console.warn('sqlite open ' + path, e); return -26; }   // SQLITE_NOTADB
  },
  close(h) { const d = sqlDbs.get(h); if (!d) return; d.tx = 0; sqlFlush(); try { d.db.close(); } catch {} sqlDbs.delete(h); },
  setTx(h, depth) { const d = sqlDbs.get(h); if (d) { d.tx = depth; if (!depth && d.dirty) sqlChanged(d); } },
  // runs one statement; args: array of null/number/bigint/string/Uint8Array. Returns
  // { cols, rows, changes, lastId } or { error, code }
  run(h, sql, args, wantRows) {
    const d = sqlDbs.get(h);
    if (!d) return { error: 'database not open', code: 21 };
    let st = null;
    try {
      st = d.db.prepare(sql);
      if (args && args.length) st.bind(args);
      const rows = [];
      let cols = null;
      while (st.step()) { if (wantRows) rows.push(st.get(null, { useBigInt: true })); else break; }
      if (wantRows || st.getColumnNames().length) cols = st.getColumnNames();
      st.free(); st = null;
      const ro = /^\s*(select|pragma\s+\w+\s*$|explain|with\s[\s\S]*\bselect\b(?![\s\S]*\b(insert|update|delete)\b))/i.test(sql);
      const changes = ro ? 0 : d.db.getRowsModified();
      if (!ro) sqlChanged(d);
      let lastId = 0;
      if (!ro && /^\s*(insert|replace)/i.test(sql)) {
        const r = d.db.exec('SELECT last_insert_rowid()');
        lastId = r.length ? Number(r[0].values[0][0]) : 0;
      }
      return { cols: cols || [], rows, changes, lastId };
    } catch (e) {
      if (st) try { st.free(); } catch {}
      const msg = String(e && e.message || e);
      return { error: msg, code: sqlCode(msg) };
    }
  },
  // a prepared statement stepped by the app (SQLiteRawStatement): { id } or { error, code }
  prepare(h, sql) {
    const d = sqlDbs.get(h);
    if (!d) return { error: 'database not open', code: 21 };
    try {
      const st = d.db.prepare(sql);
      const id = sqlNext++;
      sqlStmts.set(id, { d, st, sql, started: false, row: null, cols: st.getColumnNames() });
      return { id };
    } catch (e) {
      const msg = String(e && e.message || e);
      return { error: msg, code: sqlCode(msg) };
    }
  },
  // the next row: { code: 100 } with a row, { code: 101 } when done, or { error, code }; args bind on the first step
  stmtStep(id, args) {
    const s = sqlStmts.get(id);
    if (!s) return { error: 'statement finalized', code: 21 };
    try {
      if (!s.started) { s.st.bind(args || []); s.started = true; }
      if (s.st.step()) { s.row = s.st.get(null, { useBigInt: true }); return { code: 100 }; }
      s.row = null;
      if (!/^\s*(select|explain)/i.test(s.sql)) sqlChanged(s.d);
      return { code: 101 };
    } catch (e) {
      s.row = null;
      const msg = String(e && e.message || e);
      return { error: msg, code: sqlCode(msg) };
    }
  },
  stmtReset(id) { const s = sqlStmts.get(id); if (s) { try { s.st.reset(); } catch {} s.started = false; s.row = null; } },
  stmtFree(id) { const s = sqlStmts.get(id); if (s) { try { s.st.free(); } catch {} sqlStmts.delete(id); } },
  stmtCols(id) { const s = sqlStmts.get(id); return s ? s.cols : []; },
  // the current row as a one-row result for the cell accessors below (null without a row)
  stmtRow(id) { const s = sqlStmts.get(id); return s && s.row ? { rows: [s.row] } : null; },
  // sqlite3_changes, sqlite3_last_insert_rowid and sqlite3_total_changes (as decimal strings)
  counter(h, what) {
    const d = sqlDbs.get(h);
    if (!d) return '0';
    if (what === 0) return String(d.db.getRowsModified());
    const r = d.db.exec(what === 1 ? 'SELECT last_insert_rowid()' : 'SELECT total_changes()');
    return r.length ? String(r[0].values[0][0]) : '0';
  },
  // a function SQL can call: a scalar one gets its first argument as text; an aggregate reduces its values
  func(h, name, aggregate, cb) {
    const d = sqlDbs.get(h);
    if (!d) return;
    // (sql.js gives integers and floats alike as numbers: an integral one reads as an integer, as SQLite's text of it)
    const text = (v) => v == null ? null : v instanceof Uint8Array ? new TextDecoder().decode(v) : String(v);
    if (!aggregate) {
      d.db.create_function(name, function (a) { return cb(text(a), null); });   // one argument, as AOSP registers it
    } else {
      d.db.create_aggregate(name, {
        init: () => ({ first: true, acc: null }),
        step: (state, v) => {
          const t = text(v);
          if (state.first) { state.first = false; state.acc = t; } else state.acc = cb(state.acc, t);
          return state;
        },
        finalize: (state) => state.acc,
      });
    }
  },
  // cell access for Java: type 0 null, 1 integer, 2 float, 3 text, 4 blob
  type(r, i, j) { const v = r.rows[i][j]; return v == null ? 0 : typeof v === 'bigint' ? 1 : typeof v === 'number' ? 2 : typeof v === 'string' ? 3 : 4; },
  long(r, i, j) { const v = r.rows[i][j]; return v == null ? '0' : typeof v === 'bigint' ? v.toString() : typeof v === 'number' ? String(Math.trunc(v)) : typeof v === 'string' ? v : '0'; },
  num(r, i, j) { const v = r.rows[i][j]; return v == null ? 0 : typeof v === 'bigint' ? Number(v) : typeof v === 'number' ? v : typeof v === 'string' ? (parseFloat(v) || 0) : 0; },
  text(r, i, j) {
    const v = r.rows[i][j];
    if (v == null) return null;
    if (v instanceof Uint8Array) return new TextDecoder().decode(v);
    if (typeof v === 'number') return Number.isInteger(v) ? v.toFixed(1) : String(v);
    return String(v);
  },
  blob(r, i, j) {
    const v = r.rows[i][j];
    if (v == null) return null;
    if (v instanceof Uint8Array) return new Int8Array(v.buffer, v.byteOffset, v.byteLength);
    const b = new TextEncoder().encode(String(v));
    return new Int8Array(b.buffer);
  },
};
// SQLite result codes from sql.js error messages (the message is sqlite3_errmsg)
function sqlCode(m) {
  if (/constraint|UNIQUE|NOT NULL|FOREIGN KEY|CHECK/i.test(m)) return 19;
  if (/no such table|no such column|syntax error|incomplete input|already exists|has no column/i.test(m)) return 1;
  if (/database is locked/i.test(m)) return 5;
  if (/not a database|malformed/i.test(m)) return 26;
  if (/readonly/i.test(m)) return 8;
  if (/out of memory/i.test(m)) return 7;
  if (/interrupt/i.test(m)) return 9;
  if (/misuse|bad parameter|column index out of range/i.test(m)) return 21;
  return 1;
}
async function loadSqlite() {
  await new Promise((res, rej) => {
    const s = document.createElement('script');
    s.src = 'sql-wasm-browser.js'; s.onload = res; s.onerror = () => rej(new Error('sql-wasm-browser.js'));
    document.head.appendChild(s);
  });
  SQL = await globalThis.initSqlJs({ locateFile: (f) => f });
}

// ------------------------------------------------------------------ images
HW.decodeImage = async (d, sample) => {
  const blob = new Blob([d]);
  let img = await createImageBitmap(blob, { premultiplyAlpha: 'premultiply', colorSpaceConversion: 'none' });
  if (sample > 1) {
    const w = Math.max(1, Math.floor(img.width / sample)), h = Math.max(1, Math.floor(img.height / sample));
    const s = await createImageBitmap(img, { resizeWidth: w, resizeHeight: h, resizeQuality: 'medium' });
    img.close();
    img = s;
  }
  return img;
};
const newCanvas = (w, h) => {
  const c = typeof OffscreenCanvas !== 'undefined' ? new OffscreenCanvas(w, h) : Object.assign(document.createElement('canvas'), { width: w, height: h });
  return c;
};
function ctxOf(c) {
  if (!c.__ctx) { c.__ctx = c.getContext('2d', { willReadFrequently: false }); c.__ctx.__base = null; }
  return c.__ctx;
}
// MediaMetadataRetriever's frames: a video element per retriever, seeked and drawn into a canvas
HW.media = {
  views: new Map(), next: 1,
  async open(d, mime) {
    const v = document.createElement('video');
    v.muted = true; v.preload = 'auto'; v.playsInline = true;
    const url = URL.createObjectURL(new Blob([d], { type: mime || '' }));
    v.src = url;
    const ok = await new Promise((res) => {
      const t = setTimeout(() => res(false), 15000);
      v.addEventListener('loadeddata', () => { clearTimeout(t); res(true); }, { once: true });
      v.addEventListener('error', () => { clearTimeout(t); res(false); }, { once: true });
    });
    if (!ok || !v.videoWidth) { URL.revokeObjectURL(url); v.removeAttribute('src'); return 0; }
    const id = HW.media.next++;
    HW.media.views.set(id, { v, url });
    return id;
  },
  async frame(id, sec, w, h) {
    const e = HW.media.views.get(id); if (!e) return null;
    const v = e.v;
    const target = Math.max(0, Math.min(sec, isFinite(v.duration) ? v.duration : sec));
    if (Math.abs(v.currentTime - target) > 1e-6 || v.readyState < 2) {
      await new Promise((res) => {
        const t = setTimeout(res, 5000);
        v.addEventListener('seeked', () => { clearTimeout(t); res(); }, { once: true });
        v.currentTime = target;
      });
    }
    const c = newCanvas(w > 0 ? w : v.videoWidth, h > 0 ? h : v.videoHeight);
    try { ctxOf(c).drawImage(v, 0, 0, c.width, c.height); } catch { return null; }
    return c;
  },
  size(id) { const e = HW.media.views.get(id); return e ? [e.v.videoWidth | 0, e.v.videoHeight | 0] : [0, 0]; },
  close(id) {
    const e = HW.media.views.get(id); if (!e) return;
    HW.media.views.delete(id);
    e.v.removeAttribute('src'); e.v.load(); URL.revokeObjectURL(e.url);
  },
};
// The cameras (getUserMedia video): the devices as enumerated (ids and labels come once the user allowed a camera; until
// then each camera is a placeholder opened by its kind), an open camera a playing <video> whose frames are grabbed into
// a canvas for the Java side to draw into its surfaces.
HW.camera = {
  devices: [], open: new Map(), next: 1, enumerated: false,
  async enumerate() {
    if (!navigator.mediaDevices || !navigator.mediaDevices.enumerateDevices) { HW.camera.enumerated = true; return; }
    try {
      const all = await navigator.mediaDevices.enumerateDevices();
      HW.camera.devices = all.filter((d) => d.kind === 'videoinput').map((d) => {
        let facing = '', w = 0, h = 0, torch = false, zoom = null;
        try {
          const c = d.getCapabilities ? d.getCapabilities() : {};
          facing = (c.facingMode && c.facingMode[0]) || '';
          w = (c.width && c.width.max) | 0; h = (c.height && c.height.max) | 0;
          torch = !!c.torch; zoom = c.zoom ? [c.zoom.min, c.zoom.max] : null;
        } catch {}
        return { id: d.deviceId || '', label: d.label || '', facing, w, h, torch, zoom };
      });
    } catch { HW.camera.devices = []; }
    HW.camera.enumerated = true;
  },
  list() { return JSON.stringify(HW.camera.devices); },
  async start(index, w, h, fps) {
    if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) return '';
    const dev = HW.camera.devices[index];
    const video = { width: { ideal: w }, height: { ideal: h }, frameRate: { ideal: fps } };
    if (dev && dev.id) video.deviceId = { exact: dev.id };
    let stream;
    try { stream = await navigator.mediaDevices.getUserMedia({ video }); } catch (e) { HW.log(5, 'camera: ' + e); return ''; }
    const v = document.createElement('video');
    v.muted = true; v.playsInline = true; v.autoplay = true;
    v.srcObject = stream;
    try { await v.play(); } catch {}
    if (!v.videoWidth) await new Promise((res) => { const t = setTimeout(res, 3000); v.addEventListener('loadeddata', () => { clearTimeout(t); res(); }, { once: true }); });
    const track = stream.getVideoTracks()[0];
    const e = { v, stream, track, frames: 0, waiters: [], canvas: null, grabbed: -1 };
    const tick = () => { e.frames++; const w = e.waiters; e.waiters = []; for (const f of w) f(); if (e.v.requestVideoFrameCallback && !e.closed) e.v.requestVideoFrameCallback(tick); };
    if (v.requestVideoFrameCallback) v.requestVideoFrameCallback(tick);
    else e.timer = setInterval(tick, 33);
    const id = HW.camera.next++;
    HW.camera.open.set(id, e);
    // the enumeration's ids and labels are there now
    HW.camera.enumerate();
    const st = track.getSettings ? track.getSettings() : {};
    let caps = {};
    try { caps = track.getCapabilities ? track.getCapabilities() : {}; } catch {}
    return JSON.stringify({ id, width: v.videoWidth | 0, height: v.videoHeight | 0, fps: st.frameRate || fps, facing: st.facingMode || '',
      torch: !!caps.torch, zoom: caps.zoom ? [caps.zoom.min, caps.zoom.max] : null, label: track.label || '' });
  },
  /** resolves at the camera's next frame (or after 200 ms) */
  frame(id, cb) {
    const e = HW.camera.open.get(id);
    if (!e) { cb(0); return; }
    let done = false;
    const fire = () => { if (!done) { done = true; cb(1); } };
    e.waiters.push(fire);
    setTimeout(fire, 200);
  },
  /** the latest frame drawn into the camera's canvas (its size: the video's) */
  grab(id) {
    const e = HW.camera.open.get(id); if (!e) return null;
    const v = e.v, w = v.videoWidth | 0, h = v.videoHeight | 0;
    if (!w || !h) return null;
    if (!e.canvas || e.canvas.width !== w || e.canvas.height !== h) e.canvas = newCanvas(w, h);
    try { ctxOf(e.canvas).drawImage(v, 0, 0, w, h); } catch { return null; }
    return e.canvas;
  },
  size(id) { const e = HW.camera.open.get(id); return e ? [e.v.videoWidth | 0, e.v.videoHeight | 0] : [0, 0]; },
  torch(id, on) { const e = HW.camera.open.get(id); if (e) e.track.applyConstraints({ advanced: [{ torch: !!on }] }).catch(() => {}); },
  zoom(id, z) { const e = HW.camera.open.get(id); if (e) e.track.applyConstraints({ advanced: [{ zoom: z }] }).catch(() => {}); },
  stop(id) {
    const e = HW.camera.open.get(id); if (!e) return;
    HW.camera.open.delete(id);
    e.closed = true;
    if (e.timer) clearInterval(e.timer);
    for (const t of e.stream.getTracks()) t.stop();
    e.v.srcObject = null;
    for (const f of e.waiters) f();
  },
};
if (navigator.mediaDevices) {
  HW.camera.enumerate();
  if (navigator.mediaDevices.addEventListener) navigator.mediaDevices.addEventListener('devicechange', () => HW.camera.enumerate());
}
// MediaCodec's codecs that the browser runs (WebCodecs): one decoder or encoder per codec, its outputs queued for the
// Java side to take (frames turned into I420/NV12 bytes or kept for a surface, audio as interleaved PCM)
HW.codec = {
  m: new Map(), next: 1,
  async probe(q) {
    const out = [];
    for (const item of q.split(';')) {
      if (!item) continue;
      const enc = item[0] === 'E', video = item[1] === 'V', codec = item.slice(2);
      let ok = false;
      try {
        if (video && !enc && typeof VideoDecoder !== 'undefined') ok = (await VideoDecoder.isConfigSupported({ codec, codedWidth: 320, codedHeight: 240 })).supported;
        else if (video && enc && typeof VideoEncoder !== 'undefined') ok = (await VideoEncoder.isConfigSupported({ codec, width: 320, height: 240, bitrate: 1e6, framerate: 30 })).supported;
        else if (!video && !enc && typeof AudioDecoder !== 'undefined') {
          const cfg = { codec, sampleRate: codec === 'opus' ? 48000 : 44100, numberOfChannels: 2 };
          if (codec === 'vorbis') cfg.description = HW.codec.vorbisProbe();
          ok = (await AudioDecoder.isConfigSupported(cfg)).supported;
        } else if (!video && enc && typeof AudioEncoder !== 'undefined') ok = (await AudioEncoder.isConfigSupported({ codec, sampleRate: 48000, numberOfChannels: 2, bitrate: 128000 })).supported;
      } catch (e) { ok = false; }
      if (ok) out.push(item + ';');
    }
    return out.join('');
  },
  // a Vorbis description (identification, comment and setup headers, Xiph-laced) for asking about Vorbis
  vorbisProbe() {
    const id = new Uint8Array(30); id.set([1, 0x76, 0x6f, 0x72, 0x62, 0x69, 0x73], 0); id[11] = 2; id.set([0x44, 0xac], 12); id[28] = 0xb8; id[29] = 1;
    const cm = new Uint8Array([3, 0x76, 0x6f, 0x72, 0x62, 0x69, 0x73, 0, 0, 0, 0, 0, 0, 0, 0, 1]);
    const st = new Uint8Array([5, 0x76, 0x6f, 0x72, 0x62, 0x69, 0x73, 0, 1]);
    const d = new Uint8Array(3 + id.length + cm.length + st.length);
    d.set([2, id.length, cm.length], 0); d.set(id, 3); d.set(cm, 3 + id.length); d.set(st, 3 + id.length + cm.length);
    return d;
  },
  create(kind, cfgJson, desc) {
    const cfg = JSON.parse(cfgJson);
    if (desc) cfg.description = new Uint8Array(desc.buffer, desc.byteOffset, desc.byteLength);
    const e = { kind, cfg, out: [], waiters: [], inWaiters: [], error: null, pend: 0, nv12: !!cfg.a2wNv12, surface: !!cfg.a2wSurface, pcmFloat: !!cfg.a2wFloat, gen: 0 };
    delete cfg.a2wNv12; delete cfg.a2wSurface; delete cfg.a2wFloat;
    const push = (o) => { e.out.push(o); const w = e.waiters; e.waiters = []; w.forEach((f) => f()); };
    const fail = (err) => { e.error = String(err && err.message || err); push({ t: 'error', msg: e.error }); };
    const wake = () => { const w = e.inWaiters; e.inWaiters = []; w.forEach((f) => f()); };
    e.push = push;
    try {
      if (kind === 'vd') {
        e.c = new VideoDecoder({ output: (f) => HW.codec.videoOut(e, f, push), error: fail });
      } else if (kind === 've') {
        e.c = new VideoEncoder({ output: (ch, md) => HW.codec.chunkOut(e, ch, md, push), error: fail });
      } else if (kind === 'ad') {
        e.c = new AudioDecoder({ output: (a) => HW.codec.audioOut(e, a, push), error: fail });
      } else {
        e.c = new AudioEncoder({ output: (ch, md) => HW.codec.chunkOut(e, ch, md, push), error: fail });
      }
      e.c.addEventListener && e.c.addEventListener('dequeue', wake);
      e.c.configure(cfg);
    } catch (err) { return -1; }
    e.wake = wake;
    const id = HW.codec.next++;
    HW.codec.m.set(id, e);
    return id;
  },
  // a decoded frame: kept for a surface, else its pixels as I420 (or NV12) bytes of the visible rectangle
  videoOut(e, f, push) {
    const gen = e.gen;
    const vr = f.visibleRect || { x: 0, y: 0, width: f.codedWidth, height: f.codedHeight };
    const w = vr.width, h = vr.height, ts = f.timestamp;
    if (e.surface) { push({ t: 'frame', ts, w, h, frame: f, gen }); return; }
    e.pend++;
    HW.codec.yuv(f, vr, e.nv12).then((data) => {
      e.pend--; f.close();
      if (gen === e.gen) push({ t: 'data', ts, w, h, data, key: 1, gen }); else if (e.pend === 0) e.wake();
    }, (err) => { e.pend--; f.close(); push({ t: 'error', msg: String(err) }); });
  },
  async yuv(f, vr, nv12) {
    const w = vr.width, h = vr.height, cw = (w + 1) >> 1, ch = (h + 1) >> 1;
    const out = new Int8Array(w * h + 2 * cw * ch);
    const layoutI420 = [{ offset: 0, stride: w }, { offset: w * h, stride: cw }, { offset: w * h + cw * ch, stride: cw }];
    let done = false;
    if (f.format === 'I420') {
      try { await f.copyTo(out, { rect: vr, layout: layoutI420 }); done = true; } catch (e) { done = false; }
    }
    if (!done) {
      try { await f.copyTo(out, { rect: vr, layout: layoutI420, format: 'I420' }); done = true; } catch (e) { done = false; }
    }
    if (!done && f.format === 'NV12') {
      const tmp = new Uint8Array(w * h + 2 * cw * ch);
      await f.copyTo(tmp, { rect: vr, layout: [{ offset: 0, stride: w }, { offset: w * h, stride: 2 * cw }] });
      out.set(new Int8Array(tmp.buffer, 0, w * h), 0);
      for (let i = 0; i < cw * ch; i++) { out[w * h + i] = tmp[w * h + 2 * i]; out[w * h + cw * ch + i] = tmp[w * h + 2 * i + 1]; }
      done = true;
    }
    if (!done) {   // anything else: through a canvas, converted with BT.601 limited range
      const c = newCanvas(w, h), x = ctxOf(c);
      x.drawImage(f, vr.x, vr.y, w, h, 0, 0, w, h);
      const px = x.getImageData(0, 0, w, h).data;
      for (let y = 0; y < h; y++) for (let i = 0; i < w; i++) {
        const p = (y * w + i) * 4, r = px[p], g = px[p + 1], b = px[p + 2];
        out[y * w + i] = ((66 * r + 129 * g + 25 * b + 128) >> 8) + 16;
        if ((y & 1) === 0 && (i & 1) === 0) {
          const k = (y >> 1) * cw + (i >> 1);
          out[w * h + k] = ((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128;
          out[w * h + cw * ch + k] = ((112 * r - 94 * g - 18 * b + 128) >> 8) + 128;
        }
      }
    }
    if (nv12) {   // U and V interleaved
      const uv = new Int8Array(2 * cw * ch);
      for (let i = 0; i < cw * ch; i++) { uv[2 * i] = out[w * h + i]; uv[2 * i + 1] = out[w * h + cw * ch + i]; }
      out.set(uv, w * h);
    }
    return out;
  },
  // decoded audio as interleaved 16-bit (or float) samples
  audioOut(e, a, push) {
    const n = a.numberOfFrames, chs = a.numberOfChannels, ts = a.timestamp, rate = a.sampleRate;
    const planes = [];
    try {
      for (let c = 0; c < chs; c++) { const p = new Float32Array(n); a.copyTo(p, { planeIndex: c, format: 'f32-planar' }); planes.push(p); }
    } catch (err) { a.close(); push({ t: 'error', msg: String(err) }); return; }
    a.close();
    let data;
    if (e.pcmFloat) {
      const f = new Float32Array(n * chs);
      for (let i = 0; i < n; i++) for (let c = 0; c < chs; c++) f[i * chs + c] = planes[c][i];
      data = new Int8Array(f.buffer);
    } else {
      const s = new Int16Array(n * chs);
      for (let i = 0; i < n; i++) for (let c = 0; c < chs; c++) { const v = Math.max(-1, Math.min(1, planes[c][i])); s[i * chs + c] = v < 0 ? v * 32768 : v * 32767; }
      data = new Int8Array(s.buffer);
    }
    push({ t: 'data', ts, data, key: 1, rate, chs, gen: e.gen });
  },
  chunkOut(e, ch, md, push) {
    const data = new Int8Array(ch.byteLength);
    ch.copyTo(data);
    let desc = null;
    if (md && md.decoderConfig && md.decoderConfig.description) {
      const dd = md.decoderConfig.description;
      desc = dd instanceof ArrayBuffer ? new Int8Array(dd.slice(0)) : new Int8Array(dd.buffer.slice(dd.byteOffset, dd.byteOffset + dd.byteLength));
    }
    push({ t: 'data', ts: ch.timestamp, dur: ch.duration || 0, data, key: ch.type === 'key' ? 1 : 0, desc, gen: e.gen });
  },
  decode(id, d, ts, key, dur) {
    const e = HW.codec.m.get(id); if (!e || e.error) return false;
    try {
      const init = { type: key ? 'key' : 'delta', timestamp: ts, data: d };
      if (dur > 0) init.duration = dur;
      e.c.decode(e.kind === 'vd' ? new EncodedVideoChunk(init) : new EncodedAudioChunk(init));
      return true;
    } catch (err) { e.error = String(err); e.push({ t: 'error', msg: e.error }); return false; }
  },
  encodeVideo(id, d, w, h, nv12, ts, dur, key) {
    const e = HW.codec.m.get(id); if (!e || e.error) return false;
    try {
      const init = { format: nv12 ? 'NV12' : 'I420', codedWidth: w, codedHeight: h, timestamp: ts };
      if (dur > 0) init.duration = dur;
      const f = new VideoFrame(new Uint8Array(d.buffer, d.byteOffset, d.byteLength), init);
      e.c.encode(f, { keyFrame: !!key });
      f.close();
      return true;
    } catch (err) { e.error = String(err); e.push({ t: 'error', msg: e.error }); return false; }
  },
  encodeCanvas(id, c, ts, key) {
    const e = HW.codec.m.get(id); if (!e || e.error) return false;
    try {
      const f = new VideoFrame(c, { timestamp: ts });
      e.c.encode(f, { keyFrame: !!key });
      f.close();
      return true;
    } catch (err) { e.error = String(err); e.push({ t: 'error', msg: e.error }); return false; }
  },
  encodeAudio(id, d, rate, chs, isFloat, ts) {
    const e = HW.codec.m.get(id); if (!e || e.error) return false;
    try {
      const n = d.byteLength / (chs * (isFloat ? 4 : 2));
      if (n <= 0) return true;
      const a = new AudioData({ format: isFloat ? 'f32' : 's16', sampleRate: rate, numberOfChannels: chs, numberOfFrames: n, timestamp: ts, data: new Uint8Array(d.buffer, d.byteOffset, d.byteLength) });
      e.c.encode(a);
      a.close();
      return true;
    } catch (err) { e.error = String(err); e.push({ t: 'error', msg: e.error }); return false; }
  },
  // the end of the input: every output, then an end-of-stream marker
  eos(id) {
    const e = HW.codec.m.get(id); if (!e) return;
    const gen = e.gen;
    e.c.flush().then(() => {
      const fin = () => { if (gen !== e.gen) return; if (e.pend > 0) { setTimeout(fin, 1); return; } e.push({ t: 'eos', gen }); };
      fin();
    }, (err) => { if (gen === e.gen && !e.error) e.push({ t: 'error', msg: String(err) }); });
  },
  // a flush: drop what is queued and in the codec; the codec is configured again
  reset(id) {
    const e = HW.codec.m.get(id); if (!e) return;
    e.gen++;
    for (const o of e.out) if (o.frame) o.frame.close();
    e.out = [];
    try { if (e.c.state !== 'closed') { e.c.reset(); e.c.configure(e.cfg); } } catch (err) { e.error = String(err); }
    e.error = null;
  },
  queued(id) {
    const e = HW.codec.m.get(id); if (!e || !e.c) return 0;
    return (e.kind === 'vd' || e.kind === 'ad' ? e.c.decodeQueueSize : e.c.encodeQueueSize) + e.pend;
  },
  available(id) { const e = HW.codec.m.get(id); return e ? e.out.length : 0; },
  waitOutput(id, ms) {
    const e = HW.codec.m.get(id); if (!e) return Promise.resolve(0);
    if (e.out.length) return Promise.resolve(1);
    return new Promise((res) => {
      let t = null;
      const f = () => { if (t) clearTimeout(t); res(e.out.length ? 1 : 0); };
      e.waiters.push(f);
      if (ms >= 0) t = setTimeout(() => { e.waiters = e.waiters.filter((x) => x !== f); res(0); }, ms);
    });
  },
  waitInput(id, ms) {
    const e = HW.codec.m.get(id); if (!e) return Promise.resolve(0);
    return new Promise((res) => {
      let done = false, t = null, poll = null;
      const f = () => { if (done) return; done = true; if (t) clearTimeout(t); if (poll) clearInterval(poll); res(1); };
      e.inWaiters.push(f);
      poll = setInterval(() => { if (HW.codec.queued(id) < 4) f(); }, 4);
      if (ms >= 0) t = setTimeout(() => { if (done) return; done = true; clearInterval(poll); res(0); }, ms);
    });
  },
  take(id) { const e = HW.codec.m.get(id); return e && e.out.length ? e.out.shift() : null; },
  peek(id) { const e = HW.codec.m.get(id); return e && e.out.length ? e.out[0] : null; },
  // a kept frame drawn into a canvas of its size, then closed
  frameCanvas(o) {
    const c = newCanvas(o.w, o.h);
    try { ctxOf(c).drawImage(o.frame, 0, 0, o.w, o.h); } catch (e) {}
    try { o.frame.close(); } catch (e) {}
    o.frame = null;
    return c;
  },
  dropFrame(o) { if (o && o.frame) { try { o.frame.close(); } catch (e) {} o.frame = null; } },
  close(id) {
    const e = HW.codec.m.get(id); if (!e) return;
    HW.codec.m.delete(id);
    for (const o of e.out) if (o.frame) o.frame.close();
    try { if (e.c.state !== 'closed') e.c.close(); } catch (err) {}
    e.waiters.forEach((f) => f()); e.inWaiters.forEach((f) => f());
  },
};
HW.bmp = {
  create: (w, h) => newCanvas(Math.max(1, w), Math.max(1, h)),
  ctx: (c) => ctxOf(c),
  toCanvas(img) { const c = newCanvas(img.width, img.height); ctxOf(c).drawImage(img, 0, 0); return c; },
  getPixels(img, x, y, w, h) {
    let ctx;
    if (img.getContext) ctx = ctxOf(img);
    else { const c = newCanvas(w, h); ctx = ctxOf(c); ctx.drawImage(img, -x, -y); x = 0; y = 0; }
    const px = ctx.getImageData(x, y, w, h).data, out = new Int32Array(w * h);
    for (let i = 0, j = 0; i < out.length; i++, j += 4) out[i] = (px[j + 3] << 24) | (px[j] << 16) | (px[j + 1] << 8) | px[j + 2];
    return out;
  },
  setPixels(ctx, p, x, y, w, h) {
    const id = new ImageData(w, h), px = id.data;
    for (let i = 0, j = 0; i < p.length; i++, j += 4) { const c = p[i]; px[j] = (c >> 16) & 255; px[j + 1] = (c >> 8) & 255; px[j + 2] = c & 255; px[j + 3] = (c >>> 24) & 255; }
    ctx.putImageData(id, x, y);
  },
  transformed(img, m, sx, sy, sw, sh, dw, dh, filter) {
    const c = newCanvas(dw, dh), ctx = ctxOf(c);
    ctx.imageSmoothingEnabled = !!filter;
    if (m) { ctx.setTransform(m[0], m[1], m[2], m[3], m[4], m[5]); ctx.drawImage(img, sx, sy, sw, sh, 0, 0, sw, sh); ctx.setTransform(1, 0, 0, 1, 0, 0); }
    else ctx.drawImage(img, sx, sy, sw, sh, 0, 0, dw, dh);
    return c;
  },
  erase(ctx, col) {
    ctx.save(); ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.clearRect(0, 0, ctx.canvas.width, ctx.canvas.height);
    if (col >>> 24) { ctx.fillStyle = css(col); ctx.fillRect(0, 0, ctx.canvas.width, ctx.canvas.height); }
    ctx.restore();
  },
  rgba(img, w, h) {   // Android ARGB_8888 buffer layout: premultiplied R,G,B,A bytes
    const c = img.getContext ? img : HW.bmp.toCanvas(img);
    const px = ctxOf(c).getImageData(0, 0, w, h).data, out = new Int8Array(px.length);
    for (let i = 0; i < px.length; i += 4) { const a = px[i + 3]; out[i] = (px[i] * a + 127) / 255; out[i + 1] = (px[i + 1] * a + 127) / 255; out[i + 2] = (px[i + 2] * a + 127) / 255; out[i + 3] = a; }
    return out;
  },
  // Bitmap.compress: the browser's encoder on a document canvas (synchronous), bytes of the file
  encode(img, w, h, type, q) {
    if (typeof document === 'undefined') return null;
    const c = document.createElement('canvas');
    c.width = w; c.height = h;
    const x = c.getContext('2d');
    if (type === 'image/jpeg') { x.fillStyle = '#000'; x.fillRect(0, 0, w, h); }
    x.drawImage(img, 0, 0);
    const u = c.toDataURL(type, q), k = u.indexOf(',');
    if (k < 0 || u.length <= k + 1) return null;
    const s = atob(u.slice(k + 1)), out = new Int8Array(s.length);
    for (let i = 0; i < s.length; i++) out[i] = s.charCodeAt(i);
    return out;
  },
  // ALPHA_8 bitmaps draw in the paint's color
  tint(img, w, h, col) {
    const c = newCanvas(w, h), x = ctxOf(c);
    x.drawImage(img, 0, 0);
    x.globalCompositeOperation = 'source-in';
    x.fillStyle = css(col); x.fillRect(0, 0, w, h);
    x.globalCompositeOperation = 'source-over';
    return c;
  },
  // extractAlpha: black with the source's alpha, optionally blurred (sigma) into a padded canvas
  alpha(img, w, h, sigma, pad) {
    const c = newCanvas(w + 2 * pad, h + 2 * pad), x = ctxOf(c);
    if (sigma > 0) x.filter = 'blur(' + sigma + 'px)';
    x.drawImage(img, pad, pad);
    x.filter = 'none';
    x.globalCompositeOperation = 'source-in';
    x.fillStyle = '#000'; x.fillRect(0, 0, c.width, c.height);
    x.globalCompositeOperation = 'source-over';
    return c;
  },
  // RGB_565 copies: composited over black
  opaque(img, w, h) {
    const c = newCanvas(w, h), x = ctxOf(c);
    x.fillStyle = '#000'; x.fillRect(0, 0, w, h);
    x.drawImage(img, 0, 0);
    return c;
  },
};

// ------------------------------------------------------------------ fonts
// Android 4.x metrics (Roboto) as fractions of the text size: top, ascent, descent, bottom
const ROBOTO = [-1.0566406, -0.9277344, 0.2441406, 0.2709961];
const fontMetrics = new Map();
function ttfMetrics(u8) {
  try {
    const dv = new DataView(u8.buffer, u8.byteOffset, u8.byteLength);
    const n = dv.getUint16(4), tables = {};
    for (let i = 0; i < n; i++) {
      const o = 12 + 16 * i;
      tables[String.fromCharCode(u8[o], u8[o + 1], u8[o + 2], u8[o + 3])] = dv.getUint32(o + 8);
    }
    const head = tables.head, hhea = tables.hhea;
    const upem = dv.getUint16(head + 18), yMin = dv.getInt16(head + 38), yMax = dv.getInt16(head + 42);
    const asc = dv.getInt16(hhea + 4), desc = dv.getInt16(hhea + 6);
    return [-yMax / upem, -asc / upem, -desc / upem, -yMin / upem];
  } catch { return ROBOTO; }
}
HW.loadFont = async (name, d, weight, italic) => {
  const u8 = new Uint8Array(d.buffer, d.byteOffset, d.byteLength).slice();
  // a face with a weight and slant (a font file's) matches requests for them without synthesized bold or italic
  const face = weight ? new FontFace(name, u8, { weight: String(weight), style: italic ? 'italic' : 'normal' }) : new FontFace(name, u8);
  await face.load();
  document.fonts.add(face);
  fontMetrics.set(name, ttfMetrics(u8));
};
function cssFamily(f) {
  if (!f || f === 'sans-serif') return 'Roboto, "Droid Sans", sans-serif';
  return f.replace(/(^|, *)sans-serif$/, '$1Roboto, sans-serif');
}
function metricsFor(f) {
  const m = /^"(hwfont\d+)"/.exec(f || '');
  return (m && fontMetrics.get(m[1])) || ROBOTO;
}
const measureCtx = newCanvas(4, 4).getContext('2d');

// ------------------------------------------------------------------ canvas drawing
const css = (c) => {
  const a = (c >>> 24) & 255;
  return a === 255 ? '#' + (c & 0xffffff).toString(16).padStart(6, '0') : `rgba(${(c >> 16) & 255},${(c >> 8) & 255},${c & 255},${(a / 255).toFixed(4)})`;
};
const COMPOSITE = {
  CLEAR: 'destination-out', SRC: 'copy', DST: 'destination-over', SRC_OVER: 'source-over', DST_OVER: 'destination-over',
  SRC_IN: 'source-in', DST_IN: 'destination-in', SRC_OUT: 'source-out', DST_OUT: 'destination-out', SRC_ATOP: 'source-atop',
  DST_ATOP: 'destination-atop', XOR: 'xor', DARKEN: 'darken', LIGHTEN: 'lighten', MULTIPLY: 'multiply', SCREEN: 'screen',
  ADD: 'lighter', OVERLAY: 'overlay',
};
const MODES = Object.keys(COMPOSITE);
/** Paint letter spacing (em) and word spacing (px), where the canvas supports them */
function spacing(c, p) {
  if (!('letterSpacing' in c)) return;
  const ls = p.ls ? `${p.ls * p.size}px` : '0px', ws = p.ws ? `${p.ws}px` : '0px';
  if (c.letterSpacing !== ls) c.letterSpacing = ls;
  if (c.wordSpacing !== ws) c.wordSpacing = ws;
}
const CAPS = ['butt', 'round', 'square'], JOINS = ['miter', 'round', 'bevel'], ALIGNS = ['left', 'center', 'right'];

function scaleOf(c) { const t = c.getTransform(); return Math.hypot(t.a, t.b) || 1; }
function applyCommon(c, p) {
  c.globalCompositeOperation = p.xfer ? COMPOSITE[p.xfer] || 'source-over' : 'source-over';
  if (p.sc >>> 24 && (p.sr > 0 || p.sdx || p.sdy)) {
    const s = scaleOf(c);
    c.shadowColor = css(p.sc);
    c.shadowBlur = p.sr * s;
    c.shadowOffsetX = p.sdx * s; c.shadowOffsetY = p.sdy * s;
  } else if (c.shadowColor !== 'rgba(0, 0, 0, 0)') { c.shadowColor = 'rgba(0,0,0,0)'; c.shadowBlur = 0; c.shadowOffsetX = 0; c.shadowOffsetY = 0; }
}
// ---- shaders: {k: 1 linear | 2 radial | 3 sweep | 4 bitmap | 5 compose | 6 two-point radial, m: local matrix (a..f) or null,
// d: geometry then stop positions, c: colors, img, a, b (compose), tx, ty (tile modes: clamp, repeat, mirror, decal), mode}
// | 7 runtime (AGSL) with id (the compiled program), u (uniform values by name), ch (child shaders by name)
const mirroredImages = new WeakMap();
function mirrored(img, mx, my) {
  let byMode = mirroredImages.get(img);
  const key = (mx ? 1 : 0) | (my ? 2 : 0);
  if (byMode && byMode[key] && !img.getContext) return byMode[key];
  const w = img.width, h = img.height, c = newCanvas(mx ? 2 * w : w, my ? 2 * h : h), x = ctxOf(c);
  x.drawImage(img, 0, 0);
  if (mx) { x.save(); x.translate(2 * w, 0); x.scale(-1, 1); x.drawImage(img, 0, 0); x.restore(); }
  if (my) { x.save(); x.translate(0, 2 * h); x.scale(1, -1); x.drawImage(img, 0, 0); if (mx) { x.translate(2 * w, 0); x.scale(-1, 1); x.drawImage(img, 0, 0); } x.restore(); }
  if (!img.getContext) { if (!byMode) mirroredImages.set(img, byMode = {}); byMode[key] = c; }
  return c;
}
/** color stops for one period, repeated n times each way for REPEAT and MIRROR (returns the period count) */
function addStops(g, s, pa, n) {
  const cols = s.c, off = s.k === 1 ? 4 : s.k === 6 ? 6 : s.k === 3 ? 2 : 3, reps = 2 * n + 1, tile = s.tx;
  const stop = (t, col) => {
    if (pa < 1) col = ((Math.round(((col >>> 24) & 255) * pa) << 24) | (col & 0xffffff)) >>> 0;
    g.addColorStop(Math.min(1, Math.max(0, t)), css(col));
  };
  for (let k = 0; k < reps; k++) {
    const flip = tile === 2 && ((k - n) & 1) !== 0;
    for (let i0 = 0; i0 < cols.length; i0++) {
      const i = flip ? cols.length - 1 - i0 : i0;
      const t = Math.min(1, Math.max(0, s.d[off + i]));
      stop((k + (flip ? 1 - t : t)) / reps, cols[i]);
    }
  }
}
// ------------------------------------------------------------------ RuntimeShader: AGSL through WebGL 2
// AGSL (SkSL) is translated to GLSL ES 3.00: its types (half4, float2, int3, float3x3...) are GLSL's, main(float2)
// becomes a function the fragment shader calls with the pixel's local coordinates (gl_FragCoord through the inverse
// of the canvas transform and the shader's local matrix), a uniform shader is a texture of that shader rendered at the
// canvas's size whose eval(p) samples it where p falls on the canvas, and layout(color) marks a color uniform. The
// result, premultiplied, is laid on a 2D canvas and used as the paint's pattern, as a compose shader is.
const AGSL = { gl: null, canvas: null, programs: [] };
const AGSL_TYPES = { half: 'float', half2: 'vec2', half3: 'vec3', half4: 'vec4', float2: 'vec2', float3: 'vec3', float4: 'vec4',
  short: 'int', short2: 'ivec2', short3: 'ivec3', short4: 'ivec4', int2: 'ivec2', int3: 'ivec3', int4: 'ivec4',
  bool2: 'bvec2', bool3: 'bvec3', bool4: 'bvec4', half2x2: 'mat2', half3x3: 'mat3', half4x4: 'mat4',
  float2x2: 'mat2', float3x3: 'mat3', float4x4: 'mat4' };
const AGSL_PRELUDE = `
vec4 unpremul(vec4 c) { return c.a > 0.0 ? vec4(c.rgb / c.a, c.a) : vec4(0.0); }
vec3 toLinearSrgb(vec3 c) { return mix(c / 12.92, pow((c + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), c)); }
float saturate(float x) { return clamp(x, 0.0, 1.0); }
vec2 saturate(vec2 x) { return clamp(x, 0.0, 1.0); }
vec3 saturate(vec3 x) { return clamp(x, 0.0, 1.0); }
vec4 saturate(vec4 x) { return clamp(x, 0.0, 1.0); }
vec3 fromLinearSrgb(vec3 c) { return mix(c * 12.92, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), c)); }
`;
function agslGl() {
  if (AGSL.gl === null) {
    AGSL.canvas = typeof OffscreenCanvas !== 'undefined' ? new OffscreenCanvas(1, 1) : document.createElement('canvas');
    AGSL.gl = AGSL.canvas.getContext('webgl2', { premultipliedAlpha: true, preserveDrawingBuffer: true, antialias: false }) || false;
    if (AGSL.gl) {
      const gl = AGSL.gl, b = gl.createBuffer();
      AGSL.quad = b;
      gl.bindBuffer(gl.ARRAY_BUFFER, b);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, -1, 1, 1, -1, 1, 1]), gl.STATIC_DRAW);
    }
  }
  return AGSL.gl;
}
// the parts of AGSL every program shares: comments out, uniforms (and layout(color)) read, SkSL's type names to GLSL's,
// child shaders' eval() to texture lookups
function agslPrep(src) {
  let t = src.replace(/\/\*[\s\S]*?\*\//g, (m) => m.replace(/[^\n]/g, ' ')).replace(/\/\/[^\n]*/g, '');
  const uniforms = [], children = [], colors = new Set();
  t = t.replace(/layout\s*\(\s*color\s*\)\s*uniform\s+(\w+)\s+(\w+)/g, (m, ty, n) => { colors.add(n); return 'uniform ' + ty + ' ' + n; });
  t = t.replace(/\buniform\s+(\w+)\s+(\w+)\s*(?:\[\s*(\d+)\s*\])?\s*;/g, (m, ty, n, arr) => {
    if (ty === 'shader') { children.push(n); return 'uniform sampler2D ' + n + ';\nuniform mat3 a2w_m_' + n + ';'; }
    uniforms.push({ n, t: AGSL_TYPES[ty] || ty, c: arr ? +arr : 1, color: colors.has(n) });
    return m;
  });
  t = t.replace(/\b(half[234]?(?:x[234])?|float[234](?:x[234])?|short[234]?|int[234]|bool[234])\b/g, (m) => AGSL_TYPES[m] || m);
  for (const n of children) {
    t = t.replace(new RegExp('\\b' + n + '\\s*\\.\\s*eval\\s*\\(', 'g'), 'a2w_eval_' + n + '(');
    t = t.replace(new RegExp('\\bsample\\s*\\(\\s*' + n + '\\s*,', 'g'), 'a2w_eval_' + n + '(');
  }
  const evals = children.map((n) => 'vec4 a2w_eval_' + n + '(vec2 p) { return texture(' + n + ', (a2w_m_' + n + ' * vec3(p, 1.0)).xy); }\n').join('');
  return { t, uniforms, children, evals };
}
function agslSource(src) {
  const pr = agslPrep(src);
  let t = pr.t;
  const main = /\bvec4\s+main\s*\(\s*(?:in\s+)?vec2\s+(\w+)\s*\)/;
  if (!main.test(t)) return { error: 'error: 1: \'main\' must be declared as: vec4 main(vec2)' };
  t = t.replace(main, 'vec4 a2w_main(vec2 $1)');
  const decl = t.indexOf('vec4 a2w_main');
  const glsl = '#version 300 es\nprecision highp float;\nprecision highp int;\nuniform mat3 a2w_toLocal;\nuniform vec2 a2w_size;\nout vec4 a2w_out;\n'
    + AGSL_PRELUDE + t.slice(0, decl) + pr.evals + t.slice(decl)
    + '\nvoid main() { vec2 d = vec2(gl_FragCoord.x, a2w_size.y - gl_FragCoord.y); a2w_out = clamp(a2w_main((a2w_toLocal * vec3(d, 1.0)).xy), 0.0, 1.0); }\n';
  return { glsl, uniforms: pr.uniforms, children: pr.children };
}
// SkSL converts int literals where floats are wanted and GLSL does not: a stage that fails to compile has the int
// literals of its first failing line made float ones, one at a time, keeping each change that moves the error on
const INT_LITERAL = /(^|[^\w.])(\d+)(?![\w.])/g;
function stageErrors(gl, type, src) {
  const sh = gl.createShader(type);
  gl.shaderSource(sh, src);
  gl.compileShader(sh);
  if (gl.getShaderParameter(sh, gl.COMPILE_STATUS)) return { sh };
  const log = gl.getShaderInfoLog(sh) || 'error';
  gl.deleteShader(sh);
  const lines = [...log.matchAll(/ERROR:\s*\d+:(\d+):/g)].map((m) => +m[1]);
  return { log, line: lines.length ? lines[0] : -1, count: lines.length || 1 };
}
function stageFixed(gl, type, src) {
  let r = stageErrors(gl, type, src);
  const firstLog = r.log;
  for (let round = 0; !r.sh && r.line > 0 && round < 24; round++) {
    const lines = src.split('\n'), i = r.line - 1, line = lines[i] || '';
    const spots = [...line.matchAll(INT_LITERAL)].map((m) => m.index + m[1].length + m[2].length);
    const better = (x) => x.sh || x.line > r.line || (x.line === r.line && x.count < r.count);
    let next = null;
    for (const at of spots) {
      lines[i] = line.slice(0, at) + '.0' + line.slice(at);
      const cand = lines.join('\n'), x = stageErrors(gl, type, cand);
      if (better(x)) { next = { src: cand, r: x }; break; }
    }
    if (!next && spots.length > 1) {
      lines[i] = line.replace(INT_LITERAL, '$1$2.0');
      const cand = lines.join('\n'), x = stageErrors(gl, type, cand);
      if (better(x)) next = { src: cand, r: x };
    }
    if (!next) break;
    src = next.src;
    r = next.r;
  }
  return r.sh ? r : { log: firstLog };
}
function agslLink(gl, fsrc, vsrc) {
  const v = stageFixed(gl, gl.VERTEX_SHADER, vsrc || '#version 300 es\nin vec2 a2w_pos;\nvoid main() { gl_Position = vec4(a2w_pos, 0.0, 1.0); }\n');
  if (!v.sh) return { error: v.log };
  const f = stageFixed(gl, gl.FRAGMENT_SHADER, fsrc);
  if (!f.sh) { gl.deleteShader(v.sh); return { error: f.log }; }
  const p = gl.createProgram();
  gl.attachShader(p, v.sh);
  gl.attachShader(p, f.sh);
  gl.bindAttribLocation(p, 0, 'a2w_pos');
  gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) return { error: gl.getProgramInfoLog(p) };
  return { p };
}
// compiles an AGSL program: JSON {id, uniforms: [{n, t, c, color}], children} or {error}
HW.agslCompile = (src) => {
  const gl = agslGl();
  const tr = agslSource(src);
  if (tr.error) return JSON.stringify({ error: tr.error });
  if (!gl) return JSON.stringify({ id: -1, uniforms: tr.uniforms, children: tr.children });
  const linked = agslLink(gl, tr.glsl);
  if (linked.error) return JSON.stringify({ error: linked.error });
  const prog = { p: linked.p, uniforms: tr.uniforms, children: tr.children, loc: {} };
  for (const n of ['a2w_toLocal', 'a2w_size', ...tr.uniforms.map((u) => u.n), ...tr.children, ...tr.children.map((n) => 'a2w_m_' + n)]) {
    prog.loc[n] = gl.getUniformLocation(linked.p, n);
  }
  AGSL.programs.push(prog);
  return JSON.stringify({ id: AGSL.programs.length - 1, uniforms: tr.uniforms, children: tr.children });
};
// a program's uniform values (unset ones are zero)
function agslUniforms(gl, prog, values) {
  for (const u of prog.uniforms) {
    const loc = prog.loc[u.n];
    if (!loc) continue;
    const v = values && values[u.n];
    const ints = /^(int|ivec[234])$/.test(u.t), n = { float: 1, vec2: 2, vec3: 3, vec4: 4, int: 1, ivec2: 2, ivec3: 3, ivec4: 4, mat2: 4, mat3: 9, mat4: 16 }[u.t] || 1;
    const data = ints ? new Int32Array(n * u.c) : new Float32Array(n * u.c);
    if (v) data.set(v.slice(0, data.length));
    if (u.t === 'mat2') gl.uniformMatrix2fv(loc, false, data);
    else if (u.t === 'mat3') gl.uniformMatrix3fv(loc, false, data);
    else if (u.t === 'mat4') gl.uniformMatrix4fv(loc, false, data);
    else gl['uniform' + n + (ints ? 'iv' : 'fv')](loc, data);
  }
}
// a shader description drawn over the whole canvas (device space mapped by toDevice), as a texture's source
function shaderCanvas(cs, W, H, toDevice) {
  const oc = newCanvas(W, H), ox = ctxOf(oc);
  ox.setTransform(toDevice);
  const st = cs ? shaderStyle(ox, cs, 1) : null;
  if (st) { ox.fillStyle = st; ox.fillRect(-1e5, -1e5, 2e5, 2e5); }
  return oc;
}
function bindTexture(gl, unit, source) {
  const tex = gl.createTexture();
  gl.activeTexture(gl.TEXTURE0 + unit);
  gl.bindTexture(gl.TEXTURE_2D, tex);
  gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, source);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
  return tex;
}
const mat3Of = (m) => new Float32Array([m.a, m.b, 0, m.c, m.d, 0, m.e, m.f, 1]);
function agslStyle(c, s) {
  const prog = AGSL.programs[s.id], gl = AGSL.gl;
  const W = c.canvas.width, H = c.canvas.height;
  if (!prog || !gl || !W || !H) return null;
  const t = c.getTransform(), m = s.m ? new DOMMatrix([s.m[0], s.m[1], s.m[2], s.m[3], s.m[4], s.m[5]]) : new DOMMatrix();
  const toDevice = t.multiply(m);
  // the same description drawn again under the same transform reuses its pattern
  const key = W + ',' + H + ',' + [t.a, t.b, t.c, t.d, t.e, t.f].join(',');
  if (s.__cache && s.__cache.key === key && s.__cache.ctx === c) return s.__cache.pat;
  // the children first: each rendered in the local space at the canvas's size, as a texture
  const textures = prog.children.map((n) => shaderCanvas(s.ch ? s.ch[n] : null, W, H, toDevice));
  const cv = AGSL.canvas;
  if (cv.width !== W || cv.height !== H) { cv.width = W; cv.height = H; }
  gl.viewport(0, 0, W, H);
  gl.useProgram(prog.p);
  gl.uniformMatrix3fv(prog.loc.a2w_toLocal, false, mat3Of(toDevice.inverse()));
  gl.uniform2f(prog.loc.a2w_size, W, H);
  agslUniforms(gl, prog, s.u);
  const made = [];
  prog.children.forEach((n, i) => {
    made.push(bindTexture(gl, i, textures[i]));
    gl.uniform1i(prog.loc[n], i);
    gl.uniformMatrix3fv(prog.loc['a2w_m_' + n], false, mat3Of(new DOMMatrix().scale(1 / W, 1 / H).multiply(toDevice)));
  });
  gl.bindBuffer(gl.ARRAY_BUFFER, AGSL.quad);
  gl.enableVertexAttribArray(0);
  gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
  gl.disable(gl.BLEND);
  gl.clearColor(0, 0, 0, 0);
  gl.clear(gl.COLOR_BUFFER_BIT);
  gl.drawArrays(gl.TRIANGLES, 0, 6);
  for (const tex of made) gl.deleteTexture(tex);
  const out = newCanvas(W, H);
  ctxOf(out).drawImage(cv, 0, 0);
  const pat = c.createPattern(out, 'no-repeat');
  if (pat && pat.setTransform) pat.setTransform(t.inverse());
  s.__cache = { key, ctx: c, pat };
  return pat;
}
// ------------------------------------------------------------------ Mesh: MeshSpecification's AGSL vertex and fragment
// programs as one WebGL 2 program. Attributes and Varyings become structs the wrappers fill from the vertex buffer and
// pass between the stages (position is always a varying); the vertex position goes through the canvas transform, and the
// fragment's color, if it has one, is blended (as dst) with the paint's color or shader (src) in the given BlendMode.
const MESH = { programs: [] };
const MESH_ATTR = ['float', 'vec2', 'vec3', 'vec4', 'vec4'], MESH_VARY = ['float', 'vec2', 'vec3', 'vec4', 'float', 'vec2', 'vec3', 'vec4'];
const MESH_BLEND = `
float a2w_lum(vec3 c) { return dot(c, vec3(0.3, 0.59, 0.11)); }
vec3 a2w_clipColor(vec3 c) {
  float l = a2w_lum(c), n = min(min(c.r, c.g), c.b), x = max(max(c.r, c.g), c.b);
  if (n < 0.0) c = l + (c - l) * l / max(l - n, 1e-6);
  if (x > 1.0) c = l + (c - l) * (1.0 - l) / max(x - l, 1e-6);
  return c;
}
vec3 a2w_setLum(vec3 c, float l) { return a2w_clipColor(c + (l - a2w_lum(c))); }
float a2w_sat(vec3 c) { return max(max(c.r, c.g), c.b) - min(min(c.r, c.g), c.b); }
vec3 a2w_setSat(vec3 c, float s) {
  float n = min(min(c.r, c.g), c.b), x = max(max(c.r, c.g), c.b);
  return x > n ? (c - n) * s / (x - n) : vec3(0.0);
}
float a2w_dodge(float s, float d) { return d == 0.0 ? 0.0 : s >= 1.0 ? 1.0 : min(1.0, d / (1.0 - s)); }
float a2w_burn(float s, float d) { return d >= 1.0 ? 1.0 : s <= 0.0 ? 0.0 : 1.0 - min(1.0, (1.0 - d) / s); }
float a2w_soft(float s, float d) {
  float dd = d <= 0.25 ? ((16.0 * d - 12.0) * d + 4.0) * d : sqrt(d);
  return s <= 0.5 ? d - (1.0 - 2.0 * s) * d * (1.0 - d) : d + (2.0 * s - 1.0) * (dd - d);
}
vec3 a2w_mix(int m, vec3 s, vec3 d) {
  if (m == 14) return s + d - s * d;
  if (m == 15) return mix(2.0 * s * d, 1.0 - 2.0 * (1.0 - s) * (1.0 - d), step(0.5, d));
  if (m == 16) return min(s, d);
  if (m == 17) return max(s, d);
  if (m == 18) return vec3(a2w_dodge(s.r, d.r), a2w_dodge(s.g, d.g), a2w_dodge(s.b, d.b));
  if (m == 19) return vec3(a2w_burn(s.r, d.r), a2w_burn(s.g, d.g), a2w_burn(s.b, d.b));
  if (m == 20) return mix(2.0 * s * d, 1.0 - 2.0 * (1.0 - s) * (1.0 - d), step(0.5, s));
  if (m == 21) return vec3(a2w_soft(s.r, d.r), a2w_soft(s.g, d.g), a2w_soft(s.b, d.b));
  if (m == 22) return abs(s - d);
  if (m == 23) return s + d - 2.0 * s * d;
  if (m == 25) return a2w_setLum(a2w_setSat(s, a2w_sat(d)), a2w_lum(d));
  if (m == 26) return a2w_setLum(a2w_setSat(d, a2w_sat(s)), a2w_lum(d));
  if (m == 27) return a2w_setLum(s, a2w_lum(d));
  if (m == 28) return a2w_setLum(d, a2w_lum(s));
  return s * d;
}
// BlendMode's order: CLEAR SRC DST SRC_OVER DST_OVER SRC_IN DST_IN SRC_OUT DST_OUT SRC_ATOP DST_ATOP XOR PLUS MODULATE
// SCREEN OVERLAY DARKEN LIGHTEN COLOR_DODGE COLOR_BURN HARD_LIGHT SOFT_LIGHT DIFFERENCE EXCLUSION MULTIPLY HUE SATURATION
// COLOR LUMINOSITY; premultiplied s and d
vec4 a2w_blend(int m, vec4 s, vec4 d) {
  if (m == 0) return vec4(0.0);
  if (m == 1) return s;
  if (m == 2) return d;
  if (m == 3) return s + d * (1.0 - s.a);
  if (m == 4) return d + s * (1.0 - d.a);
  if (m == 5) return s * d.a;
  if (m == 6) return d * s.a;
  if (m == 7) return s * (1.0 - d.a);
  if (m == 8) return d * (1.0 - s.a);
  if (m == 9) return vec4(s.rgb * d.a + d.rgb * (1.0 - s.a), d.a);
  if (m == 10) return vec4(d.rgb * s.a + s.rgb * (1.0 - d.a), s.a);
  if (m == 11) return s * (1.0 - d.a) + d * (1.0 - s.a);
  if (m == 12) return min(s + d, 1.0);
  if (m == 13) return s * d;
  vec3 cs = s.a > 0.0 ? s.rgb / s.a : vec3(0.0), cd = d.a > 0.0 ? d.rgb / d.a : vec3(0.0);
  vec3 b = a2w_mix(m, cs, cd);
  return vec4((1.0 - d.a) * s.rgb + (1.0 - s.a) * d.rgb + s.a * d.a * b, s.a + d.a - s.a * d.a);
}
`;
function meshSources(spec, vsrc, fsrc) {
  const vp = agslPrep(vsrc), fp = agslPrep(fsrc);
  const vmain = /\bVaryings\s+main\s*\(\s*(?:const\s+)?(?:in\s+)?Attributes\s+(\w+)\s*\)/;
  const fmain = /\bvec2\s+main\s*\(\s*(?:const\s+)?(?:in\s+)?Varyings\s+(\w+)\s*(?:,\s*out\s+vec4\s+(\w+)\s*)?\)/;
  if (!vmain.test(vp.t)) return { error: 'error: 1: vertex \'main\' must be declared as: Varyings main(const Attributes)' };
  const fm = fmain.exec(fp.t);
  if (!fm) return { error: 'error: 1: fragment \'main\' must be declared as: float2 main(const Varyings) or float2 main(const Varyings, out half4|float4 color)' };
  const color = !!fm[2];
  const attrs = 'struct Attributes {\n' + spec.attributes.map((a) => '  ' + MESH_ATTR[a.type] + ' ' + a.name + ';\n').join('') + '};\n';
  const vary = 'struct Varyings {\n  vec2 position;\n' + spec.varyings.map((v) => '  ' + MESH_VARY[v.type] + ' ' + v.name + ';\n').join('') + '};\n';
  const head = '#version 300 es\nprecision highp float;\nprecision highp int;\n';
  const vs = head + spec.attributes.map((a) => 'in ' + MESH_ATTR[a.type] + ' a2w_a_' + a.name + ';\n').join('')
    + 'out vec2 a2w_v_position;\n' + spec.varyings.map((v) => 'out ' + MESH_VARY[v.type] + ' a2w_v_' + v.name + ';\n').join('')
    + 'uniform mat3 a2w_toDevice;\nuniform vec2 a2w_size;\n' + AGSL_PRELUDE + attrs + vary + vp.t.replace(vmain, 'Varyings a2w_vmain(Attributes $1)')
    + '\nvoid main() {\n  Attributes a;\n' + spec.attributes.map((a) => '  a.' + a.name + ' = a2w_a_' + a.name + ';\n').join('')
    + '  Varyings v = a2w_vmain(a);\n  a2w_v_position = v.position;\n' + spec.varyings.map((v) => '  a2w_v_' + v.name + ' = v.' + v.name + ';\n').join('')
    + '  vec3 d = a2w_toDevice * vec3(v.position, 1.0);\n  gl_Position = vec4(d.x / a2w_size.x * 2.0 - 1.0, 1.0 - d.y / a2w_size.y * 2.0, 0.0, 1.0);\n}\n';
  let ft = fp.t.replace(fmain, color ? 'vec2 a2w_fmain(Varyings $1, out vec4 $2)' : 'vec2 a2w_fmain(Varyings $1)');
  const decl = ft.indexOf('vec2 a2w_fmain');
  const fs = head + 'in vec2 a2w_v_position;\n' + spec.varyings.map((v) => 'in ' + MESH_VARY[v.type] + ' a2w_v_' + v.name + ';\n').join('')
    + 'uniform sampler2D a2w_paint;\nuniform mat3 a2w_paintM;\nuniform int a2w_hasPaint;\nuniform vec4 a2w_paintColor;\nuniform int a2w_mode;\nout vec4 a2w_out;\n'
    + AGSL_PRELUDE + MESH_BLEND + vary + ft.slice(0, decl) + fp.evals + ft.slice(decl)
    + '\nvoid main() {\n  Varyings v;\n  v.position = a2w_v_position;\n' + spec.varyings.map((v) => '  v.' + v.name + ' = a2w_v_' + v.name + ';\n').join('')
    + (color ? '  vec4 color = vec4(0.0);\n  vec2 p = a2w_fmain(v, color);\n  color = clamp(color, 0.0, 1.0);\n'
      + (spec.alphaType === 3 ? '  color.rgb *= color.a;\n' : spec.alphaType === 1 ? '  color.a = 1.0;\n' : '') : '  vec2 p = a2w_fmain(v);\n')
    + '  vec4 src = a2w_hasPaint != 0 ? texture(a2w_paint, (a2w_paintM * vec3(p, 1.0)).xy) : a2w_paintColor;\n'
    + (color ? '  a2w_out = clamp(a2w_blend(a2w_mode, src, color), 0.0, 1.0);\n' : '  a2w_out = src;\n') + '}\n';
  const uniforms = vp.uniforms.slice();
  for (const u of fp.uniforms) if (!uniforms.some((x) => x.n === u.n)) uniforms.push(u);
  return { vs, fs, uniforms, color };
}
// compiles a MeshSpecification ({attributes: [{type, offset, name}], stride, varyings: [{type, name}]}): JSON {id, uniforms} or {error}
HW.meshCompile = (specJson, vsrc, fsrc) => {
  const spec = JSON.parse(specJson), gl = agslGl();
  const tr = meshSources(spec, vsrc, fsrc);
  if (tr.error) return JSON.stringify({ error: tr.error });
  if (!gl) return JSON.stringify({ id: -1, uniforms: tr.uniforms });
  const linked = agslLink(gl, tr.fs, tr.vs);
  if (linked.error) return JSON.stringify({ error: linked.error });
  const prog = { p: linked.p, uniforms: tr.uniforms, spec, loc: {}, attr: [] };
  for (const n of ['a2w_toDevice', 'a2w_size', 'a2w_paint', 'a2w_paintM', 'a2w_hasPaint', 'a2w_paintColor', 'a2w_mode', ...tr.uniforms.map((u) => u.n)]) {
    prog.loc[n] = gl.getUniformLocation(linked.p, n);
  }
  for (const a of spec.attributes) prog.attr.push({ loc: gl.getAttribLocation(linked.p, 'a2w_a_' + a.name), a });
  MESH.programs.push(prog);
  return JSON.stringify({ id: MESH.programs.length - 1, uniforms: tr.uniforms });
};
HW.meshDraw = (c, id, bytes, vertexCount, indices, mode, u, blend, p) => {
  const prog = MESH.programs[id], gl = AGSL.gl;
  const W = c.canvas.width, H = c.canvas.height;
  if (!prog || !gl || !W || !H) return;
  const pa = p ? ((p.color >>> 24) & 255) / 255 : 1;
  if (pa <= 0) return;
  const t = c.getTransform();
  const cv = AGSL.canvas;
  if (cv.width !== W || cv.height !== H) { cv.width = W; cv.height = H; }
  gl.viewport(0, 0, W, H);
  gl.useProgram(prog.p);
  gl.uniformMatrix3fv(prog.loc.a2w_toDevice, false, mat3Of(t));
  gl.uniform2f(prog.loc.a2w_size, W, H);
  gl.uniform1i(prog.loc.a2w_mode, blend);
  agslUniforms(gl, prog, u);
  let tex = null;
  if (p && p.shader) {
    tex = bindTexture(gl, 0, shaderCanvas(p.shader, W, H, t));
    gl.uniform1i(prog.loc.a2w_paint, 0);
    gl.uniform1i(prog.loc.a2w_hasPaint, 1);
    gl.uniformMatrix3fv(prog.loc.a2w_paintM, false, mat3Of(new DOMMatrix().scale(1 / W, 1 / H).multiply(t)));
  } else {
    const col = p ? p.color : 0xff000000;
    gl.uniform1i(prog.loc.a2w_hasPaint, 0);
    gl.uniform4f(prog.loc.a2w_paintColor, ((col >> 16) & 255) / 255, ((col >> 8) & 255) / 255, (col & 255) / 255, 1);
  }
  const vb = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, vb);
  gl.bufferData(gl.ARRAY_BUFFER, bytes, gl.STREAM_DRAW);
  const used = [];
  for (const { loc, a } of prog.attr) {
    if (loc < 0) continue;
    used.push(loc);
    gl.enableVertexAttribArray(loc);
    if (a.type === 4) gl.vertexAttribPointer(loc, 4, gl.UNSIGNED_BYTE, true, prog.spec.stride, a.offset);
    else gl.vertexAttribPointer(loc, a.type + 1, gl.FLOAT, false, prog.spec.stride, a.offset);
  }
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  gl.clearColor(0, 0, 0, 0);
  gl.clear(gl.COLOR_BUFFER_BIT);
  const prim = mode === 1 ? gl.TRIANGLE_STRIP : gl.TRIANGLES;
  let ib = null;
  if (indices) {
    ib = gl.createBuffer();
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, ib);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, indices, gl.STREAM_DRAW);
    gl.drawElements(prim, indices.length, gl.UNSIGNED_SHORT, 0);
  } else gl.drawArrays(prim, 0, vertexCount);
  gl.disable(gl.BLEND);
  for (const loc of used) gl.disableVertexAttribArray(loc);
  gl.deleteBuffer(vb);
  if (ib) gl.deleteBuffer(ib);
  if (tex) gl.deleteTexture(tex);
  const out = newCanvas(W, H);
  ctxOf(out).drawImage(cv, 0, 0);
  c.save();
  c.setTransform(1, 0, 0, 1, 0, 0);
  if (pa < 1) c.globalAlpha *= pa;
  if (p) applyCommon(c, p);
  c.drawImage(out, 0, 0);
  c.restore();
};
function shaderStyle(c, s, pa) {
  const m = s.m, n = s.tx === 1 || s.tx === 2 ? 64 : 0;
  const map = (x, y) => m ? [m[0] * x + m[2] * y + m[4], m[1] * x + m[3] * y + m[5]] : [x, y];
  const det = m ? m[0] * m[3] - m[1] * m[2] : 1;
  if (s.k === 1) {
    let [x0, y0] = map(s.d[0], s.d[1]);
    const vx = s.d[2] - s.d[0], vy = s.d[3] - s.d[1], vv = vx * vx + vy * vy;
    let x1, y1;
    if (!m || vv === 0 || det === 0) { [x1, y1] = map(s.d[2], s.d[3]); }
    else {
      // t(q) = (q - q0) . A^-T v / |v|^2: the same gradient after any affine local matrix
      const ux = (m[3] * vx - m[1] * vy) / det / vv, uy = (-m[2] * vx + m[0] * vy) / det / vv, uu = ux * ux + uy * uy;
      x1 = x0 + ux / uu; y1 = y0 + uy / uu;
    }
    const dx = x1 - x0, dy = y1 - y0;
    const g = c.createLinearGradient(x0 - n * dx, y0 - n * dy, x1 + n * dx, y1 + n * dy);
    addStops(g, s, pa, n);
    return g;
  }
  if (s.k === 2 || s.k === 6) {
    const sc = Math.sqrt(Math.abs(det)) || 1;
    let g;
    if (s.k === 2) { const [x, y] = map(s.d[0], s.d[1]); g = c.createRadialGradient(x, y, 0, x, y, Math.max(0.001, s.d[2] * sc * (2 * n + 1))); addStops(g, s, pa, n); }
    else { const [x0, y0] = map(s.d[0], s.d[1]), [x1, y1] = map(s.d[3], s.d[4]); g = c.createRadialGradient(x0, y0, Math.max(0, s.d[2] * sc), x1, y1, Math.max(0.001, s.d[5] * sc)); addStops(g, s, pa, 0); }
    return g;
  }
  if (s.k === 3) {
    if (!c.createConicGradient) return null;
    const [x, y] = map(s.d[0], s.d[1]);
    const g = c.createConicGradient(m ? Math.atan2(m[1], m[0]) : 0, x, y);
    addStops(g, s, pa, 0);
    return g;
  }
  if (s.k === 4) {
    if (!s.img) return null;
    const rx = s.tx === 1 || s.tx === 2, ry = s.ty === 1 || s.ty === 2;
    const src = s.tx === 2 || s.ty === 2 ? mirrored(s.img, s.tx === 2, s.ty === 2) : s.img;
    const pat = c.createPattern(src, rx && ry ? 'repeat' : rx ? 'repeat-x' : ry ? 'repeat-y' : 'no-repeat');
    if (pat && m && pat.setTransform) pat.setTransform(new DOMMatrix([m[0], m[1], m[2], m[3], m[4], m[5]]));
    return pat;
  }
  if (s.k === 7) return agslStyle(c, s);
  if (s.k === 5) {
    // compose: shader a, then b over it with the mode, rendered at the canvas's size and laid back in device space
    const W = c.canvas.width, H = c.canvas.height, oc = newCanvas(W, H), ox = ctxOf(oc), t = c.getTransform();
    ox.setTransform(t);
    const big = 1e5;
    const sa = shaderStyle(ox, s.a, 1), sb = shaderStyle(ox, s.b, 1);
    if (sa) { ox.fillStyle = sa; ox.fillRect(-big, -big, 2 * big, 2 * big); }
    ox.globalCompositeOperation = COMPOSITE[s.mode] || 'source-over';
    if (sb) { ox.fillStyle = sb; ox.fillRect(-big, -big, 2 * big, 2 * big); }
    const pat = c.createPattern(oc, 'no-repeat');
    if (pat && pat.setTransform) pat.setTransform(t.inverse());
    return pat;
  }
  return null;
}
/** the fill or stroke style of the paint; patterns take the paint's alpha through globalAlpha (see paintShape) */
function fillStyle(c, p) {
  const s = p.shader;
  if (!s) return p.css;
  const pa = ((p.color >>> 24) & 255) / 255;
  return shaderStyle(c, s, s.k === 4 || s.k === 5 || s.k === 7 ? 1 : pa) || p.css;
}
function paintShape(c, p, draw) {
  applyCommon(c, p);
  const ga = c.globalAlpha, sk = p.shader && p.shader.k;
  if ((sk === 4 || sk === 5 || sk === 7) && (p.color >>> 24) !== 255) c.globalAlpha = ga * ((p.color >>> 24) & 255) / 255;
  if (p.style === 0 || p.style === 2) { c.fillStyle = fillStyle(c, p); draw(false); }
  if (p.style === 1 || p.style === 2) {
    c.strokeStyle = fillStyle(c, p);
    c.lineWidth = p.w > 0 ? p.w : 1 / scaleOf(c);
    c.lineCap = CAPS[p.cap]; c.lineJoin = JOINS[p.join];
    if (p.dash) { c.setLineDash(p.dash); c.lineDashOffset = p.dashPhase || 0; }
    draw(true);
    if (p.dash) c.setLineDash([]);
  }
  c.globalAlpha = ga;
  c.globalCompositeOperation = 'source-over';
}
function setTransformBase(c, a, b, cc, d, e, f) {
  const B = c.__base;
  if (!B) { c.setTransform(a, b, cc, d, e, f); return; }
  c.setTransform(B[0] * a + B[2] * b, B[1] * a + B[3] * b, B[0] * cc + B[2] * d, B[1] * cc + B[3] * d,
    B[0] * e + B[2] * f + B[4], B[1] * e + B[3] * f + B[5]);
}
function buildPath(a) {
  const p = new Path2D();
  let i = 0;
  const arc = (l, t, r, b, start, sweep, move) => {
    const cx = (l + r) / 2, cy = (t + b) / 2, rx = Math.abs(r - l) / 2, ry = Math.abs(b - t) / 2;
    const s = (start * Math.PI) / 180, e = ((start + sweep) * Math.PI) / 180;
    if (move) p.moveTo(cx + rx * Math.cos(s), cy + ry * Math.sin(s));
    p.ellipse(cx, cy, rx, ry, 0, s, e, sweep < 0);
  };
  while (i < a.length) {
    const op = a[i++];
    switch (op) {
      case 0: p.moveTo(a[i], a[i + 1]); i += 2; break;
      case 1: p.lineTo(a[i], a[i + 1]); i += 2; break;
      case 2: p.quadraticCurveTo(a[i], a[i + 1], a[i + 2], a[i + 3]); i += 4; break;
      case 3: p.bezierCurveTo(a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]); i += 6; break;
      case 4: p.closePath(); break;
      case 5: p.rect(a[i], a[i + 1], a[i + 2] - a[i], a[i + 3] - a[i + 1]); i += 4; break;
      case 6: { const [l, t, r, b] = [a[i], a[i + 1], a[i + 2], a[i + 3]]; const ccw = a[i + 6] === 1;
        p.moveTo(r, (t + b) / 2); p.ellipse((l + r) / 2, (t + b) / 2, Math.abs(r - l) / 2, Math.abs(b - t) / 2, 0, 0, Math.PI * 2, ccw); p.closePath(); i += 7; break; }
      case 7: arc(a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5], a[i + 6] === 1); i += 7; break;
      case 8: if (p.roundRect) p.roundRect(a[i], a[i + 1], a[i + 2] - a[i], a[i + 3] - a[i + 1], [Math.max(0, Math.min(a[i + 4], Math.abs(a[i + 2] - a[i]) / 2))]); else p.rect(a[i], a[i + 1], a[i + 2] - a[i], a[i + 3] - a[i + 1]); i += 6; break;
      default: i = a.length;
    }
  }
  return p;
}
// color-filtered copies of images, cached per source image
const filtered = new WeakMap();
function filterImage(img, f) {
  const key = f.m ? Array.prototype.join.call(f.m, ',') : f.pc + f.pm;
  let m = img.getContext ? null : filtered.get(img);
  if (m && m.has(key)) return m.get(key);
  const w = img.width, h = img.height, c = newCanvas(w, h), x = ctxOf(c);
  if (f.m) {
    x.drawImage(img, 0, 0);
    const id = x.getImageData(0, 0, w, h), px = id.data, M = f.m;
    for (let i = 0; i < px.length; i += 4) {
      const r = px[i], g = px[i + 1], b = px[i + 2], a = px[i + 3];
      px[i] = M[0] * r + M[1] * g + M[2] * b + M[3] * a + M[4];
      px[i + 1] = M[5] * r + M[6] * g + M[7] * b + M[8] * a + M[9];
      px[i + 2] = M[10] * r + M[11] * g + M[12] * b + M[13] * a + M[14];
      px[i + 3] = M[15] * r + M[16] * g + M[17] * b + M[18] * a + M[19];
    }
    x.putImageData(id, 0, 0);
  } else {
    const col = css(f.pc);
    x.drawImage(img, 0, 0);
    switch (f.pm) {
      case 'SRC_ATOP': case 'SRC_IN': x.globalCompositeOperation = 'source-in'; x.fillStyle = col; x.fillRect(0, 0, w, h); break;
      case 'MULTIPLY': x.globalCompositeOperation = 'multiply'; x.fillStyle = col; x.fillRect(0, 0, w, h);
        x.globalCompositeOperation = 'destination-in'; x.drawImage(img, 0, 0); break;
      case 'SRC': x.clearRect(0, 0, w, h); x.fillStyle = col; x.fillRect(0, 0, w, h); break;
      case 'CLEAR': x.clearRect(0, 0, w, h); break;
      case 'DST_IN': x.globalCompositeOperation = 'destination-in'; x.fillStyle = col; x.fillRect(0, 0, w, h); break;
      case 'SCREEN': x.globalCompositeOperation = 'screen'; x.fillStyle = col; x.fillRect(0, 0, w, h);
        x.globalCompositeOperation = 'destination-in'; x.drawImage(img, 0, 0); break;
      default:
        if (f.pm && f.pm.startsWith('BLEND:')) {   // a blend mode color filter: blended, kept within the image's alpha
          x.globalCompositeOperation = f.pm.slice(6); x.fillStyle = col; x.fillRect(0, 0, w, h);
          x.globalCompositeOperation = 'destination-in'; x.drawImage(img, 0, 0);
        } else { x.globalCompositeOperation = 'source-atop'; x.fillStyle = col; x.fillRect(0, 0, w, h); }
    }
    x.globalCompositeOperation = 'source-over';
  }
  if (!img.getContext) { if (!m) filtered.set(img, (m = new Map())); m.set(key, c); }
  return c;
}

HW.cv = {
  newPaint: () => ({ color: 0xff000000, css: '#000000', style: 0, w: 0, size: 12, font: '12px sans-serif', align: 0, sr: 0, sdx: 0, sdy: 0, sc: 0, cap: 0, join: 0, flags: 0, scaleX: 1, met: ROBOTO }),
  setPaint(p, color, style, w, size, family, bold, italic, align, sr, sdx, sdy, sc, cap, join, flags, scaleX) {
    p.color = color >>> 0; p.css = css(color); p.style = style; p.w = w; p.size = size;
    p.font = `${italic ? 'italic ' : ''}${bold ? 'bold ' : ''}${size}px ${cssFamily(family)}`;
    p.align = align; p.sr = sr; p.sdx = sdx; p.sdy = sdy; p.sc = sc >>> 0; p.cap = cap; p.join = join; p.flags = flags; p.scaleX = scaleX || 1;
    p.met = metricsFor(family);
    p.underline = (flags & 8) !== 0; p.strike = (flags & 16) !== 0;
  },
  setSpacing(p, ls, ws) { p.ls = ls; p.ws = ws; },
  path: (a) => buildPath(a),
  setMatrix: (c, a, b, cc, d, e, f) => setTransformBase(c, a, b, cc, d, e, f),
  getMatrix(c) {
    const t = c.getTransform(), B = c.__base;
    if (!B) return new Float32Array([t.a, t.b, t.c, t.d, t.e, t.f]);
    const ib = new DOMMatrix(B).inverse().multiply(t);
    return new Float32Array([ib.a, ib.b, ib.c, ib.d, ib.e, ib.f]);
  },
  clipRect(c, l, t, r, b, op) {
    if (op === 2 || op === 3) return;   // UNION / XOR: can't grow a canvas clip
    const p = new Path2D();
    if (op === 0 || op === 4) {
      const big = 1e6;
      p.rect(-big, -big, 2 * big, 2 * big);
      p.rect(l, t, r - l, b - t);
      c.clip(p, 'evenodd');
    } else { p.rect(l, t, Math.max(0, r - l), Math.max(0, b - t)); c.clip(p); }
  },
  /** a region of the page's GL canvas (kept between frames) drawn into a 2D context: PixelCopy of a GL surface */
  drawGL(c, sx, sy, sw, sh, dw, dh) { c.save(); c.setTransform(1, 0, 0, 1, 0, 0); c.drawImage(glCanvas, sx, sy, sw, sh, 0, 0, dw, dh); c.restore(); },
  clipPath(c, path, eo, op) {
    if (op === 2 || op === 3) return;
    if (op === 0 || op === 4) {
      const p = new Path2D(); const big = 1e6;
      p.rect(-big, -big, 2 * big, 2 * big); p.addPath(path);
      c.clip(p, 'evenodd');
    } else c.clip(path, eo ? 'evenodd' : 'nonzero');
  },
  color(c, col, mode) {
    c.save();
    c.setTransform(1, 0, 0, 1, 0, 0);
    const w = c.canvas.width, h = c.canvas.height;
    const m = MODES[mode] || 'SRC_OVER';
    if (m === 'CLEAR' || (m === 'SRC' && (col >>> 24) === 0)) c.clearRect(0, 0, w, h);
    else {
      if (m === 'SRC') c.clearRect(0, 0, w, h);
      else c.globalCompositeOperation = COMPOSITE[m];
      c.fillStyle = css(col);
      c.fillRect(0, 0, w, h);
    }
    c.restore();
  },
  rect(c, l, t, r, b, p) {
    paintShape(c, p, (stroke) => stroke ? c.strokeRect(l, t, r - l, b - t) : c.fillRect(l, t, r - l, b - t));
  },
  rrect(c, l, t, r, b, rx, ry, p) {
    const path = new Path2D();
    if (path.roundRect) path.roundRect(l, t, r - l, b - t, [{ x: Math.max(0, Math.min(rx, Math.abs(r - l) / 2)), y: Math.max(0, Math.min(ry, Math.abs(b - t) / 2)) }]);
    else path.rect(l, t, r - l, b - t);
    paintShape(c, p, (stroke) => stroke ? c.stroke(path) : c.fill(path));
  },
  arc(c, l, t, r, b, start, sweep, useCenter, p) {
    const path = new Path2D(), cx = (l + r) / 2, cy = (t + b) / 2;
    const s = (start * Math.PI) / 180, e = ((start + sweep) * Math.PI) / 180;
    if (useCenter) path.moveTo(cx, cy);
    path.ellipse(cx, cy, Math.abs(r - l) / 2, Math.abs(b - t) / 2, 0, s, e, sweep < 0);
    if (useCenter) path.closePath();
    if (Math.abs(sweep) >= 360) path.closePath();
    paintShape(c, p, (stroke) => stroke ? c.stroke(path) : c.fill(path));
  },
  lines(c, pts, p) {
    const path = new Path2D();
    for (let i = 0; i + 3 < pts.length; i += 4) { path.moveTo(pts[i], pts[i + 1]); path.lineTo(pts[i + 2], pts[i + 3]); }
    const st = p.style; p.style = 1;
    paintShape(c, p, () => c.stroke(path));
    p.style = st;
  },
  points(c, pts, p) {
    applyCommon(c, p);
    c.fillStyle = p.css;
    const w = p.w > 0 ? p.w : 1;
    for (let i = 0; i + 1 < pts.length; i += 2) {
      if (p.cap === 1) { c.beginPath(); c.arc(pts[i], pts[i + 1], w / 2, 0, Math.PI * 2); c.fill(); }
      else c.fillRect(pts[i] - w / 2, pts[i + 1] - w / 2, w, w);
    }
  },
  path2d(c, path, eo, p) {
    paintShape(c, p, (stroke) => stroke ? c.stroke(path) : c.fill(path, eo ? 'evenodd' : 'nonzero'));
  },
  image(c, img, sx, sy, sw, sh, dx, dy, dw, dh, p) {
    if (!img || sw <= 0 || sh <= 0 || dw === 0 || dh === 0) return;
    const pa = p ? ((p.color >>> 24) & 255) / 255 : 1;
    if (pa <= 0) return;
    if (p && p.filter) img = filterImage(img, p.filter);
    const ga = c.globalAlpha;
    if (pa < 1) c.globalAlpha = ga * pa;
    c.imageSmoothingEnabled = !p || (p.flags & 2) !== 0 || (c.__base != null && c.__base[0] !== 1);
    if (p) applyCommon(c, p);
    // keep the source rectangle inside the image (drawImage rejects/clamps differently)
    if (sx < 0) { dx -= (sx * dw) / sw; dw += (sx * dw) / sw; sw += sx; sx = 0; }
    if (sy < 0) { dy -= (sy * dh) / sh; dh += (sy * dh) / sh; sh += sy; sy = 0; }
    if (sx + sw > img.width) { const k = img.width - sx; dw = (dw * k) / sw; sw = k; }
    if (sy + sh > img.height) { const k = img.height - sy; dh = (dh * k) / sh; sh = k; }
    if (sw > 0 && sh > 0) c.drawImage(img, sx, sy, sw, sh, dx, dy, dw, dh);
    c.globalAlpha = ga;
    c.globalCompositeOperation = 'source-over';
  },
  text(c, s, x, y, p) {
    c.font = p.font;
    spacing(c, p);
    c.textAlign = ALIGNS[p.align];
    c.textBaseline = 'alphabetic';
    const sx = p.scaleX;
    if (sx !== 1) { c.save(); c.translate(x, y); c.scale(sx, 1); x = 0; y = 0; }
    paintShape(c, p, (stroke) => stroke ? c.strokeText(s, x, y) : c.fillText(s, x, y));
    if (p.underline || p.strike) {
      const w = c.measureText(s).width, x0 = p.align === 1 ? x - w / 2 : p.align === 2 ? x - w : x;
      c.fillStyle = p.css;
      const th = Math.max(1, p.size / 18);
      if (p.underline) c.fillRect(x0, y + p.size * 0.11, w, th);
      if (p.strike) c.fillRect(x0, y - p.size * 0.28, w, th);
    }
    if (sx !== 1) c.restore();
  },
  measure(p, s) { measureCtx.font = p.font; spacing(measureCtx, p); return measureCtx.measureText(s).width * p.scaleX; },
  metric(p, i) { return p.met[i] * p.size; },
  widths(p, s) {
    measureCtx.font = p.font;
    spacing(measureCtx, p);
    const out = new Float32Array(s.length);
    let prev = 0;
    // cumulative measuring keeps kerning and surrogate pairs consistent with whole-string measure
    for (let i = 0; i < s.length; i++) {
      const code = s.charCodeAt(i);
      if (code >= 0xd800 && code < 0xdc00 && i + 1 < s.length) { const w = measureCtx.measureText(s.slice(0, i + 2)).width; out[i] = (w - prev) * p.scaleX; out[i + 1] = 0; prev = w; i++; continue; }
      const w = measureCtx.measureText(s.slice(0, i + 1)).width;
      out[i] = (w - prev) * p.scaleX; prev = w;
    }
    return out;
  },
};

// ------------------------------------------------------------------ input: pointer and keys
function toLogical(e) {
  const r = uiCanvas.getBoundingClientRect();
  return [((e.clientX - r.left) / r.width) * W, ((e.clientY - r.top) / r.height) * H];
}
const activePointers = new Set();
const TOOL = { touch: 1, pen: 2, mouse: 3 };
const pointerTool = (e) => (e.pointerType === 'pen' && e.buttons & 32 ? 4 : TOOL[e.pointerType] || 1);   // eraser: a pen's button 5
const pointerPressure = (e) => (e.pointerType === 'pen' ? e.pressure : e.pointerType === 'mouse' ? (e.buttons ? 1 : 0) : 1);
uiCanvas.addEventListener('pointerdown', (e) => {
  if (!HW.java) return;
  unlockAudio();
  unlockSensors();
  e.preventDefault();
  try { uiCanvas.setPointerCapture(e.pointerId); } catch {}
  if (activePointers.has(e.pointerId)) return;   // another mouse button on a held pointer
  activePointers.add(e.pointerId);
  const [x, y] = toLogical(e);
  HW.java.onPointer(0, e.pointerId & 0xffff, x, y, pointerPressure(e), pointerTool(e), e.pointerType === 'mouse' ? e.buttons : 0);
});
uiCanvas.addEventListener('pointermove', (e) => {
  if (!HW.java) return;
  if (!activePointers.has(e.pointerId)) {
    if (e.pointerType === 'mouse') { const [x, y] = toLogical(e); HW.java.onHover(7, x, y); }
    return;
  }
  const evs = e.getCoalescedEvents ? e.getCoalescedEvents() : [];
  const now = performance.now();
  for (let k = 0; k + 1 < evs.length; k++) {
    const [hx, hy] = toLogical(evs[k]);
    HW.java.onPointerSample(e.pointerId & 0xffff, hx, hy, Math.max(0, now - evs[k].timeStamp));
  }
  const last = evs.length ? evs[evs.length - 1] : e;
  const [x, y] = toLogical(last);
  HW.java.onPointer(2, e.pointerId & 0xffff, x, y, pointerPressure(last), pointerTool(e), e.pointerType === 'mouse' ? e.buttons : 0);
});
const up = (cancel) => (e) => {
  if (!HW.java || !activePointers.has(e.pointerId)) return;
  if (!cancel && e.pointerType === 'mouse' && e.buttons) return;   // a button released while others are held
  activePointers.delete(e.pointerId);
  const [x, y] = toLogical(e);
  HW.java.onPointer(cancel ? 3 : 1, e.pointerId & 0xffff, x, y, pointerPressure(e), pointerTool(e), e.pointerType === 'mouse' ? e.buttons : 0);
};
uiCanvas.addEventListener('pointerup', up(false));
uiCanvas.addEventListener('pointercancel', up(true));
uiCanvas.addEventListener('pointerleave', (e) => { if (HW.java && e.pointerType === 'mouse' && !activePointers.has(e.pointerId)) { const [x, y] = toLogical(e); HW.java.onHover(10, x, y); } });
uiCanvas.addEventListener('contextmenu', (e) => e.preventDefault());
// the mouse wheel: AXIS_VSCROLL / AXIS_HSCROLL, one unit per notch (positive vertical: away from the user)
uiCanvas.addEventListener('wheel', (e) => {
  if (!HW.java) return;
  if (e.ctrlKey) return;   // browser zoom
  e.preventDefault();
  const unit = e.deltaMode === 1 ? 3 : e.deltaMode === 2 ? 1 : 100;
  const [x, y] = toLogical(e);
  HW.java.onScroll(x, y, e.deltaX / unit, -e.deltaY / unit);
}, { passive: false });
// keys by physical position (KeyboardEvent.code), as Android's Generic.kl maps a USB keyboard; Escape is Back
const CODES = { Escape: 4, BrowserBack: 4, ContextMenu: 82, F1: 82, Enter: 66, NumpadEnter: 160, Backspace: 67, Delete: 112, Tab: 61, Space: 62,
  ArrowUp: 19, ArrowDown: 20, ArrowLeft: 21, ArrowRight: 22, Home: 122, End: 123, PageUp: 92, PageDown: 93, Insert: 124,
  ShiftLeft: 59, ShiftRight: 60, ControlLeft: 113, ControlRight: 114, AltLeft: 57, AltRight: 58, MetaLeft: 117, MetaRight: 118,
  CapsLock: 115, NumLock: 143, ScrollLock: 116, Pause: 121, PrintScreen: 120,
  Minus: 69, Equal: 70, BracketLeft: 71, BracketRight: 72, Backslash: 73, Semicolon: 74, Quote: 75, Backquote: 68, Comma: 55, Period: 56, Slash: 76,
  NumpadDivide: 154, NumpadMultiply: 155, NumpadSubtract: 156, NumpadAdd: 157, NumpadDecimal: 158, NumpadComma: 159, NumpadEqual: 161,
  NumpadParenLeft: 162, NumpadParenRight: 163,
  AudioVolumeUp: 24, AudioVolumeDown: 25, AudioVolumeMute: 164, MediaPlayPause: 85, MediaStop: 86, MediaTrackNext: 87, MediaTrackPrevious: 88 };
for (let i = 0; i < 26; i++) CODES['Key' + String.fromCharCode(65 + i)] = 29 + i;
for (let i = 0; i < 10; i++) { CODES['Digit' + i] = 7 + i; CODES['Numpad' + i] = 144 + i; }
for (let i = 2; i <= 12; i++) CODES['F' + i] = 130 + i;
const META = { ShiftLeft: 0x41, ShiftRight: 0x81, ControlLeft: 0x3000, ControlRight: 0x5000, AltLeft: 0x12, AltRight: 0x22, MetaLeft: 0x30000, MetaRight: 0x50000 };
const heldModifiers = new Set();
function metaState(e) {
  let m = 0;
  for (const c of heldModifiers) m |= META[c];
  if (e.shiftKey && !(m & 1)) m |= 0x41;
  if (e.ctrlKey && !(m & 0x1000)) m |= 0x3000;
  if (e.altKey && !(m & 2)) m |= 0x12;
  if (e.metaKey && !(m & 0x10000)) m |= 0x30000;
  if (e.getModifierState) {
    if (e.getModifierState('CapsLock')) m |= 0x100000;
    if (e.getModifierState('NumLock')) m |= 0x200000;
    if (e.getModifierState('ScrollLock')) m |= 0x400000;
  }
  return m;
}
const browserKey = (e) => e.code === 'F5' || e.code === 'F11' || e.code === 'F12' || ((e.ctrlKey || e.metaKey) && /^Key[RWTLNQ]$|^Digit/.test(e.code))
  || ((e.ctrlKey || e.metaKey) && e.shiftKey && e.code === 'KeyI');
function keyEvent(down) {
  return (e) => {
    if (!HW.java || inputEl && document.activeElement === inputEl) return;
    if (META[e.code]) { if (down) heldModifiers.add(e.code); else heldModifiers.delete(e.code); }
    const code = CODES[e.code] != null ? CODES[e.code] : e.key === 'Escape' ? 4 : undefined;
    if (code == null || browserKey(e)) return;
    e.preventDefault();
    HW.java.onKey(code, down, e.repeat ? 1 : 0, metaState(e));
  };
}
window.addEventListener('keydown', keyEvent(true));
window.addEventListener('keyup', keyEvent(false));
window.addEventListener('blur', () => heldModifiers.clear());
// the legacy menu button (the navigation bar's overflow): shown while the top activity has an options menu
const menuBtn = document.getElementById('menu');
HW.menuButton = (v) => { if (menuBtn) menuBtn.style.display = v ? 'block' : 'none'; };
if (menuBtn) {
  menuBtn.addEventListener('pointerdown', (e) => e.stopPropagation());
  menuBtn.addEventListener('click', (e) => { e.preventDefault(); if (HW.java) { HW.java.onKey(82, true, 0, 0); HW.java.onKey(82, false, 0, 0); } });
}
document.addEventListener('visibilitychange', () => {
  const vis = document.visibilityState === 'visible';
  if (!vis) flushFiles();
  if (HW.java) HW.java.onVisibility(vis);
});

// ------------------------------------------------------------------ soft keyboard: a DOM text field over the EditText
let inputEl = null, inputPlace = null, inputSuppressBlur = false;
function placeInput() {
  if (!inputEl || !inputPlace) return;
  const [x, y, w, h] = inputPlace;
  Object.assign(inputEl.style, { left: x * cssScale + 'px', top: y * cssScale + 'px', width: Math.max(8, w) * cssScale + 'px', height: Math.max(8, h) * cssScale + 'px' });
}
let lastSel = '';
/** the field's selection to Java when it changed (with the text first, so offsets match) */
function reportSel() {
  if (!inputEl || inputEl.selectionStart == null) return;
  const k = inputEl.selectionStart + ',' + inputEl.selectionEnd;
  if (k === lastSel) return;
  lastSel = k;
  if (HW.java.onSelection) HW.java.onSelection(inputEl.selectionStart, inputEl.selectionEnd);
}
HW.input = {
  show(x, y, w, h, text, hint, size, color, max, flags, gravity, family) {
    const multi = (flags & 2) !== 0;
    if (inputEl && (inputEl.tagName === 'TEXTAREA') !== multi) HW.input.hide();
    if (!inputEl) {
      inputEl = document.createElement(multi ? 'textarea' : 'input');
      inputEl.className = 'hw-input';
      inputEl.addEventListener('input', () => { HW.java.onText(inputEl.value, 0); reportSel(); });
      for (const ev of ['select', 'keyup', 'mouseup', 'touchend']) inputEl.addEventListener(ev, reportSel);
      inputEl.addEventListener('keydown', (e) => {
        e.stopPropagation();
        if (e.key === 'Enter' && inputEl.tagName === 'INPUT') { e.preventDefault(); HW.java.onText(inputEl.value, 1); }
        else if (e.key === 'Escape') { e.preventDefault(); HW.java.onText(inputEl.value, 2); }
        else if (!e.ctrlKey && !e.altKey && !e.metaKey && (e.key === 'Tab' || (inputEl.tagName === 'INPUT' && (e.key === 'ArrowUp' || e.key === 'ArrowDown')))) {
          // focus navigation out of the field (Tab; up/down in a single-line field), as the key would on a device
          e.preventDefault();
          const code = e.key === 'Tab' ? 61 : e.key === 'ArrowUp' ? 19 : 20, m = metaState(e);
          HW.java.onText(inputEl.value, 0);
          HW.java.onKey(code, true, e.repeat ? 1 : 0, m);
          HW.java.onKey(code, false, 0, m);
        }
      });
      inputEl.addEventListener('keyup', (e) => e.stopPropagation());
      inputEl.addEventListener('blur', () => { if (!inputSuppressBlur && inputEl) HW.java.onText(inputEl.value, 2); });
      stage.appendChild(inputEl);
      overlaysToPlace.add(placeInput);
    }
    if (inputEl.tagName === 'INPUT') inputEl.type = flags & 1 ? 'password' : flags & 8 ? 'email' : 'text';
    inputEl.inputMode = flags & 4 ? 'numeric' : 'text';
    inputEl.value = text;
    inputEl.placeholder = hint || '';
    if (max > 0 && max < 100000) inputEl.maxLength = max; else inputEl.removeAttribute('maxlength');
    const hg = gravity & 7, vg = gravity & 0x70;
    Object.assign(inputEl.style, {
      font: `${size * cssScale}px ${cssFamily(family)}`, color: css(color),
      textAlign: hg === 1 ? 'center' : hg === 5 ? 'right' : 'left',
    });
    inputEl.style.alignContent = vg === 0x10 ? 'center' : vg === 0x50 ? 'end' : 'start';
    inputPlace = [x, y, w, h];
    placeInput();
    inputEl.focus({ preventScroll: true });
    try { inputEl.setSelectionRange(text.length, text.length); } catch {}
  },
  hide() {
    if (!inputEl) return;
    const el = inputEl;
    inputEl = null; inputPlace = null;
    overlaysToPlace.delete(placeInput);
    inputSuppressBlur = true;
    el.blur(); el.remove();
    inputSuppressBlur = false;
  },
  set(s) { if (inputEl && inputEl.value !== s) inputEl.value = s; },
  select(a, b) {
    if (!inputEl) return;
    const n = inputEl.value.length;
    a = Math.max(0, Math.min(a, n)); b = Math.max(0, Math.min(b, n));
    try { inputEl.setSelectionRange(Math.min(a, b), Math.max(a, b), a > b ? 'backward' : 'forward'); } catch {}
    lastSel = inputEl.selectionStart + ',' + inputEl.selectionEnd;
  },
};

// ------------------------------------------------------------------ WebView: iframes over the view
const webs = new Map();
const SANDBOX = 'allow-scripts allow-forms allow-popups allow-modals';
/** where an android_asset path is served, when the build put it beside the page (CONFIG.webAssets) */
function servedAsset(path) {
  const dirs = CONFIG.webAssets || [];
  return dirs.some((d) => path.startsWith(d)) ? new URL('android_asset/' + path, location.href).href : null;
}
/** the script a page gets first: scripts posted by its WebView (a page of another origin can't be reached
 *  otherwise), and (same origin) window.<name> for each JavaScript interface of its WebView */
function webBootstrap(id, w) {
  return '<script>(function(){addEventListener("message",function(e){if(e.source===parent&&e.data&&typeof e.data.a2wEval==="string")' +
    '{try{(0,eval)(e.data.a2wEval);}catch(x){console.warn("WebView script: "+x);}}});' +
    'var P;try{P=parent.HW&&parent.HW.web;}catch(x){}if(!P)return;P.install(' + id + ',window);})();</' + 'script>';
}
/** a same-origin page's window, or null */
function webWin(w) { try { const win = w.f.contentWindow; void win.document; return win; } catch { return null; } }
function webDoc(w) { const win = webWin(w); return win ? win.document : null; }
/** the message ports the app holds, by id */
const webPorts = new Map();
let webNextPort = 1;
function webPort(p) { const id = webNextPort++; webPorts.set(id, p); return id; }
function webTakePort(id) { const p = webPorts.get(id); webPorts.delete(id); return p; }
/** the page's caller of a console method: [url, line] from a stack (the first frame is the hook) */
function webCaller(stack) {
  const frames = [];
  for (const l of String(stack || '').split('\n')) {
    const m = /\(?((?:[a-z][\w+.-]*):[^\s()]*?):(\d+):(\d+)\)?\s*$/i.exec(l);
    if (m) frames.push([m[1], +m[2]]);
  }
  return frames[1] || null;
}
/** a console message's text: its arguments as strings, space-separated */
function webConsoleText(args) {
  return Array.prototype.map.call(args, (v) => { try { return typeof v === 'string' ? v : String(v); } catch { return Object.prototype.toString.call(v); } }).join(' ');
}
/** geolocation requests of pages waiting for the app's answer */
const webGeoAsks = new Map();
let webGeoNext = 1;
function webAskGeolocation(id, cb) { const r = webGeoNext++; webGeoAsks.set(r, cb); HW.java.webGeolocation(id, r); }
/** a navigation of the frame starts (scripts from Java wait for its page) / its document is set */
function webLoading(w) { w.loading = true; }
function webNavigate(w, set) { w.nav++; w.loading = true; set(); }
/** a page as the frame's document, its relative URLs resolving against base (a served android_asset URL) */
function webDocument(id, w, html, base) {
  const doc = new DOMParser().parseFromString(html, 'text/html');
  const head = doc.head || doc.documentElement.insertBefore(doc.createElement('head'), doc.documentElement.firstChild);
  if (base && !doc.querySelector('base[href]')) { const b = doc.createElement('base'); b.href = base; head.insertBefore(b, head.firstChild); }
  return '<!DOCTYPE html>' + doc.documentElement.outerHTML.replace(/<head([^>]*)>/i, (m) => m + webBootstrap(id, w));
}
HW.web = {
  create(id) {
    const f = document.createElement('iframe');
    f.className = 'hw-web';
    f.setAttribute('sandbox', SANDBOX);
    f.referrerPolicy = 'no-referrer';
    f.style.visibility = 'hidden';
    f.name = 'hw-web-' + id;
    const w = { f, rect: null, place: null, ifaces: new Set(), nav: 0, navDone: 0, loading: false, queued: [], scale: 1, hitType: 0 };
    f.addEventListener('load', () => {
      if (w.nav === 0) return;   // the new frame's own blank document
      if (w.navDone < w.nav) {
        w.navDone = w.nav; w.loading = false;
        for (const c of w.queued.splice(0)) HW.web.js(id, c, false);
      }
      // a same-origin page the frame navigated to by itself gets its interfaces and listeners now
      const win = webWin(w);
      if (win) HW.web.install(id, win);
      let url = f.dataset.url || 'about:blank', title = '';
      if (win) {
        try { const h = win.location.href; if (h && h !== 'about:srcdoc' && h !== 'about:blank') url = h; } catch {}
        try { title = win.document.title || ''; } catch {}
      }
      HW.java.onWeb(id, 1, url + '\n' + title);
    });
    f.addEventListener('error', () => HW.java.onWeb(id, 2, f.dataset.url || ''));
    stage.appendChild(f);
    // the zoom scales the frame: its page lays out in the view's size over the scale
    w.place = () => {
      if (!w.rect) return;
      const [x, y, ww, hh] = w.rect, z = w.scale;
      Object.assign(f.style, { left: x * cssScale + 'px', top: y * cssScale + 'px', width: ww * cssScale / z + 'px', height: hh * cssScale / z + 'px',
        transform: z === 1 ? '' : 'scale(' + z + ')', transformOrigin: '0 0' });
    };
    overlaysToPlace.add(w.place);
    webs.set(id, w);
  },
  remove(id) { const w = webs.get(id); if (w) { overlaysToPlace.delete(w.place); w.f.remove(); webs.delete(id); } },
  url(id, u) {
    const w = webs.get(id); if (!w) return;
    w.f.dataset.url = u;
    webLoading(w);
    if (/^file:\/\/\/android_asset\//.test(u)) {
      const path = u.slice('file:///android_asset/'.length);
      const served = servedAsset(path.split(/[?#]/)[0]);
      if (served) {
        // the app's own page, served beside this one: same origin, so its requests, scripts and the app's
        // JavaScript interfaces work as in a WebView
        HW.apk.bytes('assets/' + path.split(/[?#]/)[0]).then((b) => webNavigate(w, () => {
          w.f.setAttribute('sandbox', SANDBOX + ' allow-same-origin');
          w.f.srcdoc = webDocument(id, w, b ? new TextDecoder().decode(b) : '', served);
        }));
      } else {
        w.f.setAttribute('sandbox', SANDBOX);
        assetPage(path).then((h) => webNavigate(w, () => { w.f.srcdoc = webDocument(id, w, h, null); }));
      }
    } else if (/^https?:/i.test(u)) webNavigate(w, () => { w.f.setAttribute('sandbox', SANDBOX); w.f.removeAttribute('srcdoc'); w.f.src = u; });
    else webNavigate(w, () => { w.f.srcdoc = ''; });
  },
  /** postUrl: a form POST of the url-encoded body into the frame */
  post(id, u, body) {
    const w = webs.get(id); if (!w) return;
    w.f.dataset.url = u;
    const decode = (x) => { try { return decodeURIComponent(x.replace(/\+/g, ' ')); } catch { return x; } };
    webNavigate(w, () => {
      w.f.setAttribute('sandbox', SANDBOX);
      w.f.removeAttribute('srcdoc');
      const form = document.createElement('form');
      form.method = 'POST'; form.action = u; form.target = w.f.name; form.style.display = 'none';
      for (const pair of body.split('&')) {
        if (!pair) continue;
        const i = pair.indexOf('=');
        const input = document.createElement('input');
        input.type = 'hidden'; input.name = decode(i < 0 ? pair : pair.slice(0, i)); input.value = i < 0 ? '' : decode(pair.slice(i + 1));
        form.appendChild(input);
      }
      document.body.appendChild(form);
      form.submit();
      form.remove();
    });
  },
  stop(id) { const w = webs.get(id); const win = w && webWin(w); if (win) try { win.stop(); } catch {} },
  loading(id) { const w = webs.get(id); return !!(w && w.loading); },
  /** a same-origin page's window: the app's JavaScript interfaces, its links (shouldOverrideUrlLoading) and touches */
  install(id, win) {
    const w = webs.get(id); if (!w || win.__a2w) return;
    win.__a2w = true;
    for (const n of w.ifaces) {
      win[n] = new win.Proxy({}, { get: (t, m) => {
        if (typeof m !== 'string' || m === 'then' || m === 'toJSON') return undefined;
        return function () { return HW.web.call(id, n, m, Array.prototype.slice.call(arguments)); };
      } });
    }
    const doc = win.document;
    doc.addEventListener('click', (e) => {
      if (e.defaultPrevented || e.button !== 0) return;
      const a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
      if (!a) return;
      const t = a.getAttribute('target');
      if (t && t !== '_self') return;
      const h = a.href;
      if (!h || /^javascript:/i.test(h)) return;
      if (h.split('#')[0] === win.location.href.split('#')[0] && h.indexOf('#') >= 0) return;   // in-page anchor
      if (HW.java.webShouldOverride(id, h)) { e.preventDefault(); return; }
      w.f.dataset.url = h; w.nav++; w.loading = true;
    });
    doc.addEventListener('pointerdown', (e) => HW.web.touch(id, e.target), true);
    // the console and uncaught errors reach WebChromeClient.onConsoleMessage
    const con = win.console, levels = { log: 1, info: 1, warn: 2, error: 3, debug: 4 };
    for (const k of Object.keys(levels)) {
      const orig = con[k];
      if (typeof orig !== 'function') continue;
      con[k] = function () {
        try { orig.apply(con, arguments); } catch {}
        const at = webCaller(new Error().stack) || ['', 0];
        HW.java.onWebConsole(id, levels[k], webConsoleText(arguments), at[0], at[1]);
      };
    }
    win.addEventListener('error', (e) => {
      if (!e || typeof e.message !== 'string' || !e.message) return;
      HW.java.onWebConsole(id, 3, /^Uncaught/.test(e.message) ? e.message : 'Uncaught ' + e.message, e.filename || '', e.lineno | 0);
    });
    // alert, confirm and prompt go to the WebChromeClient (the browser's own dialog when it doesn't handle one)
    const nAlert = win.alert, nConfirm = win.confirm, nPrompt = win.prompt;
    const dlg = (kind, m, d) => HW.java.webDialog(id, kind, m === undefined ? '' : String(m), d === undefined || d === null ? '' : String(d));
    win.alert = function (m) { if (dlg(0, m) === '!') nAlert.call(win, m); };
    win.confirm = function (m) { const r = dlg(1, m); return r === '!' ? nConfirm.call(win, m) : r === '1'; };
    win.prompt = function (m, d) { const r = dlg(2, m, d); return r === '!' ? nPrompt.call(win, m, d) : r == null ? null : r.slice(1); };
    // geolocation asks the app first (GeolocationPermissions, WebChromeClient.onGeolocationPermissionsShowPrompt)
    const geo = win.navigator.geolocation;
    if (geo) {
      const get = geo.getCurrentPosition.bind(geo), watch = geo.watchPosition.bind(geo), clear = geo.clearWatch.bind(geo);
      const denied = (e) => { if (typeof e === 'function') e({ code: 1, message: 'User denied Geolocation', PERMISSION_DENIED: 1, POSITION_UNAVAILABLE: 2, TIMEOUT: 3 }); };
      const watches = new Map();
      let next = 1;
      geo.getCurrentPosition = function (ok, err, o) { webAskGeolocation(id, (allow) => (allow ? get(ok, err, o) : denied(err))); };
      geo.watchPosition = function (ok, err, o) {
        const n = next++;
        watches.set(n, null);
        webAskGeolocation(id, (allow) => {
          if (!watches.has(n)) return;
          if (allow) watches.set(n, watch(ok, err, o)); else { watches.delete(n); denied(err); }
        });
        return n;
      };
      geo.clearWatch = function (n) { const r = watches.get(n); watches.delete(n); if (r != null) clear(r); };
    }
    // document.cookie is the WebView's cookie jar (CookieManager) for its URL
    try {
      Object.defineProperty(doc, 'cookie', { configurable: true, get: () => HW.java.webCookie(id) || '', set: (v) => { HW.java.webSetCookie(id, String(v)); } });
    } catch {}
  },
  /** the app's answer to a page's geolocation request */
  geoAnswer(r, allow) {
    const cb = webGeoAsks.get(r);
    webGeoAsks.delete(r);
    if (cb) try { cb(!!allow); } catch (e) { HW.log(5, 'W/WebView: geolocation callback: ' + e); }
  },
  /** what a touch landed on, for getHitTestResult */
  touch(id, el) {
    const w = webs.get(id); if (!w || !el || !el.closest) return;
    const a = el.closest('a[href]'), img = el.closest('img');
    let type = 0, extra = '';
    if (a && /^tel:/i.test(a.href)) { type = 2; extra = decodeURIComponent(a.href.slice(4)); }
    else if (a && /^mailto:/i.test(a.href)) { type = 4; extra = decodeURIComponent(a.href.slice(7)); }
    else if (a && /^geo:/i.test(a.href)) { type = 3; extra = decodeURIComponent(a.href.slice(4)); }
    else if (a && img) { type = 8; extra = img.src; }
    else if (a) { type = 7; extra = a.href; }
    else if (img) { type = 5; extra = img.src; }
    else if (el.closest('input,textarea,select,[contenteditable=""],[contenteditable="true"]')) type = 9;
    Object.assign(w, { hitType: type, hitExtra: extra, hitUrl: a ? a.href : '', hitTitle: a ? (a.title || a.textContent.trim()) : '', hitSrc: img ? img.src : '' });
  },
  hit(id) { const w = webs.get(id); return w ? (w.hitType | 0) + '|' + (w.hitExtra || '') : '0|'; },
  focusNode(id) { const w = webs.get(id); return w ? [w.hitUrl || '', w.hitTitle || '', w.hitSrc || ''].join('|') : '||'; },
  hasImages(id) { const w = webs.get(id); const d = w && webDoc(w); return !!(d && d.images && d.images.length); },
  zoom(id, s) { const w = webs.get(id); if (w) { w.scale = s; w.place(); } },
  /** WebView.setBackgroundColor: the color under the page (the frame's own background; white by default) */
  baseColor(id, c) {
    const w = webs.get(id); if (!w) return;
    w.f.style.background = 'rgba(' + ((c >>> 16) & 255) + ',' + ((c >>> 8) & 255) + ',' + (c & 255) + ',' + ((c >>> 24) / 255).toFixed(3) + ')';
  },
  /** matches of the text in a same-origin page (case-insensitive) */
  find(id, t) {
    const w = webs.get(id); const d = w && webDoc(w); if (!d || !t) return 0;
    const hay = (d.body ? d.body.innerText : '').toLowerCase(), needle = t.toLowerCase();
    let n = 0, i = 0;
    while ((i = hay.indexOf(needle, i)) >= 0) { n++; i += needle.length; }
    try { d.getSelection().removeAllRanges(); } catch {}
    return n;
  },
  findNext(id, t, forward) { const w = webs.get(id); const win = w && webWin(w); if (win) try { win.find(t, false, !forward, true, false, false, false); } catch {} },
  clearFind(id) { const w = webs.get(id); const win = w && webWin(w); if (win) try { win.getSelection().removeAllRanges(); } catch {} },
  contentHeight(id) {
    const w = webs.get(id); const d = w && webDoc(w); if (!d) return -1;
    return Math.max(d.documentElement ? d.documentElement.scrollHeight : 0, d.body ? d.body.scrollHeight : 0);
  },
  /** half a page up or down (-1, 1), or to the top or bottom (-2, 2): whether it scrolled */
  page(id, how) {
    const w = webs.get(id); const win = w && webWin(w); if (!win) return false;
    const before = win.scrollY;
    if (how === -2) win.scrollTo(win.scrollX, 0);
    else if (how === 2) win.scrollTo(win.scrollX, win.document.documentElement ? win.document.documentElement.scrollHeight : 0);
    else win.scrollBy(0, how * win.innerHeight / 2);
    return win.scrollY !== before;
  },
  fling(id, vx, vy) { const w = webs.get(id); const win = w && webWin(w); if (win) win.scrollBy({ left: vx * 0.2, top: vy * 0.2, behavior: 'smooth' }); },
  network(id, up) { const w = webs.get(id); const win = w && webWin(w); if (win) try { win.dispatchEvent(new win.Event(up ? 'online' : 'offline')); } catch {} },
  print(id) { const w = webs.get(id); const win = w && webWin(w); if (win) try { win.print(); } catch {} },
  /** web message channels: ports by id, posted to the page or kept by the app */
  channel() { const c = new MessageChannel(); return [webPort(c.port1), webPort(c.port2)]; },
  postMessage(id, d, origin, ids) {
    const w = webs.get(id); if (!w) return;
    try { w.f.contentWindow.postMessage(d, origin, Array.from(ids, webTakePort).filter(Boolean)); } catch (e) { HW.log(5, 'W/WebView: postWebMessage: ' + e); }
  },
  portPost(port, d, ids) { const p = webPorts.get(port); if (p) p.postMessage(d, Array.from(ids, webTakePort).filter(Boolean)); },
  portClose(port) { const p = webPorts.get(port); if (p) { p.close(); webPorts.delete(port); } },
  portListen(port, on) {
    const p = webPorts.get(port); if (!p) return;
    p.onmessage = on ? (e) => HW.java.onWebPort(port, typeof e.data === 'string' ? e.data : JSON.stringify(e.data), e.ports.map(webPort).join(',')) : null;
  },
  /** loadDataWithBaseURL: a base under file:///android_asset/ that the build served makes the page same-origin */
  html(id, d, base) {
    const w = webs.get(id); if (!w) return;
    w.f.dataset.url = 'about:blank';
    w.f.removeAttribute('src');
    const served = base && /^file:\/\/\/android_asset\//.test(base) ? servedAsset(base.slice('file:///android_asset/'.length)) : null;
    webNavigate(w, () => {
      w.f.setAttribute('sandbox', SANDBOX + ' allow-same-origin');
      w.f.srcdoc = webDocument(id, w, d, served);
    });
  },
  iface(id, name, on) {
    const w = webs.get(id); if (!w) return;
    if (on) w.ifaces.add(name); else w.ifaces.delete(name);
  },
  /** a page calling a JavaScript interface */
  call(id, name, method, args) {
    let a;
    try { a = JSON.stringify(args); } catch { a = '[]'; }
    const r = HW.java.webJsCall(id, name, method, a);
    if (r == null || r === 'undefined') return undefined;
    try { return JSON.parse(r); } catch { return r; }
  },
  /** script from Java (loadUrl("javascript:..."), evaluateJavascript): run in the page; its value as JSON */
  js(id, code, urlEncoded) {
    const w = webs.get(id); if (!w) return 'null';
    if (urlEncoded) { try { code = decodeURIComponent(code); } catch {} }
    // a page still loading gets the script once it is there (an app's loadUrl("javascript:...") right after its page)
    if (w.loading) { w.queued.push(code); return 'null'; }
    const win = w.f.contentWindow;
    let ev;
    try { ev = win.eval; } catch {
      // a page of another origin: posted to its listener (no value comes back)
      try { win.postMessage({ a2wEval: code }, '*'); } catch (e) { HW.log(5, 'W/WebView: script not delivered: ' + e); }
      return 'null';
    }
    try {
      const j = JSON.stringify(ev.call(win, code));
      return j === undefined ? 'null' : j;
    } catch (e) {
      HW.log(5, 'W/WebView: script failed: ' + e);
      return 'null';
    }
  },
  place(id, x, y, ww, hh, v) {
    const w = webs.get(id); if (!w) return;
    w.rect = [x, y, ww, hh]; w.place();
    w.f.style.visibility = v ? 'visible' : 'hidden';
  },
};

/** a page from the APK's assets for a WebView: the scripts, style sheets and images it names by relative path are
 *  put in the page (the frame has no URL they could be resolved against) */
const MIME_BY_EXT = { png: 'image/png', jpg: 'image/jpeg', jpeg: 'image/jpeg', gif: 'image/gif', webp: 'image/webp', svg: 'image/svg+xml',
  mp3: 'audio/mpeg', ogg: 'audio/ogg', wav: 'audio/wav', m4a: 'audio/mp4', mp4: 'video/mp4', webm: 'video/webm', ttf: 'font/ttf', woff: 'font/woff' };
async function assetPage(path) {
  const page = await HW.apk.bytes('assets/' + path.split(/[?#]/)[0]);
  if (!page) return '';
  const doc = new DOMParser().parseFromString(new TextDecoder().decode(page), 'text/html');
  const dir = path.slice(0, path.lastIndexOf('/') + 1);
  const relative = (u) => u && !/^([a-z][\w+.-]*:|\/\/|#)/i.test(u);
  const asset = (u) => {
    const out = [];
    for (const p of (dir + u.split(/[?#]/)[0]).split('/')) { if (p === '..') out.pop(); else if (p && p !== '.') out.push(p); }
    return HW.apk.bytes('assets/' + out.join('/'));
  };
  const text = (b) => (b ? new TextDecoder().decode(b) : '');
  for (const e of doc.querySelectorAll('script[src]')) {
    const u = e.getAttribute('src');
    if (!relative(u)) continue;
    e.removeAttribute('src');
    e.textContent = text(await asset(u));
  }
  for (const e of doc.querySelectorAll('link[rel~="stylesheet"][href]')) {
    const u = e.getAttribute('href');
    if (!relative(u)) continue;
    const st = doc.createElement('style');
    st.textContent = text(await asset(u));
    e.replaceWith(st);
  }
  for (const e of doc.querySelectorAll('img[src], audio[src], video[src], source[src], input[src]')) {
    const u = e.getAttribute('src');
    if (!relative(u)) continue;
    const b = await asset(u);
    if (!b) continue;
    let bin = '';
    for (let i = 0; i < b.length; i += 0x8000) bin += String.fromCharCode.apply(null, b.subarray(i, i + 0x8000));
    e.setAttribute('src', 'data:' + (MIME_BY_EXT[u.split('.').pop().toLowerCase()] || 'application/octet-stream') + ';base64,' + btoa(bin));
  }
  return '<!DOCTYPE html>' + doc.documentElement.outerHTML;
}

// ------------------------------------------------------------------ audio: MediaPlayer on <audio>, SoundPool on Web Audio
let actx = null;
function audioCtx() { if (!actx) actx = new (window.AudioContext || window.webkitAudioContext)(); return actx; }
// the device volume (android.media.AudioManager's music stream): a gain every sound goes through
let masterGain = 1, masterNode = null;
function audioOut() {
  const ctx = audioCtx();
  if (!masterNode) { masterNode = ctx.createGain(); masterNode.gain.value = masterGain; masterNode.connect(ctx.destination); }
  return masterNode;
}
const pendingPlays = new Set();
let audioUnlocked = false;
function unlockAudio() {
  if (audioUnlocked) return;
  audioUnlocked = true;
  try { audioCtx().resume(); } catch {}
  for (const a of pendingPlays) a.play().catch(() => {});
  pendingPlays.clear();
}
window.addEventListener('keydown', unlockAudio);
const players = new Map();
let nextPlayer = 1;
const pools = new Map();   // sound id -> AudioBuffer (or promise)
const streams = new Map();
let nextStream = 1;
const tracks = new Map();
const recorders = new Map();
let nextRecorder = 1;
/** the microphone's stream (the browser asks the user the first time), unprocessed where the browser allows */
const recPre = new Map();   // recording session -> { aec, agc, ns } (enabled pre-processing effects)
function micStream(ch, sid) {
  if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) return Promise.reject(new Error('no microphone'));
  const pre = recPre.get(sid) || {};
  return navigator.mediaDevices.getUserMedia({ audio: { channelCount: ch, echoCancellation: !!pre.aec, noiseSuppression: !!pre.ns, autoGainControl: !!pre.agc } });
}
let nextTrack = 1;
let pageHidden = false;
/** a chunk's clock: the audio context's, or (while audio cannot play) the page's */
const trackNow = (c) => (c.real ? audioCtx().currentTime : performance.now() / 1000);
const trackFraction = (c) => Math.max(0, Math.min(1, (trackNow(c) - c.at) / c.dur));
function trackBuffer(t, pcm, n) {
  const buf = audioCtx().createBuffer(t.ch, n, t.rate);
  for (let c = 0; c < t.ch; c++) {
    const d = buf.getChannelData(c);
    for (let i = 0; i < n; i++) d[i] = pcm[i * t.ch + c] / 32768;
  }
  return buf;
}
/** the track's output: its left and right volumes (mono plays on both) */
function trackNode(t) {
  if (t.in) return t.in;
  const ctx = audioCtx();
  t.in = ctx.createGain();
  t.in.channelCount = 2; t.in.channelCountMode = 'explicit'; t.in.channelInterpretation = 'speakers';
  const sp = ctx.createChannelSplitter(2), m = ctx.createChannelMerger(2);
  t.gl = ctx.createGain(); t.gr = ctx.createGain();
  t.gl.gain.value = t.vol[0]; t.gr.gain.value = t.vol[1];
  t.in.connect(sp); sp.connect(t.gl, 0); sp.connect(t.gr, 1);
  t.gl.connect(m, 0, 0); t.gr.connect(m, 0, 1); m.connect(fxIn(t.session || 0));
  t.m = m;
  fxSends(t);
  capWire('t', t);
  return t.in;
}
// ---- playback capture (AudioPlaybackCaptureConfiguration): each capture is a bus the app's sources feed while the
// capture admits them (by usage: media, games and unknown ones only, and only those whose capture policy allows
// apps), recorded through a MediaStream as an AudioRecord records the microphone
const captures = new Map();
let nextCapture = 1;
function capOut(kind, o) { return kind === 't' ? o.m : kind === 'p' ? o.node : (o.pan || o.gain); }
function capAdmits(c, o) {
  if (o.policy !== undefined && o.policy !== 1) return false;
  const u = o.usage || 0;
  if (u !== 0 && u !== 1 && u !== 14) return false;
  if (c.none) return false;
  if (c.match.length && !c.match.includes(u)) return false;
  return !c.exclude.includes(u);
}
function capWire(kind, o) {
  if (!o || (!captures.size && !(o.capTaps && o.capTaps.size))) return;
  if (kind === 'p' && !o.node && captures.size) mpRoute(o);
  const out = capOut(kind, o);
  if (!out) return;
  o.capTaps = o.capTaps || new Map();
  for (const [id, bus] of [...o.capTaps]) if (!captures.has(id)) { try { out.disconnect(bus); } catch {} o.capTaps.delete(id); }
  for (const [id, c] of captures) {
    const want = capAdmits(c, o), has = o.capTaps.has(id);
    if (want && !has) { out.connect(c.bus); o.capTaps.set(id, c.bus); }
    else if (!want && has) { try { out.disconnect(c.bus); } catch {} o.capTaps.delete(id); }
  }
}
function capRewire() {
  for (const t of tracks.values()) capWire('t', t);
  for (const p of players.values()) capWire('p', p);
  for (const s of streams.values()) capWire('s', s);
}
// ---- audio effects (android.media.audiofx): each audio session's sources feed a chain of Web Audio nodes ending in the
// output (masterNode); session 0, the output mix, runs its chain between masterNode and the speakers. Auxiliary
// effects (reverbs on session 0) take sends from tracks and players and add their output to the mix. Visualizers
// listen to the end of their session's chain.
const fxSessions = new Map();   // session -> { in, effects: [] }
const fxs = new Map();          // effect id -> effect
let nextFx = 1;
function fxIn(sid) {
  if (!sid) return audioOut();
  let s = fxSessions.get(sid);
  if (!s) { s = { in: audioCtx().createGain(), effects: [] }; fxSessions.set(sid, s); s.in.connect(audioOut()); }
  return s.in;
}
function fxRewire(sid) {
  const ctx = audioCtx(), s = fxSessions.get(sid);
  if (!s) return;
  const head = sid === 0 ? audioOut() : s.in, dest = sid === 0 ? ctx.destination : audioOut();
  try { head.disconnect(); } catch {}
  for (const f of s.effects) if (f.insert) try { f.out.disconnect(); } catch {}
  let node = head;
  for (const f of s.effects) if (f.insert && f.enabled && f.in) { node.connect(f.in); node = f.out; }
  node.connect(dest);
  for (const f of s.effects) if (f.tap) node.connect(f.in);
  if (sid === 0) for (const f of s.effects) if (f.aux && f.out) { try { f.out.disconnect(); } catch {} f.out.connect(head); }
  // players play through the graph once their session (or the mix) has effects
  for (const p of players.values()) if (s.effects.length && (sid === 0 || p.session === sid)) mpRoute(p);
}
/** a track's or player's send to the auxiliary effect it is attached to */
function fxSends(t) {
  if (t.sendNode) { try { t.sendNode.disconnect(); } catch {} t.sendNode = null; }
  const f = t.aux ? fxs.get(t.aux) : null, from = t.m || t.node;
  if (!f || !f.in || !from) return;
  t.sendNode = audioCtx().createGain(); t.sendNode.gain.value = t.sendLevel || 0;
  from.connect(t.sendNode); t.sendNode.connect(f.in);
}
/** a player whose session (or the output mix) has effects, or that sends to an auxiliary one, goes through the graph */
function mpEffects(p) {
  const has = (sid) => (fxSessions.get(sid) || { effects: [] }).effects.length > 0;
  if (!p.node && (p.aux || has(0) || (p.session && has(p.session)))) mpRoute(p);
}
/** a player into the graph (a media element source; only same-origin and blob media, others would play silence) */
function mpRoute(p) {
  if (p.node) return;
  try {
    const src = p.a.currentSrc || p.a.src || '';
    if (!src || (!src.startsWith('blob:') && !src.startsWith('data:') && new URL(src, location.href).origin !== location.origin)) return;
    p.node = audioCtx().createMediaElementSource(p.a);
    p.node.connect(fxIn(p.session || 0));
    p.a.volume = p.vol ?? 1;
    fxSends(p);
    capWire('p', p);
  } catch (e) { HW.log(5, 'W/AudioEffect: player not routed: ' + e); }
}
function fxReverbIR(ctx, decayMs, hfRatio, density) {
  const rate = ctx.sampleRate, secs = Math.max(0.1, Math.min(7, decayMs / 1000)), len = Math.max(1, Math.round(rate * secs));
  const buf = ctx.createBuffer(2, len, rate);
  // high frequencies decay faster when the ratio is below 1: a low-pass on the tail, darker for smaller ratios
  const cutoff = 1500 + 18500 * Math.max(0, Math.min(1, hfRatio / 2000)), a = Math.exp(-2 * Math.PI * cutoff / rate);
  const sparse = 1 - Math.max(0, Math.min(1, density / 1000)) * 0.9;
  for (let c = 0; c < 2; c++) {
    const d = buf.getChannelData(c);
    let lp = 0;
    for (let i = 0; i < len; i++) {
      const env = Math.pow(10, -3 * (i / rate) / secs);
      const n = Math.random() < sparse ? (Math.random() * 2 - 1) : (Math.random() * 2 - 1) * 0.3;
      lp = a * lp + (1 - a) * n;
      d[i] = lp * env;
    }
  }
  return buf;
}
function fxCompressor(ctx, threshold, ratio, knee, attackMs, releaseMs) {
  const c = ctx.createDynamicsCompressor();
  c.threshold.value = Math.max(-100, Math.min(0, threshold));
  c.ratio.value = Math.max(1, Math.min(20, ratio || 1));
  c.knee.value = Math.max(0, Math.min(40, knee || 0));
  c.attack.value = Math.max(0, Math.min(1, (attackMs || 0) / 1000));
  c.release.value = Math.max(0, Math.min(1, (releaseMs || 0) / 1000));
  return c;
}
const dB = (v) => Math.pow(10, (v || 0) / 20);
/** builds an effect's nodes from its settings (some kinds anew each time) */
function fxBuild(f) {
  const ctx = audioCtx(), q = f.q || {};
  const old = f.nodes || [];
  if (f.kind === 'eq') {
    if (!f.in) {
      f.nodes = [60, 230, 910, 3600, 14000].map((hz) => { const b = ctx.createBiquadFilter(); b.type = 'peaking'; b.frequency.value = hz; b.Q.value = 0.96; return b; });
      for (let i = 0; i < 4; i++) f.nodes[i].connect(f.nodes[i + 1]);
      f.in = f.nodes[0]; f.out = f.nodes[4];
    }
    f.nodes.forEach((b, i) => { b.gain.value = (q.gains || [])[i] || 0; });
    return false;
  }
  if (f.kind === 'bass') {
    if (!f.in) { const b = ctx.createBiquadFilter(); b.type = 'lowshelf'; b.frequency.value = 90; f.in = f.out = b; f.nodes = [b]; }
    f.in.gain.value = q.gain || 0;
    return false;
  }
  if (f.kind === 'virt') {
    if (!f.in) {
      const i = ctx.createGain(), sp = ctx.createChannelSplitter(2), m = ctx.createChannelMerger(2), o = ctx.createGain();
      i.channelCount = 2; i.channelCountMode = 'explicit';
      const g = [0, 1, 2, 3].map(() => ctx.createGain());
      i.connect(sp); sp.connect(g[0], 0); sp.connect(g[1], 1); sp.connect(g[2], 1); sp.connect(g[3], 0);
      g[0].connect(m, 0, 0); g[1].connect(m, 0, 0); g[2].connect(m, 0, 1); g[3].connect(m, 0, 1); m.connect(o);
      f.in = i; f.out = o; f.g = g; f.nodes = [i, sp, m, o, ...g];
    }
    // mid/side widening: the side signal scaled by k (1 leaves the sound as it is)
    const k = q.width || 1;
    f.g[0].gain.value = f.g[2].gain.value = (1 + k) / 2;
    f.g[1].gain.value = f.g[3].gain.value = (1 - k) / 2;
    return false;
  }
  if (f.kind === 'loud') {
    if (!f.in) { const g = ctx.createGain(), c = fxCompressor(ctx, -1, 20, 0, 1, 100); g.connect(c); f.in = g; f.out = c; f.nodes = [g, c]; }
    f.in.gain.value = dB((q.gainmB || 0) / 100);
    return false;
  }
  if (f.kind === 'reverb') {
    if (!f.in) {
      const i = ctx.createGain(), dry = ctx.createGain(), conv = ctx.createConvolver(), wet = ctx.createGain(), o = ctx.createGain();
      i.connect(conv); conv.connect(wet); wet.connect(o);
      if (!f.aux) { i.connect(dry); dry.connect(o); }
      Object.assign(f, { in: i, out: o, dry, wet, conv, nodes: [i, dry, conv, wet, o] });
    }
    const key = [q.decay, q.hfRatio, q.density].join();
    if (key !== f.irKey) { f.irKey = key; f.conv.buffer = fxReverbIR(ctx, q.decay || 1490, q.hfRatio || 420, q.density == null ? 1000 : q.density); }
    f.wet.gain.value = q.preset === 0 ? 0 : Math.min(4, dB((q.levelmB || -12000) / 100));
    return false;
  }
  if (f.kind === 'dp') {
    for (const n of old) try { n.disconnect(); } catch {}
    const nodes = [], add = (n) => { nodes.push(n); return n; };
    const i = add(ctx.createGain()), o = add(ctx.createGain());
    i.gain.value = dB(q.inputGain);
    let node = i;
    const eq = (e) => {
      if (!e || !e.inUse || !e.enabled) return;
      let lo = 20;
      (e.bands || []).forEach((b, k) => {
        const hi = Math.max(lo + 1, b.cutoff || lo + 1);
        if (b.enabled && b.gain) {
          const flt = add(ctx.createBiquadFilter());
          if (k === 0) { flt.type = 'lowshelf'; flt.frequency.value = hi; }
          else { flt.type = 'peaking'; flt.frequency.value = Math.sqrt(lo * hi); flt.Q.value = Math.max(0.1, Math.sqrt(lo * hi) / (hi - lo)); }
          flt.gain.value = b.gain;
          node.connect(flt); node = flt;
        }
        lo = hi;
      });
    };
    eq(q.preEq);
    const mbc = q.mbc;
    if (mbc && mbc.inUse && mbc.enabled && (mbc.bands || []).length) {
      const sum = add(ctx.createGain());
      let lo = 0;
      mbc.bands.forEach((b, k) => {
        const hi = k === mbc.bands.length - 1 ? 0 : b.cutoff;
        let n = node;
        if (lo > 0) { const hp = add(ctx.createBiquadFilter()); hp.type = 'highpass'; hp.frequency.value = lo; n.connect(hp); n = hp; }
        if (hi > 0) { const lp = add(ctx.createBiquadFilter()); lp.type = 'lowpass'; lp.frequency.value = hi; n.connect(lp); n = lp; }
        if (b.enabled) {
          const pre = add(ctx.createGain()), c = add(fxCompressor(ctx, b.threshold, b.ratio, b.knee, b.attack, b.release)), post = add(ctx.createGain());
          pre.gain.value = dB(b.preGain); post.gain.value = dB(b.postGain);
          n.connect(pre); pre.connect(c); c.connect(post); n = post;
        }
        n.connect(sum);
        lo = b.cutoff;
      });
      node = sum;
    }
    eq(q.postEq);
    const l = q.limiter;
    if (l && l.inUse && l.enabled) {
      const c = add(fxCompressor(ctx, l.threshold, l.ratio, 0, l.attack, l.release)), post = add(ctx.createGain());
      post.gain.value = dB(l.postGain);
      node.connect(c); c.connect(post); node = post;
    }
    node.connect(o);
    Object.assign(f, { in: i, out: o, nodes });
    return true;
  }
  if (f.kind === 'vis') {
    if (!f.in) { const an = ctx.createAnalyser(); an.fftSize = 2048; f.in = f.out = an; f.nodes = [an]; }
    return false;
  }
  return false;
}
/** chunks played to their end count as played; a playing track whose queue ran dry underran */
function trackSettle(t) {
  const had = t.queued.length;
  t.queued = t.queued.filter((c) => {
    if (trackNow(c) < c.at + c.dur) return true;
    t.played += c.src;
    return false;
  });
  if (had && !t.queued.length && t.playing && !t.stat) t.under++;
  t.draining = t.draining.filter((c) => trackNow(c) < c.at + c.dur);
}
/** the track's frames written and not yet presented */
function trackAhead(t) {
  trackSettle(t);
  let a = 0;
  for (const c of t.pending) a += c.src;
  for (const c of t.queued) a += (1 - trackFraction(c)) * c.src;
  return a;
}
function trackSchedule(t, c) {
  const audible = !pageHidden && audioCtx().state === 'running', dur = c.n / (t.rate * c.pr);
  if (audible) {
    const ctx = audioCtx(), now = ctx.currentTime;
    if (t.end < now + 0.02) t.end = now + 0.02;
    const node = ctx.createBufferSource();
    node.buffer = c.buf; node.playbackRate.value = c.pr; node.connect(trackNode(t));
    node.start(t.end, c.off / t.rate, c.n / t.rate);
    t.queued.push({ ...c, node, at: t.end, dur, real: true });
    t.end += dur;
  } else {
    const now = performance.now() / 1000;
    if (t.vend < now) t.vend = now;
    t.queued.push({ ...c, at: t.vend, dur, real: false });
    t.vend += dur;
  }
}
/** the pending chunks play once the start threshold is reached (or at once when already started) */
function trackStart(t) {
  if (!t.pending.length) return;
  if (!t.started) {
    let a = 0;
    for (const c of t.pending) a += c.src;
    if (a < Math.min(t.thresh, t.cap)) return;
  }
  for (const c of t.pending) trackSchedule(t, c);
  t.pending = [];
  t.started = true;
}
function trackStaticPlayed(sp) {
  const now = sp.real ? audioCtx().currentTime : performance.now() / 1000;
  return Math.min(sp.total, Math.max(0, (now - sp.at) * sp.rate * sp.pr));
}
/** a static track stops (keep: what it played still counts) */
function trackStaticHalt(t, keep) {
  const sp = t.splay; if (!sp) return;
  if (keep) t.played += trackStaticPlayed(sp);
  for (const n of sp.nodes) try { n.stop(); } catch {}
  t.splay = null;
}
HW.audio = {
  // a <video> element plays both audio and video; it sits in the page (invisible) so that its frames decode, and
  // MediaPlayer draws them into its surface. Events to Java (onAudio): 1 ended, 2 | (error code << 8) error,
  // 3 metadata loaded, 4 waiting for data, 5 playing again, 6 seek done, 0x100 + percent buffered
  mpCreate() {
    const id = nextPlayer++;
    const a = document.createElement('video');
    a.preload = 'auto';
    a.playsInline = true;
    a.setAttribute('playsinline', '');
    a.style.cssText = 'position:fixed;left:0;top:0;width:1px;height:1px;opacity:0;pointer-events:none';
    try { document.body.appendChild(a); } catch {}
    const send = (ev) => { if (HW.java) HW.java.onAudio(id, ev); };
    a.addEventListener('ended', () => { if (!a.loop) send(1); });
    a.addEventListener('error', () => { if (a.src) send(2 | ((a.error ? a.error.code : 0) << 8)); });
    a.addEventListener('loadedmetadata', () => send(3));
    a.addEventListener('waiting', () => send(4));
    a.addEventListener('playing', () => send(5));
    a.addEventListener('seeked', () => send(6));
    a.addEventListener('progress', () => {
      if (!isFinite(a.duration) || a.duration <= 0 || !a.buffered.length) return;
      send(0x100 + Math.min(100, Math.round(a.buffered.end(a.buffered.length - 1) * 100 / a.duration)));
    });
    players.set(id, { a, url: null, wantPlay: false, vol: 1 });
    return id;
  },
  mpUrl(id, url, loop) {
    const p = players.get(id); if (!p) return;
    if (p.url) { URL.revokeObjectURL(p.url); p.url = null; }
    p.a.src = url;
    p.a.loop = !!loop;
    mpEffects(p);
  },
  mpVideoWidth(id) { const p = players.get(id); return p ? p.a.videoWidth | 0 : 0; },
  mpVideoHeight(id) { const p = players.get(id); return p ? p.a.videoHeight | 0 : 0; },
  // draws the current video frame (false: none yet)
  mpDraw(id, ctx, x, y, w, h) {
    const p = players.get(id);
    if (!p || p.a.readyState < 2 || !p.a.videoWidth) return false;
    try { ctx.drawImage(p.a, x, y, w, h); return true; } catch { return false; }
  },
  mpRate(id, rate, keepPitch) {
    const p = players.get(id); if (!p) return;
    try { p.a.playbackRate = rate; p.a.preservesPitch = !!keepPitch; } catch {}
  },
  mpSource(id, d, loop) {
    const p = players.get(id); if (!p) return;
    if (p.url) URL.revokeObjectURL(p.url);
    const bytes = new Uint8Array(d.buffer, d.byteOffset, d.byteLength);
    const mime = bytes[0] === 0x4f && bytes[1] === 0x67 ? 'audio/ogg' : bytes[0] === 0x52 && bytes[1] === 0x49 ? 'audio/wav'
      : bytes[4] === 0x66 && bytes[5] === 0x74 && bytes[6] === 0x79 && bytes[7] === 0x70 ? 'video/mp4'
      : bytes[0] === 0x1a && bytes[1] === 0x45 && bytes[2] === 0xdf && bytes[3] === 0xa3 ? 'video/webm' : 'audio/mpeg';
    p.url = URL.createObjectURL(new Blob([bytes], { type: mime }));
    p.a.src = p.url;
    p.a.loop = !!loop;
    mpEffects(p);
  },
  mpPlay(id) {
    const p = players.get(id); if (!p) return;
    p.wantPlay = true;
    if (pageHidden) return;
    p.a.play().catch(() => pendingPlays.add(p.a));
  },
  mpPause(id) { const p = players.get(id); if (p) { p.wantPlay = false; p.a.pause(); pendingPlays.delete(p.a); } },
  mpStop(id) { const p = players.get(id); if (p) { p.wantPlay = false; p.a.pause(); pendingPlays.delete(p.a); try { p.a.currentTime = 0; } catch {} } },
  mpSeek(id, ms) { const p = players.get(id); if (p) try { p.a.currentTime = ms / 1000; } catch {} },
  mpLoop(id, l) { const p = players.get(id); if (p) p.a.loop = !!l; },
  mpVolume(id, v) { const p = players.get(id); if (p) { p.vol = Math.max(0, Math.min(1, v)); p.a.volume = p.vol * (p.node ? 1 : masterGain); } },
  mpPosition(id) { const p = players.get(id); return p ? Math.floor(p.a.currentTime * 1000) : 0; },
  mpDuration(id) { const p = players.get(id); return p && isFinite(p.a.duration) ? Math.floor(p.a.duration * 1000) : -1; },
  mpPlaying(id) { const p = players.get(id); return !!p && (p.wantPlay || !p.a.paused); },
  mpRelease(id) {
    const p = players.get(id); if (!p) return;
    p.a.pause(); pendingPlays.delete(p.a); p.a.removeAttribute('src');
    if (p.url) URL.revokeObjectURL(p.url);
    try { p.a.remove(); } catch {}
    players.delete(id);
  },
  spLoad(id, d) {
    const bytes = new Uint8Array(d.buffer, d.byteOffset, d.byteLength).slice();
    const pr = audioCtx().decodeAudioData(bytes.buffer).then((b) => { pools.set(id, b); HW.java.onAudio(id | 0x40000000, 0); },
      () => { pools.delete(id); HW.java.onAudio(id | 0x40000000, 2); });
    pools.set(id, pr);
  },
  spPlay(id, l, r, loop, rate) {
    const b = pools.get(id);
    if (!(b instanceof AudioBuffer) || pageHidden) return 0;
    const ctx = audioCtx();
    const src = ctx.createBufferSource();
    src.buffer = b;
    src.playbackRate.value = rate > 0 ? rate : 1;
    const gain = ctx.createGain(), pan = ctx.createStereoPanner ? ctx.createStereoPanner() : null;
    const vol = Math.max(l, r);
    gain.gain.value = vol;
    if (pan) pan.pan.value = vol > 0 ? (r - l) / vol : 0;
    src.connect(gain);
    if (pan) { gain.connect(pan); pan.connect(audioOut()); } else gain.connect(audioOut());
    const sid = nextStream++;
    const s = { src, gain, pan, id, vol, paused: false };
    if (loop < 0) src.loop = true;
    else if (loop > 0) { src.loop = true; s.loopTimer = setTimeout(() => { try { src.loop = false; } catch {} }, (b.duration * loop * 1000) / src.playbackRate.value); }
    src.addEventListener('ended', () => streams.delete(sid));
    src.start();
    streams.set(sid, s);
    return sid;
  },
  spStop(sid) { const s = streams.get(sid); if (s) { try { s.src.stop(); } catch {} streams.delete(sid); } },
  spPause(sid) { const s = streams.get(sid); if (s) { s.gain.gain.value = 0; s.paused = true; } },
  spResume(sid) { const s = streams.get(sid); if (s && s.paused) { s.paused = false; s.gain.gain.value = s.vol ?? 1; } },
  spVolume(sid, l, r) { const s = streams.get(sid); if (s) { const v = Math.max(l, r); s.vol = v; if (!s.paused) s.gain.gain.value = v; if (s.pan) s.pan.pan.value = v > 0 ? (r - l) / v : 0; } },
  spUnload(id) { pools.delete(id); },
  spRate(sid, rate) { const s = streams.get(sid); if (s) s.src.playbackRate.value = rate > 0 ? rate : 1; },
  spLoop(sid, loop) {
    const s = streams.get(sid); if (!s) return;
    clearTimeout(s.loopTimer);
    s.src.loop = loop !== 0;
    if (loop > 0 && s.src.buffer) s.loopTimer = setTimeout(() => { try { s.src.loop = false; } catch {} }, (s.src.buffer.duration * loop * 1000) / s.src.playbackRate.value);
  },
  spActive(sid) { return streams.has(sid); },
  // AudioTrack: PCM chunks played back to back on Web Audio (or, while audio cannot play, timed on the clock). A
  // chunk holds n frames played at rate pr (the track's playback rate and pitch) and stands for src of the track's
  // frames (more or fewer than n when time-stretched); positions count those. A static track plays one buffer.
  trackCreate(rate, ch, cap) {
    const id = nextTrack++;
    tracks.set(id, { rate, ch, cap, thresh: cap, pending: [], queued: [], draining: [], played: 0, end: 0, vend: 0,
      playing: false, started: false, under: 0, vol: [1, 1], in: null, stat: null, splay: null });
    return id;
  },
  trackConfig(id, cap, thresh) { const t = tracks.get(id); if (t) { t.cap = cap; t.thresh = thresh; if (t.playing) trackStart(t); } },
  trackWrite(id, pcm, src, pr) {
    const t = tracks.get(id);
    if (!t || !pcm.length) return 0;
    const n = Math.floor(pcm.length / t.ch), buf = trackBuffer(t, pcm, n);
    const chunk = { buf, off: 0, n, src, pr };
    if (!t.playing) { t.pending.push(chunk); return 0; }
    trackSettle(t);
    t.pending.push(chunk);
    trackStart(t);
    const wait = HW.audio.trackWait(id);
    if (wait > 0 && nativeDepth > 0) { HW.nativeWait = Math.max(HW.nativeWait || 0, wait); return 0; }
    return wait;
  },
  /** how long (ms) a blocking writer waits for the queue to come down to the track's buffer size */
  trackWait(id) {
    const t = tracks.get(id);
    if (!t || !t.playing) return 0;
    const over = trackAhead(t) - t.cap, last = t.queued[t.queued.length - 1];
    if (over <= 0 || !last) return 0;
    return (over / (last.src / last.dur)) * 1000;
  },
  /** the frames a write can add without going over the buffer size */
  trackSpace(id) { const t = tracks.get(id); return t ? Math.max(0, Math.floor(t.cap - trackAhead(t))) : 0; },
  trackControl(id, op) {
    const t = tracks.get(id); if (!t) return;
    trackSettle(t);
    if (op === 1) {   // play: what was written, and what a pause held back, plays on
      t.playing = true;
      try { audioCtx().resume(); } catch {}
      if (!t.stat) trackStart(t);
    } else if (op === 2) {   // pause: what is queued but not yet presented is held for play()
      t.playing = false;
      const held = [];
      for (const c of t.queued) {
        const f = trackFraction(c), k = Math.min(c.n, Math.floor(f * c.n));
        if (c.node) try { c.node.stop(); } catch {}
        t.played += f * c.src;
        if (k < c.n) held.push({ buf: c.buf, off: c.off + k, n: c.n - k, src: c.src * (1 - f), pr: c.pr });
      }
      t.queued = []; t.end = 0; t.vend = 0;
      t.pending = held.concat(t.pending);
      trackStaticHalt(t, true);
    } else if (op === 3) {   // stop: a playing track plays out what was written; the position is 0 again
      if (t.playing && !t.stat) { t.started = true; trackStart(t); t.draining.push(...t.queued.filter((c) => c.node)); }
      else for (const c of t.queued) if (c.node) try { c.node.stop(); } catch {}
      trackStaticHalt(t, false);
      t.playing = false; t.queued = []; t.pending = []; t.played = 0; t.started = false; t.vend = 0;
    } else if (op === 4 || op === 5) {   // flush: what was not presented is dropped (release: and the track)
      for (const c of t.queued.concat(t.draining)) if (c.node) try { c.node.stop(); } catch {}
      trackStaticHalt(t, false);
      t.queued = []; t.pending = []; t.draining = []; t.played = 0; t.started = false; t.end = 0; t.vend = 0;
      if (op === 5) { if (t.in) t.in.disconnect(); tracks.delete(id); }
    }
  },
  trackVolume(id, l, r) {
    const t = tracks.get(id); if (!t) return;
    t.vol = [l, r];
    if (t.gl) { t.gl.gain.value = l; t.gr.gain.value = r; }
  },
  trackUnderruns(id) { const t = tracks.get(id); return t ? t.under : 0; },
  /** a static track's buffer */
  trackStatic(id, pcm) {
    const t = tracks.get(id); if (!t) return;
    const n = Math.floor(pcm.length / t.ch);
    t.stat = n > 0 ? { buf: trackBuffer(t, pcm, n), n } : null;
  },
  /** plays a static track's buffer from a frame, looping [ls, le) count more times (-1: for ever) */
  trackStaticPlay(id, from, ls, le, count, pr) {
    const t = tracks.get(id); if (!t || !t.stat) return;
    t.playing = true;
    try { audioCtx().resume(); } catch {}
    trackStaticHalt(t, true);
    const s = t.stat, loop = count !== 0 && from < le && ls < le;
    const total = Math.max(0, loop ? (count < 0 ? Infinity : le - from + count * (le - ls) + s.n - le) : s.n - from);
    const audible = !pageHidden && audioCtx().state === 'running';
    const sp = { pr, rate: t.rate, total, real: audible, at: audible ? audioCtx().currentTime + 0.01 : performance.now() / 1000, nodes: [] };
    t.splay = sp;
    if (!audible || total === 0) return;
    const ctx = audioCtx(), out = trackNode(t);
    const a = ctx.createBufferSource();
    a.buffer = s.buf; a.playbackRate.value = pr; a.connect(out);
    if (loop) { a.loop = true; a.loopStart = ls / t.rate; a.loopEnd = le / t.rate; }
    a.start(sp.at, from / t.rate);
    sp.nodes.push(a);
    if (loop && count > 0) {   // the last loop ends: the rest of the buffer follows
      const t1 = sp.at + (le - from + count * (le - ls)) / (t.rate * pr);
      a.stop(t1);
      if (le < s.n) {
        const b = ctx.createBufferSource();
        b.buffer = s.buf; b.playbackRate.value = pr; b.connect(out);
        b.start(t1, le / t.rate);
        sp.nodes.push(b);
      }
    }
  },
  // AudioRecord: the microphone's samples (resampled to the record's rate, 16-bit interleaved) in a queue
  recCreate(rate, ch, max) {
    const id = nextRecorder++;
    recorders.set(id, { rate, ch, max, chunks: [], avail: 0, captured: 0, state: 0, pos: 0, stopped: true });
    return id;
  },
  recStart(id) {
    const r = recorders.get(id); if (!r) return;
    r.chunks = []; r.avail = 0; r.state = 0; r.stopped = false; r.pos = 0;
    const cap = r.capture ? captures.get(r.capture) : null;
    const input = r.capture ? (cap ? Promise.resolve(cap.dest.stream) : Promise.reject(new Error('the playback capture stopped'))) : micStream(r.ch, r.session);
    input.then((stream) => {
      if (r.stopped) { if (!r.capture) stream.getTracks().forEach((t) => t.stop()); return; }
      let ctx;
      try { ctx = new AudioContext({ sampleRate: r.rate }); } catch { ctx = new AudioContext(); }
      const src = ctx.createMediaStreamSource(stream), proc = ctx.createScriptProcessor(2048, r.ch, r.ch), mute = ctx.createGain();
      mute.gain.value = 0;
      const step = ctx.sampleRate / r.rate;
      proc.onaudioprocess = (e) => {
        const ib = e.inputBuffer, len = ib.length, chans = [];
        for (let c = 0; c < r.ch; c++) chans.push(ib.getChannelData(Math.min(c, ib.numberOfChannels - 1)));
        const frames = [];
        for (; r.pos < len; r.pos += step) frames.push(r.pos);
        r.pos -= len;
        const out = new Int16Array(frames.length * r.ch);
        frames.forEach((p, i) => {
          const k = Math.floor(p), f = p - k;
          for (let c = 0; c < r.ch; c++) {
            const d = chans[c], v = d[k] + ((k + 1 < len ? d[k + 1] : d[k]) - d[k]) * f;
            out[i * r.ch + c] = Math.max(-32768, Math.min(32767, Math.round(v * 32767)));
          }
        });
        r.chunks.push(out); r.avail += out.length; r.captured += out.length;
        while (r.avail > r.max && r.chunks.length > 1) r.avail -= r.chunks.shift().length;   // overrun: the oldest go
      };
      src.connect(proc); proc.connect(mute); mute.connect(ctx.destination);
      Object.assign(r, { ctx, stream, src, proc, state: 1 });
      ctx.resume();
    }, (e) => { HW.log(5, 'W/AudioRecord: the microphone: ' + e); r.state = -1; });
  },
  recStop(id) {
    const r = recorders.get(id); if (!r) return;
    r.stopped = true;
    if (r.stream && !r.capture) r.stream.getTracks().forEach((t) => t.stop());
    try { if (r.proc) r.proc.disconnect(); if (r.src) r.src.disconnect(); if (r.ctx) r.ctx.close(); } catch {}
    Object.assign(r, { stream: null, proc: null, src: null, ctx: null });
    if (r.state > 0) r.state = 0;
  },
  recRelease(id) { HW.audio.recStop(id); recorders.delete(id); },
  /** the recorder records the capture's bus (0: the microphone) */
  recCapture(id, cap) { const r = recorders.get(id); if (r) r.capture = cap; },
  /** a source's usage and capture policy (t: track, p: player, s: sound pool stream) */
  tag(kind, id, usage, policy) {
    const o = kind === 't' ? tracks.get(id) : kind === 'p' ? players.get(id) : streams.get(id);
    if (!o) return;
    o.usage = usage; o.policy = policy;
    capWire(kind, o);
  },
  /** a playback capture: usages it matches or excludes (comma-separated), none: it admits nothing (its uid rules) */
  captureStart(match, exclude, none) {
    const ctx = audioCtx(), bus = ctx.createGain(), dest = ctx.createMediaStreamDestination();
    bus.connect(dest);
    const list = (v) => (v ? String(v).split(',').filter((x) => x !== '').map(Number) : []);
    const id = nextCapture++;
    captures.set(id, { bus, dest, match: list(match), exclude: list(exclude), none: !!none });
    capRewire();
    return id;
  },
  captureStop(id) {
    const c = captures.get(id); if (!c) return;
    captures.delete(id);
    capRewire();
    try { c.bus.disconnect(); } catch {}
    c.dest.stream.getTracks().forEach((t) => t.stop());
  },
  recRead(id, max) {
    const r = recorders.get(id); if (!r || !r.avail || max <= 0) return new Int16Array(0);
    const out = new Int16Array(Math.min(max, r.avail));
    let n = 0;
    while (n < out.length) {
      const c = r.chunks[0], take = Math.min(c.length, out.length - n);
      out.set(c.subarray(0, take), n); n += take;
      if (take === c.length) r.chunks.shift(); else r.chunks[0] = c.subarray(take);
    }
    r.avail -= n;
    return out;
  },
  recState(id) { const r = recorders.get(id); return r ? r.state : -1; },
  recCaptured(id) { const r = recorders.get(id); return r ? r.captured : 0; },
  // MediaRecorder: the browser's recorder on the microphone and/or a canvas's video; the bytes when it stops
  mrStart(mime, bitrate, ch, rate) { return HW.audio.mrStartAV(mime, bitrate, 0, ch, rate, true, null, 0); },
  mrStartAV(mime, abps, vbps, ch, rate, audio, canvas, fps) {
    const id = nextRecorder++, m = { chunks: [], size: 0, done: false, bytes: null, rec: null, an: null, stream: null, finish: false, paused: false };
    recorders.set(id, m);
    let video = null;
    if (canvas) {
      try { video = canvas.captureStream(fps > 0 ? fps : 30).getVideoTracks()[0] || null; } catch (e) { HW.log(5, 'W/MediaRecorder: the video: ' + e); }
    }
    const go = (mic) => {
      const stream = new MediaStream([...(video ? [video] : []), ...(mic ? mic.getAudioTracks() : [])]);
      m.stream = stream;
      if (m.finish) { stream.getTracks().forEach((t) => t.stop()); m.done = true; m.bytes = new Int8Array(0); return; }
      if (mic) {
        try {
          const ctx = audioCtx(); const src = ctx.createMediaStreamSource(mic); m.an = ctx.createAnalyser(); m.an.fftSize = 2048; src.connect(m.an); m.src = src;
          // the peak since getMaxAmplitude last asked: the analyser's window (about 43 ms) read every 20 ms
          m.peak = 0; m.buf = new Float32Array(m.an.fftSize);
          m.poll = setInterval(() => {
            if (m.paused || !m.an) return;
            m.an.getFloatTimeDomainData(m.buf);
            for (const v of m.buf) { const a = Math.abs(v); if (a > m.peak) m.peak = a; }
          }, 20);
        } catch {}
      }
      const opts = {};
      if (mime) opts.mimeType = mime;
      if (abps > 0) opts.audioBitsPerSecond = abps;
      if (vbps > 0) opts.videoBitsPerSecond = vbps;
      let rec;
      try { rec = new MediaRecorder(stream, opts); } catch (e) { HW.log(5, 'W/MediaRecorder: ' + e); stream.getTracks().forEach((t) => t.stop()); m.done = true; m.bytes = new Int8Array(0); return; }
      rec.ondataavailable = (e) => { if (e.data && e.data.size) { m.chunks.push(e.data); m.size += e.data.size; } };
      rec.onstop = () => {
        new Blob(m.chunks, { type: rec.mimeType }).arrayBuffer().then((b) => { m.bytes = new Int8Array(b); m.done = true; });
        stream.getTracks().forEach((t) => t.stop());
        try { if (m.src) m.src.disconnect(); } catch {}
        if (m.poll) { clearInterval(m.poll); m.poll = 0; }
      };
      m.rec = rec;
      rec.start(250);
      if (m.paused) rec.pause();
    };
    if (audio) micStream(ch).then(go, (e) => { HW.log(5, 'W/MediaRecorder: the microphone: ' + e); m.done = true; m.bytes = new Int8Array(0); });
    else go(null);
    return id;
  },
  /** a canvas the recorder records (a page canvas: captureStream needs one) */
  mrCanvas(w, h) { return Object.assign(document.createElement('canvas'), { width: w, height: h }); },
  /** a frame drawn into the recorder's canvas */
  mrDraw(canvas, img) { try { ctxOf(canvas).drawImage(img, 0, 0, canvas.width, canvas.height); } catch {} },
  /** the camera's frames into the recorder's canvas (the middle of each at the canvas's aspect) until stopped */
  mrFeed(canvas, host) {
    const e = HW.camera.open.get(host); if (!e) return;
    const c = ctxOf(canvas);
    canvas.feeding = true;
    const draw = () => {
      if (!canvas.feeding || e.closed) return;
      const vw = e.v.videoWidth, vh = e.v.videoHeight, cw = canvas.width, ch = canvas.height;
      if (vw && vh) {
        let sw = vw, sh = vh;
        if (sw * ch > sh * cw) sw = sh * cw / ch; else sh = sw * ch / cw;
        try { c.drawImage(e.v, (vw - sw) / 2, (vh - sh) / 2, sw, sh, 0, 0, cw, ch); } catch {}
      }
      if (e.v.requestVideoFrameCallback) e.v.requestVideoFrameCallback(draw); else setTimeout(draw, 33);
    };
    draw();
  },
  mrUnfeed(canvas) { if (canvas) canvas.feeding = false; },
  mrPause(id, p) { const m = recorders.get(id); if (!m) return; m.paused = p; if (m.rec) try { if (p) m.rec.pause(); else m.rec.resume(); } catch {} },
  mrFinish(id) { const m = recorders.get(id); if (!m || m.finish) return; m.finish = true; if (m.rec && m.rec.state !== 'inactive') m.rec.stop(); },
  mrDone(id) { const m = recorders.get(id); return !m || m.done; },
  mrBytes(id) { const m = recorders.get(id); return m && m.bytes ? m.bytes : new Int8Array(0); },
  mrSize(id) { const m = recorders.get(id); return m ? m.size : 0; },
  /** the maximum absolute amplitude since the last call (MediaRecorder.getMaxAmplitude), as 16-bit */
  mrAmplitude(id) {
    const m = recorders.get(id); if (!m || !m.an || m.paused) return 0;
    const d = m.buf || new Float32Array(m.an.fftSize); m.an.getFloatTimeDomainData(d);
    let peak = m.peak || 0; for (const v of d) peak = Math.max(peak, Math.abs(v));
    m.peak = 0;
    return Math.min(32767, Math.round(peak * 32767));
  },
  mrRelease(id) { const m = recorders.get(id); if (m && m.poll) clearInterval(m.poll); if (m && m.stream) m.stream.getTracks().forEach((t) => t.stop()); recorders.delete(id); },
  trackPosition(id) {
    const t = tracks.get(id); if (!t) return 0;
    trackSettle(t);
    let p = t.played;
    for (const c of t.queued) p += trackFraction(c) * c.src;
    if (t.splay) p += trackStaticPlayed(t.splay);
    return Math.floor(p);
  },
  debug: () => ({ players: [...players.entries()].map(([id, p]) => [id, p.a.src.slice(0, 30), p.a.paused, p.wantPlay, p.a.currentTime]), pools: pools.size, streams: streams.size, ctx: actx && actx.state }),
  // the device volume (0..1) of every player, sound and track
  setMaster(v) {
    masterGain = Math.max(0, Math.min(1, v));
    if (masterNode) masterNode.gain.value = masterGain;
    for (const p of players.values()) p.a.volume = (p.vol ?? 1) * (p.node ? 1 : masterGain);
  },
  // whether anything is playing (AudioManager.isMusicActive)
  active() {
    for (const p of players.values()) if (!p.a.paused) return true;
    for (const t of tracks.values()) if (t.playing && t.queued.length) return true;
    return streams.size > 0;
  },
  sampleRate() { try { return audioCtx().sampleRate | 0; } catch { return 48000; } },
  framesPerBuffer() { try { const c = audioCtx(); return Math.max(64, Math.round((c.baseLatency || 0.005) * c.sampleRate)); } catch { return 256; } },
  // a short synthesized sound effect (AudioManager.playSoundEffect): a click, or a tone for the navigation ones
  effect(type, volume) {
    if (pageHidden) return;
    const ctx = audioCtx(), t = ctx.currentTime, g = ctx.createGain(), o = ctx.createOscillator();
    const freq = [0, 0, 0, 0, 0, 880, 1320, 660, 440, 0][type] || 1760;
    o.type = type === 0 || type > 8 ? 'square' : 'sine';
    o.frequency.value = freq;
    g.gain.setValueAtTime(0.15 * (volume < 0 ? 1 : volume), t);
    g.gain.exponentialRampToValueAtTime(0.001, t + (type === 0 ? 0.012 : 0.06));
    o.connect(g); g.connect(audioOut());
    o.start(t); o.stop(t + 0.07);
  },
  // ---- audio effects
  fxCreate(kind, sid, aux) {
    const id = nextFx++, f = { id, kind, sid, aux: !!aux, enabled: false, q: {}, insert: kind !== 'vis' && !aux, tap: kind === 'vis' };
    try { audioCtx(); } catch { return id; }
    fxIn(sid);
    if (!fxSessions.has(sid)) fxSessions.set(sid, { in: null, effects: [] });
    fxs.set(id, f);
    fxBuild(f);
    fxSessions.get(sid).effects.push(f);
    fxRewire(sid);
    return id;
  },
  fxSet(id, json) {
    const f = fxs.get(id); if (!f) return;
    f.q = JSON.parse(json);
    if (fxBuild(f)) fxRewire(f.sid);
  },
  fxEnable(id, on) {
    const f = fxs.get(id); if (!f) return;
    f.enabled = !!on;
    if (f.aux && f.wet) f.in.gain.value = on ? 1 : 0;
    fxRewire(f.sid);
  },
  fxRelease(id) {
    const f = fxs.get(id); if (!f) return;
    fxs.delete(id);
    const s = fxSessions.get(f.sid);
    if (s) s.effects = s.effects.filter((e) => e !== f);
    for (const n of f.nodes || []) try { n.disconnect(); } catch {}
    fxRewire(f.sid);
  },
  /** the last n samples a visualizer heard, mono (the analyser mixes the channels down) */
  fxWave(id, n) {
    const f = fxs.get(id), out = new Float32Array(n);
    if (!f || !f.in || pageHidden) return out;
    const all = new Float32Array(f.in.fftSize);
    f.in.getFloatTimeDomainData(all);
    out.set(all.subarray(all.length - n));
    return out;
  },
  fxSampleRate() { try { return audioCtx().sampleRate; } catch { return 48000; } },
  /** a track's or player's session and auxiliary send */
  trackSession(id, sid) {
    const t = tracks.get(id); if (!t) return;
    t.session = sid;
    if (t.m) { try { t.m.disconnect(); } catch {} t.m.connect(fxIn(sid)); fxSends(t); }
  },
  trackAux(id, fx, level) { const t = tracks.get(id); if (t) { t.aux = fx; t.sendLevel = level; if (t.m) fxSends(t); } },
  mpSession(id, sid) {
    const p = players.get(id); if (!p) return;
    p.session = sid;
    if (p.node) { try { p.node.disconnect(); } catch {} p.node.connect(fxIn(sid)); fxSends(p); }
    else mpEffects(p);
  },
  mpAux(id, fx, level) {
    const p = players.get(id); if (!p) return;
    p.aux = fx; p.sendLevel = level;
    if (fx && !p.node) mpRoute(p);
    if (p.node) fxSends(p);
  },
  /** the pre-processing (AEC, AGC, NS) a recording session asks of the microphone */
  recPre(sid, aec, agc, ns) {
    recPre.set(sid, { aec, agc, ns });
    for (const r of recorders.values()) if (r.session === sid && r.stream) {
      for (const tr of r.stream.getAudioTracks()) tr.applyConstraints({ echoCancellation: !!aec, autoGainControl: !!agc, noiseSuppression: !!ns }).catch(() => {});
    }
  },
  recSession(id, sid) { const r = recorders.get(id); if (r) r.session = sid; },
  preSupported(kind) {
    try { const c = navigator.mediaDevices.getSupportedConstraints(); return !!c[kind]; } catch { return false; }
  },
  pageHidden(h) {
    pageHidden = h;
    if (h) {
      if (actx) actx.suspend();
      for (const p of players.values()) if (!p.a.paused) p.a.pause();
    } else {
      if (actx && audioUnlocked) actx.resume();
      for (const p of players.values()) if (p.wantPlay) p.a.play().catch(() => pendingPlays.add(p.a));
    }
  },
};

// ------------------------------------------------------------------ device: motion sensors, location, vibration
// Motion: devicemotion and deviceorientation(absolute) events, in the device frame Android uses (x right, y up, z out of
// the screen); a2w.SensorManagerImpl turns them into Android's sensors. Location: navigator.geolocation for
// android.location.LocationManager. Vibration: navigator.vibrate.
const IOS = /iP(hone|ad|od)/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
const TOUCH_DEVICE = navigator.maxTouchPoints > 0;
const screenAngle = () => {
  const a = screen.orientation && typeof screen.orientation.angle === 'number' ? screen.orientation.angle : +(window.orientation || 0);
  return ((Math.round(a / 90) * 90) % 360 + 360) % 360;
};
const finite = (v) => (v == null || !isFinite(v) ? NaN : +v);
const motion = { seen: 0, active: 0, asked: false };   // bits: 1 motion, 2 orientation, 4 absolute orientation
function onDeviceMotion(e) {
  const g = e.accelerationIncludingGravity, a = e.acceleration, r = e.rotationRate;
  const k = IOS ? -1 : 1;   // iOS Safari reports both accelerations with the opposite sign of the spec (and of Chrome)
  const gx = g ? finite(g.x) * k : NaN, gy = g ? finite(g.y) * k : NaN, gz = g ? finite(g.z) * k : NaN;
  const rx = r ? finite(r.beta) : NaN, ry = r ? finite(r.gamma) : NaN, rz = r ? finite(r.alpha) : NaN;
  if (isNaN(gx) && isNaN(rx)) return;   // (desktop browsers may send one empty event)
  motion.seen |= 1;
  if (!(motion.active & 1) || !HW.java) return;
  HW.java.onMotion(gx, gy, gz, a ? finite(a.x) * k : NaN, a ? finite(a.y) * k : NaN, a ? finite(a.z) * k : NaN,
    rx, ry, rz, finite(e.interval), e.timeStamp, screenAngle());
}
function onDeviceOrientation(e, absoluteEvent) {
  let alpha = finite(e.alpha), absolute = absoluteEvent || e.absolute === true;
  const beta = finite(e.beta), gamma = finite(e.gamma);
  let accuracy = -1;
  if (e.webkitCompassHeading != null && isFinite(e.webkitCompassHeading)) {   // iOS: heading clockwise from north
    alpha = (360 - e.webkitCompassHeading) % 360;
    absolute = true;
    if (isFinite(e.webkitCompassAccuracy) && e.webkitCompassAccuracy >= 0) accuracy = e.webkitCompassAccuracy * Math.PI / 180;
  }
  if (isNaN(alpha) || isNaN(beta) || isNaN(gamma)) return;
  motion.seen |= absolute ? 4 : 2;
  if (!(motion.active & (absolute ? 6 : 2)) || !HW.java) return;
  HW.java.onOrientation(alpha, beta, gamma, absolute, accuracy, e.timeStamp, screenAngle());
}
window.addEventListener('devicemotion', onDeviceMotion);
window.addEventListener('deviceorientation', (e) => onDeviceOrientation(e, false));
window.addEventListener('deviceorientationabsolute', (e) => onDeviceOrientation(e, true));
// iOS asks for motion access, from a user gesture: the first touch after the app registers a sensor listener
function unlockSensors() {
  if (!motion.active || motion.asked) return;
  motion.asked = true;
  for (const E of [globalThis.DeviceMotionEvent, globalThis.DeviceOrientationEvent]) {
    if (E && typeof E.requestPermission === 'function') E.requestPermission().catch(() => {});
  }
}
HW.sensors = {
  // the kinds of readings the page has: seen, or expected on a touch device whose browser has the events
  caps() {
    let c = motion.seen;
    if (TOUCH_DEVICE && 'DeviceMotionEvent' in window) c |= 1;
    if (TOUCH_DEVICE && 'DeviceOrientationEvent' in window) c |= 2;
    if (TOUCH_DEVICE && ('ondeviceorientationabsolute' in window || IOS)) c |= 4;
    return c;
  },
  activate(mask) { motion.active = mask; },
  screenAngle,
};

const geoWatches = new Map();   // Java request id -> geolocation watch id
let geoState = navigator.geolocation ? 'prompt' : 'unavailable';
if (navigator.geolocation && !window.isSecureContext) geoState = 'unavailable';   // browsers only locate secure pages
if (geoState !== 'unavailable' && navigator.permissions) {
  navigator.permissions.query({ name: 'geolocation' }).then((st) => {
    geoState = st.state;
    st.onchange = () => { geoState = st.state; if (HW.java) HW.java.onLocationState(); };
  }, () => {});
}
const geoFix = (id) => (p) => {
  const c = p.coords;
  if (geoState === 'prompt') geoState = 'granted';
  if (HW.java) HW.java.onLocation(id, c.latitude, c.longitude, finite(c.altitude), finite(c.accuracy), finite(c.altitudeAccuracy),
    finite(c.heading), finite(c.speed), p.timestamp);
};
const geoError = (id) => (err) => {
  if (err.code === 1) geoState = 'denied';
  if (HW.java) HW.java.onLocationError(id, err.code, String(err.message || ''));
};
HW.geo = {
  state: () => geoState,   // granted, prompt, denied, unavailable
  watch(id, high, maxAge) {
    if (geoState === 'unavailable') return;
    geoWatches.set(id, navigator.geolocation.watchPosition(geoFix(id), geoError(id), { enableHighAccuracy: high, maximumAge: maxAge }));
  },
  clear(id) { const w = geoWatches.get(id); if (w != null) { navigator.geolocation.clearWatch(w); geoWatches.delete(id); } },
  once(id, high, timeout, maxAge) {
    if (geoState === 'unavailable') { if (HW.java) HW.java.onLocationError(id, 2, 'no geolocation'); return; }
    navigator.geolocation.getCurrentPosition(geoFix(id), geoError(id), { enableHighAccuracy: high, timeout, maximumAge: maxAge });
  },
};

// Android patterns start with an off time; navigator.vibrate's start with an on time
HW.lastVibration = null;
HW.vibrate = (pattern) => {
  const p = pattern ? pattern.split(',').map(Number) : [];
  HW.lastVibration = p;
  try { return typeof navigator.vibrate === 'function' ? navigator.vibrate(p.length ? [0, ...p] : 0) : false; } catch { return false; }
};
HW.hasVibrator = () => TOUCH_DEVICE && typeof navigator.vibrate === 'function';

// ------------------------------------------------------------------ network: online state and the Network Information API
// android.net.ConnectivityManager reads the page's state (navigator.onLine; navigator.connection where the browser has
// it: type, effectiveType, downlink in Mbit/s, rtt in ms, saveData) and hears of changes (onNetwork()).
// The page's JavaScript heap, where the app's objects live (Chrome's performance.memory: used, total, limit in
// bytes; -1 elsewhere).
HW.memory = function (which) {
  const m = performance.memory;
  if (!m) return -1;
  return which === 0 ? m.usedJSHeapSize : which === 1 ? m.totalJSHeapSize : m.jsHeapSizeLimit;
};

HW.net = {
  conn() { return navigator.connection || navigator.mozConnection || navigator.webkitConnection || null; },
  // online \u0001 type \u0001 effectiveType \u0001 downlink \u0001 rtt \u0001 saveData \u0001 downlinkMax
  state() {
    const c = HW.net.conn();
    const n = v => (typeof v === 'number' && isFinite(v) ? v : -1);
    return [navigator.onLine === false ? 0 : 1, c && c.type || '', c && c.effectiveType || '', c ? n(c.downlink) : -1,
      c ? n(c.rtt) : -1, c && c.saveData ? 1 : 0, c ? n(c.downlinkMax) : -1].join('\u0001');
  },
  // bytes the page received (the Resource Timing API's transfer sizes; cross-origin responses without
  // Timing-Allow-Origin count 0), and the number of responses
  rx: 0, responses: 0,
  count() {
    if (HW.net.counting || typeof performance === 'undefined' || !performance.getEntriesByType) return;
    HW.net.counting = true;
    try { performance.setResourceTimingBufferSize(1e6); } catch {}
    const add = entries => { for (const e of entries) { HW.net.rx += e.transferSize || 0; HW.net.responses++; } };
    add(performance.getEntriesByType('navigation'));
    add(performance.getEntriesByType('resource'));
    if (typeof PerformanceObserver !== 'undefined') try { new PerformanceObserver(l => add(l.getEntries())).observe({ type: 'resource' }); } catch {}
  },
  received() { HW.net.count(); return HW.net.rx; },
  responseCount() { HW.net.count(); return HW.net.responses; },
  watch() {
    if (HW.net.watching) return;
    HW.net.watching = true;
    const f = () => { if (HW.java) HW.java.onNetwork(); };
    addEventListener('online', f);
    addEventListener('offline', f);
    const c = HW.net.conn();
    if (c && c.addEventListener) c.addEventListener('change', f);
  },
};

HW.net.count();

// ------------------------------------------------------------------ notifications: the page's Notification API
// android.app.NotificationManager posts here once the user allows notifications; a click or close goes back to Java
// (onNotification(key, 0 click / 1 closed)). Browsers without a Notification constructor (Chrome on Android needs a
// service worker) show nothing; the app still sees its notifications as posted.
const pageNotes = new Map();
HW.notify = {
  permission: () => (typeof Notification === 'undefined' ? 'unsupported' : Notification.permission),
  request() {
    if (typeof Notification === 'undefined' || Notification.permission !== 'default' || HW.notify.asked) return;
    HW.notify.asked = true;
    try { Promise.resolve(Notification.requestPermission()).catch(() => {}); } catch {}
  },
  show(key, title, body, icon, silent, sticky) {
    if (typeof Notification === 'undefined' || Notification.permission !== 'granted') return;
    const old = pageNotes.get(key);
    if (old) { pageNotes.delete(key); old.onclose = null; old.close(); }
    let n;
    try {
      n = new Notification(title || LABEL, { body, icon: icon || undefined, tag: PKG + ':' + key, silent, requireInteraction: sticky });
    } catch { return; }
    pageNotes.set(key, n);
    n.onclick = () => { try { window.focus(); } catch {} if (HW.java) HW.java.onNotification(key, 0); };
    n.onclose = () => { if (pageNotes.get(key) === n) { pageNotes.delete(key); if (HW.java) HW.java.onNotification(key, 1); } };
  },
  close(key) { const n = pageNotes.get(key); if (n) { pageNotes.delete(key); n.onclose = null; n.close(); } },
};

// ------------------------------------------------------------------ text to speech: speechSynthesis
// android.speech.tts.TextToSpeech keeps its queue; one utterance at a time is spoken here. Events to Java
// (onTts(id, kind, a, b)): 0 start, 1 done, 2 error, 3 word boundary (a..b), 5 ready (a: 1 with speech).
const synth = globalThis.speechSynthesis && globalThis.SpeechSynthesisUtterance ? globalThis.speechSynthesis : null;
HW.tts = {
  available: () => !!synth,
  // the browser lists its voices asynchronously: ready once they are there (or after 1.5 s)
  ready(id) {
    const tell = () => { if (HW.java) HW.java.onTts(id, 5, synth ? 1 : 0, 0); };
    if (!synth || synth.getVoices().length) { setTimeout(tell, 0); return; }
    let told = false;
    const once = () => { if (!told) { told = true; tell(); } };
    synth.addEventListener('voiceschanged', once, { once: true });
    setTimeout(once, 1500);
  },
  voices: () => (synth ? synth.getVoices().map((v) => [v.name, v.lang, v.localService ? 1 : 0, v.default ? 1 : 0].join('\t')).join('\n') : ''),
  speak(id, text, lang, voice, rate, pitch, volume) {
    const ev = (kind, a, b) => { if (HW.java) HW.java.onTts(id, kind, a | 0, b | 0); };
    if (!synth) { setTimeout(() => ev(2, 0, 0), 0); return; }
    const u = new SpeechSynthesisUtterance(text);
    if (lang) u.lang = lang;
    const v = voice ? synth.getVoices().find((x) => x.name === voice) : null;
    if (v) u.voice = v;
    u.rate = rate; u.pitch = pitch; u.volume = volume;
    let started = false, over = false;
    u.onstart = () => { if (!started && !over) { started = true; ev(0, 0, 0); } };
    u.onboundary = (e) => { if (!over && e.name !== 'sentence') ev(3, e.charIndex, e.charIndex + (e.charLength || 0)); };
    u.onend = () => { if (over) return; over = true; if (!started) ev(0, 0, 0); ev(1, 0, 0); };
    u.onerror = (e) => { if (over) return; over = true; if (e.error !== 'interrupted' && e.error !== 'canceled') ev(2, 0, 0); };
    // some browsers never start an utterance (no voices, or no user gesture yet): an error rather than a stuck queue
    setTimeout(() => { if (!started && !over) { over = true; synth.cancel(); ev(2, 0, 0); } }, 10000);
    synth.speak(u);
  },
  cancel() { if (synth) synth.cancel(); },
};

// ------------------------------------------------------------------ speech recognition: SpeechRecognition (Web Speech)
// a2w.WebSpeech, the system's recognizer: one recognition at a time. Events to Java (onSpeech(id, kind, data)): 0 audio
// started, 1 speech started, 2 speech ended, 3 interim results, 4 final results ("text\tconfidence" lines, best first),
// 5 error (the Web Speech error name), 6 ended.
const SpeechRec = globalThis.SpeechRecognition || globalThis.webkitSpeechRecognition;
let speechRec = null, speechId = 0;
HW.speech = {
  available: () => !!SpeechRec,
  start(id, lang, interim, max) {
    const ev = (kind, data) => { if (HW.java) HW.java.onSpeech(id, kind, data || ''); };
    if (!SpeechRec) { setTimeout(() => ev(5, 'service-not-allowed'), 0); return; }
    if (speechRec) { try { speechRec.abort(); } catch {} }
    const r = new SpeechRec();
    speechRec = r; speechId = id;
    if (lang) r.lang = lang;
    r.interimResults = !!interim;
    r.maxAlternatives = max;
    r.continuous = false;
    let over = false;
    const alternatives = (results) => {
      // the alternatives of the whole utterance: each result's j-th alternative (or its last), joined
      let n = 0;
      for (const res of results) n = Math.max(n, res.length);
      const lines = [];
      for (let j = 0; j < n; j++) {
        let text = '', conf = 0;
        for (const res of results) { const alt = res[Math.min(j, res.length - 1)]; text += alt.transcript; conf = alt.confidence; }
        lines.push(text.trim() + '\t' + (conf || 0));
      }
      return lines.join('\n');
    };
    r.onaudiostart = () => ev(0);
    r.onspeechstart = () => ev(1);
    r.onspeechend = () => ev(2);
    r.onresult = (e) => {
      const results = Array.from(e.results);
      if (results.length && results.every((x) => x.isFinal)) { over = true; ev(4, alternatives(results)); }
      else ev(3, alternatives(results));
    };
    r.onerror = (e) => { if (!over) { over = true; ev(5, e.error); } };
    r.onend = () => { if (speechRec === r) speechRec = null; if (!over) { over = true; ev(6); } };
    try { r.start(); } catch (e) { over = true; setTimeout(() => ev(5, 'not-allowed'), 0); }
  },
  stop(id) { if (speechRec && speechId === id) speechRec.stop(); },
  abort(id) { if (speechRec && speechId === id) { const r = speechRec; speechRec = null; r.onend = r.onerror = r.onresult = null; r.abort(); } },
};

// ------------------------------------------------------------------ native libraries: the ARM emulator and JNI
let M;                           // the emulator (Emscripten module)
const libFiles = new Map();      // "libfoo.so" -> bytes, from lib/<abi>/ in the APK
let androidLib = null;              // the runtime's libandroid (config.json androidLib), loaded first
const symFns = new Map();          // libandroid's exports a2w.Jni.sym called
const loadedLibs = new Set();
const registeredNatives = new Map();   // "pkg/Cls.name(sig)" -> guest function (RegisterNatives)
const nativeFns = new Map();     // native method id -> guest function
let nativeDepth = 0, lastHi = 0;
HW.inNative = () => nativeDepth > 0;   // Java called from native code cannot suspend (a2w.XhrConnection then goes synchronous)
function cstr(s) { const n = M.lengthBytesUTF8(s) + 1, p = M._malloc(n); M.stringToUTF8(s, p, n); return p; }
function guestSym(name) { const p = cstr(name); try { return M._emu_sym(p); } finally { M._free(p); } }
function argTypes(sig) {
  const out = [];
  for (let i = 1; sig[i] !== ')';) {
    const t = sig[i];
    if (t === '[') { while (sig[i] === '[') i++; if (sig[i] === 'L') i = sig.indexOf(';', i); i++; out.push('L'); }
    else if (t === 'L') { i = sig.indexOf(';', i) + 1; out.push('L'); }
    else { out.push(t); i++; }
  }
  return out;
}
/** run guest code: the outermost entry synchronizes direct-buffer mirrors, and gets a JNI local frame unless Java
 *  already made one (a native method call does; library loading, threads and callbacks don't) */
function inJniFrame(fn, javaFrame = false) {
  const outer = nativeDepth === 0;
  if (outer) { if (!javaFrame) HW.java.jniEnter(); M.JNI.syncIn(); }
  nativeDepth++;
  try { return fn(); } catch (e) {
    // a WebAssembly trap inside the emulator is the guest's fault (a bad pointer): say where the guest was
    if (e instanceof WebAssembly.RuntimeError && !e.guestWhere) {
      e.guestWhere = M.UTF8ToString(M._emu_where());
      e.message += ' in native code at ' + e.guestWhere;
      console.error('native crash: ' + e.message);
    }
    throw e;
  } finally {
    nativeDepth--;
    if (outer) { M.JNI.syncOut(); if (!javaFrame) HW.java.jniExit(); }
  }
}
HW.jni = {
  /** Java touches a buffer after native code ran: native memory comes back to the mirrored buffers (a2w.Jni) */
  refreshMirrors() { if (M && M.JNI) M.JNI.refresh(); },
  /** a buffer's native mirror address, made on first use (as GetDirectBufferAddress; java.nio.NIOAccess) */
  directAddress(h) {
    let g = HW.java.jniBufferMirrorOf(h);
    const known = g && M.JNI.mirrors.get(g);
    if (known) return known.ptr;
    const bytes = HW.java.jniBufferBytes(h);
    if (bytes == null) return 0;
    const p = M._malloc(Math.max(8, bytes.length));
    M.HEAPU8.set(new Uint8Array(bytes.buffer, bytes.byteOffset, bytes.length), p);
    g = HW.java.jniNewGlobalRef(h);
    M.JNI.mirrors.set(g, { ptr: p, cap: bytes.length, owned: false });
    HW.java.jniBufferMirror(h, g);
    return p;
  },
  /** the runtime's libandroid (native/libandroid), loaded as libandroid.so before the app's libraries, which link
   *  against it: false when the app's libraries do not use it (the page has none) */
  ensureAndroid() {
    if (loadedLibs.has('libandroid.so')) return true;
    if (!androidLib || !M) return false;
    loadedLibs.add('libandroid.so');
    const p = M._malloc(androidLib.length);
    M.HEAPU8.set(androidLib, p);
    const n = cstr('libandroid.so');
    inJniFrame(() => M._emu_load_lib(p, androidLib.length, n));
    M._free(n);
    nativeFns.clear();
    return true;
  },
  /** a function libandroid exports, called as a native method (a2w.Jni.sym): (JNIEnv*, self, words...) */
  callSym(name, self, slots) {
    if (!HW.jni.ensureAndroid()) { HW.java.jniThrowUnsatisfied('libandroid is not loaded (calling ' + name + ')'); return 0; }
    let fn = symFns.get(name);
    if (fn === undefined) {
      const c = cstr(name);
      fn = M._emu_sym(c);
      M._free(c);
      if (fn) symFns.set(name, fn);
    }
    if (!fn) { HW.java.jniThrowUnsatisfied('libandroid has no ' + name); return 0; }
    const words = [M._emu_env(), self];
    for (let i = 0; i < slots.length; i++) words.push(slots[i]);
    const buf = M._malloc(4 * words.length);
    M.HEAP32.set(words, buf >> 2);
    try {
      return inJniFrame(() => M._emu_call(fn, words.length, buf), true);
    } finally { M._free(buf); }
  },
  /** System.loadLibrary(name): false when the APK has no such library for the emulator */
  loadLibrary(name) {
    const file = 'lib' + name + '.so';
    if (loadedLibs.has(file)) return true;
    HW.jni.ensureAndroid();
    const bytes = libFiles.get(file);
    if (!bytes) { HW.log(6, 'E/apk2web: ' + file + ' is not in the APK for ' + (CONFIG.abi || 'an ABI the emulator runs')); return false; }
    loadedLibs.add(file);
    const p = M._malloc(bytes.length);
    M.HEAPU8.set(bytes, p);
    const n = cstr(file);
    inJniFrame(() => M._emu_load_lib(p, bytes.length, n));
    M._free(n);
    nativeFns.clear();
    return true;
  },
  /** a native method (natives.json id) called from Java: AAPCS arguments are (JNIEnv*, this|class, args...) */
  callNative(id, self, slots) {
    const n = CONFIG.natives[id - 1];
    let fn = nativeFns.get(id);
    if (fn === undefined) {
      fn = registeredNatives.get(n.cls + '.' + n.name + n.sig) || (M ? guestSym(n.sym) || guestSym(n.lsym) : 0);
      if (fn) nativeFns.set(id, fn);
    }
    if (!fn) {
      HW.java.jniThrowUnsatisfied('No implementation found for ' + n.cls.replace(/\//g, '.') + '.' + n.name + n.sig +
        ' (tried ' + n.sym + ' and ' + n.lsym + ')');
      return 0;
    }
    // the emulator puts them where the ABI does (32-bit ARM: core registers and pairs; arm64: X and V registers)
    const words = [M._emu_env(), self];
    let kinds = 'ii', k = 0;
    for (const t of argTypes(n.sig)) {
      if (t === 'J' || t === 'D') { words.push(slots[k], slots[k + 1]); k += 2; kinds += t === 'J' ? 'j' : 'd'; }
      else { words.push(slots[k++]); kinds += t === 'F' ? 'f' : 'i'; }
    }
    const ret = n.sig.charCodeAt(n.sig.indexOf(')') + 1);
    const buf = M._malloc(4 * words.length + kinds.length + 1);
    M.HEAP32.set(words, buf >> 2);
    const kp = buf + 4 * words.length;
    M.stringToUTF8(kinds, kp, kinds.length + 1);
    try {
      return inJniFrame(() => { const r = M._emu_call_typed(fn, kp, buf, ret); lastHi = M._emu_r1(); return r; }, true);
    } finally { M._free(buf); }
  },
  hi: () => lastHi,
};
/** run the emulator's other threads for a while (each frame) */
HW.nativeThreads = () => { if (M) M._emu_threads(); };   // diagnostics: where each native thread is, in the log
// for up to ms milliseconds, in slices, while any of them can run (a loading thread gets most of an idle page)
HW.tickNative = (ms = 6) => {
  if (!M || !loadedLibs.size) return;
  inJniFrame(() => {
    const end = performance.now() + ms;
    while (M._emu_tick(CONFIG.tickBudget || 200000) > 64 && performance.now() < end) { /* next slice */ }
  });
};
setInterval(() => { if (!frameRequested && HW.java) HW.tickNative(24); }, 33);   // native threads also run without frames

// ------------------------------------------------------------------ boot
function progress(f, label) {
  const bar = document.getElementById('bar');
  if (bar) bar.style.width = Math.round(f * 100) + '%';
  if (label && document.getElementById('label')) document.getElementById('label').textContent = label;
}
async function fetchBytes(url, onProgress) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(url + ': HTTP ' + r.status);
  const total = +r.headers.get('content-length') || 0;
  if (!r.body || !total || !onProgress) return new Uint8Array(await r.arrayBuffer());
  const out = new Uint8Array(total);
  const rd = r.body.getReader();
  let n = 0;
  for (;;) {
    const { done, value } = await rd.read();
    if (done) break;
    out.set(value, n); n += value.length;
    onProgress(n / total);
  }
  return n === total ? out : out.subarray(0, n);
}
/** the browser's language as the Java locale, and the app's best resource locale for the browser's languages
 *  (?lang=xx overrides both) */
function pickLocale(have, appLocales) {
  const q = /[?&]lang=([\w-]+)/.exec(location.search);
  const want = q ? [q[1]] : appLocales ? appLocales.split(',')
    : navigator.languages && navigator.languages.length ? navigator.languages : [navigator.language || 'en-US'];
  const lower = have.map((h) => h.toLowerCase());
  let res = null;
  for (const l of want) {
    const [lang, region] = l.replace('_', '-').split('-');
    const exact = lower.indexOf((lang + (region ? '-' + region : '')).toLowerCase());
    res = exact >= 0 ? have[exact] : have[lower.findIndex((h) => h.split('-')[0] === lang.toLowerCase())] || null;
    if (res || lang.toLowerCase() === 'en') break;   // English is the default resources
  }
  const [lang, region] = want[0].replace('_', '-').split('-');
  return { res, java: lang.toLowerCase() + (region ? '_' + region.toUpperCase() : '') };
}

async function boot() {
  CONFIG = await fetch('config.json').then((r) => r.json());
  PKG = CONFIG.package; APK_PATH = '/data/app/' + PKG + '.apk'; LABEL = CONFIG.label || PKG;
  const m = /(\d+)x(\d+)@(\d+)/.exec(CONFIG.screen || '');
  if (m) { W = +m[1]; H = +m[2]; }
  glRect = [0, 0, W, H];
  for (const c of [glCanvas, uiCanvas]) { c.width = W; c.height = H; }
  HW.config.screen = CONFIG.screen;
  HW.config.sdk = String(CONFIG.sdk || 19);
  HW.config.abi = CONFIG.abi || '';   // the native ABI the emulator runs (Build.SUPPORTED_ABIS follows it)
  if (CONFIG.version) { HW.config.versionName = CONFIG.version.name || ''; HW.config.versionCode = CONFIG.version.code || 0; }
  if (CONFIG.signature) { HW.config.signature = CONFIG.signature; HW.config.signatureScheme = CONFIG.signatureScheme || 2; }   // the app's certificate
  if (CONFIG.gms) HW.config.gms = 1;   // Google Play services (a2w.gms)
  layout();
  progress(0, 'Loading…');
  const loc = pickLocale(CONFIG.locales || [], HW.appSetting('appLocales'));   // the app's own locales (LocaleManager) first
  HW.locale = loc.res;
  HW.config.locale = loc.java;
  const [apkBytes, res, extra, files] = await Promise.all([
    fetchBytes('app.apk', (f) => progress(f * 0.85)),
    fetch('res.json').then((r) => r.json()),
    CONFIG.extra ? fetchBytes('extra.zip') : Promise.resolve(null),
    openDB().catch((e) => { console.warn('IndexedDB unavailable; files will not be saved', e); return []; }),
    CONFIG.sqlite ? loadSqlite().catch((e) => console.warn('SQLite unavailable', e)) : null,
    uvProbe(),
  ]);
  apk = apkBytes;
  HW.res = res;
  parseZip(apk);
  if (extra) parseZip(extra, 'extra:');
  for (const f of CONFIG.libs || []) {
    const b = await HW.apk.bytes('lib/' + CONFIG.abi + '/' + f);
    if (b) libFiles.set(f, b);
  }
  if (CONFIG.androidLib) androidLib = await fetchBytes('libandroid.so');
  progress(0.9, 'Starting…');
  M = await createEmu({
    log: (s) => HW.log(4, s),
    onFatal: (s) => HW.fatal('native: ' + s),
    locateFile: (p) => p,
    needLibrary: (name) => libFiles.get(name) || null,
  });
  HW.emu = M;   // debugging (the console): the emulator's memory and state
  M.registerNative =(key, fn) => { registeredNatives.set(key, fn); nativeFns.clear(); };
  M.systemProperty = (name) => (HW.java && HW.java.systemProperty ? HW.java.systemProperty(name) : null);   // __system_property_get
  FS = M.FS;
  FS.mkdirTree('/data/app');
  FS.writeFile(APK_PATH, apk);
  FS.mkdirTree('/data/data/' + PKG + '/files');
  FS.mkdirTree('/sdcard');
  // APK expansion files, where Google Play puts them (Context.getObbDir())
  for (const [i, name] of (CONFIG.obb || []).entries()) {
    progress(0.9, 'Loading expansion file ' + (i + 1) + '/' + CONFIG.obb.length + '…');
    const r = await fetch('obb/' + name);
    if (!r.ok) { HW.log(6, 'E/apk2web: expansion file obb/' + name + ': HTTP ' + r.status); continue; }
    FS.mkdirTree('/sdcard/Android/obb/' + PKG);
    FS.writeFile('/sdcard/Android/obb/' + PKG + '/' + name, new Uint8Array(await r.arrayBuffer()));
  }
  // the emulated device as /proc and /sys describe it: apps and libraries probe the CPU before choosing their code
  FS.mkdirTree('/proc/self');
  const a64 = CONFIG.abi === 'arm64-v8a';   // the app's libraries are AArch64 code (the emulator runs one ABI)
  FS.writeFile('/proc/cpuinfo', a64
    ? 'processor\t: 0\nBogoMIPS\t: 50.00\nFeatures\t: fp asimd aes pmull sha1 sha2 crc32 atomics\nCPU implementer\t: 0x41\n' +
      'CPU architecture: 8\nCPU variant\t: 0x0\nCPU part\t: 0xd03\nCPU revision\t: 4\n\nHardware\t: apk2web\n'
    : 'Processor\t: ARMv7 Processor rev 10 (v7l)\nprocessor\t: 0\nBogoMIPS\t: 1000.00\n\n' +
      'Features\t: swp half thumb fastmult vfp edsp neon vfpv3 tls vfpv4 idiva idivt vfpd32\nCPU implementer\t: 0x41\n' +
      'CPU architecture: 7\nCPU variant\t: 0x2\nCPU part\t: 0xc09\nCPU revision\t: 10\n\nHardware\t: apk2web\nRevision\t: 0000\n' +
      'Serial\t\t: 0000000000000000\n');
  FS.writeFile('/proc/meminfo', 'MemTotal:        1048576 kB\nMemFree:          524288 kB\nBuffers:               0 kB\nCached:           262144 kB\n');
  FS.writeFile('/proc/version', a64 ? 'Linux version 4.19.0 (apk2web) #1 SMP PREEMPT\n' : 'Linux version 3.4.0 (apk2web) #1 SMP PREEMPT\n');
  FS.writeFile('/proc/stat', 'cpu  100 0 100 10000 0 0 0 0 0 0\ncpu0 100 0 100 10000 0 0 0 0 0 0\nbtime 0\nprocesses 1\nprocs_running 1\n');
  FS.writeFile('/proc/uptime', '1000.00 1000.00\n');
  FS.writeFile('/proc/self/cmdline', PKG + '\0');
  FS.writeFile('/proc/self/status', 'Name:\t' + PKG.slice(-15) + '\nState:\tR (running)\nTracerPid:\t0\nThreads:\t1\n');
  FS.mkdirTree('/sys/devices/system/cpu/cpu0/cpufreq');
  for (const f of ['present', 'possible', 'online']) FS.writeFile('/sys/devices/system/cpu/' + f, '0\n');
  FS.writeFile('/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq', '1000000\n');
  restoreFiles(files);
  if (a64) M._emu_set_a64(1);
  M._emu_init();
  if (CONFIG.imports && CONFIG.imports.length) { const n = cstr(CONFIG.imports.join('\n')); M._emu_declare_imports(n); M._free(n); }
  const gl = glCanvas.getContext('webgl2', { alpha: false, depth: true, stencil: true, antialias: false, premultipliedAlpha: false, preserveDrawingBuffer: true });
  if (gl) HW.GLES = M.GLES = createGLES(gl, (s) => HW.log(5, s));
  else {   // no WebGL 2: GL calls do nothing instead of failing
    console.warn('WebGL 2 is not available: OpenGL ES rendering is off');
    HW.GLES = M.GLES = new Proxy({}, { get: () => () => 0 });
  }
  const trace = /[?&]gltrace(?:=(\d+))?/.exec(location.search);
  if (gl && trace) {   // debugging: GL calls in the log (?gltrace=N: 20000 calls after the first N), with errors
    const G = M.GLES, skip = +(trace[1] || 0);
    let n = 0;
    for (const k of Object.keys(G)) {
      const f = G[k];
      if (typeof f !== 'function') continue;
      G[k] = (...a) => {
        const on = n >= skip && n < skip + 20000;
        n++;
        const r = f(...a);
        if (on) HW.log(4, 'GL ' + k + '(' + a.map((x) => (typeof x === 'object' && x ? '[' + (x.length ?? 'obj') + ']' : x)).join(', ') + ')'
          + (r !== undefined && r !== 0 ? ' = ' + r : ''));
        return r;
      };
    }
  }
  M.canvasSize = () => [glCanvas.width, glCanvas.height];
  HW.webgl = gl;
  await Promise.all([document.fonts.load('16px Roboto').catch(() => {}), document.fonts.load('bold 16px Roboto').catch(() => {})]);
  const teavm = await loadTeaVM('app.wasm', {});
  HW.java = teavm.exports;
  M.java = HW.java;
  progress(1);
  document.getElementById('loading')?.remove();
  if (HW.verbose && HW.java.debugLog) HW.java.debugLog(true);   // ?log: android.util.Log debug/verbose lines too
  HW.java.main([]);
}

boot().catch((e) => { console.error(e); showMessage('Could not start: ' + (e && e.message ? e.message : e)); });

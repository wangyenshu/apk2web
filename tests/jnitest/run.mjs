// Opens a converted site in headless Chrome (the DevTools protocol, Node 22's WebSocket) and prints its console log.
//   node tests/jnitest/run.mjs SITE_DIR [options]
//   --until 'RE;;RE'   stop once every pattern has been logged (default: THREADS DONE), after --grace ms (1500)
//   --timeout SEC      give up (default 180)        --query QS   page URL parameters (default: log)
//   --synth            synthetic devicemotion and deviceorientation events: a device tilted 30 degrees about y,
//                      turning at 10, 20, 30 deg/s about x, y, z (60 per second, from page start)
//   --tts              a deterministic speechSynthesis with two voices (en-US local default, de-DE network)
//   --geo LAT,LON,ACC  grant geolocation and override it          --deny-geo   refuse geolocation
//   --net-cycle RE     once a line matches: the page goes offline, and back online 1.5 s later
//   --eval JS          evaluate in the page at the end and print   --shot FILE  save a screenshot at the end
//   --out FILE         also write the log to FILE                  --echo       print the log as it comes
//   --mic              a fake microphone (a tone) the page may open without asking
//   --webauthn         a virtual platform authenticator that verifies the user (the page is then at localhost: WebAuthn
//                      has no relying party at an IP address)   --uv-off RE / --uv-on RE  once a line matches, it stops /
//                      starts verifying the user
// CHROME names the browser (default google-chrome).
import { spawn } from 'node:child_process';
import { writeFileSync } from 'node:fs';

const args = process.argv.slice(2);
const site = args[0];
const opt = (k, d) => { const i = args.indexOf(k); return i < 0 ? d : args[i + 1]; };
const flag = (k) => args.includes(k);
// every pattern (separated by ;;) must have been logged
const untilAll = opt('--until', 'THREADS DONE').split(';;').map((p) => new RegExp(p));
const seen = new Set();
const until = { test: (s) => { untilAll.forEach((r, i) => { if (r.test(s)) seen.add(i); }); return seen.size === untilAll.length; } };
const timeout = +opt('--timeout', '180') * 1000;
const qs = opt('--query', 'log');
const port = 8100 + Math.floor(Math.random() * 800);
const dbg = 9300 + Math.floor(Math.random() * 600);

const server = spawn('python3', ['-m', 'http.server', String(port), '-d', site, '--bind', '127.0.0.1'], { stdio: 'ignore' });
const chrome = spawn(process.env.CHROME || 'google-chrome', ['--headless=new', '--no-sandbox', '--remote-debugging-port=' + dbg, '--use-angle=swiftshader',
  '--enable-unsafe-swiftshader', '--autoplay-policy=no-user-gesture-required', '--user-data-dir=/tmp/chrome-' + dbg,
  '--window-size=1000,800', ...(flag('--mic') ? ['--use-fake-ui-for-media-stream', '--use-fake-device-for-media-stream'] : []), 'about:blank'],
  { stdio: 'ignore' });
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const lines = [];
let done = false;
function finish(code) {
  if (done) return; done = true;
  try { chrome.kill('SIGKILL'); } catch {}
  try { server.kill(); } catch {}
  const out = opt('--out', null);
  if (out) writeFileSync(out, lines.join('\n') + '\n');
  process.exit(code);
}
setTimeout(() => { console.log('TIMEOUT'); finish(2); }, timeout + 20000);

let ws, id = 0, netCycled = false, uvAuth = null;
const uvSwitched = new Set();
const pending = new Map();
const send = (method, params = {}) => new Promise((res, rej) => {
  const i = ++id; pending.set(i, { res, rej }); ws.send(JSON.stringify({ id: i, method, params }));
});
for (let i = 0; i < 50; i++) {
  try {
    const r = await fetch(`http://127.0.0.1:${dbg}/json/list`);
    const t = (await r.json()).find((x) => x.type === 'page');
    if (t) { ws = new WebSocket(t.webSocketDebuggerUrl); break; }
  } catch {}
  await sleep(200);
}
await new Promise((r) => ws.addEventListener('open', r));
ws.addEventListener('message', (m) => {
  const msg = JSON.parse(m.data);
  if (msg.id && pending.has(msg.id)) {
    const p = pending.get(msg.id); pending.delete(msg.id);
    if (msg.error) p.rej(new Error(JSON.stringify(msg.error))); else p.res(msg.result);
    return;
  }
  if (msg.method === 'Runtime.consoleAPICalled') {
    const s = msg.params.args.map((a) => a.value ?? a.description ?? '').join(' ');
    lines.push(s); if (flag('--echo')) console.log(s);
    const cycle = opt('--net-cycle', null);
    if (cycle && !netCycled && new RegExp(cycle).test(s)) {
      netCycled = true;
      const net = (offline) => send('Network.emulateNetworkConditions', { offline, latency: 0, downloadThroughput: -1, uploadThroughput: -1 });
      net(true).then(() => sleep(1500)).then(() => net(false)).catch((e) => console.log('NET ERR', e.message));
    }
    for (const [k, on] of [['--uv-off', false], ['--uv-on', true]]) {
      const re = opt(k, null);
      if (re && uvAuth && !uvSwitched.has(k) && new RegExp(re).test(s)) {
        uvSwitched.add(k);
        send('WebAuthn.setUserVerified', { authenticatorId: uvAuth, isUserVerified: on }).catch((e) => console.log('UV ERR', e.message));
      }
    }
    if (!done && !until.fired && until.test(s) && (until.fired = true)) setTimeout(async () => {
      const ev = opt('--eval', null);
      if (ev) { try { const r = await send('Runtime.evaluate', { expression: ev, awaitPromise: true, returnByValue: true }); console.log('EVAL', JSON.stringify(r.result.value)); } catch (e) { console.log('EVAL ERR', e.message); } }
      const shot = opt('--shot', null);
      if (shot) { const r = await send('Page.captureScreenshot', { format: 'png' }); writeFileSync(shot, Buffer.from(r.data, 'base64')); }
      if (!flag('--echo')) console.log(lines.join('\n'));
      console.log('DONE');
      finish(0);
    }, +opt('--grace', '1500'));
  } else if (msg.method === 'Runtime.exceptionThrown') {
    const s = 'EXCEPTION ' + JSON.stringify(msg.params.exceptionDetails.exception?.description || msg.params.exceptionDetails.text);
    lines.push(s); if (flag('--echo')) console.log(s);
  }
});
await send('Runtime.enable');
if (opt('--net-cycle', null)) await send('Network.enable');
await send('Page.enable');
const origin = `http://${flag('--webauthn') ? 'localhost' : '127.0.0.1'}:${port}`;
if (flag('--webauthn')) {
  await send('WebAuthn.enable', { enableUI: false });
  uvAuth = (await send('WebAuthn.addVirtualAuthenticator', { options: { protocol: 'ctap2', transport: 'internal', hasResidentKey: true,
    hasUserVerification: true, isUserVerified: true, automaticPresenceSimulation: true } })).authenticatorId;
}
const geo = opt('--geo', null);
if (geo) {
  const [latitude, longitude, accuracy] = geo.split(',').map(Number);
  await send('Browser.grantPermissions', { origin, permissions: ['geolocation'] });
  await send('Emulation.setGeolocationOverride', { latitude, longitude, accuracy: accuracy || 10 });
}
if (flag('--deny-geo')) await send('Browser.setPermission', { origin, permission: { name: 'geolocation' }, setting: 'denied' });
if (flag('--synth')) {
  // a device tilted 30 degrees about y, turning at 10, 20, 30 deg/s about x, y, z; 60 events per second from page start
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `(() => {
    const a = Math.PI / 6;
    const send = () => {
      window.dispatchEvent(new DeviceMotionEvent('devicemotion', { accelerationIncludingGravity: { x: -9.80665 * Math.sin(a), y: 0, z: 9.80665 * Math.cos(a) },
        acceleration: { x: 0.5, y: 0.25, z: -0.125 }, rotationRate: { alpha: 30, beta: 10, gamma: 20 }, interval: 16 }));
      window.dispatchEvent(new DeviceOrientationEvent('deviceorientation', { alpha: 0, beta: 0, gamma: 30, absolute: false }));
      window.dispatchEvent(new DeviceOrientationEvent('deviceorientationabsolute', { alpha: 0, beta: 0, gamma: 30, absolute: true }));
    };
    setInterval(send, 16);
  })();` });
}
if (flag('--tts')) {
  // a deterministic speechSynthesis: two voices; start after 10 ms, one word boundary, end 50 ms + 10 ms per character later
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `(() => {
    const voices = [{ name: 'Test Voice', lang: 'en-US', localService: true, default: true, voiceURI: 't1' },
      { name: 'Test Stimme', lang: 'de-DE', localService: false, default: false, voiceURI: 't2' }];
    const log = (window.__ttsLog = []);
    const q = [];
    let cur = null, timer = 0;
    const fake = new EventTarget();
    fake.getVoices = () => voices;
    fake.pause = () => {}; fake.resume = () => {};
    Object.defineProperty(fake, 'speaking', { get: () => !!cur });
    const pump = () => {
      if (cur || !q.length) return;
      const u = (cur = q.shift());
      log.push(u.text + '|' + u.lang + '|' + (u.voice ? u.voice.name : '') + '|' + u.rate + '|' + u.pitch);
      setTimeout(() => {
        if (cur !== u) return;
        if (u.onstart) u.onstart({});
        if (u.onboundary) u.onboundary({ name: 'word', charIndex: 0, charLength: 5 });
        timer = setTimeout(() => { if (cur !== u) return; cur = null; if (u.onend) u.onend({}); pump(); }, 50 + 10 * u.text.length);
      }, 10);
    };
    fake.speak = (u) => { q.push(u); pump(); };
    fake.cancel = () => { const c = cur; q.length = 0; cur = null; clearTimeout(timer); if (c && c.onerror) c.onerror({ error: 'interrupted' }); };
    Object.defineProperty(window, 'speechSynthesis', { value: fake, configurable: true });
    window.SpeechSynthesisUtterance = class { constructor(t) { this.text = t; this.lang = ''; this.voice = null; this.rate = 1; this.pitch = 1; this.volume = 1; } };
  })();` });
}
await send('Page.navigate', { url: `${origin}/?${qs}` });

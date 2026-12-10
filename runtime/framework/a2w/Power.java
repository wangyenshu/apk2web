package a2w;

import org.teavm.jso.JSBody;

/** The page's side of PowerManager: its visibility, and keeping the screen on (Screen Wake Lock API). */
public final class Power {
  private Power() {}

  @JSBody(script = "return typeof document === 'undefined' || document.visibilityState !== 'hidden';")
  public static native boolean visible();

  /** holds the page's screen wake lock while wanted, taking it again when the page becomes visible */
  @JSBody(params = {"on"}, script = "const s = window.a2wScreenLock || (window.a2wScreenLock = { want: false, lock: null });"
      + " s.want = on;"
      + " const take = () => { if (s.want && !s.lock && navigator.wakeLock && document.visibilityState === 'visible')"
      + "   navigator.wakeLock.request('screen').then((l) => { if (!s.want) { l.release(); return; } s.lock = l;"
      + "     l.addEventListener('release', () => { if (s.lock === l) s.lock = null; }); }).catch(() => {}); };"
      + " if (!s.listening) { s.listening = true; document.addEventListener('visibilitychange', take); }"
      + " if (on) take(); else if (s.lock) { const l = s.lock; s.lock = null; l.release().catch(() => {}); }")
  public static native void keepScreenOn(boolean on);
}

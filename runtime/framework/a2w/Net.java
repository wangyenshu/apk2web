package a2w;

import org.teavm.jso.JSBody;

/** The page's network state (site/hw.js "network"). */
public final class Net {
  private Net() {}
  @JSBody(script = "return HW.net.state();")
  private static native String stateJoined();
  @JSBody(script = "HW.net.watch();")
  public static native void watch();

  /** bytes the page has received (Resource Timing transfer sizes) */
  @JSBody(script = "return HW.net.received();")
  public static native double received();
  /** responses the page has received */
  @JSBody(script = "return HW.net.responseCount();")
  public static native double responses();
  /** a snapshot: online, the connection's type ("" when the browser does not tell), effective type, downlink Mbit/s, rtt ms, save-data */
  public static final class State {
    public final boolean online, saveData;
    public final String type, effectiveType;
    public final double downlinkMbps, rttMs, downlinkMaxMbps;
    State(String joined) {
      String[] p = Res.split(joined);
      online = !"0".equals(p[0]);
      type = p[1];
      effectiveType = p[2];
      downlinkMbps = num(p[3]);
      rttMs = num(p[4]);
      saveData = "1".equals(p[5]);
      downlinkMaxMbps = p.length > 6 ? num(p[6]) : -1;
    }
    private static double num(String s) { try { return Double.parseDouble(s); } catch (NumberFormatException e) { return -1; } }
    public boolean sameAs(State o) {
      return o != null && online == o.online && saveData == o.saveData && type.equals(o.type) && effectiveType.equals(o.effectiveType)
          && downlinkMbps == o.downlinkMbps && rttMs == o.rttMs;
    }
  }
  public static State state() { return new State(stateJoined()); }
}

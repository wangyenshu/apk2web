package a2w.jdk.net;

/** java.net.NetPermission: Android's legacy security model, where permission objects grant everything. */
public final class NetPermission extends a2w.jdk.security.BasicPermission {
  public NetPermission(String name) { super(""); }
  public NetPermission(String name, String actions) { super("", ""); }
}

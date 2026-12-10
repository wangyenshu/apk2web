package a2w.jdk.nio.file;

/** java.nio.file.LinkPermission: Android's legacy security model, where permission objects grant everything. */
public final class LinkPermission extends a2w.jdk.security.BasicPermission {
  public LinkPermission(java.lang.String name) { super(""); }
  public LinkPermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}

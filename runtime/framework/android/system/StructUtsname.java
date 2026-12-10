package android.system;

public final class StructUtsname {
  public final String sysname, nodename, release, version, machine;
  public StructUtsname(String sysname, String nodename, String release, String version, String machine) {
    this.sysname = sysname; this.nodename = nodename; this.release = release; this.version = version; this.machine = machine;
  }
  /** as libcore's Objects.toString: the class's simple name and its fields (strings quoted) */
  @Override public String toString() {
    return "StructUtsname[sysname=" + q(sysname) + ",nodename=" + q(nodename) + ",release=" + q(release) + ",version=" + q(version) + ",machine=" + q(machine) + "]";
  }
  private static String q(String s) { return s == null ? "null" : "\"" + s + "\""; }
}

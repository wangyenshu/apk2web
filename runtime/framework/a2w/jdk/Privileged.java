package a2w.jdk;

/**
 * Members of TeaVM's class library that are private there. Each nested class stands in for the class its name spells
 * (java_io_PrintWriter for java.io.PrintWriter), with the members of the same name and type: the TeaVM compiler plugin
 * (jp.teavm.FiberFix) turns this class's allocations, constructor calls, casts and field accesses of a stand-in into
 * the real class's.
 */
public final class Privileged {
  private Privileged() {}

  static final class java_io_PrintWriter { boolean ioError; }

  static final class java_net_URLDecoder { }

  /** new URLDecoder() (only Android declares it public) */
  public static java.net.URLDecoder newURLDecoder() { return (java.net.URLDecoder) (Object) new java_net_URLDecoder(); }

  /** PrintWriter.clearError: TeaVM's PrintWriter keeps its error flag in a private field and cannot clear it */
  public static void clearError(java.io.PrintWriter w) { ((java_io_PrintWriter) (Object) w).ioError = false; }
}

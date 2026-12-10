package a2w.jdk.lang;

/** java.lang.Compiler: there is no JIT to direct (Android's answers). */
public final class Compiler {
  private Compiler() { }
  public static Object command(Object cmd) { return null; }
  public static boolean compileClass(Class<?> classToCompile) { return false; }
  public static boolean compileClasses(String nameRoot) { return false; }
  public static void disable() { }
  public static void enable() { }
}

// From the Android SDK's declaration (tools/genapi.sh), moved here: Dalvik's stack queries (API 1-8), from the
// calling thread's stack trace and the app's class loader (the page has one).
package dalvik.system;

public final class VMStack {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VMStack(a2w.Hidden hidden) { }
  public VMStack() { this((a2w.Hidden) null); }
  private static ClassLoader appLoader() {
    android.app.Application app = android.app.ActivityThread.currentApplication();
    ClassLoader l = app != null ? app.getClassLoader() : null;
    return l != null ? l : VMStack.class.getClassLoader();
  }
  /** the class loader of the method that called the caller */
  public static java.lang.ClassLoader getCallingClassLoader() { return appLoader(); }
  /** the class loader of the caller's caller's caller */
  public static java.lang.ClassLoader getCallingClassLoader2() { return appLoader(); }
  /** the classes of the calling methods, innermost first (those the page can name), at most maxDepth of them */
  public static java.lang.Class<?>[] getClasses(int maxDepth, boolean stopAtPrivileged) {
    StackTraceElement[] st = new Throwable().getStackTrace();
    java.util.ArrayList<Class<?>> out = new java.util.ArrayList<>();
    for (int i = 1; i < st.length && (maxDepth < 0 || out.size() < maxDepth); i++) {
      try { out.add(Class.forName(st[i].getClassName(), false, appLoader())); } catch (Throwable e) { }
    }
    return out.toArray(new Class<?>[0]);
  }
  public static java.lang.StackTraceElement[] getThreadStackTrace(java.lang.Thread t) { return t.getStackTrace(); }
}

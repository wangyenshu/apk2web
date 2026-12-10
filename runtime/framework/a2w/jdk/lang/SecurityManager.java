package a2w.jdk.lang;

/** java.lang.SecurityManager: Android's legacy security model, where every check passes. */
public class SecurityManager {
  public SecurityManager() {}
  protected Class<?>[] getClassContext() { return null; }
  public Object getSecurityContext() { return null; }
  public void checkPermission(java.security.Permission perm) {}
  public void checkPermission(java.security.Permission perm, Object context) {}
  public void checkCreateClassLoader() {}
  public void checkAccess(Thread t) {}
  public void checkAccess(ThreadGroup g) {}
  public void checkExit(int status) {}
  public void checkExec(String cmd) {}
  public void checkLink(String lib) {}
  public void checkRead(a2w.jdk.FileDescriptor fd) {}
  public void checkRead(String file) {}
  public void checkRead(String file, Object context) {}
  public void checkWrite(a2w.jdk.FileDescriptor fd) {}
  public void checkWrite(String file) {}
  public void checkDelete(String file) {}
  public void checkConnect(String host, int port) {}
  public void checkConnect(String host, int port, Object context) {}
  public void checkListen(int port) {}
  public void checkAccept(String host, int port) {}
  public void checkMulticast(a2w.jdk.net.InetAddress maddr) {}
  @Deprecated public void checkMulticast(a2w.jdk.net.InetAddress maddr, byte ttl) {}
  public void checkPropertiesAccess() {}
  public void checkPropertyAccess(String key) {}
  public void checkPrintJobAccess() {}
  public void checkPackageAccess(String pkg) {}
  public void checkPackageDefinition(String pkg) {}
  public void checkSetFactory() {}
  public void checkSecurityAccess(String target) {}
  public ThreadGroup getThreadGroup() { return a2w.jdk.Compat.Thread_getThreadGroup(Thread.currentThread()); }
  // the legacy members (Android's answers: there is no class context to look at)
  @Deprecated protected boolean inCheck;
  @Deprecated public boolean getInCheck() { return inCheck; }
  @Deprecated protected int classDepth(String name) { return -1; }
  @Deprecated protected int classLoaderDepth() { return -1; }
  @Deprecated protected ClassLoader currentClassLoader() { return null; }
  @Deprecated protected Class<?> currentLoadedClass() { return null; }
  @Deprecated protected boolean inClass(String name) { return false; }
  @Deprecated protected boolean inClassLoader() { return false; }
  @Deprecated public boolean checkTopLevelWindow(Object window) { return true; }
  @Deprecated public void checkSystemClipboardAccess() {}
  @Deprecated public void checkAwtEventQueueAccess() {}
  @Deprecated public void checkMemberAccess(Class<?> clazz, int which) {}
}

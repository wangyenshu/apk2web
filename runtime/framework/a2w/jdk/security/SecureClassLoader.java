package a2w.jdk.security;

/** java.security.SecureClassLoader: as on Android, class files can't be defined at run time. */
public class SecureClassLoader extends ClassLoader {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SecureClassLoader(a2w.Hidden hidden) { super(); }
  protected SecureClassLoader(ClassLoader parent) { super(parent); }
  protected SecureClassLoader() { super(); }
  protected final Class<?> defineClass(String name, byte[] b, int off, int len, CodeSource cs) {
    throw new UnsupportedOperationException("can't load this type of class file");
  }
  protected final Class<?> defineClass(String name, java.nio.ByteBuffer b, CodeSource cs) {
    throw new UnsupportedOperationException("can't load this type of class file");
  }
  protected PermissionCollection getPermissions(CodeSource codesource) { return null; }
}

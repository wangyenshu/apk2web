package dalvik.system;

/** dalvik.system.InMemoryDexClassLoader: dex code in buffers cannot be loaded at run time; the app's classes can. */
public final class InMemoryDexClassLoader extends BaseDexClassLoader {
  public InMemoryDexClassLoader(java.nio.ByteBuffer[] dexBuffers, String librarySearchPath, ClassLoader parent) {
    super("memory", null, librarySearchPath, parent);
    if (dexBuffers == null) throw new NullPointerException("dexBuffers must not be null");
    android.util.Log.w("apk2web", "InMemoryDexClassLoader: code loaded at run time is not available; the app's own classes are");
  }
  public InMemoryDexClassLoader(java.nio.ByteBuffer[] dexBuffers, ClassLoader parent) { this(dexBuffers, null, parent); }
  public InMemoryDexClassLoader(java.nio.ByteBuffer dexBuffer, ClassLoader parent) { this(new java.nio.ByteBuffer[] {dexBuffer}, parent); }
}

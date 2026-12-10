// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.util.jar;

/**
 * java.util.jar.Pack200 (deprecated; gone from the JDK since 14): the runtime has no pack200 packer or unpacker, so
 * newPacker and newUnpacker fail as they do when the implementation class cannot be loaded. The interfaces'
 * property change listener methods are the deprecated defaults, which do nothing.
 */
public abstract class Pack200 {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Pack200(a2w.Hidden hidden) { }
  public static a2w.jdk.util.jar.Pack200.Packer newPacker() { return (Packer) newInstance("java.util.jar.Pack200.Packer", "com.sun.java.util.jar.pack.PackerImpl"); }
  public static a2w.jdk.util.jar.Pack200.Unpacker newUnpacker() { return (Unpacker) newInstance("java.util.jar.Pack200.Unpacker", "com.sun.java.util.jar.pack.UnpackerImpl"); }

  /** the implementation the system property names, else the JDK's (not here) */
  private static Object newInstance(String property, String defaultImpl) {
    String name = System.getProperty(property, "");
    if (name.isEmpty()) name = defaultImpl;
    try {
      return Class.forName(name).newInstance();
    } catch (ClassNotFoundException e) {
      throw new Error("No pack200 implementation: " + name + " (system property " + property + ")", e);
    } catch (InstantiationException | IllegalAccessException | ClassCastException e) {
      throw new Error("Cannot make the pack200 implementation " + name + " (system property " + property + ")", e);
    }
  }

  public interface Packer {
    java.lang.String CLASS_ATTRIBUTE_PFX = "pack.class.attribute.";
    java.lang.String CODE_ATTRIBUTE_PFX = "pack.code.attribute.";
    java.lang.String DEFLATE_HINT = "pack.deflate.hint";
    java.lang.String EFFORT = "pack.effort";
    java.lang.String ERROR = "error";
    java.lang.String FALSE = "false";
    java.lang.String FIELD_ATTRIBUTE_PFX = "pack.field.attribute.";
    java.lang.String KEEP = "keep";
    java.lang.String KEEP_FILE_ORDER = "pack.keep.file.order";
    java.lang.String LATEST = "latest";
    java.lang.String METHOD_ATTRIBUTE_PFX = "pack.method.attribute.";
    java.lang.String MODIFICATION_TIME = "pack.modification.time";
    java.lang.String PASS = "pass";
    java.lang.String PASS_FILE_PFX = "pack.pass.file.";
    java.lang.String PROGRESS = "pack.progress";
    java.lang.String SEGMENT_LIMIT = "pack.segment.limit";
    java.lang.String STRIP = "strip";
    java.lang.String TRUE = "true";
    java.lang.String UNKNOWN_ATTRIBUTE = "pack.unknown.attribute";
    @Deprecated default void addPropertyChangeListener(a2w.jdk.beans.PropertyChangeListener listener) { }
    void pack(a2w.jdk.util.jar.JarFile p0, java.io.OutputStream p1) throws java.io.IOException;
    void pack(a2w.jdk.util.jar.JarInputStream p0, java.io.OutputStream p1) throws java.io.IOException;
    java.util.SortedMap<java.lang.String, java.lang.String> properties();
    @Deprecated default void removePropertyChangeListener(a2w.jdk.beans.PropertyChangeListener listener) { }
  }

  public interface Unpacker {
    java.lang.String DEFLATE_HINT = "unpack.deflate.hint";
    java.lang.String FALSE = "false";
    java.lang.String KEEP = "keep";
    java.lang.String PROGRESS = "unpack.progress";
    java.lang.String TRUE = "true";
    @Deprecated default void addPropertyChangeListener(a2w.jdk.beans.PropertyChangeListener listener) { }
    java.util.SortedMap<java.lang.String, java.lang.String> properties();
    @Deprecated default void removePropertyChangeListener(a2w.jdk.beans.PropertyChangeListener listener) { }
    void unpack(java.io.File p0, java.util.jar.JarOutputStream p1) throws java.io.IOException;
    void unpack(java.io.InputStream p0, java.util.jar.JarOutputStream p1) throws java.io.IOException;
  }
}

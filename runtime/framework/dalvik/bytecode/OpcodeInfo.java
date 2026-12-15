// From the Android SDK's declaration (tools/genapi.sh), moved here: the values of libcore's OpcodeInfo.
package dalvik.bytecode;

public final class OpcodeInfo {
  public static final int MAXIMUM_PACKED_VALUE;
  public static final int MAXIMUM_VALUE;
  static {
    // not constants, so that compiled code does not depend on them (libcore)
    MAXIMUM_VALUE = 65535;
    MAXIMUM_PACKED_VALUE = 255;
  }
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public OpcodeInfo(a2w.Hidden hidden) { }
}

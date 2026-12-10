package android.hardware.security.keymint;

/** KeyMint's tag types (the AIDL constants of hardware/interfaces/security/keymint). @hide */
public final class TagType {
  private TagType() {}
  public static final int INVALID = 0;
  public static final int ENUM = 1 << 28;
  public static final int ENUM_REP = 2 << 28;
  public static final int UINT = 3 << 28;
  public static final int UINT_REP = 4 << 28;
  public static final int ULONG = 5 << 28;
  public static final int DATE = 6 << 28;
  public static final int BOOL = 7 << 28;
  public static final int BIGNUM = 8 << 28;
  public static final int BYTES = 9 << 28;
  public static final int ULONG_REP = 10 << 28;
}

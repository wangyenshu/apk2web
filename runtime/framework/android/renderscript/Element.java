package android.renderscript;

/** (deprecated) The type of one cell of an allocation: a basic type or vector, a pixel, or a structure of elements. */
@Deprecated
public class Element extends BaseObj {
  int mSize;
  Element[] mElements;
  String[] mElementNames;
  int[] mArraySizes;
  int[] mOffsetInBytes;
  int[] mVisibleElementMap;
  DataType mType;
  DataKind mKind;
  boolean mNormalized;
  int mVectorSize;

  public enum DataType {
    NONE(0, 0), FLOAT_16(1, 2), FLOAT_32(2, 4), FLOAT_64(3, 8), SIGNED_8(4, 1), SIGNED_16(5, 2), SIGNED_32(6, 4), SIGNED_64(7, 8),
    UNSIGNED_8(8, 1), UNSIGNED_16(9, 2), UNSIGNED_32(10, 4), UNSIGNED_64(11, 8), BOOLEAN(12, 1), UNSIGNED_5_6_5(13, 2),
    UNSIGNED_5_5_5_1(14, 2), UNSIGNED_4_4_4_4(15, 2), MATRIX_4X4(16, 64), MATRIX_3X3(17, 36), MATRIX_2X2(18, 16),
    RS_ELEMENT(1000), RS_TYPE(1001), RS_ALLOCATION(1002), RS_SAMPLER(1003), RS_SCRIPT(1004), RS_MESH(1005), RS_PROGRAM_FRAGMENT(1006),
    RS_PROGRAM_VERTEX(1007), RS_PROGRAM_RASTER(1008), RS_PROGRAM_STORE(1009), RS_FONT(1010);
    int mID, mSize;
    DataType(int id) { mID = id; mSize = 4; }   // object handles: 32-bit
    DataType(int id, int size) { mID = id; mSize = size; }
  }
  public enum DataKind {
    USER(0), PIXEL_L(7), PIXEL_A(8), PIXEL_LA(9), PIXEL_RGB(10), PIXEL_RGBA(11), PIXEL_DEPTH(12), PIXEL_YUV(13);
    int mID;
    DataKind(int id) { mID = id; }
  }

  private void updateVisibleSubElements() {
    if (mElements == null) return;
    int noPaddingFieldCount = 0;
    for (String n : mElementNames) if (n.charAt(0) != '#') noPaddingFieldCount++;
    mVisibleElementMap = new int[noPaddingFieldCount];
    int ctNoPadding = 0;
    for (int ct = 0; ct < mElementNames.length; ct++) if (mElementNames[ct].charAt(0) != '#') mVisibleElementMap[ctNoPadding++] = ct;
  }
  /** a structure */
  Element(RenderScript rs, Element[] e, String[] n, int[] as) {
    super(rs);
    mSize = 0;
    mVectorSize = 1;
    mElements = e;
    mElementNames = n;
    mArraySizes = as;
    mType = DataType.NONE;
    mKind = DataKind.USER;
    mOffsetInBytes = new int[mElements.length];
    for (int ct = 0; ct < mElements.length; ct++) {
      mOffsetInBytes[ct] = mSize;
      mSize += mElements[ct].mSize * mArraySizes[ct];
    }
    updateVisibleSubElements();
  }
  /** a basic type, vector or pixel */
  Element(RenderScript rs, DataType dt, DataKind dk, boolean norm, int size) {
    super(rs);
    if (dt != DataType.UNSIGNED_5_6_5 && dt != DataType.UNSIGNED_4_4_4_4 && dt != DataType.UNSIGNED_5_5_5_1) {
      mSize = size == 3 ? dt.mSize * 4 : dt.mSize * size;
    } else {
      mSize = dt.mSize;
    }
    mType = dt;
    mKind = dk;
    mNormalized = norm;
    mVectorSize = size;
  }

  public int getBytesSize() { return mSize; }
  public int getVectorSize() { return mVectorSize; }
  public boolean isComplex() {
    if (mElements == null) return false;
    for (Element e : mElements) if (e.mElements != null) return true;
    return false;
  }
  public int getSubElementCount() { return mVisibleElementMap == null ? 0 : mVisibleElementMap.length; }
  private int visible(int index) {
    if (mVisibleElementMap == null) throw new RSIllegalArgumentException("Element contains no sub-elements");
    if (index < 0 || index >= mVisibleElementMap.length) throw new RSIllegalArgumentException("Illegal sub-element index");
    return mVisibleElementMap[index];
  }
  public Element getSubElement(int index) { return mElements[visible(index)]; }
  public String getSubElementName(int index) { return mElementNames[visible(index)]; }
  public int getSubElementArraySize(int index) { return mArraySizes[visible(index)]; }
  public int getSubElementOffsetBytes(int index) { return mOffsetInBytes[visible(index)]; }
  public DataType getDataType() { return mType; }
  public DataKind getDataKind() { return mKind; }

  /** elements of the same shape are the same element (the driver keeps one of each) */
  @Override public boolean equals(Object obj) {
    if (this == obj) return true;
    if (!(obj instanceof Element)) return false;
    Element o = (Element) obj;
    if (mType != o.mType || mKind != o.mKind || mNormalized != o.mNormalized || mVectorSize != o.mVectorSize || mSize != o.mSize) return false;
    if (mElements == null || o.mElements == null) return mElements == o.mElements;
    return java.util.Arrays.equals(mElements, o.mElements) && java.util.Arrays.equals(mElementNames, o.mElementNames)
        && java.util.Arrays.equals(mArraySizes, o.mArraySizes);
  }
  @Override public int hashCode() {
    return java.util.Objects.hash(mType, mKind, mNormalized, mVectorSize, mSize, mElements == null ? 0 : java.util.Arrays.hashCode(mElements));
  }
  /** the same element, or one of the same basic type, size and vector size */
  public boolean isCompatible(Element e) {
    if (this.equals(e)) return true;
    return e != null && mSize == e.mSize && mType != DataType.NONE && mType == e.mType && mVectorSize == e.mVectorSize;
  }

  // ---------------------------------------------------------------- the platform's elements (one per context)
  private static Element cached(RenderScript rs, String key, DataType dt, DataKind dk, boolean norm, int size) {
    rs.validate();
    Element e = rs.mElements.get(key);
    if (e == null) {
      e = new Element(rs, dt, dk, norm, size);
      rs.mElements.put(key, e);
    }
    return e;
  }
  private static Element user(RenderScript rs, DataType dt) { return cached(rs, dt.name(), dt, DataKind.USER, false, 1); }
  private static Element vec(RenderScript rs, DataType dt, int n) { return cached(rs, dt.name() + "_" + n, dt, DataKind.USER, false, n); }
  public static Element BOOLEAN(RenderScript rs) { return user(rs, DataType.BOOLEAN); }
  public static Element U8(RenderScript rs) { return user(rs, DataType.UNSIGNED_8); }
  public static Element I8(RenderScript rs) { return user(rs, DataType.SIGNED_8); }
  public static Element U16(RenderScript rs) { return user(rs, DataType.UNSIGNED_16); }
  public static Element I16(RenderScript rs) { return user(rs, DataType.SIGNED_16); }
  public static Element U32(RenderScript rs) { return user(rs, DataType.UNSIGNED_32); }
  public static Element I32(RenderScript rs) { return user(rs, DataType.SIGNED_32); }
  public static Element U64(RenderScript rs) { return user(rs, DataType.UNSIGNED_64); }
  public static Element I64(RenderScript rs) { return user(rs, DataType.SIGNED_64); }
  public static Element F16(RenderScript rs) { return user(rs, DataType.FLOAT_16); }
  public static Element F32(RenderScript rs) { return user(rs, DataType.FLOAT_32); }
  public static Element F64(RenderScript rs) { return user(rs, DataType.FLOAT_64); }
  public static Element ELEMENT(RenderScript rs) { return user(rs, DataType.RS_ELEMENT); }
  public static Element TYPE(RenderScript rs) { return user(rs, DataType.RS_TYPE); }
  public static Element ALLOCATION(RenderScript rs) { return user(rs, DataType.RS_ALLOCATION); }
  public static Element SAMPLER(RenderScript rs) { return user(rs, DataType.RS_SAMPLER); }
  public static Element SCRIPT(RenderScript rs) { return user(rs, DataType.RS_SCRIPT); }
  public static Element MESH(RenderScript rs) { return user(rs, DataType.RS_MESH); }
  public static Element PROGRAM_FRAGMENT(RenderScript rs) { return user(rs, DataType.RS_PROGRAM_FRAGMENT); }
  public static Element PROGRAM_VERTEX(RenderScript rs) { return user(rs, DataType.RS_PROGRAM_VERTEX); }
  public static Element PROGRAM_RASTER(RenderScript rs) { return user(rs, DataType.RS_PROGRAM_RASTER); }
  public static Element PROGRAM_STORE(RenderScript rs) { return user(rs, DataType.RS_PROGRAM_STORE); }
  public static Element FONT(RenderScript rs) { return user(rs, DataType.RS_FONT); }
  public static Element A_8(RenderScript rs) { return createPixel(rs, DataType.UNSIGNED_8, DataKind.PIXEL_A); }
  public static Element RGB_565(RenderScript rs) { return createPixel(rs, DataType.UNSIGNED_5_6_5, DataKind.PIXEL_RGB); }
  public static Element RGB_888(RenderScript rs) { return createPixel(rs, DataType.UNSIGNED_8, DataKind.PIXEL_RGB); }
  public static Element RGBA_5551(RenderScript rs) { return createPixel(rs, DataType.UNSIGNED_5_5_5_1, DataKind.PIXEL_RGBA); }
  public static Element RGBA_4444(RenderScript rs) { return createPixel(rs, DataType.UNSIGNED_4_4_4_4, DataKind.PIXEL_RGBA); }
  public static Element RGBA_8888(RenderScript rs) { return createPixel(rs, DataType.UNSIGNED_8, DataKind.PIXEL_RGBA); }
  public static Element F16_2(RenderScript rs) { return vec(rs, DataType.FLOAT_16, 2); }
  public static Element F16_3(RenderScript rs) { return vec(rs, DataType.FLOAT_16, 3); }
  public static Element F16_4(RenderScript rs) { return vec(rs, DataType.FLOAT_16, 4); }
  public static Element F32_2(RenderScript rs) { return vec(rs, DataType.FLOAT_32, 2); }
  public static Element F32_3(RenderScript rs) { return vec(rs, DataType.FLOAT_32, 3); }
  public static Element F32_4(RenderScript rs) { return vec(rs, DataType.FLOAT_32, 4); }
  public static Element F64_2(RenderScript rs) { return vec(rs, DataType.FLOAT_64, 2); }
  public static Element F64_3(RenderScript rs) { return vec(rs, DataType.FLOAT_64, 3); }
  public static Element F64_4(RenderScript rs) { return vec(rs, DataType.FLOAT_64, 4); }
  public static Element U8_2(RenderScript rs) { return vec(rs, DataType.UNSIGNED_8, 2); }
  public static Element U8_3(RenderScript rs) { return vec(rs, DataType.UNSIGNED_8, 3); }
  public static Element U8_4(RenderScript rs) { return vec(rs, DataType.UNSIGNED_8, 4); }
  public static Element I8_2(RenderScript rs) { return vec(rs, DataType.SIGNED_8, 2); }
  public static Element I8_3(RenderScript rs) { return vec(rs, DataType.SIGNED_8, 3); }
  public static Element I8_4(RenderScript rs) { return vec(rs, DataType.SIGNED_8, 4); }
  public static Element U16_2(RenderScript rs) { return vec(rs, DataType.UNSIGNED_16, 2); }
  public static Element U16_3(RenderScript rs) { return vec(rs, DataType.UNSIGNED_16, 3); }
  public static Element U16_4(RenderScript rs) { return vec(rs, DataType.UNSIGNED_16, 4); }
  public static Element I16_2(RenderScript rs) { return vec(rs, DataType.SIGNED_16, 2); }
  public static Element I16_3(RenderScript rs) { return vec(rs, DataType.SIGNED_16, 3); }
  public static Element I16_4(RenderScript rs) { return vec(rs, DataType.SIGNED_16, 4); }
  public static Element U32_2(RenderScript rs) { return vec(rs, DataType.UNSIGNED_32, 2); }
  public static Element U32_3(RenderScript rs) { return vec(rs, DataType.UNSIGNED_32, 3); }
  public static Element U32_4(RenderScript rs) { return vec(rs, DataType.UNSIGNED_32, 4); }
  public static Element I32_2(RenderScript rs) { return vec(rs, DataType.SIGNED_32, 2); }
  public static Element I32_3(RenderScript rs) { return vec(rs, DataType.SIGNED_32, 3); }
  public static Element I32_4(RenderScript rs) { return vec(rs, DataType.SIGNED_32, 4); }
  public static Element U64_2(RenderScript rs) { return vec(rs, DataType.UNSIGNED_64, 2); }
  public static Element U64_3(RenderScript rs) { return vec(rs, DataType.UNSIGNED_64, 3); }
  public static Element U64_4(RenderScript rs) { return vec(rs, DataType.UNSIGNED_64, 4); }
  public static Element I64_2(RenderScript rs) { return vec(rs, DataType.SIGNED_64, 2); }
  public static Element I64_3(RenderScript rs) { return vec(rs, DataType.SIGNED_64, 3); }
  public static Element I64_4(RenderScript rs) { return vec(rs, DataType.SIGNED_64, 4); }
  public static Element YUV(RenderScript rs) { return createPixel(rs, DataType.UNSIGNED_8, DataKind.PIXEL_YUV); }
  public static Element MATRIX_4X4(RenderScript rs) { return user(rs, DataType.MATRIX_4X4); }
  @Deprecated public static Element MATRIX4X4(RenderScript rs) { return MATRIX_4X4(rs); }
  public static Element MATRIX_3X3(RenderScript rs) { return user(rs, DataType.MATRIX_3X3); }
  public static Element MATRIX_2X2(RenderScript rs) { return user(rs, DataType.MATRIX_2X2); }

  /** (deprecated before API 1's release, kept for scripts' reflected code) a single basic element */
  static Element createUser(RenderScript rs, DataType dt) { return user(rs, dt); }

  public static Element createVector(RenderScript rs, DataType dt, int size) {
    if (size < 2 || size > 4) throw new RSIllegalArgumentException("Vector size out of range 2-4.");
    switch (dt) {
      case FLOAT_16: case FLOAT_32: case FLOAT_64: case SIGNED_8: case SIGNED_16: case SIGNED_32: case SIGNED_64: case UNSIGNED_8:
      case UNSIGNED_16: case UNSIGNED_32: case UNSIGNED_64: case BOOLEAN:
        return vec(rs, dt, size);
      default:
        throw new RSIllegalArgumentException("Cannot create vector of non-primitive type.");
    }
  }
  public static Element createPixel(RenderScript rs, DataType dt, DataKind dk) {
    if (!(dk == DataKind.PIXEL_L || dk == DataKind.PIXEL_A || dk == DataKind.PIXEL_LA || dk == DataKind.PIXEL_RGB
        || dk == DataKind.PIXEL_RGBA || dk == DataKind.PIXEL_DEPTH || dk == DataKind.PIXEL_YUV)) {
      throw new RSIllegalArgumentException("Unsupported DataKind");
    }
    if (!(dt == DataType.UNSIGNED_8 || dt == DataType.UNSIGNED_16 || dt == DataType.UNSIGNED_5_6_5 || dt == DataType.UNSIGNED_4_4_4_4
        || dt == DataType.UNSIGNED_5_5_5_1)) {
      throw new RSIllegalArgumentException("Unsupported DataType");
    }
    if (dt == DataType.UNSIGNED_5_6_5 && dk != DataKind.PIXEL_RGB) throw new RSIllegalArgumentException("Bad kind and type combo");
    if (dt == DataType.UNSIGNED_5_5_5_1 && dk != DataKind.PIXEL_RGBA) throw new RSIllegalArgumentException("Bad kind and type combo");
    if (dt == DataType.UNSIGNED_4_4_4_4 && dk != DataKind.PIXEL_RGBA) throw new RSIllegalArgumentException("Bad kind and type combo");
    if (dt == DataType.UNSIGNED_16 && dk != DataKind.PIXEL_DEPTH) throw new RSIllegalArgumentException("Bad kind and type combo");
    int size = 1;
    switch (dk) {
      case PIXEL_LA: size = 2; break;
      case PIXEL_RGB: size = 3; break;
      case PIXEL_RGBA: size = 4; break;
      default: break;
    }
    return cached(rs, dt.name() + "_" + dk.name(), dt, dk, true, size);
  }

  /** a structure of named sub-elements (names starting with '#' are padding, hidden from the sub-element accessors) */
  public static class Builder {
    RenderScript mRS;
    Element[] mElements = new Element[8];
    String[] mElementNames = new String[8];
    int[] mArraySizes = new int[8];
    int mCount, mSkipPadding;
    public Builder(RenderScript rs) { mRS = rs; }
    public Builder add(Element element, String name, int arraySize) {
      if (arraySize < 1) throw new RSIllegalArgumentException("Array size cannot be less than 1.");
      // Skip padding fields after a vector 3 type
      if (mSkipPadding != 0 && name.startsWith("#padding_")) { mSkipPadding = 0; return this; }
      mSkipPadding = element.mVectorSize == 3 ? 1 : 0;
      if (mCount == mElements.length) {
        mElements = java.util.Arrays.copyOf(mElements, mCount + 8);
        mElementNames = java.util.Arrays.copyOf(mElementNames, mCount + 8);
        mArraySizes = java.util.Arrays.copyOf(mArraySizes, mCount + 8);
      }
      mElements[mCount] = element;
      mElementNames[mCount] = name;
      mArraySizes[mCount] = arraySize;
      mCount++;
      return this;
    }
    public Builder add(Element element, String name) { return add(element, name, 1); }
    public Element create() {
      mRS.validate();
      return new Element(mRS, java.util.Arrays.copyOf(mElements, mCount), java.util.Arrays.copyOf(mElementNames, mCount),
          java.util.Arrays.copyOf(mArraySizes, mCount));
    }
  }
}

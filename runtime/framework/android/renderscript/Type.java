package android.renderscript;

/** (deprecated) The shape of an allocation: its element and dimensions (X, Y, Z, mipmap levels, cube faces, YUV). */
@Deprecated
public class Type extends BaseObj {
  int mDimX, mDimY, mDimZ, mDimYuv, mElementCount;
  boolean mDimMipmaps, mDimFaces;
  Element mElement;

  public enum CubemapFace {
    POSITIVE_X(0), NEGATIVE_X(1), POSITIVE_Y(2), NEGATIVE_Y(3), POSITIVE_Z(4), NEGATIVE_Z(5),
    @Deprecated POSITVE_X(0), @Deprecated POSITVE_Y(2), @Deprecated POSITVE_Z(4);
    int mID;
    CubemapFace(int id) { mID = id; }
  }

  Type(RenderScript rs, Element e, int x, int y, int z, boolean mips, boolean faces, int yuv) {
    super(rs);
    mElement = e; mDimX = x; mDimY = y; mDimZ = z; mDimMipmaps = mips; mDimFaces = faces; mDimYuv = yuv;
    calcElementCount();
  }
  /** types of the same shape are the same type (the driver keeps one of each) */
  @Override public boolean equals(Object obj) {
    if (this == obj) return true;
    if (!(obj instanceof Type)) return false;
    Type o = (Type) obj;
    return mElement.equals(o.mElement) && mDimX == o.mDimX && mDimY == o.mDimY && mDimZ == o.mDimZ && mDimMipmaps == o.mDimMipmaps
        && mDimFaces == o.mDimFaces && mDimYuv == o.mDimYuv;
  }
  @Override public int hashCode() { return java.util.Objects.hash(mElement, mDimX, mDimY, mDimZ, mDimMipmaps, mDimFaces, mDimYuv); }
  public Element getElement() { return mElement; }
  public int getX() { return mDimX; }
  public int getY() { return mDimY; }
  public int getZ() { return mDimZ; }
  public int getYuv() { return mDimYuv; }
  public boolean hasMipmaps() { return mDimMipmaps; }
  public boolean hasFaces() { return mDimFaces; }
  public int getCount() { return mElementCount; }
  /** cells of all mipmap levels and faces */
  void calcElementCount() {
    boolean hasLod = hasMipmaps();
    int x = getX(), y = getY(), z = getZ(), faces = hasFaces() ? 6 : 1;
    if (x == 0) x = 1;
    if (y == 0) y = 1;
    if (z == 0) z = 1;
    int count = x * y * z * faces;
    while (hasLod && (x > 1 || y > 1 || z > 1)) {
      if (x > 1) x >>= 1;
      if (y > 1) y >>= 1;
      if (z > 1) z >>= 1;
      count += x * y * z * faces;
    }
    mElementCount = count;
  }
  /** the number of mipmap levels */
  int lodCount() {
    if (!mDimMipmaps) return 1;
    int x = Math.max(1, mDimX), y = Math.max(1, mDimY), z = Math.max(1, mDimZ), n = 1;
    while (x > 1 || y > 1 || z > 1) { if (x > 1) x >>= 1; if (y > 1) y >>= 1; if (z > 1) z >>= 1; n++; }
    return n;
  }
  static int lodDim(int d, int lod) { return d == 0 ? 0 : Math.max(1, d >> lod); }

  public static Type createX(RenderScript rs, Element e, int dimX) {
    if (dimX < 1) throw new RSInvalidStateException("Dimension must be >= 1.");
    return new Type(rs, e, dimX, 0, 0, false, false, 0);
  }
  public static Type createXY(RenderScript rs, Element e, int dimX, int dimY) {
    if (dimX < 1 || dimY < 1) throw new RSInvalidStateException("Dimension must be >= 1.");
    return new Type(rs, e, dimX, dimY, 0, false, false, 0);
  }
  public static Type createXYZ(RenderScript rs, Element e, int dimX, int dimY, int dimZ) {
    if (dimX < 1 || dimY < 1 || dimZ < 1) throw new RSInvalidStateException("Dimension must be >= 1.");
    return new Type(rs, e, dimX, dimY, dimZ, false, false, 0);
  }

  public static class Builder {
    RenderScript mRS;
    int mDimX = 1, mDimY, mDimZ, mYuv;
    boolean mDimMipmaps, mDimFaces;
    Element mElement;
    public Builder(RenderScript rs, Element e) {
      e.checkValid();
      mRS = rs;
      mElement = e;
    }
    public Builder setX(int value) {
      if (value < 1) throw new RSIllegalArgumentException("Values of less than 1 for Dimension X are not valid.");
      mDimX = value;
      return this;
    }
    public Builder setY(int value) {
      if (value < 1) throw new RSIllegalArgumentException("Values of less than 1 for Dimension Y are not valid.");
      mDimY = value;
      return this;
    }
    public Builder setZ(int value) {
      if (value < 1) throw new RSIllegalArgumentException("Values of less than 1 for Dimension Z are not valid.");
      mDimZ = value;
      return this;
    }
    public Builder setMipmaps(boolean value) { mDimMipmaps = value; return this; }
    public Builder setFaces(boolean value) { mDimFaces = value; return this; }
    public Builder setYuvFormat(int yuvFormat) {
      switch (yuvFormat) {
        case android.graphics.ImageFormat.NV21: case android.graphics.ImageFormat.YV12: case android.graphics.ImageFormat.YUV_420_888: break;
        default: throw new RSIllegalArgumentException("Only ImageFormat.NV21, .YV12, and .YUV_420_888 are supported..");
      }
      mYuv = yuvFormat;
      return this;
    }
    public Type create() {
      if (mDimZ > 0) {
        if (mDimX < 1 || mDimY < 1) throw new RSInvalidStateException("Both X and Y dimension required when Z is present.");
        if (mDimFaces) throw new RSInvalidStateException("Cube maps not supported with 3D types.");
      }
      if (mDimY > 0 && mDimX < 1) throw new RSInvalidStateException("X dimension required when Y is present.");
      if (mDimFaces && mDimY < 1) throw new RSInvalidStateException("Cube maps require 2D Types.");
      if (mYuv != 0 && (mDimZ != 0 || mDimFaces || mDimMipmaps)) throw new RSInvalidStateException("YUV only supports basic 2D.");
      return new Type(mRS, mElement, mDimX, mDimY, mDimZ, mDimMipmaps, mDimFaces, mYuv);
    }
  }
}

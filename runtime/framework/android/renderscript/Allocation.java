package android.renderscript;

import android.graphics.Bitmap;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * (deprecated) Memory for RenderScript: cells of a Type, little-endian, row after row, mipmap levels after one another
 * within each cube face. Bitmap copies use the bitmap's own pixel bytes (RGBA for ARGB_8888).
 */
@Deprecated
public class Allocation extends BaseObj {
  public static final int USAGE_SCRIPT = 1, USAGE_GRAPHICS_TEXTURE = 2, USAGE_GRAPHICS_VERTEX = 4, USAGE_GRAPHICS_CONSTANTS = 8,
      USAGE_GRAPHICS_RENDER_TARGET = 16, USAGE_IO_INPUT = 32, USAGE_IO_OUTPUT = 64, USAGE_SHARED = 128;

  public enum MipmapControl {
    MIPMAP_NONE(0), MIPMAP_FULL(1), MIPMAP_ON_SYNC_TO_TEXTURE(2);
    int mID;
    MipmapControl(int id) { mID = id; }
  }
  public interface OnBufferAvailableListener { void onBufferAvailable(Allocation a); }

  Type mType;
  Bitmap mBitmap;
  int mUsage;
  /** the cells, shared with adapters */
  byte[] mData;
  boolean mReadAllowed = true, mWriteAllowed = true, mAutoPadding;
  Allocation mAdaptedAllocation;
  int mSelectedX, mSelectedY, mSelectedZ, mSelectedLOD;
  Type.CubemapFace mSelectedFace = Type.CubemapFace.POSITIVE_X;
  int mCurrentDimX, mCurrentDimY, mCurrentDimZ, mCurrentCount;
  android.view.Surface mSurface;
  OnBufferAvailableListener mBufferNotifier;
  long mTimeStamp = -1;
  private ByteBuffer mByteBuffer;

  Allocation(RenderScript rs, Type t, int usage) {
    super(rs);
    if ((usage & ~(USAGE_SCRIPT | USAGE_GRAPHICS_TEXTURE | USAGE_GRAPHICS_VERTEX | USAGE_GRAPHICS_CONSTANTS | USAGE_GRAPHICS_RENDER_TARGET
        | USAGE_IO_INPUT | USAGE_IO_OUTPUT | USAGE_SHARED)) != 0) {
      throw new RSIllegalArgumentException("Unknown usage specified.");
    }
    if ((usage & USAGE_IO_INPUT) != 0) {
      mWriteAllowed = false;
      if ((usage & ~(USAGE_IO_INPUT | USAGE_GRAPHICS_TEXTURE | USAGE_SCRIPT)) != 0) throw new RSIllegalArgumentException("Invalid usage combination.");
    }
    mType = t;
    mUsage = usage;
    mData = new byte[storageBytes(t)];
    updateCacheInfo(t);
  }
  /** an adapter: a view of a's cells */
  Allocation(RenderScript rs, Allocation a, Type t) {
    super(rs);
    mAdaptedAllocation = a;
    mType = t;
    mUsage = a.mUsage;
    mData = a.mData;
    mReadAllowed = a.mReadAllowed;
    mWriteAllowed = a.mWriteAllowed;
    updateCacheInfo(t);
  }
  static int storageBytes(Type t) {
    if (t.mDimYuv != 0) {
      int w = Math.max(1, t.mDimX), h = Math.max(1, t.mDimY);
      return w * h + 2 * ((w + 1) / 2) * ((h + 1) / 2);   // 4:2:0
    }
    return t.getCount() * t.mElement.mSize;
  }
  void updateCacheInfo(Type t) {
    mCurrentDimX = t.getX();
    mCurrentDimY = t.getY();
    mCurrentDimZ = t.getZ();
    mCurrentCount = mCurrentDimX;
    if (mCurrentDimY > 1) mCurrentCount *= mCurrentDimY;
    if (mCurrentDimZ > 1) mCurrentCount *= mCurrentDimZ;
  }

  // ---------------------------------------------------------------- cell addressing
  /** the storage: the allocation this one adapts, or itself */
  Allocation storage() { return mAdaptedAllocation != null ? mAdaptedAllocation : this; }
  int cellBytes() { return mType.mElement.mSize; }
  /** dimensions of the selected mipmap level of the storage */
  int lodX() { return Math.max(1, Type.lodDim(storage().mType.mDimX, mSelectedLOD)); }
  int lodY() { return Math.max(1, Type.lodDim(storage().mType.mDimY, mSelectedLOD)); }
  int lodZ() { return Math.max(1, Type.lodDim(storage().mType.mDimZ, mSelectedLOD)); }
  /** the first byte of the selected level and face */
  int base() {
    Type st = storage().mType;
    int cell = st.mElement.mSize, off = 0;
    int faceBytes = st.getCount() / (st.mDimFaces ? 6 : 1) * cell;
    if (st.mDimFaces) off += mSelectedFace.mID * faceBytes;
    for (int l = 0; l < mSelectedLOD; l++) {
      off += Math.max(1, Type.lodDim(st.mDimX, l)) * Math.max(1, Type.lodDim(st.mDimY, l)) * Math.max(1, Type.lodDim(st.mDimZ, l)) * cell;
    }
    return off;
  }
  /** byte offset of cell (x, y, z) of this allocation (adapters: relative to their selected origin) */
  int offset(int x, int y, int z) {
    int cell = cellBytes();
    return base() + (((z + mSelectedZ) * lodY() + (y + mSelectedY)) * lodX() + (x + mSelectedX)) * cell;
  }

  // ---------------------------------------------------------------- information
  public Element getElement() { return mType.getElement(); }
  public int getUsage() { return mUsage; }
  public Type getType() { return mType; }
  public void setAutoPadding(boolean useAutoPadding) { mAutoPadding = useAutoPadding; }
  public int getBytesSize() {
    if (mType.mDimYuv != 0) return storageBytes(mType);
    return mType.getCount() * mType.getElement().getBytesSize();
  }
  /** the row stride of the storage, in bytes */
  public long getStride() { return (long) lodX() * cellBytes(); }
  public long getTimeStamp() { return mTimeStamp; }
  /** the cells as a little-endian buffer (1D and 2D allocations) */
  public ByteBuffer getByteBuffer() {
    if (mType.getZ() > 0) throw new RSInvalidStateException("3D Allocations cannot have a ByteBuffer");
    if (mByteBuffer == null || (mUsage & USAGE_IO_INPUT) != 0) {
      int start = offset(0, 0, 0), len = (int) getStride() * Math.max(1, mCurrentDimY);
      mByteBuffer = ByteBuffer.wrap(mData, start, Math.min(len, mData.length - start)).slice().order(ByteOrder.LITTLE_ENDIAN);
    }
    return mByteBuffer;
  }
  @Override protected void finalize() throws Throwable { super.finalize(); }
  @Override public void destroy() {
    if ((mUsage & USAGE_IO_OUTPUT) != 0) setSurface(null);
    super.destroy();
  }

  // ---------------------------------------------------------------- synchronization and IO
  public void syncAll(int srcLocation) {
    switch (srcLocation) {
      case USAGE_GRAPHICS_TEXTURE: case USAGE_SCRIPT:
        if ((mUsage & USAGE_SHARED) != 0 && mBitmap != null) copyFrom(mBitmap);
        break;
      case USAGE_GRAPHICS_CONSTANTS: case USAGE_GRAPHICS_VERTEX:
        break;
      case USAGE_SHARED:
        if ((mUsage & USAGE_SHARED) != 0 && mBitmap != null) copyTo(mBitmap);
        break;
      default:
        throw new RSIllegalArgumentException("Source must be exactly one usage type.");
    }
    mRS.validate();
  }
  /** draws the cells (RGBA_8888 or RGB_565 elements) into the output surface */
  public void ioSend() {
    if ((mUsage & USAGE_IO_OUTPUT) == 0) throw new RSIllegalArgumentException("Can only send buffer if IO_OUTPUT usage specified.");
    mRS.validate();
    if (mSurface == null || !mSurface.isValid()) return;
    Element e = mType.mElement;
    Bitmap.Config c = e.mKind == Element.DataKind.PIXEL_RGBA && e.mSize == 4 ? Bitmap.Config.ARGB_8888
        : e.mKind == Element.DataKind.PIXEL_RGB && e.mSize == 2 ? Bitmap.Config.RGB_565 : null;
    if (c == null || mCurrentDimY < 1) return;
    Bitmap b = Bitmap.createBitmap(mCurrentDimX, mCurrentDimY, c);
    copyTo(b);
    android.graphics.Canvas canvas = mSurface.lockCanvas(null);
    if (canvas == null) return;
    canvas.drawBitmap(b, 0, 0, null);
    mSurface.unlockCanvasAndPost(canvas);
  }
  /** no producer feeds the page's input allocations: the cells stay as they are */
  public void ioReceive() {
    if ((mUsage & USAGE_IO_INPUT) == 0) throw new RSIllegalArgumentException("Can only receive if IO_INPUT usage specified.");
    mRS.validate();
    mTimeStamp = System.nanoTime();
  }
  public android.view.Surface getSurface() {
    if ((mUsage & USAGE_IO_INPUT) == 0) throw new RSInvalidStateException("Allocation is not a surface texture.");
    if (mSurface == null) mSurface = new android.view.Surface();
    return mSurface;
  }
  public void setSurface(android.view.Surface sur) {
    mRS.validate();
    if ((mUsage & USAGE_IO_OUTPUT) == 0) throw new RSInvalidStateException("Allocation is not USAGE_IO_OUTPUT.");
    mSurface = sur;
  }
  public void setOnBufferAvailableListener(OnBufferAvailableListener callback) { mBufferNotifier = callback; }

  // ---------------------------------------------------------------- type checks (as the platform's)
  private void validateIsInt64() {
    Element.DataType t = mType.mElement.mType;
    if (t == Element.DataType.SIGNED_64 || t == Element.DataType.UNSIGNED_64) return;
    throw new RSIllegalArgumentException("64 bit integer source does not match allocation type " + t);
  }
  private void validateIsInt32() {
    Element.DataType t = mType.mElement.mType;
    if (t == Element.DataType.SIGNED_32 || t == Element.DataType.UNSIGNED_32) return;
    throw new RSIllegalArgumentException("32 bit integer source does not match allocation type " + t);
  }
  private void validateIsInt16OrFloat16() {
    Element.DataType t = mType.mElement.mType;
    if (t == Element.DataType.SIGNED_16 || t == Element.DataType.UNSIGNED_16 || t == Element.DataType.FLOAT_16) return;
    throw new RSIllegalArgumentException("16 bit integer source does not match allocation type " + t);
  }
  private void validateIsInt8() {
    Element.DataType t = mType.mElement.mType;
    if (t == Element.DataType.SIGNED_8 || t == Element.DataType.UNSIGNED_8) return;
    throw new RSIllegalArgumentException("8 bit integer source does not match allocation type " + t);
  }
  private void validateIsFloat32() {
    if (mType.mElement.mType == Element.DataType.FLOAT_32) return;
    throw new RSIllegalArgumentException("32 bit float source does not match allocation type " + mType.mElement.mType);
  }
  private void validateIsFloat64() {
    if (mType.mElement.mType == Element.DataType.FLOAT_64) return;
    throw new RSIllegalArgumentException("64 bit float source does not match allocation type " + mType.mElement.mType);
  }
  private void validateIsObject() {
    Element.DataType t = mType.mElement.mType;
    if (t.mID >= 1000) return;
    throw new RSIllegalArgumentException("Object source does not match allocation type " + t);
  }
  /** the data type of a primitive array (checked against the element when asked) */
  private Element.DataType arrayType(Object d, boolean checkType) {
    if (d instanceof long[]) { if (checkType) { validateIsInt64(); return mType.mElement.mType; } return Element.DataType.SIGNED_64; }
    if (d instanceof int[]) { if (checkType) { validateIsInt32(); return mType.mElement.mType; } return Element.DataType.SIGNED_32; }
    if (d instanceof short[]) { if (checkType) { validateIsInt16OrFloat16(); return mType.mElement.mType; } return Element.DataType.SIGNED_16; }
    if (d instanceof byte[]) { if (checkType) { validateIsInt8(); return mType.mElement.mType; } return Element.DataType.SIGNED_8; }
    if (d instanceof float[]) { if (checkType) validateIsFloat32(); return Element.DataType.FLOAT_32; }
    if (d instanceof double[]) { if (checkType) validateIsFloat64(); return Element.DataType.FLOAT_64; }
    if (d == null || !d.getClass().isArray()) throw new RSIllegalArgumentException("Object passed is not an array of primitives.");
    throw new RSIllegalArgumentException("Parameter of type " + d.getClass().getSimpleName() + " is not compatible with data type "
        + mType.mElement.mType.name() + " of allocation");
  }
  private static int arrayLength(Object d) {
    if (d instanceof byte[]) return ((byte[]) d).length;
    if (d instanceof short[]) return ((short[]) d).length;
    if (d instanceof int[]) return ((int[]) d).length;
    if (d instanceof long[]) return ((long[]) d).length;
    if (d instanceof float[]) return ((float[]) d).length;
    if (d instanceof double[]) return ((double[]) d).length;
    throw new RSIllegalArgumentException("Object passed is not an array of primitives.");
  }

  // ---------------------------------------------------------------- array <-> little-endian bytes
  static byte[] toBytes(Object a) {
    if (a instanceof byte[]) return (byte[]) a;
    if (a instanceof short[]) { short[] s = (short[]) a; byte[] b = new byte[s.length * 2]; for (int i = 0; i < s.length; i++) { b[2 * i] = (byte) s[i]; b[2 * i + 1] = (byte) (s[i] >> 8); } return b; }
    if (a instanceof int[]) { int[] s = (int[]) a; byte[] b = new byte[s.length * 4]; for (int i = 0; i < s.length; i++) putInt(b, 4 * i, s[i]); return b; }
    if (a instanceof long[]) { long[] s = (long[]) a; byte[] b = new byte[s.length * 8]; for (int i = 0; i < s.length; i++) putLong(b, 8 * i, s[i]); return b; }
    if (a instanceof float[]) { float[] s = (float[]) a; byte[] b = new byte[s.length * 4]; for (int i = 0; i < s.length; i++) putInt(b, 4 * i, Float.floatToRawIntBits(s[i])); return b; }
    if (a instanceof double[]) { double[] s = (double[]) a; byte[] b = new byte[s.length * 8]; for (int i = 0; i < s.length; i++) putLong(b, 8 * i, Double.doubleToRawLongBits(s[i])); return b; }
    throw new RSIllegalArgumentException("Object passed is not an array of primitives.");
  }
  static void fromBytes(byte[] b, Object a) {
    if (a instanceof byte[]) { byte[] d = (byte[]) a; System.arraycopy(b, 0, d, 0, Math.min(b.length, d.length)); return; }
    if (a instanceof short[]) { short[] d = (short[]) a; for (int i = 0; i < d.length && 2 * i + 1 < b.length; i++) d[i] = (short) ((b[2 * i] & 0xff) | (b[2 * i + 1] << 8)); return; }
    if (a instanceof int[]) { int[] d = (int[]) a; for (int i = 0; i < d.length && 4 * i + 3 < b.length; i++) d[i] = getInt(b, 4 * i); return; }
    if (a instanceof long[]) { long[] d = (long[]) a; for (int i = 0; i < d.length && 8 * i + 7 < b.length; i++) d[i] = getLong(b, 8 * i); return; }
    if (a instanceof float[]) { float[] d = (float[]) a; for (int i = 0; i < d.length && 4 * i + 3 < b.length; i++) d[i] = Float.intBitsToFloat(getInt(b, 4 * i)); return; }
    if (a instanceof double[]) { double[] d = (double[]) a; for (int i = 0; i < d.length && 8 * i + 7 < b.length; i++) d[i] = Double.longBitsToDouble(getLong(b, 8 * i)); return; }
    throw new RSIllegalArgumentException("Object passed is not an array of primitives.");
  }
  static void putInt(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); b[o + 2] = (byte) (v >> 16); b[o + 3] = (byte) (v >> 24); }
  static int getInt(byte[] b, int o) { return (b[o] & 0xff) | (b[o + 1] & 0xff) << 8 | (b[o + 2] & 0xff) << 16 | (b[o + 3] & 0xff) << 24; }
  static void putLong(byte[] b, int o, long v) { putInt(b, o, (int) v); putInt(b, o + 4, (int) (v >>> 32)); }
  static long getLong(byte[] b, int o) { return (getInt(b, o) & 0xffffffffL) | ((long) getInt(b, o + 4) << 32); }

  /** copies cells of a w x h x d box at (x, y, z) from or to packed bytes (with vec3 padding when asked) */
  private void box(int x, int y, int z, int w, int h, int d, byte[] packed, int packedOff, boolean write, boolean usePadding) {
    int cell = cellBytes();
    int packedCell = usePadding ? cell / 4 * 3 : cell;
    int p = packedOff;
    for (int k = 0; k < d; k++) {
      for (int j = 0; j < h; j++) {
        int o = offset(x, y + j, z + k);
        if (!usePadding) {
          if (write) System.arraycopy(packed, p, mData, o, w * cell); else System.arraycopy(mData, o, packed, p, w * cell);
          p += w * cell;
        } else {
          for (int i = 0; i < w; i++) {
            if (write) System.arraycopy(packed, p, mData, o + i * cell, packedCell); else System.arraycopy(mData, o + i * cell, packed, p, packedCell);
            p += packedCell;
          }
        }
      }
    }
  }
  /** cells off..off+count in storage order (1D, or the whole of a 2D or 3D allocation row by row) */
  private void range1D(int off, int count, byte[] packed, boolean write, boolean usePadding) {
    int w = Math.max(1, mCurrentDimX);
    int cell = cellBytes(), packedCell = usePadding ? cell / 4 * 3 : cell, p = 0;
    for (int i = off; i < off + count; i++) {
      int x = i % w, y = (i / w) % Math.max(1, mCurrentDimY), z = i / (w * Math.max(1, mCurrentDimY));
      int o = offset(x, y, z);
      if (write) System.arraycopy(packed, p, mData, o, packedCell); else System.arraycopy(mData, o, packed, p, packedCell);
      p += packedCell;
    }
  }

  // ---------------------------------------------------------------- writes
  private void data1DChecks(int off, int count, int len, int dataSize, boolean usePadding) {
    mRS.validate();
    if (off < 0) throw new RSIllegalArgumentException("Offset must be >= 0.");
    if (count < 1) throw new RSIllegalArgumentException("Count must be >= 1.");
    if (off + count > mCurrentCount) {
      throw new RSIllegalArgumentException("Overflow, Available count " + mCurrentCount + ", got " + count + " at offset " + off + ".");
    }
    if (usePadding ? len < dataSize / 4 * 3 : len < dataSize) throw new RSIllegalArgumentException("Array too small for allocation type.");
  }
  private boolean padding() { return mAutoPadding && mType.getElement().getVectorSize() == 3; }
  private void copyFromUnchecked(Object array, Element.DataType dt, int arrayLen) {
    mRS.validate();
    if (mCurrentDimZ > 0) copy3DRangeFromUnchecked(0, 0, 0, mCurrentDimX, mCurrentDimY, mCurrentDimZ, array, dt, arrayLen);
    else if (mCurrentDimY > 0) copy2DRangeFromUnchecked(0, 0, mCurrentDimX, mCurrentDimY, array, dt, arrayLen);
    else copy1DRangeFromUnchecked(0, mCurrentCount, array, dt, arrayLen);
  }
  /** the bytes of a YUV allocation are its planes, whole */
  private boolean copyYuv(Object array, boolean write) {
    if (mType.mDimYuv == 0) return false;
    byte[] b = write ? toBytes(array) : null;
    int n = Math.min(mData.length, write ? b.length : arrayLength(array));
    if (write) System.arraycopy(b, 0, mData, 0, n);
    else { byte[] out = new byte[mData.length]; System.arraycopy(mData, 0, out, 0, mData.length); fromBytes(out, array); }
    return true;
  }
  public void copyFrom(BaseObj[] d) {
    mRS.validate();
    validateIsObject();
    if (d.length != mCurrentCount) {
      throw new RSIllegalArgumentException("Array size mismatch, allocation sizeX = " + mCurrentCount + ", array length = " + d.length);
    }
    int[] ids = new int[d.length];
    for (int i = 0; i < d.length; i++) ids[i] = d[i] == null ? 0 : (int) d[i].getID(mRS);
    copy1DRangeFromUnchecked(0, mCurrentCount, ids);
  }
  public void copyFromUnchecked(Object array) {
    if (copyYuv(array, true)) return;
    copyFromUnchecked(array, arrayType(array, false), arrayLength(array));
  }
  public void copyFromUnchecked(int[] d) { copyFromUnchecked((Object) d); }
  public void copyFromUnchecked(short[] d) { copyFromUnchecked((Object) d); }
  public void copyFromUnchecked(byte[] d) { copyFromUnchecked((Object) d); }
  public void copyFromUnchecked(float[] d) { copyFromUnchecked((Object) d); }
  public void copyFrom(Object array) {
    if (copyYuv(array, true)) return;
    copyFromUnchecked(array, arrayType(array, true), arrayLength(array));
  }
  public void copyFrom(int[] d) { validateIsInt32(); copyFrom((Object) d); }
  public void copyFrom(short[] d) { validateIsInt16OrFloat16(); copyFrom((Object) d); }
  public void copyFrom(byte[] d) { validateIsInt8(); copyFrom((Object) d); }
  public void copyFrom(float[] d) { validateIsFloat32(); copyFrom((Object) d); }
  public void copyFrom(Bitmap b) {
    mRS.validate();
    if (b.getConfig() == null) {
      Bitmap newBitmap = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
      new android.graphics.Canvas(newBitmap).drawBitmap(b, 0, 0, null);
      copyFrom(newBitmap);
      return;
    }
    validateBitmapSize(b);
    validateBitmapFormat(b);
    byte[] px = new byte[b.getRowBytes() * b.getHeight()];
    b.copyPixelsToBuffer(ByteBuffer.wrap(px));
    box(0, 0, 0, mCurrentDimX, mCurrentDimY, 1, px, 0, true, false);
  }
  public void copyFrom(Allocation a) {
    mRS.validate();
    if (!mType.equals(a.getType())) throw new RSIllegalArgumentException("Types of allocations must match.");
    copyBox(a, 0, 0, 0, 0, 0, 0, mCurrentDimX, Math.max(1, mCurrentDimY), Math.max(1, mCurrentDimZ));
  }
  private void copyBox(Allocation src, int x, int y, int z, int sx, int sy, int sz, int w, int h, int d) {
    byte[] tmp = new byte[w * h * d * cellBytes()];
    src.box(sx, sy, sz, w, h, d, tmp, 0, false, false);
    box(x, y, z, w, h, d, tmp, 0, true, false);
  }
  public void setFromFieldPacker(int xoff, FieldPacker fp) {
    mRS.validate();
    int eSize = mType.mElement.getBytesSize();
    final byte[] data = fp.getData();
    int dataLength = fp.getPos();
    int count = dataLength / eSize;
    if (eSize * count != dataLength) throw new RSIllegalArgumentException("Field packer length " + dataLength + " not divisible by element size " + eSize + ".");
    copy1DRangeFromUnchecked(xoff, count, data);
  }
  public void setFromFieldPacker(int xoff, int component_number, FieldPacker fp) { setFromFieldPacker(xoff, 0, 0, component_number, fp); }
  public void setFromFieldPacker(int xoff, int yoff, int zoff, int component_number, FieldPacker fp) {
    mRS.validate();
    if (mType.mElement.mElements == null || component_number >= mType.mElement.mElements.length) {
      throw new RSIllegalArgumentException("Component_number " + component_number + " out of range.");
    }
    if (xoff < 0) throw new RSIllegalArgumentException("Offset x must be >= 0.");
    if (yoff < 0) throw new RSIllegalArgumentException("Offset y must be >= 0.");
    if (zoff < 0) throw new RSIllegalArgumentException("Offset z must be >= 0.");
    final byte[] data = fp.getData();
    int dataLength = fp.getPos();
    int eSize = mType.mElement.mElements[component_number].getBytesSize() * mType.mElement.mArraySizes[component_number];
    if (dataLength != eSize) throw new RSIllegalArgumentException("Field packer sizelength " + dataLength + " does not match component size " + eSize + ".");
    System.arraycopy(data, 0, mData, offset(xoff, yoff, zoff) + mType.mElement.mOffsetInBytes[component_number], dataLength);
  }
  /** each mipmap level from the one above: the rounded average of 2x2 cells, per byte (8-bit pixel elements) */
  public void generateMipmaps() {
    mRS.validate();
    Type t = mType;
    if (!t.mDimMipmaps) return;
    int cell = cellBytes(), faces = t.mDimFaces ? 6 : 1;
    Type.CubemapFace savedFace = mSelectedFace;
    int savedLod = mSelectedLOD;
    for (int f = 0; f < faces; f++) {
      mSelectedFace = Type.CubemapFace.values()[f];
      for (int l = 1; l < t.lodCount(); l++) {
        mSelectedLOD = l - 1;
        int pw = lodX(), ph = lodY(), pbase = base();
        mSelectedLOD = l;
        int w = lodX(), h = lodY(), nbase = base();
        for (int y = 0; y < h; y++) {
          for (int x = 0; x < w; x++) {
            int x0 = Math.min(2 * x, pw - 1), x1 = Math.min(2 * x + 1, pw - 1), y0 = Math.min(2 * y, ph - 1), y1 = Math.min(2 * y + 1, ph - 1);
            for (int c = 0; c < cell; c++) {
              int s = (mData[pbase + (y0 * pw + x0) * cell + c] & 0xff) + (mData[pbase + (y0 * pw + x1) * cell + c] & 0xff)
                  + (mData[pbase + (y1 * pw + x0) * cell + c] & 0xff) + (mData[pbase + (y1 * pw + x1) * cell + c] & 0xff);
              mData[nbase + (y * w + x) * cell + c] = (byte) ((s + 2) >> 2);
            }
          }
        }
      }
    }
    mSelectedFace = savedFace;
    mSelectedLOD = savedLod;
  }

  private void copy1DRangeFromUnchecked(int off, int count, Object array, Element.DataType dt, int arrayLen) {
    final int dataSize = mType.mElement.getBytesSize() * count;
    boolean usePadding = padding();
    data1DChecks(off, count, arrayLen * dt.mSize, dataSize, usePadding);
    range1D(off, count, toBytes(array), true, usePadding);
  }
  public void copy1DRangeFromUnchecked(int off, int count, Object array) { copy1DRangeFromUnchecked(off, count, array, arrayType(array, false), arrayLength(array)); }
  public void copy1DRangeFromUnchecked(int off, int count, int[] d) { copy1DRangeFromUnchecked(off, count, (Object) d); }
  public void copy1DRangeFromUnchecked(int off, int count, short[] d) { copy1DRangeFromUnchecked(off, count, (Object) d); }
  public void copy1DRangeFromUnchecked(int off, int count, byte[] d) { copy1DRangeFromUnchecked(off, count, (Object) d); }
  public void copy1DRangeFromUnchecked(int off, int count, float[] d) { copy1DRangeFromUnchecked(off, count, (Object) d); }
  public void copy1DRangeFrom(int off, int count, Object array) { copy1DRangeFromUnchecked(off, count, array, arrayType(array, true), arrayLength(array)); }
  public void copy1DRangeFrom(int off, int count, int[] d) { validateIsInt32(); copy1DRangeFromUnchecked(off, count, d); }
  public void copy1DRangeFrom(int off, int count, short[] d) { validateIsInt16OrFloat16(); copy1DRangeFromUnchecked(off, count, d); }
  public void copy1DRangeFrom(int off, int count, byte[] d) { validateIsInt8(); copy1DRangeFromUnchecked(off, count, d); }
  public void copy1DRangeFrom(int off, int count, float[] d) { validateIsFloat32(); copy1DRangeFromUnchecked(off, count, d); }
  public void copy1DRangeFrom(int off, int count, Allocation data, int dataOff) {
    mRS.validate();
    if (off < 0 || dataOff < 0 || off + count > mCurrentCount || dataOff + count > data.mCurrentCount) {
      throw new RSIllegalArgumentException("Overflow, Available count " + mCurrentCount + ", got " + count + " at offset " + off + ".");
    }
    byte[] tmp = new byte[count * cellBytes()];
    data.range1D(dataOff, count, tmp, false, false);
    range1D(off, count, tmp, true, false);
  }

  private void validate2DRange(int xoff, int yoff, int w, int h) {
    if (mAdaptedAllocation != null) return;
    if (xoff < 0 || yoff < 0) throw new RSIllegalArgumentException("Offset cannot be negative.");
    if (h < 0 || w < 0) throw new RSIllegalArgumentException("Height or width cannot be negative.");
    if (xoff + w > mCurrentDimX || yoff + h > mCurrentDimY) throw new RSIllegalArgumentException("Updated region larger than allocation.");
  }
  private void validate3DRange(int xoff, int yoff, int zoff, int w, int h, int d) {
    if (mAdaptedAllocation != null) return;
    if (xoff < 0 || yoff < 0 || zoff < 0) throw new RSIllegalArgumentException("Offset cannot be negative.");
    if (h < 0 || w < 0 || d < 0) throw new RSIllegalArgumentException("Height or width cannot be negative.");
    if (xoff + w > mCurrentDimX || yoff + h > mCurrentDimY || zoff + d > mCurrentDimZ) {
      throw new RSIllegalArgumentException("Updated region larger than allocation.");
    }
  }
  private void copy2DRangeFromUnchecked(int xoff, int yoff, int w, int h, Object array, Element.DataType dt, int arrayLen) {
    mRS.validate();
    validate2DRange(xoff, yoff, w, h);
    final int dataSize = mType.mElement.getBytesSize() * w * h;
    boolean usePadding = padding();
    int sizeBytes = arrayLen * dt.mSize;
    if (usePadding ? dataSize / 4 * 3 > sizeBytes : dataSize > sizeBytes) throw new RSIllegalArgumentException("Array too small for allocation type.");
    box(xoff, yoff, 0, w, h, 1, toBytes(array), 0, true, usePadding);
  }
  public void copy2DRangeFrom(int xoff, int yoff, int w, int h, Object array) { copy2DRangeFromUnchecked(xoff, yoff, w, h, array, arrayType(array, true), arrayLength(array)); }
  public void copy2DRangeFrom(int xoff, int yoff, int w, int h, byte[] data) { validateIsInt8(); copy2DRangeFrom(xoff, yoff, w, h, (Object) data); }
  public void copy2DRangeFrom(int xoff, int yoff, int w, int h, short[] data) { validateIsInt16OrFloat16(); copy2DRangeFrom(xoff, yoff, w, h, (Object) data); }
  public void copy2DRangeFrom(int xoff, int yoff, int w, int h, int[] data) { validateIsInt32(); copy2DRangeFrom(xoff, yoff, w, h, (Object) data); }
  public void copy2DRangeFrom(int xoff, int yoff, int w, int h, float[] data) { validateIsFloat32(); copy2DRangeFrom(xoff, yoff, w, h, (Object) data); }
  public void copy2DRangeFrom(int xoff, int yoff, int w, int h, Allocation data, int dataXoff, int dataYoff) {
    mRS.validate();
    validate2DRange(xoff, yoff, w, h);
    copyBox(data, xoff, yoff, 0, dataXoff, dataYoff, 0, w, h, 1);
  }
  public void copy2DRangeFrom(int xoff, int yoff, Bitmap data) {
    mRS.validate();
    if (data.getConfig() == null) {
      Bitmap newBitmap = Bitmap.createBitmap(data.getWidth(), data.getHeight(), Bitmap.Config.ARGB_8888);
      new android.graphics.Canvas(newBitmap).drawBitmap(data, 0, 0, null);
      copy2DRangeFrom(xoff, yoff, newBitmap);
      return;
    }
    validateBitmapFormat(data);
    validate2DRange(xoff, yoff, data.getWidth(), data.getHeight());
    byte[] px = new byte[data.getRowBytes() * data.getHeight()];
    data.copyPixelsToBuffer(ByteBuffer.wrap(px));
    box(xoff, yoff, 0, data.getWidth(), data.getHeight(), 1, px, 0, true, false);
  }
  private void copy3DRangeFromUnchecked(int xoff, int yoff, int zoff, int w, int h, int d, Object array, Element.DataType dt, int arrayLen) {
    mRS.validate();
    validate3DRange(xoff, yoff, zoff, w, h, d);
    final int dataSize = mType.mElement.getBytesSize() * w * h * d;
    boolean usePadding = padding();
    int sizeBytes = arrayLen * dt.mSize;
    if (usePadding ? dataSize / 4 * 3 > sizeBytes : dataSize > sizeBytes) throw new RSIllegalArgumentException("Array too small for allocation type.");
    box(xoff, yoff, zoff, w, h, d, toBytes(array), 0, true, usePadding);
  }
  public void copy3DRangeFrom(int xoff, int yoff, int zoff, int w, int h, int d, Object array) {
    copy3DRangeFromUnchecked(xoff, yoff, zoff, w, h, d, array, arrayType(array, true), arrayLength(array));
  }
  public void copy3DRangeFrom(int xoff, int yoff, int zoff, int w, int h, int d, Allocation data, int dataXoff, int dataYoff, int dataZoff) {
    mRS.validate();
    validate3DRange(xoff, yoff, zoff, w, h, d);
    copyBox(data, xoff, yoff, zoff, dataXoff, dataYoff, dataZoff, w, h, d);
  }

  // ---------------------------------------------------------------- reads
  private void validateBitmapFormat(Bitmap b) {
    Bitmap.Config bc = b.getConfig();
    if (bc == null) throw new RSIllegalArgumentException("Bitmap has an unsupported format for this operation");
    Element e = mType.getElement();
    String err = "Allocation kind is " + e.mKind + ", type " + e.mType + " of " + e.getBytesSize() + " bytes, passed bitmap was " + bc;
    switch (bc) {
      case ALPHA_8: if (e.mKind != Element.DataKind.PIXEL_A) throw new RSIllegalArgumentException(err); break;
      case ARGB_8888: if (e.mKind != Element.DataKind.PIXEL_RGBA || e.getBytesSize() != 4) throw new RSIllegalArgumentException(err); break;
      case RGB_565: if (e.mKind != Element.DataKind.PIXEL_RGB || e.getBytesSize() != 2) throw new RSIllegalArgumentException(err); break;
      case ARGB_4444: if (e.mKind != Element.DataKind.PIXEL_RGBA || e.getBytesSize() != 2) throw new RSIllegalArgumentException(err); break;
      default: break;
    }
  }
  private void validateBitmapSize(Bitmap b) {
    if (mCurrentDimX != b.getWidth() || mCurrentDimY != b.getHeight()) throw new RSIllegalArgumentException("Cannot update allocation from bitmap, sizes mismatch");
  }
  public void copyTo(Bitmap b) {
    mRS.validate();
    validateBitmapFormat(b);
    validateBitmapSize(b);
    byte[] px = new byte[b.getRowBytes() * b.getHeight()];
    box(0, 0, 0, mCurrentDimX, mCurrentDimY, 1, px, 0, false, false);
    b.copyPixelsFromBuffer(ByteBuffer.wrap(px));
  }
  private void copyTo(Object array, Element.DataType dt, int arrayLen) {
    mRS.validate();
    if (copyYuv(array, false)) return;
    boolean usePadding = padding();
    int size = mCurrentCount * cellBytes();
    if (usePadding ? dt.mSize * arrayLen < size / 4 * 3 : dt.mSize * arrayLen < size) {
      throw new RSIllegalArgumentException("Size of output array cannot be smaller than size of allocation.");
    }
    byte[] out = new byte[Math.max(dt.mSize * arrayLen, size)];
    range1D(0, mCurrentCount, out, false, usePadding);
    fromBytes(out, array);
  }
  public void copyTo(Object array) { copyTo(array, arrayType(array, true), arrayLength(array)); }
  public void copyTo(byte[] d) { validateIsInt8(); copyTo(d, Element.DataType.SIGNED_8, d.length); }
  public void copyTo(short[] d) { validateIsInt16OrFloat16(); copyTo(d, Element.DataType.SIGNED_16, d.length); }
  public void copyTo(int[] d) { validateIsInt32(); copyTo(d, Element.DataType.SIGNED_32, d.length); }
  public void copyTo(float[] d) { validateIsFloat32(); copyTo(d, Element.DataType.FLOAT_32, d.length); }

  private void copy1DRangeToUnchecked(int off, int count, Object array, Element.DataType dt, int arrayLen) {
    final int dataSize = mType.mElement.getBytesSize() * count;
    boolean usePadding = padding();
    data1DChecks(off, count, arrayLen * dt.mSize, dataSize, usePadding);
    byte[] out = new byte[Math.max(arrayLen * dt.mSize, dataSize)];
    range1D(off, count, out, false, usePadding);
    fromBytes(out, array);
  }
  public void copy1DRangeToUnchecked(int off, int count, Object array) { copy1DRangeToUnchecked(off, count, array, arrayType(array, false), arrayLength(array)); }
  public void copy1DRangeToUnchecked(int off, int count, int[] d) { copy1DRangeToUnchecked(off, count, (Object) d); }
  public void copy1DRangeToUnchecked(int off, int count, short[] d) { copy1DRangeToUnchecked(off, count, (Object) d); }
  public void copy1DRangeToUnchecked(int off, int count, byte[] d) { copy1DRangeToUnchecked(off, count, (Object) d); }
  public void copy1DRangeToUnchecked(int off, int count, float[] d) { copy1DRangeToUnchecked(off, count, (Object) d); }
  public void copy1DRangeTo(int off, int count, Object array) { copy1DRangeToUnchecked(off, count, array, arrayType(array, true), arrayLength(array)); }
  public void copy1DRangeTo(int off, int count, int[] d) { validateIsInt32(); copy1DRangeToUnchecked(off, count, d); }
  public void copy1DRangeTo(int off, int count, short[] d) { validateIsInt16OrFloat16(); copy1DRangeToUnchecked(off, count, d); }
  public void copy1DRangeTo(int off, int count, byte[] d) { validateIsInt8(); copy1DRangeToUnchecked(off, count, d); }
  public void copy1DRangeTo(int off, int count, float[] d) { validateIsFloat32(); copy1DRangeToUnchecked(off, count, d); }
  private void copy2DRangeToUnchecked(int xoff, int yoff, int w, int h, Object array, Element.DataType dt, int arrayLen) {
    mRS.validate();
    validate2DRange(xoff, yoff, w, h);
    final int dataSize = mType.mElement.getBytesSize() * w * h;
    boolean usePadding = padding();
    int sizeBytes = arrayLen * dt.mSize;
    if (usePadding ? dataSize / 4 * 3 > sizeBytes : dataSize > sizeBytes) throw new RSIllegalArgumentException("Array too small for allocation type.");
    byte[] out = new byte[Math.max(sizeBytes, dataSize)];
    box(xoff, yoff, 0, w, h, 1, out, 0, false, usePadding);
    fromBytes(out, array);
  }
  public void copy2DRangeTo(int xoff, int yoff, int w, int h, Object array) { copy2DRangeToUnchecked(xoff, yoff, w, h, array, arrayType(array, true), arrayLength(array)); }
  public void copy2DRangeTo(int xoff, int yoff, int w, int h, byte[] data) { validateIsInt8(); copy2DRangeTo(xoff, yoff, w, h, (Object) data); }
  public void copy2DRangeTo(int xoff, int yoff, int w, int h, short[] data) { validateIsInt16OrFloat16(); copy2DRangeTo(xoff, yoff, w, h, (Object) data); }
  public void copy2DRangeTo(int xoff, int yoff, int w, int h, int[] data) { validateIsInt32(); copy2DRangeTo(xoff, yoff, w, h, (Object) data); }
  public void copy2DRangeTo(int xoff, int yoff, int w, int h, float[] data) { validateIsFloat32(); copy2DRangeTo(xoff, yoff, w, h, (Object) data); }
  public void copy3DRangeTo(int xoff, int yoff, int zoff, int w, int h, int d, Object array) {
    mRS.validate();
    validate3DRange(xoff, yoff, zoff, w, h, d);
    Element.DataType dt = arrayType(array, true);
    final int dataSize = mType.mElement.getBytesSize() * w * h * d;
    boolean usePadding = padding();
    int sizeBytes = arrayLength(array) * dt.mSize;
    if (usePadding ? dataSize / 4 * 3 > sizeBytes : dataSize > sizeBytes) throw new RSIllegalArgumentException("Array too small for allocation type.");
    byte[] out = new byte[Math.max(sizeBytes, dataSize)];
    box(xoff, yoff, zoff, w, h, d, out, 0, false, usePadding);
    fromBytes(out, array);
  }

  /** (deprecated) a new size for a 1D allocation; cells that remain keep their values */
  @Deprecated public synchronized void resize(int dimX) {
    if (mType.getY() > 0 || mType.getZ() > 0 || mType.hasFaces() || mType.hasMipmaps()) {
      throw new RSInvalidStateException("Resize only support for 1D allocations at this time.");
    }
    Type t = new Type(mRS, mType.mElement, dimX, 0, 0, false, false, 0);
    byte[] d = new byte[storageBytes(t)];
    System.arraycopy(mData, 0, d, 0, Math.min(d.length, mData.length));
    mData = d;
    mType = t;
    mByteBuffer = null;
    updateCacheInfo(t);
  }

  // ---------------------------------------------------------------- creation
  public static Allocation createTyped(RenderScript rs, Type type, MipmapControl mips, int usage) {
    rs.validate();
    if (type.getID(rs) == 0) throw new RSInvalidStateException("Bad Type");
    if (mips == MipmapControl.MIPMAP_FULL && !type.hasMipmaps()) {
      type = new Type.Builder(rs, type.mElement).setX(Math.max(1, type.mDimX)).setMipmaps(true).create();
    }
    return new Allocation(rs, type, usage);
  }
  public static Allocation createTyped(RenderScript rs, Type type, int usage) { return createTyped(rs, type, MipmapControl.MIPMAP_NONE, usage); }
  public static Allocation createTyped(RenderScript rs, Type type) { return createTyped(rs, type, MipmapControl.MIPMAP_NONE, USAGE_SCRIPT); }
  public static Allocation createSized(RenderScript rs, Element e, int count, int usage) {
    rs.validate();
    Type.Builder b = new Type.Builder(rs, e);
    b.setX(count);
    return new Allocation(rs, b.create(), usage);
  }
  public static Allocation createSized(RenderScript rs, Element e, int count) { return createSized(rs, e, count, USAGE_SCRIPT); }
  public static Allocation[] createAllocations(RenderScript rs, Type t, int usage, int numAlloc) {
    if (numAlloc < 1 || numAlloc > 16) throw new RSIllegalArgumentException("Exceeds the max number of Allocations allowed: 16");
    if (numAlloc > 1 && (usage & USAGE_IO_INPUT) == 0) throw new RSIllegalArgumentException("Exceeds the max number of Allocations allowed: 1");
    Allocation[] all = new Allocation[numAlloc];
    for (int i = 0; i < numAlloc; i++) all[i] = createTyped(rs, t, usage);
    return all;
  }
  static Element elementFromBitmap(RenderScript rs, Bitmap b) {
    Bitmap.Config bc = b.getConfig();
    if (bc == Bitmap.Config.ALPHA_8) return Element.A_8(rs);
    if (bc == Bitmap.Config.ARGB_4444) return Element.RGBA_4444(rs);
    if (bc == Bitmap.Config.ARGB_8888) return Element.RGBA_8888(rs);
    if (bc == Bitmap.Config.RGB_565) return Element.RGB_565(rs);
    throw new RSInvalidStateException("Bad bitmap type: " + bc);
  }
  static Type typeFromBitmap(RenderScript rs, Bitmap b, MipmapControl mip) {
    Type.Builder tb = new Type.Builder(rs, elementFromBitmap(rs, b));
    tb.setX(b.getWidth());
    tb.setY(b.getHeight());
    tb.setMipmaps(mip == MipmapControl.MIPMAP_FULL);
    return tb.create();
  }
  public static Allocation createFromBitmap(RenderScript rs, Bitmap b, MipmapControl mips, int usage) {
    rs.validate();
    if (b.getConfig() == null) {
      if ((usage & USAGE_SHARED) != 0) throw new RSIllegalArgumentException("USAGE_SHARED cannot be used with a Bitmap that has a null config.");
      Bitmap newBitmap = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
      new android.graphics.Canvas(newBitmap).drawBitmap(b, 0, 0, null);
      return createFromBitmap(rs, newBitmap, mips, usage);
    }
    Type t = typeFromBitmap(rs, b, mips);
    Allocation a = new Allocation(rs, t, usage);
    if ((usage & USAGE_SHARED) != 0) a.mBitmap = b;
    a.copyFrom(b);
    if (mips == MipmapControl.MIPMAP_FULL) a.generateMipmaps();
    return a;
  }
  public static Allocation createFromBitmap(RenderScript rs, Bitmap b) {
    android.content.Context ctx = rs.getApplicationContext();
    if (ctx == null || ctx.getApplicationInfo().targetSdkVersion >= 18) {
      return createFromBitmap(rs, b, MipmapControl.MIPMAP_NONE, USAGE_SHARED | USAGE_SCRIPT | USAGE_GRAPHICS_TEXTURE);
    }
    return createFromBitmap(rs, b, MipmapControl.MIPMAP_NONE, USAGE_GRAPHICS_TEXTURE);
  }
  /** six square faces laid out side by side (+x, -x, +y, -y, +z, -z) */
  public static Allocation createCubemapFromBitmap(RenderScript rs, Bitmap b, MipmapControl mips, int usage) {
    rs.validate();
    int height = b.getHeight(), width = b.getWidth();
    if (width % 6 != 0) throw new RSIllegalArgumentException("Cubemap height must be multiple of 6");
    if (width / 6 != height) throw new RSIllegalArgumentException("Only square cube map faces supported");
    if ((height & (height - 1)) != 0) throw new RSIllegalArgumentException("Only power of 2 cube faces supported");
    Bitmap[] faces = new Bitmap[6];
    for (int f = 0; f < 6; f++) faces[f] = Bitmap.createBitmap(b, f * height, 0, height, height);
    return cube(rs, faces, mips, usage);
  }
  public static Allocation createCubemapFromBitmap(RenderScript rs, Bitmap b) {
    return createCubemapFromBitmap(rs, b, MipmapControl.MIPMAP_NONE, USAGE_GRAPHICS_TEXTURE);
  }
  public static Allocation createCubemapFromCubeFaces(RenderScript rs, Bitmap xpos, Bitmap xneg, Bitmap ypos, Bitmap yneg, Bitmap zpos, Bitmap zneg,
      MipmapControl mips, int usage) {
    int height = xpos.getHeight();
    if (xpos.getWidth() != height || xneg.getWidth() != height || xneg.getHeight() != height || ypos.getWidth() != height
        || ypos.getHeight() != height || yneg.getWidth() != height || yneg.getHeight() != height || zpos.getWidth() != height
        || zpos.getHeight() != height || zneg.getWidth() != height || zneg.getHeight() != height) {
      throw new RSIllegalArgumentException("Only square cube map faces supported");
    }
    if ((height & (height - 1)) != 0) throw new RSIllegalArgumentException("Only power of 2 cube faces supported");
    return cube(rs, new Bitmap[] {xpos, xneg, ypos, yneg, zpos, zneg}, mips, usage);
  }
  public static Allocation createCubemapFromCubeFaces(RenderScript rs, Bitmap xpos, Bitmap xneg, Bitmap ypos, Bitmap yneg, Bitmap zpos, Bitmap zneg) {
    return createCubemapFromCubeFaces(rs, xpos, xneg, ypos, yneg, zpos, zneg, MipmapControl.MIPMAP_NONE, USAGE_GRAPHICS_TEXTURE);
  }
  private static Allocation cube(RenderScript rs, Bitmap[] faces, MipmapControl mips, int usage) {
    int size = faces[0].getHeight();
    Type t = new Type.Builder(rs, elementFromBitmap(rs, faces[0])).setX(size).setY(size).setFaces(true)
        .setMipmaps(mips == MipmapControl.MIPMAP_FULL).create();
    Allocation a = new Allocation(rs, t, usage);
    AllocationAdapter adapter = AllocationAdapter.create2D(rs, a);
    for (int f = 0; f < 6; f++) {
      adapter.setFace(Type.CubemapFace.values()[f]);
      adapter.copyFrom(faces[f]);
    }
    if (mips == MipmapControl.MIPMAP_FULL) a.generateMipmaps();
    return a;
  }
  public static Allocation createFromBitmapResource(RenderScript rs, android.content.res.Resources res, int id, MipmapControl mips, int usage) {
    rs.validate();
    if ((usage & (USAGE_SHARED | USAGE_IO_INPUT | USAGE_IO_OUTPUT)) != 0) throw new RSIllegalArgumentException("Unsupported usage specified.");
    Bitmap b = android.graphics.BitmapFactory.decodeResource(res, id);
    Allocation alloc = createFromBitmap(rs, b, mips, usage);
    b.recycle();
    return alloc;
  }
  public static Allocation createFromBitmapResource(RenderScript rs, android.content.res.Resources res, int id) {
    android.content.Context ctx = rs.getApplicationContext();
    if (ctx == null || ctx.getApplicationInfo().targetSdkVersion >= 18) {
      return createFromBitmapResource(rs, res, id, MipmapControl.MIPMAP_NONE, USAGE_SCRIPT | USAGE_GRAPHICS_TEXTURE);
    }
    return createFromBitmapResource(rs, res, id, MipmapControl.MIPMAP_NONE, USAGE_GRAPHICS_TEXTURE);
  }
  public static Allocation createFromString(RenderScript rs, String str, int usage) {
    rs.validate();
    byte[] allocArray = str.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    Allocation alloc = createSized(rs, Element.U8(rs), allocArray.length, usage);
    alloc.copyFrom(allocArray);
    return alloc;
  }
}

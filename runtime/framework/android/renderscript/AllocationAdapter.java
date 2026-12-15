package android.renderscript;

/** (deprecated) A view of part of an allocation: one mipmap level, cube face, and an origin in it. */
@Deprecated
public class AllocationAdapter extends Allocation {
  private Type mWindow;
  AllocationAdapter(RenderScript rs, Allocation alloc, Type t) {
    super(rs, alloc, t);
    mWindow = t;
  }
  private void initLOD(int lod) {
    if (lod < 0) throw new RSIllegalArgumentException("Attempting to set negative lod (" + lod + ").");
    Type st = mAdaptedAllocation.mType;
    int tx = st.getX(), ty = st.getY(), tz = st.getZ();
    for (int ct = 0; ct < lod; ct++) {
      if (tx == 1 && ty == 1 && tz == 1) throw new RSIllegalArgumentException("Attempting to set lod (" + lod + ") out of range.");
      if (tx > 1) tx >>= 1;
      if (ty > 1) ty >>= 1;
      if (tz > 1) tz >>= 1;
    }
    mCurrentDimX = tx;
    mCurrentDimY = ty;
    mCurrentDimZ = tz;
    mCurrentCount = mCurrentDimX;
    if (mCurrentDimY > 1) mCurrentCount *= mCurrentDimY;
    if (mCurrentDimZ > 1) mCurrentCount *= mCurrentDimZ;
    mSelectedY = 0;
    mSelectedZ = 0;
  }
  public void setLOD(int lod) {
    if (!mAdaptedAllocation.getType().hasMipmaps()) throw new RSInvalidStateException("Cannot set LOD when the allocation type does not include mipmaps.");
    if (mWindow.hasMipmaps()) throw new RSInvalidStateException("Cannot set LOD when the adapter includes mipmaps.");
    initLOD(lod);
    mSelectedLOD = lod;
  }
  public void setFace(Type.CubemapFace cf) {
    if (!mAdaptedAllocation.getType().hasFaces()) throw new RSInvalidStateException("Cannot set Face when the allocation type does not include faces.");
    if (mWindow.hasFaces()) throw new RSInvalidStateException("Cannot set face when the adapter includes faces.");
    if (cf == null) throw new RSIllegalArgumentException("Cannot set null face.");
    mSelectedFace = cf;
  }
  public void setX(int x) {
    if (mAdaptedAllocation.getType().getX() <= x) throw new RSInvalidStateException("Cannot set X greater than dimension of allocation.");
    if (mWindow.getX() == mAdaptedAllocation.getType().getX()) throw new RSInvalidStateException("Cannot set X when the adapter includes X.");
    if (mWindow.getX() + x >= mAdaptedAllocation.getType().getX()) throw new RSInvalidStateException("Cannot set (X + window) which would be larger than dimension of allocation.");
    mSelectedX = x;
  }
  public void setY(int y) {
    if (mAdaptedAllocation.getType().getY() == 0) throw new RSInvalidStateException("Cannot set Y when the allocation type does not include Y dim.");
    if (mAdaptedAllocation.getType().getY() <= y) throw new RSInvalidStateException("Cannot set Y greater than dimension of allocation.");
    if (mWindow.getY() == mAdaptedAllocation.getType().getY()) throw new RSInvalidStateException("Cannot set Y when the adapter includes Y.");
    if (mWindow.getY() + y >= mAdaptedAllocation.getType().getY()) throw new RSInvalidStateException("Cannot set (Y + window) which would be larger than dimension of allocation.");
    mSelectedY = y;
  }
  public void setZ(int z) {
    if (mAdaptedAllocation.getType().getZ() == 0) throw new RSInvalidStateException("Cannot set Z when the allocation type does not include Z dim.");
    if (mAdaptedAllocation.getType().getZ() <= z) throw new RSInvalidStateException("Cannot set Z greater than dimension of allocation.");
    if (mWindow.getZ() == mAdaptedAllocation.getType().getZ()) throw new RSInvalidStateException("Cannot set Z when the adapter includes Z.");
    if (mWindow.getZ() + z >= mAdaptedAllocation.getType().getZ()) throw new RSInvalidStateException("Cannot set (Z + window) which would be larger than dimension of allocation.");
    mSelectedZ = z;
  }
  public static AllocationAdapter create1D(RenderScript rs, Allocation a) {
    rs.validate();
    AllocationAdapter aa = new AllocationAdapter(rs, a, new Type(rs, a.mType.mElement, a.mType.mDimX, 0, 0, false, false, 0));
    aa.initLOD(0);
    aa.mCurrentDimY = aa.mCurrentDimZ = 0;
    aa.mCurrentCount = aa.mCurrentDimX;
    return aa;
  }
  public static AllocationAdapter create2D(RenderScript rs, Allocation a) {
    rs.validate();
    AllocationAdapter aa = new AllocationAdapter(rs, a, new Type(rs, a.mType.mElement, a.mType.mDimX, a.mType.mDimY, 0, false, false, 0));
    aa.initLOD(0);
    aa.mCurrentDimZ = 0;
    aa.mCurrentCount = aa.mCurrentDimX * Math.max(1, aa.mCurrentDimY);
    return aa;
  }
  public static AllocationAdapter createTyped(RenderScript rs, Allocation a, Type t) {
    rs.validate();
    if (a.mAdaptedAllocation != null) throw new RSInvalidStateException("Adapters cannot be nested.");
    if (!a.getType().getElement().equals(t.getElement())) throw new RSInvalidStateException("Element must match Allocation type.");
    if (t.hasFaces() || t.hasMipmaps()) throw new RSInvalidStateException("Adapters do not support window types with Mipmaps or Faces.");
    Type at = a.getType();
    if (t.getX() > at.getX() || t.getY() > at.getY() || t.getZ() > at.getZ()) throw new RSInvalidStateException("Type cannot have dimension larger than the source allocation.");
    AllocationAdapter aa = new AllocationAdapter(rs, a, t);
    aa.updateCacheInfo(t);
    return aa;
  }
  @Deprecated @Override public synchronized void resize(int dimX) { throw new RSInvalidStateException("Resize not allowed for Adapters."); }

  // API 11-13: the adapter's own forms of Allocation's calls of the time (renamed since: copy1DRangeFrom,
  // copy2DRangeFrom, setFromFieldPacker, copyTo)
  public void subData1D(int off, int count, int[] d) { copy1DRangeFrom(off, count, d); }
  public void subData1D(int off, int count, short[] d) { copy1DRangeFrom(off, count, d); }
  public void subData1D(int off, int count, byte[] d) { copy1DRangeFrom(off, count, d); }
  public void subData1D(int off, int count, float[] d) { copy1DRangeFrom(off, count, d); }
  public void subData2D(int xoff, int yoff, int w, int h, int[] d) { copy2DRangeFrom(xoff, yoff, w, h, d); }
  public void subData2D(int xoff, int yoff, int w, int h, float[] d) { copy2DRangeFrom(xoff, yoff, w, h, d); }
  public void subData(int xoff, FieldPacker fp) { setFromFieldPacker(xoff, fp); }
  public void subElementData(int xoff, int component_number, FieldPacker fp) { setFromFieldPacker(xoff, component_number, fp); }
  public void readData(int[] d) { copyTo(d); }
  public void readData(float[] d) { copyTo(d); }
}

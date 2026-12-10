// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/** A color space in a parcel: a named one by its id, an RGB one with ICC parametric transfer functions by its values. */
public final class ParcelableColorSpace implements android.os.Parcelable {
  private final ColorSpace mColorSpace;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ParcelableColorSpace(a2w.Hidden hidden) { mColorSpace = ColorSpace.get(ColorSpace.Named.SRGB); }
  public ParcelableColorSpace(ColorSpace colorSpace) {
    if (!isParcelable(colorSpace)) {
      throw new IllegalArgumentException("ColorSpace must be Named or be an RGB color space with ICC parametric transfer functions");
    }
    mColorSpace = colorSpace;
  }

  public static boolean isParcelable(ColorSpace colorSpace) {
    if (colorSpace.getId() == ColorSpace.MIN_ID) {
      if (!(colorSpace instanceof ColorSpace.Rgb)) return false;
      return ((ColorSpace.Rgb) colorSpace).getTransferParameters() != null;
    }
    return true;
  }

  public ColorSpace getColorSpace() { return mColorSpace; }
  public int describeContents() { return 0; }
  public void writeToParcel(android.os.Parcel dest, int flags) {
    int id = mColorSpace.getId();
    dest.writeInt(id);
    if (id == ColorSpace.MIN_ID) {
      ColorSpace.Rgb rgb = (ColorSpace.Rgb) mColorSpace;
      dest.writeString(rgb.getName());
      dest.writeFloatArray(rgb.getPrimaries());
      dest.writeFloatArray(rgb.getWhitePoint());
      ColorSpace.Rgb.TransferParameters t = rgb.getTransferParameters();
      dest.writeDouble(t.a); dest.writeDouble(t.b); dest.writeDouble(t.c); dest.writeDouble(t.d);
      dest.writeDouble(t.e); dest.writeDouble(t.f); dest.writeDouble(t.g);
    }
  }
  public static final android.os.Parcelable.Creator<ParcelableColorSpace> CREATOR = new android.os.Parcelable.Creator<ParcelableColorSpace>() {
    public ParcelableColorSpace createFromParcel(android.os.Parcel in) {
      int id = in.readInt();
      if (id == ColorSpace.MIN_ID) {
        String name = in.readString();
        float[] primaries = in.createFloatArray(), white = in.createFloatArray();
        double a = in.readDouble(), b = in.readDouble(), c = in.readDouble(), d = in.readDouble(), e = in.readDouble(), f = in.readDouble(), g = in.readDouble();
        return new ParcelableColorSpace(new ColorSpace.Rgb(name, primaries, white, new ColorSpace.Rgb.TransferParameters(a, b, c, d, e, f, g)));
      }
      return new ParcelableColorSpace(ColorSpace.get(id));
    }
    public ParcelableColorSpace[] newArray(int size) { return new ParcelableColorSpace[size]; }
  };
  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    ParcelableColorSpace other = (ParcelableColorSpace) o;
    return mColorSpace.equals(other.mColorSpace);
  }
  @Override public int hashCode() { return mColorSpace.hashCode(); }
}

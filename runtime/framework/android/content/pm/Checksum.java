package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A checksum of an APK file: its kind and value. */
public final class Checksum implements Parcelable {
  public static final int TYPE_PARTIAL_MERKLE_ROOT_1M_SHA256 = 32;
  public static final int TYPE_PARTIAL_MERKLE_ROOT_1M_SHA512 = 64;
  public static final int TYPE_WHOLE_MD5 = 2;
  public static final int TYPE_WHOLE_MERKLE_ROOT_4K_SHA256 = 1;
  public static final int TYPE_WHOLE_SHA1 = 4;
  public static final int TYPE_WHOLE_SHA256 = 8;
  public static final int TYPE_WHOLE_SHA512 = 16;
  private final int mType;
  private final byte[] mValue;
  public Checksum(int type, byte[] value) {
    if (value == null) throw new NullPointerException("value");
    mType = type; mValue = value;
  }
  public int getType() { return mType; }
  public byte[] getValue() { return mValue; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeInt(mType); dest.writeByteArray(mValue); }
  @Override public int describeContents() { return 0; }
  public static final android.os.Parcelable.Creator<Checksum> CREATOR = new android.os.Parcelable.Creator<Checksum>() {
    @Override public Checksum createFromParcel(Parcel in) { return new Checksum(in.readInt(), in.createByteArray()); }
    @Override public Checksum[] newArray(int size) { return new Checksum[size]; }
  };
}

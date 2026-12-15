// AOSP's FabricatedOverlayInternalEntry (an AIDL parcelable, hidden): one resource value of a fabricated overlay.
package android.os;

public class FabricatedOverlayInternalEntry implements Parcelable {
  public String resourceName;
  public int dataType = 0;
  public int data = 0;
  public String stringData;
  public ParcelFileDescriptor binaryData;
  public String configuration;
  public long binaryDataOffset = 0;
  public long binaryDataSize = 0;
  public boolean isNinePatch = false;

  public FabricatedOverlayInternalEntry() { }
  private FabricatedOverlayInternalEntry(Parcel in) {
    resourceName = in.readString();
    dataType = in.readInt();
    data = in.readInt();
    stringData = in.readString();
    binaryData = in.readInt() != 0 ? ParcelFileDescriptor.CREATOR.createFromParcel(in) : null;
    configuration = in.readString();
    binaryDataOffset = in.readLong();
    binaryDataSize = in.readLong();
    isNinePatch = in.readInt() != 0;
  }
  @Override public void writeToParcel(Parcel out, int flags) {
    out.writeString(resourceName);
    out.writeInt(dataType);
    out.writeInt(data);
    out.writeString(stringData);
    if (binaryData != null) { out.writeInt(1); binaryData.writeToParcel(out, flags); } else out.writeInt(0);
    out.writeString(configuration);
    out.writeLong(binaryDataOffset);
    out.writeLong(binaryDataSize);
    out.writeInt(isNinePatch ? 1 : 0);
  }
  @Override public int describeContents() { return binaryData != null ? CONTENTS_FILE_DESCRIPTOR : 0; }
  public static final Creator<FabricatedOverlayInternalEntry> CREATOR = new Creator<FabricatedOverlayInternalEntry>() {
    @Override public FabricatedOverlayInternalEntry createFromParcel(Parcel in) { return new FabricatedOverlayInternalEntry(in); }
    @Override public FabricatedOverlayInternalEntry[] newArray(int size) { return new FabricatedOverlayInternalEntry[size]; }
  };
}

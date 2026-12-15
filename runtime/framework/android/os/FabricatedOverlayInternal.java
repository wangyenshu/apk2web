// AOSP's FabricatedOverlayInternal (an AIDL parcelable, hidden): a fabricated overlay as it is registered.
package android.os;

import java.util.ArrayList;
import java.util.List;

public class FabricatedOverlayInternal implements Parcelable {
  public String packageName;
  public String overlayName;
  public String targetPackageName;
  public String targetOverlayable;
  public List<FabricatedOverlayInternalEntry> entries;

  public FabricatedOverlayInternal() { }
  private FabricatedOverlayInternal(Parcel in) {
    packageName = in.readString();
    overlayName = in.readString();
    targetPackageName = in.readString();
    targetOverlayable = in.readString();
    entries = in.createTypedArrayList(FabricatedOverlayInternalEntry.CREATOR);
  }
  @Override public void writeToParcel(Parcel out, int flags) {
    out.writeString(packageName);
    out.writeString(overlayName);
    out.writeString(targetPackageName);
    out.writeString(targetOverlayable);
    out.writeTypedList(entries);
  }
  @Override public int describeContents() { return 0; }
  public static final Creator<FabricatedOverlayInternal> CREATOR = new Creator<FabricatedOverlayInternal>() {
    @Override public FabricatedOverlayInternal createFromParcel(Parcel in) { return new FabricatedOverlayInternal(in); }
    @Override public FabricatedOverlayInternal[] newArray(int size) { return new FabricatedOverlayInternal[size]; }
  };
}

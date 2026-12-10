package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.List;

/** Packages changed since a sequence number. */
public final class ChangedPackages implements Parcelable {
  private final int mSequenceNumber;
  private final List<String> mPackageNames;
  public ChangedPackages(int sequenceNumber, List<String> packageNames) { mSequenceNumber = sequenceNumber; mPackageNames = packageNames; }
  public int getSequenceNumber() { return mSequenceNumber; }
  public List<String> getPackageNames() { return mPackageNames; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeInt(mSequenceNumber); dest.writeStringList(mPackageNames); }
  public static final android.os.Parcelable.Creator<ChangedPackages> CREATOR = new android.os.Parcelable.Creator<ChangedPackages>() {
    @Override public ChangedPackages createFromParcel(Parcel in) { return new ChangedPackages(in.readInt(), in.createStringArrayList()); }
    @Override public ChangedPackages[] newArray(int size) { return new ChangedPackages[size]; }
  };
}

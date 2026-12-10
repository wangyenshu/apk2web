package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** An &lt;attribution&gt; of the manifest: a tag with a label. */
public final class Attribution implements Parcelable {
  private final String mTag;
  private final int mLabel;
  Attribution(String tag, int label) { mTag = tag; mLabel = label; }
  public String getTag() { return mTag; }
  public int getLabel() { return mLabel; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeString(mTag); dest.writeInt(mLabel); }
  @Override public int describeContents() { return 0; }
  public static final android.os.Parcelable.Creator<Attribution> CREATOR = new android.os.Parcelable.Creator<Attribution>() {
    @Override public Attribution createFromParcel(Parcel in) { return new Attribution(in.readString(), in.readInt()); }
    @Override public Attribution[] newArray(int size) { return new Attribution[size]; }
  };
}

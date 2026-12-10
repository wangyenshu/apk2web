package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A &lt;feature-group&gt;: features an app needs together. */
public final class FeatureGroupInfo implements Parcelable {
  public FeatureInfo[] features;
  public FeatureGroupInfo() {}
  public FeatureGroupInfo(FeatureGroupInfo other) { features = other.features; }
  private FeatureGroupInfo(Parcel in) { features = in.createTypedArray(FeatureInfo.CREATOR); }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeTypedArray(features, flags); }
  public static final android.os.Parcelable.Creator<FeatureGroupInfo> CREATOR = new android.os.Parcelable.Creator<FeatureGroupInfo>() {
    @Override public FeatureGroupInfo createFromParcel(Parcel in) { return new FeatureGroupInfo(in); }
    @Override public FeatureGroupInfo[] newArray(int size) { return new FeatureGroupInfo[size]; }
  };
}

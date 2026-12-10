package android.location;

import android.os.Parcel;
import android.os.Parcelable;

/** Requirements for choosing a location provider (getBestProvider), with the platform's accuracy mapping. */
public class Criteria implements Parcelable {
  public static final int NO_REQUIREMENT = 0, POWER_LOW = 1, POWER_MEDIUM = 2, POWER_HIGH = 3, ACCURACY_FINE = 1, ACCURACY_COARSE = 2,
      ACCURACY_LOW = 1, ACCURACY_MEDIUM = 2, ACCURACY_HIGH = 3;
  private int mHorizontalAccuracy = NO_REQUIREMENT, mVerticalAccuracy = NO_REQUIREMENT, mSpeedAccuracy = NO_REQUIREMENT,
      mBearingAccuracy = NO_REQUIREMENT, mPowerRequirement = NO_REQUIREMENT;
  private boolean mAltitudeRequired, mBearingRequired, mSpeedRequired, mCostAllowed;

  public Criteria() {}
  public Criteria(Criteria c) {
    mHorizontalAccuracy = c.mHorizontalAccuracy;
    mVerticalAccuracy = c.mVerticalAccuracy;
    mSpeedAccuracy = c.mSpeedAccuracy;
    mBearingAccuracy = c.mBearingAccuracy;
    mPowerRequirement = c.mPowerRequirement;
    mAltitudeRequired = c.mAltitudeRequired;
    mBearingRequired = c.mBearingRequired;
    mSpeedRequired = c.mSpeedRequired;
    mCostAllowed = c.mCostAllowed;
  }

  private static int check(int v, int lo, int hi, String name) {
    if (v < lo || v > hi) throw new IllegalArgumentException(name + " is out of range of [" + lo + ", " + hi + "] (too " + (v < lo ? "low" : "high") + ")");
    return v;
  }
  public void setHorizontalAccuracy(int accuracy) { mHorizontalAccuracy = check(accuracy, NO_REQUIREMENT, ACCURACY_HIGH, "accuracy"); }
  public int getHorizontalAccuracy() { return mHorizontalAccuracy; }
  public void setVerticalAccuracy(int accuracy) { mVerticalAccuracy = check(accuracy, NO_REQUIREMENT, ACCURACY_HIGH, "accuracy"); }
  public int getVerticalAccuracy() { return mVerticalAccuracy; }
  public void setSpeedAccuracy(int accuracy) { mSpeedAccuracy = check(accuracy, NO_REQUIREMENT, ACCURACY_HIGH, "accuracy"); }
  public int getSpeedAccuracy() { return mSpeedAccuracy; }
  public void setBearingAccuracy(int accuracy) { mBearingAccuracy = check(accuracy, NO_REQUIREMENT, ACCURACY_HIGH, "accuracy"); }
  public int getBearingAccuracy() { return mBearingAccuracy; }
  /** ACCURACY_FINE is high horizontal accuracy, ACCURACY_COARSE low */
  public void setAccuracy(int accuracy) {
    check(accuracy, NO_REQUIREMENT, ACCURACY_COARSE, "accuracy");
    setHorizontalAccuracy(accuracy == ACCURACY_FINE ? ACCURACY_HIGH : accuracy == ACCURACY_COARSE ? ACCURACY_LOW : NO_REQUIREMENT);
  }
  public int getAccuracy() { return mHorizontalAccuracy >= ACCURACY_HIGH ? ACCURACY_FINE : ACCURACY_COARSE; }
  public void setPowerRequirement(int level) { mPowerRequirement = check(level, NO_REQUIREMENT, POWER_HIGH, "powerRequirement"); }
  public int getPowerRequirement() { return mPowerRequirement; }
  public void setCostAllowed(boolean costAllowed) { mCostAllowed = costAllowed; }
  public boolean isCostAllowed() { return mCostAllowed; }
  public void setAltitudeRequired(boolean altitudeRequired) { mAltitudeRequired = altitudeRequired; }
  public boolean isAltitudeRequired() { return mAltitudeRequired; }
  public void setSpeedRequired(boolean speedRequired) { mSpeedRequired = speedRequired; }
  public boolean isSpeedRequired() { return mSpeedRequired; }
  public void setBearingRequired(boolean bearingRequired) { mBearingRequired = bearingRequired; }
  public boolean isBearingRequired() { return mBearingRequired; }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel p, int flags) {
    p.writeInt(mHorizontalAccuracy);
    p.writeInt(mVerticalAccuracy);
    p.writeInt(mSpeedAccuracy);
    p.writeInt(mBearingAccuracy);
    p.writeInt(mPowerRequirement);
    p.writeInt(mAltitudeRequired ? 1 : 0);
    p.writeInt(mBearingRequired ? 1 : 0);
    p.writeInt(mSpeedRequired ? 1 : 0);
    p.writeInt(mCostAllowed ? 1 : 0);
  }
  public static final Parcelable.Creator<Criteria> CREATOR = new Parcelable.Creator<Criteria>() {
    @Override public Criteria createFromParcel(Parcel in) {
      Criteria c = new Criteria();
      c.mHorizontalAccuracy = in.readInt();
      c.mVerticalAccuracy = in.readInt();
      c.mSpeedAccuracy = in.readInt();
      c.mBearingAccuracy = in.readInt();
      c.mPowerRequirement = in.readInt();
      c.mAltitudeRequired = in.readInt() != 0;
      c.mBearingRequired = in.readInt() != 0;
      c.mSpeedRequired = in.readInt() != 0;
      c.mCostAllowed = in.readInt() != 0;
      return c;
    }
    @Override public Criteria[] newArray(int size) { return new Criteria[size]; }
  };
  @Override public String toString() {
    return "Criteria[power=" + mPowerRequirement + ", accuracy=" + mHorizontalAccuracy + (mAltitudeRequired ? ", altitudeRequired" : "")
        + (mSpeedRequired ? ", speedRequired" : "") + (mBearingRequired ? ", bearingRequired" : "") + (mCostAllowed ? ", costAllowed" : "") + "]";
  }
}

package android.location;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

/** A request for location updates (API 31), with the platform's defaults and argument checks. */
public final class LocationRequest implements Parcelable {
  public static final long PASSIVE_INTERVAL = Long.MAX_VALUE;
  public static final int QUALITY_HIGH_ACCURACY = 100, QUALITY_BALANCED_POWER_ACCURACY = 102, QUALITY_LOW_POWER = 104;
  private static final long IMPLICIT_MIN_UPDATE_INTERVAL = -1;
  private static final double IMPLICIT_MIN_UPDATE_INTERVAL_FACTOR = 1D / 6D;

  private final int mQuality;
  private final long mIntervalMillis, mMinUpdateIntervalMillis, mDurationMillis, mMaxUpdateDelayMillis;
  private final int mMaxUpdates;
  private final float mMinUpdateDistanceMeters;

  private LocationRequest(int quality, long interval, long minUpdateInterval, long duration, int maxUpdates, float minDistance,
      long maxUpdateDelay) {
    mQuality = quality;
    mIntervalMillis = interval;
    mMinUpdateIntervalMillis = minUpdateInterval;
    mDurationMillis = duration;
    mMaxUpdates = maxUpdates;
    mMinUpdateDistanceMeters = minDistance;
    mMaxUpdateDelayMillis = maxUpdateDelay;
  }

  public int getQuality() { return mQuality; }
  public long getIntervalMillis() { return mIntervalMillis; }
  /** a sixth of the interval unless set */
  public long getMinUpdateIntervalMillis() {
    if (mMinUpdateIntervalMillis == IMPLICIT_MIN_UPDATE_INTERVAL) return (long) (mIntervalMillis * IMPLICIT_MIN_UPDATE_INTERVAL_FACTOR);
    return Math.min(mMinUpdateIntervalMillis, mIntervalMillis);
  }
  public long getDurationMillis() { return mDurationMillis; }
  public int getMaxUpdates() { return mMaxUpdates; }
  public float getMinUpdateDistanceMeters() { return mMinUpdateDistanceMeters; }
  public long getMaxUpdateDelayMillis() { return mMaxUpdateDelayMillis; }
  public boolean isPassive() { return mIntervalMillis == PASSIVE_INTERVAL; }

  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof LocationRequest)) return false;
    LocationRequest r = (LocationRequest) o;
    return mQuality == r.mQuality && mIntervalMillis == r.mIntervalMillis && mMinUpdateIntervalMillis == r.mMinUpdateIntervalMillis
        && mDurationMillis == r.mDurationMillis && mMaxUpdates == r.mMaxUpdates
        && Float.compare(r.mMinUpdateDistanceMeters, mMinUpdateDistanceMeters) == 0 && mMaxUpdateDelayMillis == r.mMaxUpdateDelayMillis;
  }
  @Override public int hashCode() { return Objects.hash(mQuality, mIntervalMillis, mMinUpdateIntervalMillis, mDurationMillis, mMaxUpdates); }
  @Override public String toString() {
    StringBuilder s = new StringBuilder("Request[");
    if (mIntervalMillis != PASSIVE_INTERVAL) {
      s.append('@').append(mIntervalMillis).append("ms");
      s.append(mQuality == QUALITY_HIGH_ACCURACY ? " HIGH_ACCURACY" : mQuality == QUALITY_LOW_POWER ? " LOW_POWER" : " BALANCED");
    } else {
      s.append("PASSIVE");
    }
    if (mDurationMillis != Long.MAX_VALUE) s.append(", duration=").append(mDurationMillis).append("ms");
    if (mMaxUpdates != Integer.MAX_VALUE) s.append(", maxUpdates=").append(mMaxUpdates);
    if (mMinUpdateIntervalMillis != IMPLICIT_MIN_UPDATE_INTERVAL && mMinUpdateIntervalMillis < mIntervalMillis) {
      s.append(", minUpdateInterval=").append(mMinUpdateIntervalMillis).append("ms");
    }
    if (mMinUpdateDistanceMeters > 0) s.append(", minUpdateDistance=").append(mMinUpdateDistanceMeters);
    if (mMaxUpdateDelayMillis / 2 > mIntervalMillis) s.append(", maxUpdateDelay=").append(mMaxUpdateDelayMillis).append("ms");
    return s.append(']').toString();
  }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel p, int flags) {
    p.writeInt(mQuality);
    p.writeLong(mIntervalMillis);
    p.writeLong(mMinUpdateIntervalMillis);
    p.writeLong(mDurationMillis);
    p.writeInt(mMaxUpdates);
    p.writeFloat(mMinUpdateDistanceMeters);
    p.writeLong(mMaxUpdateDelayMillis);
  }
  public static final Parcelable.Creator<LocationRequest> CREATOR = new Parcelable.Creator<LocationRequest>() {
    @Override public LocationRequest createFromParcel(Parcel in) {
      return new LocationRequest(in.readInt(), in.readLong(), in.readLong(), in.readLong(), in.readInt(), in.readFloat(), in.readLong());
    }
    @Override public LocationRequest[] newArray(int size) { return new LocationRequest[size]; }
  };

  public static final class Builder {
    private long mIntervalMillis, mMinUpdateIntervalMillis, mDurationMillis, mMaxUpdateDelayMillis;
    private int mQuality, mMaxUpdates;
    private float mMinUpdateDistanceMeters;

    public Builder(long intervalMillis) {
      setIntervalMillis(intervalMillis);
      mQuality = QUALITY_BALANCED_POWER_ACCURACY;
      mDurationMillis = Long.MAX_VALUE;
      mMaxUpdates = Integer.MAX_VALUE;
      mMinUpdateIntervalMillis = IMPLICIT_MIN_UPDATE_INTERVAL;
    }
    public Builder(LocationRequest r) {
      mIntervalMillis = r.mIntervalMillis;
      mQuality = r.mQuality;
      mDurationMillis = r.mDurationMillis;
      mMaxUpdates = r.mMaxUpdates;
      mMinUpdateIntervalMillis = r.mMinUpdateIntervalMillis;
      mMinUpdateDistanceMeters = r.mMinUpdateDistanceMeters;
      mMaxUpdateDelayMillis = r.mMaxUpdateDelayMillis;
    }
    public Builder setIntervalMillis(long intervalMillis) {
      if (intervalMillis < 0) throw new IllegalArgumentException("intervalMillis is out of range of [0, " + Long.MAX_VALUE + "] (too low)");
      mIntervalMillis = intervalMillis;
      return this;
    }
    public Builder setQuality(int quality) {
      if (quality != QUALITY_HIGH_ACCURACY && quality != QUALITY_BALANCED_POWER_ACCURACY && quality != QUALITY_LOW_POWER) {
        throw new IllegalArgumentException("quality must be a defined QUALITY constant, not " + quality);
      }
      mQuality = quality;
      return this;
    }
    public Builder setDurationMillis(long durationMillis) {
      if (durationMillis < 1) throw new IllegalArgumentException("durationMillis is out of range of [1, " + Long.MAX_VALUE + "] (too low)");
      mDurationMillis = durationMillis;
      return this;
    }
    public Builder setMaxUpdates(int maxUpdates) {
      if (maxUpdates < 1) throw new IllegalArgumentException("maxUpdates is out of range of [1, " + Integer.MAX_VALUE + "] (too low)");
      mMaxUpdates = maxUpdates;
      return this;
    }
    public Builder setMinUpdateIntervalMillis(long minUpdateIntervalMillis) {
      if (minUpdateIntervalMillis < 0) throw new IllegalArgumentException("minUpdateIntervalMillis is out of range of [0, " + Long.MAX_VALUE + "] (too low)");
      mMinUpdateIntervalMillis = minUpdateIntervalMillis;
      return this;
    }
    public Builder clearMinUpdateIntervalMillis() {
      mMinUpdateIntervalMillis = IMPLICIT_MIN_UPDATE_INTERVAL;
      return this;
    }
    public Builder setMinUpdateDistanceMeters(float minUpdateDistanceMeters) {
      if (!(minUpdateDistanceMeters >= 0) || minUpdateDistanceMeters == Float.POSITIVE_INFINITY) {
        throw new IllegalArgumentException("minUpdateDistanceMeters is out of range of [0, Infinity]");
      }
      mMinUpdateDistanceMeters = minUpdateDistanceMeters;
      return this;
    }
    public Builder setMaxUpdateDelayMillis(long maxUpdateDelayMillis) {
      if (maxUpdateDelayMillis < 0) throw new IllegalArgumentException("maxUpdateDelayMillis is out of range of [0, " + Long.MAX_VALUE + "] (too low)");
      mMaxUpdateDelayMillis = maxUpdateDelayMillis;
      return this;
    }
    public LocationRequest build() {
      if (mIntervalMillis == PASSIVE_INTERVAL && mMinUpdateIntervalMillis == IMPLICIT_MIN_UPDATE_INTERVAL) {
        throw new IllegalStateException("passive location requests must have an explicit minimum update interval");
      }
      return new LocationRequest(mQuality, mIntervalMillis, mMinUpdateIntervalMillis, mDurationMillis, mMaxUpdates,
          mMinUpdateDistanceMeters, mMaxUpdateDelayMillis);
    }
  }
}

package android.location.provider;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

/** A location provider's properties (API 31). */
public final class ProviderProperties implements Parcelable {
  public static final int ACCURACY_FINE = 1, ACCURACY_COARSE = 2;
  public static final int POWER_USAGE_LOW = 1, POWER_USAGE_MEDIUM = 2, POWER_USAGE_HIGH = 3;

  private final boolean mNetwork, mSatellite, mCell, mCost, mAltitude, mSpeed, mBearing;
  private final int mPowerUsage, mAccuracy;

  /** not part of the API */
  public ProviderProperties(a2w.Hidden hidden, boolean requiresNetwork, boolean requiresSatellite, boolean requiresCell,
      boolean hasMonetaryCost, boolean supportsAltitude, boolean supportsSpeed, boolean supportsBearing, int powerUsage, int accuracy) {
    mNetwork = requiresNetwork;
    mSatellite = requiresSatellite;
    mCell = requiresCell;
    mCost = hasMonetaryCost;
    mAltitude = supportsAltitude;
    mSpeed = supportsSpeed;
    mBearing = supportsBearing;
    mPowerUsage = powerUsage;
    mAccuracy = accuracy;
  }

  public boolean hasNetworkRequirement() { return mNetwork; }
  public boolean hasSatelliteRequirement() { return mSatellite; }
  public boolean hasCellRequirement() { return mCell; }
  public boolean hasMonetaryCost() { return mCost; }
  public boolean hasAltitudeSupport() { return mAltitude; }
  public boolean hasSpeedSupport() { return mSpeed; }
  public boolean hasBearingSupport() { return mBearing; }
  public int getPowerUsage() { return mPowerUsage; }
  public int getAccuracy() { return mAccuracy; }

  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof ProviderProperties)) return false;
    ProviderProperties p = (ProviderProperties) o;
    return mNetwork == p.mNetwork && mSatellite == p.mSatellite && mCell == p.mCell && mCost == p.mCost && mAltitude == p.mAltitude
        && mSpeed == p.mSpeed && mBearing == p.mBearing && mPowerUsage == p.mPowerUsage && mAccuracy == p.mAccuracy;
  }
  @Override public int hashCode() { return Objects.hash(mNetwork, mSatellite, mCell, mCost, mAltitude, mSpeed, mBearing, mPowerUsage, mAccuracy); }
  @Override public String toString() {
    StringBuilder b = new StringBuilder("ProviderProperties[");
    b.append("powerUsage=").append(mPowerUsage == POWER_USAGE_LOW ? "Low" : mPowerUsage == POWER_USAGE_MEDIUM ? "Medium" : "High");
    b.append(", accuracy=").append(mAccuracy == ACCURACY_FINE ? "Fine" : "Coarse");
    if (mNetwork || mSatellite || mCell) {
      b.append(", requires=");
      if (mNetwork) b.append("network,");
      if (mSatellite) b.append("satellite,");
      if (mCell) b.append("cell,");
      b.setLength(b.length() - 1);
    }
    if (mCost) b.append(", hasMonetaryCost");
    if (mBearing || mSpeed || mAltitude) {
      b.append(", supports=[");
      if (mBearing) b.append("bearing, ");
      if (mSpeed) b.append("speed, ");
      if (mAltitude) b.append("altitude, ");
      b.setLength(b.length() - 2);
      b.append(']');
    }
    return b.append(']').toString();
  }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel p, int flags) {
    p.writeBoolean(mNetwork);
    p.writeBoolean(mSatellite);
    p.writeBoolean(mCell);
    p.writeBoolean(mCost);
    p.writeBoolean(mAltitude);
    p.writeBoolean(mSpeed);
    p.writeBoolean(mBearing);
    p.writeInt(mPowerUsage);
    p.writeInt(mAccuracy);
  }
  public static final Parcelable.Creator<ProviderProperties> CREATOR = new Parcelable.Creator<ProviderProperties>() {
    @Override public ProviderProperties createFromParcel(Parcel in) {
      return new ProviderProperties(null, in.readBoolean(), in.readBoolean(), in.readBoolean(), in.readBoolean(), in.readBoolean(),
          in.readBoolean(), in.readBoolean(), in.readInt(), in.readInt());
    }
    @Override public ProviderProperties[] newArray(int size) { return new ProviderProperties[size]; }
  };

  public static final class Builder {
    private boolean mNetwork, mSatellite, mCell, mCost, mAltitude, mSpeed, mBearing;
    private int mPowerUsage = POWER_USAGE_HIGH, mAccuracy = ACCURACY_COARSE;
    public Builder() {}
    public Builder(ProviderProperties p) {
      mNetwork = p.mNetwork; mSatellite = p.mSatellite; mCell = p.mCell; mCost = p.mCost; mAltitude = p.mAltitude;
      mSpeed = p.mSpeed; mBearing = p.mBearing; mPowerUsage = p.mPowerUsage; mAccuracy = p.mAccuracy;
    }
    public Builder setHasNetworkRequirement(boolean v) { mNetwork = v; return this; }
    public Builder setHasSatelliteRequirement(boolean v) { mSatellite = v; return this; }
    public Builder setHasCellRequirement(boolean v) { mCell = v; return this; }
    public Builder setHasMonetaryCost(boolean v) { mCost = v; return this; }
    public Builder setHasAltitudeSupport(boolean v) { mAltitude = v; return this; }
    public Builder setHasSpeedSupport(boolean v) { mSpeed = v; return this; }
    public Builder setHasBearingSupport(boolean v) { mBearing = v; return this; }
    public Builder setPowerUsage(int powerUsage) {
      if (powerUsage < POWER_USAGE_LOW || powerUsage > POWER_USAGE_HIGH) throw new IllegalArgumentException("powerUsage out of range");
      mPowerUsage = powerUsage;
      return this;
    }
    public Builder setAccuracy(int accuracy) {
      if (accuracy != ACCURACY_FINE && accuracy != ACCURACY_COARSE) throw new IllegalArgumentException("accuracy out of range");
      mAccuracy = accuracy;
      return this;
    }
    public ProviderProperties build() {
      return new ProviderProperties(null, mNetwork, mSatellite, mCell, mCost, mAltitude, mSpeed, mBearing, mPowerUsage, mAccuracy);
    }
  }
}

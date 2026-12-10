// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

import java.util.Arrays;

/** Energy readings by monitor: unavailable for a monitor not in them. */
public final class PowerMonitorReadings {
  public static final int ENERGY_UNAVAILABLE = -1;
  private final PowerMonitor[] mMonitors;
  private final long[] mEnergyUws, mTimestampsMs;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PowerMonitorReadings(a2w.Hidden hidden) { this(new PowerMonitor[0], new long[0], new long[0]); }
  /** (hidden API) */
  public PowerMonitorReadings(PowerMonitor[] powerMonitors, long[] energyUws, long[] timestampsMs) {
    mMonitors = powerMonitors; mEnergyUws = energyUws; mTimestampsMs = timestampsMs;
  }
  private int find(PowerMonitor m) {
    for (int i = 0; i < mMonitors.length; i++) if (mMonitors[i].index == m.index) return i;
    return -1;
  }
  public long getConsumedEnergy(PowerMonitor powerMonitor) { int i = find(powerMonitor); return i >= 0 ? mEnergyUws[i] : ENERGY_UNAVAILABLE; }
  public long getTimestampMillis(PowerMonitor powerMonitor) { int i = find(powerMonitor); return i >= 0 ? mTimestampsMs[i] : 0; }
  @Override public String toString() {
    StringBuilder sb = new StringBuilder("PowerMonitorReadings: ");
    for (int i = 0; i < mMonitors.length; i++) {
      if (i != 0) sb.append(", ");
      sb.append(mMonitors[i].getName()).append(" = ").append(mEnergyUws[i]).append(" (timestamp: ").append(mTimestampsMs[i]).append(")");
    }
    return sb.toString();
  }
}

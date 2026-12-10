package a2w;

import android.content.Intent;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * The page's battery (the browser's Battery Status API where it has one): BatteryManager's properties and the sticky
 * ACTION_BATTERY_CHANGED broadcast, sent again when the level or charging changes, with power connected and
 * disconnected and battery low and okay broadcasts on the transitions. Until (or without) a reading, the device is a
 * plugged-in one with a full battery, as browsers report for computers without one.
 */
public final class Battery {
  private Battery() {}

  private static boolean sStarted, sKnown;
  private static double sLevel = 1, sChargingTime = 0, sDischargingTime = Double.POSITIVE_INFINITY;
  private static boolean sCharging = true;
  private static final Handler sHandler = new Handler(Looper.getMainLooper());

  @JSFunctor interface Reading extends JSObject { void call(double level, boolean charging, double chargingTime, double dischargingTime); }
  @JSBody(params = {"cb"}, script = "if (!navigator.getBattery) return false;"
      + "navigator.getBattery().then(function (b) {"
      + "  var push = function () { cb(b.level, b.charging, b.chargingTime, b.dischargingTime); };"
      + "  push(); ['levelchange', 'chargingchange', 'chargingtimechange', 'dischargingtimechange'].forEach(function (e) { b.addEventListener(e, push); });"
      + "}, function () {}); return true;")
  private static native boolean watch(Reading cb);

  /** starts watching the page's battery (once), with the sticky broadcast for the state known now */
  public static synchronized void ensure() {
    if (sStarted) return;
    sStarted = true;
    broadcast(null);
    try { watch((level, charging, ct, dt) -> sHandler.post(() -> update(level, charging, ct, dt))); } catch (Throwable t) { }
  }

  private static void update(double level, boolean charging, double chargingTime, double dischargingTime) {
    boolean wasCharging = sCharging, wasLow = low();
    sKnown = true;
    sLevel = level;
    sCharging = charging;
    sChargingTime = chargingTime;
    sDischargingTime = dischargingTime;
    broadcast(null);
    android.content.Context c = android.app.ActivityThread.currentApplication();
    if (c == null) return;
    if (charging != wasCharging) Broadcasts.send(c, new Intent(charging ? Intent.ACTION_POWER_CONNECTED : Intent.ACTION_POWER_DISCONNECTED));
    if (low() != wasLow) Broadcasts.send(c, new Intent(low() ? Intent.ACTION_BATTERY_LOW : Intent.ACTION_BATTERY_OKAY));
  }

  private static boolean low() { return !sCharging && sLevel <= 0.15; }

  private static void broadcast(Object unused) {
    android.content.Context c = android.app.ActivityThread.currentApplication();
    if (c == null) return;
    Intent i = new Intent(Intent.ACTION_BATTERY_CHANGED);
    i.addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY | Intent.FLAG_RECEIVER_REPLACE_PENDING);
    i.putExtra(BatteryManager.EXTRA_PRESENT, true);
    i.putExtra(BatteryManager.EXTRA_LEVEL, level());
    i.putExtra(BatteryManager.EXTRA_SCALE, 100);
    i.putExtra(BatteryManager.EXTRA_STATUS, status());
    i.putExtra(BatteryManager.EXTRA_PLUGGED, sCharging ? BatteryManager.BATTERY_PLUGGED_AC : 0);
    i.putExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD);
    i.putExtra(BatteryManager.EXTRA_TEMPERATURE, 250);
    i.putExtra(BatteryManager.EXTRA_VOLTAGE, 3800);
    i.putExtra(BatteryManager.EXTRA_TECHNOLOGY, "Li-ion");
    i.putExtra(BatteryManager.EXTRA_BATTERY_LOW, low());
    Broadcasts.sendSticky(c, i);
  }

  /** the level in percent */
  public static int level() { return (int) Math.round(sLevel * 100); }
  public static boolean charging() { return sCharging; }
  public static int status() {
    if (sCharging) return sLevel >= 1 ? BatteryManager.BATTERY_STATUS_FULL : BatteryManager.BATTERY_STATUS_CHARGING;
    return BatteryManager.BATTERY_STATUS_DISCHARGING;
  }
  /** milliseconds until full while charging, else -1 (unknown) */
  public static long chargeTimeRemaining() {
    if (!sCharging) return -1;
    if (sLevel >= 1) return 0;
    return Double.isFinite(sChargingTime) && sChargingTime > 0 ? (long) (sChargingTime * 1000) : -1;
  }
  public static boolean known() { return sKnown; }
}

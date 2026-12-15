package com.a2w.gmstest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import com.google.android.gms.location.LocationResult;
import java.util.function.Consumer;

/** location updates by pending intent: LocationResult.extractResult reads the result's bytes from the intent */
public class LocationReceiver extends BroadcastReceiver {
  static Consumer<Location> onResult;
  @Override public void onReceive(Context c, Intent i) {
    if (!LocationResult.hasResult(i)) return;   // (an availability intent)
    Consumer<Location> r = onResult;
    if (r != null) r.accept(LocationResult.extractResult(i).getLastLocation());
  }
}

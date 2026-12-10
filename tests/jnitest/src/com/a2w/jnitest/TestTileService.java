package com.a2w.jnitest;

import android.app.AlertDialog;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** A quick settings tile (an active tile): a toggle; a click can also show a dialog. It records what it hears. */
public class TestTileService extends TileService {
  static volatile boolean dialogNext;

  @Override public void onTileAdded() { TestNotificationListener.add("tile:added"); }
  @Override public void onTileRemoved() { TestNotificationListener.add("tile:removed"); }
  @Override public void onStartListening() {
    Tile t = getQsTile();
    if (t.getSubtitle() == null) {
      t.setSubtitle("Ready");
      t.setState(Tile.STATE_INACTIVE);
      t.updateTile();
    }
    TestNotificationListener.add("tile:listening");
  }
  @Override public void onStopListening() { TestNotificationListener.add("tile:stopped"); }
  @Override public void onClick() {
    TestNotificationListener.add("tile:click:" + isLocked() + isSecure());
    if (dialogNext) {
      dialogNext = false;
      AlertDialog d = new AlertDialog.Builder(this).setTitle("Tile dialog").setMessage("From the tile")
          .setPositiveButton(android.R.string.ok, null).create();
      showDialog(d);
      TestNotificationListener.add("tile:dialog");
      return;
    }
    unlockAndRun(() -> {
      Tile t = getQsTile();
      boolean on = t.getState() != Tile.STATE_ACTIVE;
      t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
      t.setSubtitle(on ? "Switched on" : "Switched off");
      t.updateTile();
      TestNotificationListener.add("tile:unlocked:" + on);
    });
  }
}

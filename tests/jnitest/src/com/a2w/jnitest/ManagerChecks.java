package com.a2w.jnitest;

/** ImageDecoder, Settings, PowerManager wake locks, UserManager, StorageManager. */
final class ManagerChecks {
  private ManagerChecks() {}

  static final byte[] GIF2 = {'G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0, (byte) 0x80, 0, 0, 0, 0, 0, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF,
      0x21, (byte) 0xF9, 4, 0, 10, 0, 0, 0, 0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 0x44, 1, 0,
      0x21, (byte) 0xF9, 4, 0, 10, 0, 0, 0, 0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 0x44, 1, 0, 0x3B};

  static void imageDecoder(MainActivity t) {
    try {
      android.graphics.Bitmap src = android.graphics.Bitmap.createBitmap(40, 20, android.graphics.Bitmap.Config.ARGB_8888);
      src.eraseColor(0xFFFF0000);
      java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
      src.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, png);
      final StringBuilder info = new StringBuilder();
      android.graphics.Bitmap bm = android.graphics.ImageDecoder.decodeBitmap(
          android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(png.toByteArray())), (decoder, ii, s) -> {
            info.append(ii.getSize()).append(' ').append(ii.getMimeType()).append(' ').append(ii.isAnimated());
            decoder.setTargetSize(20, 10);
            decoder.setPostProcessor(canvas -> {
              android.graphics.Paint p = new android.graphics.Paint();
              p.setColor(0xFF0000FF);
              canvas.drawRect(0, 0, 2, 2, p);
              return android.graphics.PixelFormat.UNKNOWN;
            });
          });
      java.io.File f = new java.io.File(t.getCacheDir(), "decode.png");
      java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
      fo.write(png.toByteArray());
      fo.close();
      android.graphics.drawable.Drawable d = android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(f));
      android.graphics.drawable.Drawable gif = android.graphics.ImageDecoder.decodeDrawable(
          android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(GIF2)));
      boolean malformed = false;
      try {
        android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(new byte[] {1, 2, 3, 4})));
      } catch (android.graphics.ImageDecoder.DecodeException e) { malformed = true; }
      boolean ok = info.toString().equals("40x20 image/png false") && bm.getWidth() == 20 && bm.getHeight() == 10
          && bm.getPixel(0, 0) == 0xFF0000FF && bm.getPixel(10, 5) == 0xFFFF0000 && d instanceof android.graphics.drawable.BitmapDrawable
          && gif instanceof android.graphics.drawable.AnimatedImageDrawable && malformed
          && android.graphics.ImageDecoder.isMimeTypeSupported("image/png");
      t.check("ImageDecoder: sources (buffer, file), header info, target size, post-processor, drawables (animated GIF), errors",
          ok, info + " " + bm.getWidth() + "x" + bm.getHeight() + " " + Integer.toHexString(bm.getPixel(0, 0)) + " "
          + d.getClass().getSimpleName() + " " + gif.getClass().getSimpleName() + " " + malformed);
    } catch (Throwable e) { t.check("ImageDecoder", false, String.valueOf(e)); android.util.Log.e("JNITEST", "imagedecoder", e); }
  }

  static void managers(final MainActivity t) {
    try {
      android.content.ContentResolver cr = t.getContentResolver();
      StringBuilder b = new StringBuilder();
      boolean notFound = false, systemDenied = false, globalDenied = false;
      try { android.provider.Settings.Secure.getInt(cr, "no_such_setting"); } catch (android.provider.Settings.SettingNotFoundException e) { notFound = true; }
      try { android.provider.Settings.System.putInt(cr, android.provider.Settings.System.SCREEN_BRIGHTNESS, 10); } catch (SecurityException e) { systemDenied = true; }
      try { android.provider.Settings.Global.putInt(cr, android.provider.Settings.Global.AUTO_TIME, 0); } catch (SecurityException e) { globalDenied = true; }
      boolean settings = android.provider.Settings.Global.getInt(cr, android.provider.Settings.Global.AUTO_TIME, -1) == 1
          && android.provider.Settings.System.getFloat(cr, android.provider.Settings.System.FONT_SCALE, 0) == 1.0f
          && android.provider.Settings.Secure.getString(cr, android.provider.Settings.Secure.ANDROID_ID) != null
          && notFound && systemDenied && globalDenied && !android.provider.Settings.System.canWrite(t)
          && android.provider.Settings.System.getUriFor("font_scale").toString().equals("content://settings/system/font_scale");
      b.append(settings).append(' ');
      android.os.PowerManager pm = (android.os.PowerManager) t.getSystemService(android.content.Context.POWER_SERVICE);
      android.os.PowerManager.WakeLock wl = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "check:lock");
      wl.acquire();
      wl.acquire();
      wl.release();
      boolean heldAfterOne = wl.isHeld();
      wl.release();
      boolean underLocked = false;
      try { wl.release(); } catch (RuntimeException e) { underLocked = e.getMessage().contains("under-locked"); }
      boolean badLevel = false, sleepDenied = false;
      try { pm.newWakeLock(0x1234, "x"); } catch (IllegalArgumentException e) { badLevel = true; }
      try { pm.reboot("check"); } catch (SecurityException e) { sleepDenied = true; }
      final android.os.PowerManager.WakeLock timed = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "check:timed");
      timed.acquire(50);
      boolean power = heldAfterOne && !wl.isHeld() && underLocked && badLevel && sleepDenied && pm.isInteractive()
          && pm.getCurrentThermalStatus() == android.os.PowerManager.THERMAL_STATUS_NONE && timed.isHeld();
      b.append(power).append(' ');
      android.os.UserManager um = (android.os.UserManager) t.getSystemService(android.content.Context.USER_SERVICE);
      boolean restrictDenied = false;
      try { um.setUserRestriction(android.os.UserManager.DISALLOW_ADD_USER, true); } catch (SecurityException e) { restrictDenied = true; }
      boolean users = um.isSystemUser() && um.getUserCount() == 1 && um.getUserProfiles().size() == 1
          && um.getSerialNumberForUser(android.os.Process.myUserHandle()) == 0 && um.getApplicationRestrictions(t.getPackageName()).isEmpty()
          && restrictDenied && !um.hasUserRestriction(android.os.UserManager.DISALLOW_ADD_USER);
      b.append(users).append(' ');
      android.os.storage.StorageManager sm = (android.os.storage.StorageManager) t.getSystemService(android.content.Context.STORAGE_SERVICE);
      android.os.storage.StorageVolume v = sm.getPrimaryStorageVolume();
      java.io.FileOutputStream fo = new java.io.FileOutputStream(new java.io.File(t.getCacheDir(), "cached.bin"));
      fo.write(new byte[1000]);
      fo.close();
      final boolean storage = v.isPrimary() && v.isEmulated() && !v.isRemovable() && android.os.Environment.MEDIA_MOUNTED.equals(v.getState())
          && sm.getStorageVolumes().size() == 1 && android.os.storage.StorageManager.UUID_DEFAULT.equals(sm.getUuidForPath(t.getFilesDir()))
          && sm.getAllocatableBytes(android.os.storage.StorageManager.UUID_DEFAULT) > 0
          && sm.getCacheSizeBytes(android.os.storage.StorageManager.UUID_DEFAULT) >= 1000
          && sm.getStorageVolume(android.os.Environment.getExternalStorageDirectory()).equals(v);
      b.append(storage).append(' ').append(v.getDescription(t));
      final boolean settingsF = settings, powerF = power, usersF = users;
      new android.os.Handler().postDelayed(() -> {
        boolean ok = settingsF && powerF && usersF && storage && !timed.isHeld();
        t.check("Settings tables and permissions, PowerManager wake locks (counting, timeout), UserManager, StorageManager volumes and sizes",
            ok, b.toString() + " timedReleased=" + !timed.isHeld());
      }, 300);
    } catch (Throwable e) { t.check("managers", false, String.valueOf(e)); android.util.Log.e("JNITEST", "managers", e); }
  }

  static void appOps(final MainActivity t) {
    try {
      android.app.AppOpsManager ops = t.getSystemService(android.app.AppOpsManager.class);
      int uid = android.os.Process.myUid();
      String pkg = t.getPackageName();
      boolean fg = t.getSystemService(android.os.PowerManager.class).isInteractive();
      StringBuilder b = new StringBuilder();
      // modes: RECORD_AUDIO and CAMERA are declared (granted, foreground only), SYSTEM_ALERT_WINDOW is not; defaults for the others
      int micRaw = ops.unsafeCheckOpRawNoThrow(android.app.AppOpsManager.OPSTR_RECORD_AUDIO, uid, pkg);
      int mic = ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_RECORD_AUDIO, uid, pkg);
      int cam = ops.unsafeCheckOpRawNoThrow(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg);
      int alert = ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, uid, pkg);
      boolean mockThrows = false, unknownThrows = false, otherThrows = false, pkgThrows = false;
      try { ops.checkOp(android.app.AppOpsManager.OPSTR_MOCK_LOCATION, uid, pkg); } catch (SecurityException e) { mockThrows = true; }
      try { ops.noteOpNoThrow("android:no_such_op", uid, pkg); } catch (IllegalArgumentException e) { unknownThrows = true; }
      try { ops.noteOp(android.app.AppOpsManager.OPSTR_CAMERA, uid + 1, pkg); } catch (SecurityException e) { otherThrows = true; }
      try { ops.checkPackage(uid, "com.example.other"); } catch (SecurityException e) { pkgThrows = true; }
      ops.checkPackage(uid, pkg);
      boolean modes = micRaw == android.app.AppOpsManager.MODE_FOREGROUND
          && mic == (fg ? android.app.AppOpsManager.MODE_ALLOWED : android.app.AppOpsManager.MODE_IGNORED)
          && cam == android.app.AppOpsManager.MODE_FOREGROUND && alert == android.app.AppOpsManager.MODE_DEFAULT
          && mockThrows && unknownThrows && otherThrows && pkgThrows
          && ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_MOCK_LOCATION, uid, pkg) == android.app.AppOpsManager.MODE_ERRORED
          && "android:camera".equals(android.app.AppOpsManager.permissionToOp(android.Manifest.permission.CAMERA))
          && "android:post_notification".equals(android.app.AppOpsManager.permissionToOp(android.Manifest.permission.POST_NOTIFICATIONS))
          && android.app.AppOpsManager.permissionToOp(android.Manifest.permission.INTERNET) == null;
      b.append(modes ? "modes " : "modes? " + micRaw + "," + mic + "," + cam + "," + alert + "," + mockThrows + unknownThrows + otherThrows + pkgThrows + ' ');

      // active ops and their watchers
      final StringBuilder active = new StringBuilder();
      android.app.AppOpsManager.OnOpActiveChangedListener l = (op, u, p, a) -> active.append(op).append(a ? "+" : "-");
      ops.startWatchingActive(new String[] {android.app.AppOpsManager.OPSTR_CAMERA}, Runnable::run, l);
      ops.startOp(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg);
      boolean on = ops.isOpActive(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg);
      ops.startOp(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg);
      ops.finishOp(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg);
      boolean still = ops.isOpActive(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg);
      ops.finishOp(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg);
      ops.stopWatchingActive(l);
      ops.startOpNoThrow(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg, null, null);
      ops.finishOp(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg, null);
      boolean act = on && still && !ops.isOpActive(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg)
          && active.toString().equals("android:camera+android:camera-");
      b.append(act ? "active " : "active? " + on + still + active + ' ');

      // noted ops collected for the app itself
      final java.util.ArrayList<android.app.SyncNotedAppOp> self = new java.util.ArrayList<>();
      android.app.AppOpsManager.OnOpNotedCallback cb = new android.app.AppOpsManager.OnOpNotedCallback() {
        @Override public void onNoted(android.app.SyncNotedAppOp op) {}
        @Override public void onSelfNoted(android.app.SyncNotedAppOp op) { self.add(op); }
        @Override public void onAsyncNoted(android.app.AsyncNotedAppOp asyncOp) {}
      };
      ops.setOnOpNotedCallback(Runnable::run, cb);
      boolean twice = false;
      try { ops.setOnOpNotedCallback(Runnable::run, cb); } catch (IllegalStateException e) { twice = true; }
      ops.noteOpNoThrow(android.app.AppOpsManager.OPSTR_CAMERA, uid, pkg, "tag", "message");
      ops.noteOp("android:vibrate", uid, pkg);   // a normal permission: not collected
      ops.setOnOpNotedCallback(null, null);
      android.app.SyncNotedAppOp s1 = new android.app.SyncNotedAppOp(26, "x");
      android.os.Parcel parcel = android.os.Parcel.obtain();
      s1.writeToParcel(parcel, 0);
      parcel.setDataPosition(0);
      android.app.SyncNotedAppOp s2 = android.app.SyncNotedAppOp.CREATOR.createFromParcel(parcel);
      parcel.recycle();
      boolean noted = twice && self.size() == 1 && "android:camera".equals(self.get(0).getOp()) && "tag".equals(self.get(0).getAttributionTag())
          && "android:camera".equals(s1.getOp()) && s1.equals(s2);
      b.append(noted ? "noted" : "noted? " + twice + self + s1 + s2);
      t.check("AppOpsManager: modes from permissions (foreground, raw), defaults, other uids and packages, active ops and watchers, "
          + "self-noted ops, SyncNotedAppOp", modes && act && noted, b.toString());
    } catch (Throwable e) { t.check("AppOpsManager", false, String.valueOf(e)); android.util.Log.e("JNITEST", "appops", e); }
  }
}

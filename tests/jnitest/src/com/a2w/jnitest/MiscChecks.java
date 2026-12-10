package com.a2w.jnitest;

import android.content.Context;

/** java.util.prefs, SecurityManager, Debug, and a VideoView playing a short file. */
final class MiscChecks {
  private MiscChecks() {}
  static void run(MainActivity t) {
    try {
      java.util.prefs.Preferences root = java.util.prefs.Preferences.userRoot();
      java.util.prefs.Preferences node = root.node("a2w/test");
      node.putInt("count", 3);
      node.putBoolean("on", true);
      node.putByteArray("bytes", new byte[] {1, 2, 3});
      node.node("child").put("k", "v");
      node.flush();
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      node.exportSubtree(out);
      String xml = out.toString("UTF-8");
      boolean prefs = node.getInt("count", 0) == 3 && node.getBoolean("on", false) && java.util.Arrays.equals(node.getByteArray("bytes", null), new byte[] {1, 2, 3})
          && root.nodeExists("/a2w/test/child") && java.util.Arrays.asList(node.childrenNames()).contains("child") && "/a2w/test".equals(node.absolutePath())
          && xml.contains("<entry key=\"count\" value=\"3\"/>") && xml.contains("<node name=\"child\">");
      node.removeNode();
      prefs = prefs && !root.nodeExists("/a2w/test");
      boolean security = System.getSecurityManager() == null;
      try { System.setSecurityManager(new SecurityManager()); security = false; } catch (SecurityException e) { /* Android refuses */ }
      android.os.Debug.MemoryInfo mi = new android.os.Debug.MemoryInfo();
      android.os.Debug.getMemoryInfo(mi);
      boolean debug = mi.getTotalPss() > 0 && !android.os.Debug.isDebuggerConnected() && "0".equals(android.os.Debug.getRuntimeStat("art.gc.gc-count"))
          && android.os.Debug.getRuntimeStat("nope") == null && mi.getMemoryStat("summary.total-pss") != null;
      t.check("java.util.prefs (nodes, typed values, export, removal), SecurityManager, Debug", prefs && security && debug, prefs + " " + security + " " + debug);
    } catch (Throwable e) { t.check("prefs/security/debug", false, String.valueOf(e)); android.util.Log.e("JNITEST", "misc", e); }
  }

  /** a VideoView plays a short WAV (sound only): prepared, then completed */
  static void videoView(MainActivity t) {
    try {
      int rate = 8000, n = 800;
      java.nio.ByteBuffer w = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      w.put("RIFF".getBytes()).putInt(36 + n * 2).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate)
          .putInt(rate * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(n * 2);
      java.io.File f = new java.io.File(t.getCacheDir(), "clip.wav");
      java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
      fo.write(w.array());
      fo.close();
      // (in a window of its own: the activity is stopped by then, under the GL activity)
      final android.view.WindowManager wm = (android.view.WindowManager) t.getApplicationContext().getSystemService(Context.WINDOW_SERVICE);
      final android.widget.FrameLayout frame = new android.widget.FrameLayout(t);
      final android.widget.VideoView v = new android.widget.VideoView(t);
      final StringBuilder log = new StringBuilder();
      v.setOnPreparedListener(mp -> log.append("prepared:").append(v.getDuration()).append(' '));
      v.setOnCompletionListener(mp -> {
        log.append("completed");
        android.widget.MediaController mc = new android.widget.MediaController(t);
        v.setMediaController(mc);
        boolean ok = log.toString().startsWith("prepared:100") && !v.isPlaying() && v.canPause() && v.getAudioSessionId() != 0;
        wm.removeView(frame);
        t.check("VideoView: prepares and plays a file, completion, media controller", ok, log.toString());
      });
      frame.addView(v, new android.widget.FrameLayout.LayoutParams(160, 90));
      wm.addView(frame, new android.view.WindowManager.LayoutParams(200, 120, android.view.WindowManager.LayoutParams.TYPE_APPLICATION, 0,
          android.graphics.PixelFormat.OPAQUE));
      v.setVideoPath(f.getPath());
      v.start();
      new android.os.Handler().postDelayed(() -> { if (!log.toString().contains("completed")) t.check("VideoView", false, "no completion: " + log + " " + v.getWidth() + "x" + v.getHeight() + " shown=" + v.isShown() + " laid=" + v.isLaidOut() + " parent=" + v.getParent()); }, 8000);
    } catch (Throwable e) { t.check("VideoView", false, String.valueOf(e)); android.util.Log.e("JNITEST", "video", e); }
  }

  /** a RemoteViews (through a parcel) applied and reapplied: setters by name (platform and app views), a collection, a click */
  static void remoteViews(final MainActivity t) {
    try {
      final String action = "com.a2w.jnitest.REMOTE_CLICK";
      android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(t, 0, new android.content.Intent(action).setPackage(t.getPackageName()),
          android.app.PendingIntent.FLAG_MUTABLE);
      android.widget.RemoteViews rv = new android.widget.RemoteViews(t.getPackageName(), R.layout.remote);
      rv.setTextViewText(R.id.remote_title, "Hello remote");
      rv.setTextColor(R.id.remote_title, 0xffff0000);
      rv.setCharSequence(R.id.remote_title, "setContentDescription", "desc");
      rv.setViewVisibility(R.id.remote_icon, android.view.View.GONE);
      rv.setProgressBar(R.id.remote_bar, 10, 4, false);
      rv.setBoolean(R.id.remote_check, "setChecked", true);
      rv.setInt(R.id.remote_level, "setLevel", 5);
      rv.setViewPadding(R.id.remote_title, 1, 2, 3, 4);
      android.widget.RemoteViews one = new android.widget.RemoteViews(t.getPackageName(), R.layout.remote_item);
      one.setTextViewText(R.id.remote_item, "one");
      android.widget.RemoteViews two = new android.widget.RemoteViews(t.getPackageName(), R.layout.remote_item);
      two.setTextViewText(R.id.remote_item, "two");
      rv.setRemoteAdapter(R.id.remote_list, new android.widget.RemoteViews.RemoteCollectionItems.Builder()
          .addItem(1, one).addItem(2, two).setHasStableIds(true).build());
      rv.setOnClickPendingIntent(R.id.remote_title, pi);
      android.os.Parcel p = android.os.Parcel.obtain();
      rv.writeToParcel(p, 0);
      p.setDataPosition(0);
      android.widget.RemoteViews copy = android.widget.RemoteViews.CREATOR.createFromParcel(p);
      p.recycle();
      android.widget.FrameLayout parent = new android.widget.FrameLayout(t);
      final android.view.View v = copy.apply(t, parent);
      final android.widget.TextView title = v.findViewById(R.id.remote_title);
      android.widget.ProgressBar bar = v.findViewById(R.id.remote_bar);
      android.widget.ListView list = v.findViewById(R.id.remote_list);
      android.widget.TextView item = (android.widget.TextView) list.getAdapter().getView(1, null, list);
      final StringBuilder why = new StringBuilder();
      boolean ok = "Hello remote".contentEquals(title.getText()) && title.getCurrentTextColor() == 0xffff0000 && "desc".contentEquals(title.getContentDescription())
          && v.findViewById(R.id.remote_icon).getVisibility() == android.view.View.GONE && bar.getMax() == 10 && bar.getProgress() == 4
          && ((android.widget.CheckBox) v.findViewById(R.id.remote_check)).isChecked() && ((LevelView) v.findViewById(R.id.remote_level)).level == 5
          && title.getPaddingBottom() == 4 && list.getAdapter().getCount() == 2 && list.getAdapter().getItemId(1) == 2 && "two".contentEquals(item.getText());
      why.append("apply=").append(ok);
      android.widget.RemoteViews again = new android.widget.RemoteViews(t.getPackageName(), R.layout.remote);
      again.setTextViewText(R.id.remote_title, "again");
      again.reapply(t, v);
      ok &= "again".contentEquals(title.getText());
      android.widget.RemoteViews bad = new android.widget.RemoteViews(t.getPackageName(), R.layout.remote);
      bad.setInt(R.id.remote_title, "noSuchSetter", 1);
      boolean threw = false;
      try { bad.apply(t, parent); } catch (android.widget.RemoteViews.ActionException e) { threw = true; }
      why.append(" reapply/throws=").append(ok).append('/').append(threw);
      final boolean applied = ok && threw;
      t.registerReceiver(new android.content.BroadcastReceiver() {
        @Override public void onReceive(android.content.Context c, android.content.Intent i) {
          t.unregisterReceiver(this);
          boolean bounds = i.getSourceBounds() != null;
          t.check("RemoteViews: parcel, apply/reapply, setters by name, collection items, click pending intent", applied && bounds, why + " bounds=" + bounds);
        }
      }, new android.content.IntentFilter(action), Context.RECEIVER_NOT_EXPORTED);
      title.performClick();
    } catch (Throwable e) { t.check("RemoteViews", false, String.valueOf(e)); android.util.Log.e("JNITEST", "remote", e); }
  }

  /** movement methods: a link tap (LinkMovementMethod), arrow keys and word movement (ArrowKeyMovementMethod), lines */
  static void movement(MainActivity t) {
    try {
      final StringBuilder log = new StringBuilder();
      android.widget.TextView tv = new android.widget.TextView(t);
      android.text.SpannableString s = new android.text.SpannableString("link and more text");
      s.setSpan(new android.text.style.ClickableSpan() {
        @Override public void onClick(android.view.View w) { log.append("clicked "); }
      }, 0, 4, 0);
      tv.setText(s);
      tv.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
      tv.measure(android.view.View.MeasureSpec.makeMeasureSpec(400, android.view.View.MeasureSpec.EXACTLY),
          android.view.View.MeasureSpec.makeMeasureSpec(100, android.view.View.MeasureSpec.AT_MOST));
      tv.layout(0, 0, 400, tv.getMeasuredHeight());
      long now = android.os.SystemClock.uptimeMillis();
      float y = tv.getLayout().getLineBaseline(0) - 2;
      tv.onTouchEvent(android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, 4, y, 0));
      tv.onTouchEvent(android.view.MotionEvent.obtain(now, now + 50, android.view.MotionEvent.ACTION_UP, 4, y, 0));
      tv.onTouchEvent(android.view.MotionEvent.obtain(now, now + 100, android.view.MotionEvent.ACTION_DOWN, 390, y, 0));
      tv.onTouchEvent(android.view.MotionEvent.obtain(now, now + 150, android.view.MotionEvent.ACTION_UP, 390, y, 0));
      android.widget.EditText e = new android.widget.EditText(t);
      e.setText("hello world\nsecond line");
      e.measure(android.view.View.MeasureSpec.makeMeasureSpec(400, android.view.View.MeasureSpec.EXACTLY),
          android.view.View.MeasureSpec.makeMeasureSpec(200, android.view.View.MeasureSpec.AT_MOST));
      e.layout(0, 0, 400, e.getMeasuredHeight());
      e.setSelection(0);
      e.onKeyDown(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_RIGHT));
      log.append("right:").append(e.getSelectionStart()).append(' ');
      e.onKeyDown(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, new android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN,
          android.view.KeyEvent.KEYCODE_DPAD_RIGHT, 0, android.view.KeyEvent.META_CTRL_ON | android.view.KeyEvent.META_CTRL_LEFT_ON));
      log.append("word:").append(e.getSelectionStart()).append(' ');
      e.onKeyDown(android.view.KeyEvent.KEYCODE_DPAD_DOWN, new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_DOWN));
      log.append("down:").append(e.getLayout().getLineForOffset(e.getSelectionStart())).append(' ');
      e.onKeyDown(android.view.KeyEvent.KEYCODE_MOVE_END, new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MOVE_END));
      log.append("end:").append(e.getSelectionStart()).append(' ');
      boolean ok = log.toString().equals("clicked right:1 word:5 down:1 end:23 ") && e.getMovementMethod() instanceof android.text.method.ArrowKeyMovementMethod;
      t.check("movement methods: link taps, arrow keys, word and line movement", ok, log.toString());
    } catch (Throwable e) { t.check("movement methods", false, String.valueOf(e)); android.util.Log.e("JNITEST", "movement", e); }
  }
}

package com.a2w.jnitest;

import android.service.dreams.DreamService;
import android.view.WindowManager;
import android.widget.TextView;

/** A dream: a line of text, non-interactive unless the checks ask; it records its lifecycle. */
public class TestDreamService extends DreamService {
  static volatile boolean interactiveNext;

  @Override public void onAttachedToWindow() {
    super.onAttachedToWindow();
    setInteractive(interactiveNext);
    setFullscreen(true);
    TextView t = new TextView(this);
    t.setId(0x7f0a2001);
    t.setText("Dreaming of sheep");
    t.setTextColor(0xFFFFFFFF);
    setContentView(t);
    boolean full = (getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_FULLSCREEN) != 0;
    TestNotificationListener.add("dream:attached:" + full + isScreenBright() + isInteractive());
  }
  @Override public void onDreamingStarted() {
    TestNotificationListener.add("dream:started:" + (findViewById(0x7f0a2001) != null));
  }
  @Override public void onWakeUp() {
    TestNotificationListener.add("dream:wakeup");
    super.onWakeUp();
  }
  @Override public void onDreamingStopped() { TestNotificationListener.add("dream:stopped"); }
  @Override public void onDetachedFromWindow() { TestNotificationListener.add("dream:detached"); }
}

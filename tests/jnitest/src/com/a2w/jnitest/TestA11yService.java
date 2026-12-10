package com.a2w.jnitest;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import java.util.ArrayList;
import java.util.List;

/** The accessibility checks' service: it keeps the events it gets and says when it is connected or gone. */
public class TestA11yService extends AccessibilityService {
  static volatile TestA11yService instance;
  static final List<AccessibilityEvent> events = new ArrayList<>();
  static final List<Integer> keys = new ArrayList<>();
  static volatile boolean interrupted, unbound;

  @Override protected void onServiceConnected() {
    unbound = false;
    instance = this;
    synchronized (TestA11yService.class) { TestA11yService.class.notifyAll(); }
  }
  @Override public void onAccessibilityEvent(AccessibilityEvent event) {
    synchronized (events) {
      events.add(AccessibilityEvent.obtain(event));
      events.notifyAll();
    }
  }
  @Override public void onInterrupt() { interrupted = true; }
  @Override protected boolean onKeyEvent(KeyEvent event) {
    synchronized (keys) { keys.add(event.getKeyCode()); }
    return event.getKeyCode() == KeyEvent.KEYCODE_F12;
  }
  @Override public boolean onUnbind(android.content.Intent intent) {
    unbound = true;
    instance = null;
    synchronized (TestA11yService.class) { TestA11yService.class.notifyAll(); }
    return super.onUnbind(intent);
  }
}

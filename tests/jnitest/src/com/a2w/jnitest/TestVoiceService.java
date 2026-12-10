package com.a2w.jnitest;

import android.os.Bundle;
import android.service.voice.VoiceInteractionService;
import java.util.ArrayList;
import java.util.List;

/** The voice checks' digital assistant service. */
public class TestVoiceService extends VoiceInteractionService {
  static volatile TestVoiceService instance;
  static final List<String> log = new ArrayList<>();
  static void note(String s) { synchronized (log) { log.add(s); log.notifyAll(); } }
  static boolean saw(String s) { synchronized (log) { return log.contains(s); } }
  static boolean await(String s, long ms) throws InterruptedException {
    long until = System.currentTimeMillis() + ms;
    synchronized (log) {
      while (!log.contains(s) && System.currentTimeMillis() < until) log.wait(50);
      return log.contains(s);
    }
  }
  @Override public void onReady() { super.onReady(); instance = this; note("ready"); }
  @Override public void onShutdown() { note("shutdown"); }
  @Override public void onPrepareToShowSession(Bundle args, int flags) { note("prepare"); }
}

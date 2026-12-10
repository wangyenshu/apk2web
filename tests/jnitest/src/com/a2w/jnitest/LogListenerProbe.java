package com.a2w.jnitest;

/** LogManager's property change listeners (Android API the JDK dropped in Java 9: compiled for Java 8 here) */
final class LogListenerProbe {
  private LogListenerProbe() {}

  /** how many times a listener heard two reads of the configuration, removed after the first */
  static int fired() throws java.io.IOException {
    final int[] fired = new int[1];
    java.beans.PropertyChangeListener l = e -> fired[0]++;
    java.util.logging.LogManager lm = java.util.logging.LogManager.getLogManager();
    lm.addPropertyChangeListener(l);
    lm.readConfiguration(new java.io.ByteArrayInputStream(".level=INFO\n".getBytes("ISO-8859-1")));
    lm.removePropertyChangeListener(l);
    lm.readConfiguration(new java.io.ByteArrayInputStream(".level=INFO\n".getBytes("ISO-8859-1")));
    return fired[0];
  }
}

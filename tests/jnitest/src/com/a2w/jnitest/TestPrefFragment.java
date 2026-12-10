package com.a2w.jnitest;

import android.preference.PreferenceFragment;

/** The preferences of the "General" header. */
public class TestPrefFragment extends PreferenceFragment {
  static volatile TestPrefFragment sInstance;
  @Override public void onCreate(android.os.Bundle b) {
    super.onCreate(b);
    addPreferencesFromResource(R.xml.prefs);
    sInstance = this;
  }
}

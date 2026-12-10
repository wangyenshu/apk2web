package com.a2w.jnitest;

import android.preference.PreferenceActivity;
import java.util.List;

/** Settings headers, and the fragment of the one picked. */
public class TestPrefActivity extends PreferenceActivity {
  static volatile TestPrefActivity sHeaders, sFragmentHost;
  static volatile List<Header> sBuilt;
  @Override protected void onCreate(android.os.Bundle b) {
    super.onCreate(b);
    if (getIntent().hasExtra(EXTRA_SHOW_FRAGMENT)) sFragmentHost = this; else sHeaders = this;
  }
  @Override public void onBuildHeaders(List<Header> target) {
    loadHeadersFromResource(R.xml.pref_headers, target);
    sBuilt = target;
  }
  @Override protected boolean isValidFragment(String fragmentName) { return TestPrefFragment.class.getName().equals(fragmentName); }
}

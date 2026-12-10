package com.a2w.jnitest;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** The misc checks' share target: it notes the intent it was started with and finishes. */
public class ShareTargetActivity extends Activity {
  static volatile Intent started;
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    started = getIntent();
    finish();
  }
}

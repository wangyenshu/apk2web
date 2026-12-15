package com.a2w.jnitest;

import android.app.Activity;
import android.os.Bundle;

/** An activity whose theme (Theme.Wallpaper) shows the wallpaper behind it (WallpaperChecks). */
public class WallpaperActivity extends Activity {
  static volatile WallpaperActivity sInstance;
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    sInstance = this;
  }
}

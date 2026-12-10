package com.a2w.jnitest;

/** a live wallpaper the checks describe (WallpaperInfo) but never run */
public class TestWallpaperService extends android.service.wallpaper.WallpaperService {
  @Override public Engine onCreateEngine() { return new Engine(); }
}

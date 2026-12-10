package com.a2w.jnitest;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

/** an app view with a setter a RemoteViews calls by name */
public class LevelView extends View {
  int level;
  public LevelView(Context c, AttributeSet a) { super(c, a); }
  public void setLevel(int level) { this.level = level; }
}

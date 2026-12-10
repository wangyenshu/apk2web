package com.a2w.jnitest;

import android.app.Activity;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.FrameLayout;

/** The input method checks' screen: an editor at the bottom (adjustResize in the manifest). */
public class ImeActivity extends Activity {
  static volatile ImeActivity instance;
  EditText editor;
  FrameLayout root;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    root = new FrameLayout(this);
    editor = new EditText(this);
    editor.setSingleLine(true);
    editor.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
    root.addView(editor, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
        android.view.Gravity.BOTTOM));
    setContentView(root);
    instance = this;
  }
}

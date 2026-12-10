package com.a2w.jnitest;

import android.inputmethodservice.InputMethodService;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.Button;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;

/** The input method checks' keyboard: three keys, and a log of what the system tells it. */
public class TestIme extends InputMethodService {
  static volatile TestIme instance;
  static final List<String> log = new ArrayList<>();
  static volatile Button keyA, keyEnter;
  static volatile EditorInfo startedOn;
  static volatile int lastSelStart = -1, lastSelEnd = -1, lastCandStart = -1, lastCandEnd = -1;
  static volatile InputMethodSubtype subtype;

  static void note(String s) {
    synchronized (log) { log.add(s); log.notifyAll(); }
  }
  static boolean saw(String s) { synchronized (log) { return log.contains(s); } }
  static boolean await(String s, long ms) throws InterruptedException {
    long until = System.currentTimeMillis() + ms;
    synchronized (log) {
      while (!log.contains(s) && System.currentTimeMillis() < until) log.wait(50);
      return log.contains(s);
    }
  }

  @Override public void onCreate() { super.onCreate(); instance = this; note("create"); }
  @Override public void onDestroy() { note("destroy"); super.onDestroy(); }
  @Override public void onBindInput() { note("bindInput"); }
  @Override public View onCreateInputView() {
    note("createInputView");
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout column = new LinearLayout(this);
    column.setOrientation(LinearLayout.VERTICAL);
    strip = new LinearLayout(this);
    strip.setOrientation(LinearLayout.HORIZONTAL);
    column.addView(strip, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    column.addView(l, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    Button a = new Button(this);
    a.setText("A");
    a.setOnClickListener(v -> {
      InputConnection ic = getCurrentInputConnection();
      if (ic != null) ic.commitText("a", 1);
    });
    Button enter = new Button(this);
    enter.setText("Enter");
    enter.setOnClickListener(v -> sendKeyChar('\n'));
    l.addView(a, new LinearLayout.LayoutParams(0, 160, 1));
    l.addView(enter, new LinearLayout.LayoutParams(0, 160, 1));
    keyA = a;
    keyEnter = enter;
    return column;
  }
  @Override public void onStartInput(EditorInfo attribute, boolean restarting) { startedOn = attribute; note("startInput"); }
  @Override public void onStartInputView(EditorInfo info, boolean restarting) { note("startInputView"); }
  @Override public void onFinishInputView(boolean finishingInput) { super.onFinishInputView(finishingInput); note("finishInputView"); }
  @Override public void onFinishInput() { super.onFinishInput(); note("finishInput"); }
  @Override public void onWindowShown() { note("windowShown"); }
  @Override public void onWindowHidden() { note("windowHidden"); }
  @Override public void onUpdateSelection(int os, int oe, int ns, int ne, int cs, int ce) {
    super.onUpdateSelection(os, oe, ns, ne, cs, ce);
    lastSelStart = ns; lastSelEnd = ne; lastCandStart = cs; lastCandEnd = ce;
    note("selection " + ns + "," + ne + "," + cs + "," + ce);
  }
  @Override protected void onCurrentInputMethodSubtypeChanged(InputMethodSubtype s) {
    subtype = s;
    note("subtype " + s.getLocale());
  }
  /** the IME sees physical keys first: F2 types "!" itself */
  @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (keyCode == KeyEvent.KEYCODE_F2) {
      InputConnection ic = getCurrentInputConnection();
      if (ic != null) ic.commitText("!", 1);
      note("keyF2");
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }
  // ---- inline suggestions: a strip above the keys shows them
  static volatile android.widget.inline.InlineContentView inlineView;
  static volatile android.view.inputmethod.InlineSuggestionsResponse lastInline;
  static volatile android.os.Bundle inlineExtras;
  static LinearLayout strip;
  @Override public android.view.inputmethod.InlineSuggestionsRequest onCreateInlineSuggestionsRequest(android.os.Bundle uiExtras) {
    inlineExtras = uiExtras;
    note("inlineRequest");
    android.widget.inline.InlinePresentationSpec spec = new android.widget.inline.InlinePresentationSpec.Builder(
        new android.util.Size(100, 40), new android.util.Size(800, 160)).build();
    return new android.view.inputmethod.InlineSuggestionsRequest.Builder(java.util.Collections.singletonList(spec)).setMaxSuggestionCount(3).build();
  }
  @Override public boolean onInlineSuggestionsResponse(android.view.inputmethod.InlineSuggestionsResponse response) {
    lastInline = response;
    note("inline " + response.getInlineSuggestions().size());
    if (response.getInlineSuggestions().isEmpty()) return true;
    android.view.inputmethod.InlineSuggestion s = response.getInlineSuggestions().get(0);
    s.inflate(this, new android.util.Size(300, 80), getMainExecutor(), v -> {
      if (v == null) { note("inflated null"); return; }
      v.setOnClickListener(x -> note("inline click"));
      inlineView = v;
      if (strip != null) { strip.removeAllViews(); strip.addView(v); }
      note("inflated");
    });
    return true;
  }
  @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
    if (keyCode == KeyEvent.KEYCODE_F2) return true;
    return super.onKeyUp(keyCode, event);
  }
}

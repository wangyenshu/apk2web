package com.a2w.jnitest;

import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.provider.Settings;
import android.util.Size;
import android.view.autofill.AutofillManager;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.CorrectionInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionInfo;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.RemoveSpaceGesture;
import android.widget.inline.InlinePresentationSpec;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Inline suggestions: with the app's keyboard and autofill service, the keyboard's request goes with the fill request,
 * the dataset's inline presentation comes back to it as an InlineSuggestion, inflated into an InlineContentView in its
 * window; a tap on it fills the form and tells the keyboard. And the input method data classes' parcels.
 */
final class InlineChecks {
  private InlineChecks() {}
  static final String TITLE = "inline suggestions: the keyboard's request, the autofill response, inflated content, a tap filling the form";

  static final CountDownLatch DONE = new CountDownLatch(1);
  static final Handler MAIN = new Handler(Looper.getMainLooper());

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        AutofillChecks.DONE.await(150, TimeUnit.SECONDS);   // after the autofill check's activity
        ok = classes(b) && all(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "inline", e);
        b.append(" error=").append(e);
        ok = false;
      }
      final boolean pass = ok;
      MAIN.post(() -> { t.check(TITLE, pass, b.toString()); DONE.countDown(); });
    }).start();
  }

  @SuppressWarnings("unchecked")
  static <T> T parcel(android.os.Parcelable p, android.os.Parcelable.Creator<T> c) {
    Parcel parcel = Parcel.obtain();
    p.writeToParcel(parcel, 0);
    parcel.setDataPosition(0);
    T t = c.createFromParcel(parcel);
    parcel.recycle();
    return t;
  }

  /** the data classes: parcels and checks, as AOSP's */
  static boolean classes(StringBuilder b) {
    CompletionInfo ci = parcel(new CompletionInfo(7, 2, "text", "label"), CompletionInfo.CREATOR);
    CorrectionInfo co = parcel(new CorrectionInfo(3, "teh", "the"), CorrectionInfo.CREATOR);
    ExtractedText et = new ExtractedText();
    et.text = "hello";
    et.selectionStart = 1;
    et.selectionEnd = 3;
    et.flags = ExtractedText.FLAG_SINGLE_LINE;
    ExtractedText et2 = parcel(et, ExtractedText.CREATOR);
    ExtractedTextRequest er = new ExtractedTextRequest();
    er.token = 5;
    er.hintMaxChars = 100;
    ExtractedTextRequest er2 = parcel(er, ExtractedTextRequest.CREATOR);
    RemoveSpaceGesture g = new RemoveSpaceGesture.Builder().setPoints(new android.graphics.PointF(1, 2), new android.graphics.PointF(30, 2))
        .setFallbackText("x").build();
    RemoveSpaceGesture g2 = parcel(g, RemoveSpaceGesture.CREATOR);
    InlinePresentationSpec spec = new InlinePresentationSpec.Builder(new Size(100, 40), new Size(800, 160)).build();
    InlineSuggestionsRequest r = new InlineSuggestionsRequest.Builder(Collections.singletonList(spec)).setMaxSuggestionCount(2).build();
    InlineSuggestionsRequest r2 = parcel(r, InlineSuggestionsRequest.CREATOR);
    boolean ok = ci.getId() == 7 && ci.getPosition() == 2 && "text".contentEquals(ci.getText()) && "label".contentEquals(ci.getLabel())
        && co.getOffset() == 3 && "the".contentEquals(co.getNewText()) && "hello".contentEquals(et2.text) && et2.selectionEnd == 3
        && et2.flags == ExtractedText.FLAG_SINGLE_LINE && er2.token == 5 && er2.hintMaxChars == 100
        && g2.equals(g) && g2.getEndPoint().x == 30 && "x".equals(g2.getFallbackText())
        && r2.equals(r) && r2.getMaxSuggestionCount() == 2 && r2.getInlinePresentationSpecs().size() == 1 && r.toString().contains("InlineSuggestionsRequest");
    b.append(ok ? " classes" : " classes?" + ci.getText() + co.getNewText() + et2.text + er2.token + g2.equals(g) + r2.equals(r));
    // the object methods the SDK declares (equality, strings)
    android.graphics.Paint.FontMetrics fm1 = new android.graphics.Paint.FontMetrics(), fm2 = new android.graphics.Paint.FontMetrics();
    fm1.ascent = fm2.ascent = -10;
    android.util.SparseLongArray sla = new android.util.SparseLongArray();
    sla.put(2, 7L);
    sla.put(1, 5L);
    boolean objects = new android.graphics.PointF(1, 2).equals(new android.graphics.PointF(1, 2)) && "PointF(1.0, 2.0)".equals(new android.graphics.PointF(1, 2).toString())
        && "ForegroundColorSpan{color=#FFFF0000}".equals(new android.text.style.ForegroundColorSpan(0xffff0000).toString())
        && "URLSpan{URL='https://a.b'}".equals(new android.text.style.URLSpan("https://a.b").toString())
        && fm1.equals(fm2) && fm1.hashCode() == fm2.hashCode() && "{1=5, 2=7}".equals(sla.toString())
        && new android.graphics.PorterDuffColorFilter(0xff00ff00, android.graphics.PorterDuff.Mode.SRC_IN).equals(new android.graphics.PorterDuffColorFilter(0xff00ff00, android.graphics.PorterDuff.Mode.SRC_IN))
        && new android.graphics.ColorMatrix().equals(new android.graphics.ColorMatrix())
        && "StructTimespec[tv_sec=1,tv_nsec=2]".equals(new android.system.StructTimespec(1, 2).toString());
    b.append(objects ? " objects" : " objects?" + new android.graphics.PointF(1, 2) + new android.text.style.ForegroundColorSpan(0xffff0000) + sla);
    return ok && objects;
  }

  static boolean all(final MainActivity t, StringBuilder b) throws Exception {
    final AutofillManager afm = t.getSystemService(AutofillManager.class);
    final InputMethodManager imm = t.getSystemService(InputMethodManager.class);
    // the autofill service, through Settings' request
    AutofillChecks.onMain(() -> t.startActivity(new Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE, Uri.parse("package:" + t.getPackageName()))));
    boolean set = AccessibilityServiceChecks.click("OK");
    Thread.sleep(200);
    // the app's keyboard, picked
    synchronized (TestIme.log) { TestIme.log.clear(); }
    AutofillChecks.onMain(imm::showInputMethodPicker);
    boolean picked = ImeChecks.tap("Test English - jnitest keyboard") && TestIme.await("bindInput", 5000);
    if (!set || !picked || !afm.isEnabled()) { b.append(" set=").append(set).append(" picked=").append(picked); cleanup(t, afm, null); return false; }

    // the login form: tapping the username starts input and the fill session
    AutofillActivity.instance = null;
    TestIme.inlineView = null;
    AutofillChecks.onMain(() -> t.startActivity(new Intent(t, AutofillActivity.class)));
    for (int i = 0; i < 50 && (AutofillActivity.instance == null || !AutofillActivity.instance.hasWindowFocus()); i++) Thread.sleep(100);
    final AutofillActivity a = AutofillActivity.instance;
    if (a == null) { b.append(" activity=false"); cleanup(t, afm, null); return false; }
    ImeChecks.tapView(a.username);
    boolean requested = TestIme.await("inlineRequest", 5000) && TestIme.inlineExtras != null
        && TestIme.inlineExtras.getStringArrayList("androidx.autofill.inline.ui.version:key") != null;
    boolean response = TestIme.await("inline 1", 5000);
    InlineSuggestion s = TestIme.lastInline != null && !TestIme.lastInline.getInlineSuggestions().isEmpty() ? TestIme.lastInline.getInlineSuggestions().get(0) : null;
    InlineSuggestionInfo info = s == null ? null : s.getInfo();
    boolean suggestion = info != null && InlineSuggestionInfo.SOURCE_AUTOFILL.equals(info.getSource())
        && InlineSuggestionInfo.TYPE_SUGGESTION.equals(info.getType()) && !info.isPinned() && info.getInlinePresentationSpec().getMaxSize().getWidth() == 800;
    boolean inflated = TestIme.await("inflated", 5000);
    Thread.sleep(400);
    // the content shows in the keyboard's window: a tap fills the form and tells the keyboard
    boolean shown = TestIme.inlineView != null && TestIme.inlineView.isAttachedToWindow() && TestIme.inlineView.getSurfaceControl() != null;
    if (shown) ImeChecks.tapView(TestIme.inlineView);
    for (int i = 0; i < 30 && !"pw1".equals(AutofillChecks.text(a.password)); i++) Thread.sleep(100);
    boolean filled = "user1".equals(AutofillChecks.text(a.username)) && "pw1".equals(AutofillChecks.text(a.password));
    boolean clicked = TestIme.await("inline click", 2000);
    boolean bad = false;
    if (s != null) {
      try { s.inflate(t, new Size(10, 10), t.getMainExecutor(), v -> { }); } catch (IllegalArgumentException e) { bad = true; }
    }
    b.append(requested && response && suggestion ? " request" : " request?" + requested + response + suggestion);
    b.append(inflated && shown ? " inflated" : " inflated?" + inflated + shown);
    b.append(filled && clicked ? " filled" : " filled?" + filled + clicked + "/" + AutofillChecks.text(a.username));
    b.append(bad ? " sizes" : " sizes?");
    if (!(requested && response && suggestion && inflated && shown && filled && clicked && bad)) b.append(" ime=").append(TestIme.log).append(" svc=").append(TestAutofillService.log);
    cleanup(t, afm, a);
    return requested && response && suggestion && inflated && shown && filled && clicked && bad;
  }

  static void cleanup(MainActivity t, AutofillManager afm, AutofillActivity a) throws Exception {
    AutofillChecks.onMain(afm::cancel);
    if (a != null) AutofillChecks.onMain(a::finish);
    Thread.sleep(200);
    final InputMethodManager imm = t.getSystemService(InputMethodManager.class);
    if (TestIme.instance != null) AutofillChecks.onMain(() -> TestIme.instance.switchInputMethod(imm.getInputMethodList().get(0).getId()));
    TestIme.await("destroy", 3000);
    AutofillChecks.onMain(afm::disableAutofillServices);
    Thread.sleep(200);
  }
}

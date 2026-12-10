package com.a2w.jnitest;

import android.content.res.AssetManager;
import android.content.res.FontScaleConverter;
import android.content.res.ObbInfo;
import android.content.res.ObbScanner;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableContainer;
import android.graphics.text.LineBreakConfig;
import android.os.LocaleList;
import android.os.Parcel;
import android.text.Editable;
import android.text.Selection;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.format.DateUtils;
import android.text.method.DigitsKeyListener;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.MultiTapKeyListener;
import android.text.method.PasswordTransformationMethod;
import android.text.method.QwertyKeyListener;
import android.text.method.TextKeyListener;
import android.text.style.DrawableMarginSpan;
import android.text.style.IconMarginSpan;
import android.text.style.LineBackgroundSpan;
import android.text.style.LineBreakConfigSpan;
import android.text.style.LineHeightSpan;
import android.text.style.LocaleSpan;
import android.text.style.SuggestionSpan;
import android.text.style.TextAppearanceSpan;
import android.util.AttributeSet;
import android.util.Xml;
import android.view.KeyEvent;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.AnticipateInterpolator;
import android.view.animation.CycleInterpolator;
import android.view.animation.RotateAnimation;
import android.view.animation.ScaleAnimation;
import android.view.animation.Transformation;
import android.view.animation.TranslateAnimation;
import android.widget.EditText;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Locale;
import org.xmlpull.v1.XmlPullParser;

/** Text styles (spans), key listeners and transformation methods, XML animations, container states, and resource odds. */
final class TextOddsChecks {
  private TextOddsChecks() {}

  static final String TITLE = "text and resources odds: spans (TextAppearanceSpan, LineBreakConfigSpan, line height and background, suggestions), key listeners, XML animations, DrawableContainerState, assets and OBB";

  static void run(final MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok = true;
    try { ok &= spans(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "text odds", e); b.append(" spans=").append(e); ok = false; }
    try { ok &= keys(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "text odds", e); b.append(" keys=").append(e); ok = false; }
    try { ok &= anims(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "text odds", e); b.append(" anims=").append(e); ok = false; }
    try { ok &= res(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "text odds", e); b.append(" res=").append(e); ok = false; }
    t.check(TITLE, ok, b.toString());
  }

  static boolean spans(MainActivity t, StringBuilder b) throws Exception {
    TextAppearanceSpan large = new TextAppearanceSpan(t, android.R.style.TextAppearance_Large);
    TextPaint tp = new TextPaint();
    large.updateDrawState(tp);
    boolean appearance = large.getTextSize() > 0 && tp.getTextSize() == large.getTextSize() && large.getTextColor() != null
        && large.getTextFontWeight() == -1 && large.getTextLocales() == null && large.getFontFeatureSettings() == null
        && !large.isElegantTextHeight() && large.getShadowRadius() == 0f && large.getLetterSpacing() == 0f;
    TextAppearanceSpan serif = new TextAppearanceSpan("serif", Typeface.BOLD, 30, null, null);
    Parcel p = Parcel.obtain();
    serif.writeToParcel(p, 0);
    p.setDataPosition(0);
    TextAppearanceSpan back = new TextAppearanceSpan(p);
    p.recycle();
    appearance &= "serif".equals(back.getFamily()) && back.getTextStyle() == Typeface.BOLD && back.getTextSize() == 30 && back.getTypeface() == null;

    LineBreakConfigSpan noBreak = LineBreakConfigSpan.createNoBreakSpan();
    boolean lineBreak = noBreak.getLineBreakConfig().getLineBreakStyle() == LineBreakConfig.LINE_BREAK_STYLE_NO_BREAK
        && noBreak.equals(LineBreakConfigSpan.createNoBreakSpan()) && noBreak.hashCode() == LineBreakConfigSpan.createNoBreakSpan().hashCode()
        && LineBreakConfigSpan.createNoHyphenationSpan().getLineBreakConfig().getHyphenation() == LineBreakConfig.HYPHENATION_DISABLED;

    LineBackgroundSpan.Standard bg = new LineBackgroundSpan.Standard(Color.RED);
    Bitmap bmp = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(bmp);
    bg.drawBackground(c, new Paint(), 0, 10, 0, 8, 10, "x", 0, 1, 0);
    p = Parcel.obtain();
    bg.writeToParcel(p, 0);
    p.setDataPosition(0);
    LineBackgroundSpan.Standard bg2 = new LineBackgroundSpan.Standard(p);
    p.recycle();
    boolean background = bmp.getPixel(5, 5) == Color.RED && bg2.getColor() == Color.RED;

    LineHeightSpan.Standard lh = new LineHeightSpan.Standard(40);
    Paint.FontMetricsInt fm = new Paint.FontMetricsInt();
    fm.ascent = -10;
    fm.descent = 5;
    lh.chooseHeight("x", 0, 1, 0, 0, fm);
    boolean height = lh.getHeight() == 40 && fm.descent - fm.ascent == 40 && fm.descent == 13;

    SuggestionSpan sug = new SuggestionSpan(t, Locale.US, new String[] {"one", "two"}, SuggestionSpan.FLAG_MISSPELLED, null);
    p = Parcel.obtain();
    sug.writeToParcel(p, 0);
    p.setDataPosition(0);
    SuggestionSpan sug2 = SuggestionSpan.CREATOR.createFromParcel(p);
    p.recycle();
    boolean suggestion = "en_US".equals(sug.getLocale()) && sug2.getSuggestions().length == 2 && sug2.getFlags() == SuggestionSpan.FLAG_MISSPELLED;

    Drawable d = new ColorDrawable(Color.BLUE);
    DrawableMarginSpan dms = new DrawableMarginSpan(d, 5);
    IconMarginSpan ims = new IconMarginSpan(bmp, 3);
    LocaleSpan ls = new LocaleSpan(LocaleList.forLanguageTags("fr-FR,de"));
    boolean margins = dms.getDrawable() == d && dms.getPadding() == 5 && ims.getBitmap() == bmp && ims.getPadding() == 3
        && ls.getLocales().size() == 2 && Locale.FRANCE.equals(ls.getLocale());
    boolean ok = appearance && lineBreak && background && height && suggestion && margins;
    b.append(ok ? " spans" : " spans?" + appearance + lineBreak + background + height + suggestion + margins
        + " " + large.getTextSize() + "/" + fm.ascent + "," + fm.descent + "/" + Integer.toHexString(bmp.getPixel(5, 5)));
    return ok;
  }

  static boolean keys(MainActivity t, StringBuilder b) throws Exception {
    EditText view = new EditText(t);
    Editable e = new SpannableStringBuilder("");
    Selection.setSelection(e, 0);
    QwertyKeyListener q = QwertyKeyListener.getInstance(false, TextKeyListener.Capitalize.SENTENCES);
    q.onKeyDown(view, e, KeyEvent.KEYCODE_H, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_H));
    q.onKeyUp(view, e, KeyEvent.KEYCODE_H, new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_H));
    q.onKeyDown(view, e, KeyEvent.KEYCODE_I, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_I));
    q.onKeyUp(view, e, KeyEvent.KEYCODE_I, new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_I));
    String typed = e.toString();
    q.onKeyDown(view, e, KeyEvent.KEYCODE_DEL, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
    boolean qwerty = "Hi".equals(typed) && "H".equals(e.toString())
        && (q.getInputType() & android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) != 0;

    Editable m = new SpannableStringBuilder("");
    Selection.setSelection(m, 0);
    MultiTapKeyListener mt = MultiTapKeyListener.getInstance(false, TextKeyListener.Capitalize.NONE);
    mt.onKeyDown(view, m, KeyEvent.KEYCODE_2, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_2));
    String once = m.toString();
    mt.onKeyDown(view, m, KeyEvent.KEYCODE_2, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_2));
    boolean multitap = "a".equals(once) && "b".equals(m.toString());

    CharSequence digits = DigitsKeyListener.getInstance("0123").filter("a1b2", 0, 4, new SpannableStringBuilder(""), 0, 0);
    CharSequence pw = PasswordTransformationMethod.getInstance().getTransformation("secret", view);
    StringBuilder pws = new StringBuilder();
    for (int i = 0; i < pw.length(); i++) pws.append(pw.charAt(i));
    CharSequence hr = HideReturnsTransformationMethod.getInstance().getTransformation("a\rb", view);
    StringBuilder hrs = new StringBuilder();
    for (int i = 0; i < hr.length(); i++) hrs.append(hr.charAt(i));
    boolean others = digits != null && "12".equals(digits.toString()) && "••••••".equals(pws.toString())
        && "a﻿b".equals(hrs.toString());
    Editable c = new SpannableStringBuilder("clear me");
    TextKeyListener.clear(c);
    others &= c.length() == 0;
    String sameDay = DateUtils.formatSameDayTime(System.currentTimeMillis(), System.currentTimeMillis(), java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).toString();
    others &= sameDay.contains(":") && DateUtils.sameYearTable == null;
    boolean ok = qwerty && multitap && others;
    b.append(ok ? " keys" : " keys?" + qwerty + multitap + others + " " + typed + "/" + e + "/" + once + "," + m + "/" + digits + "/" + pws + "/" + sameDay);
    return ok;
  }

  private static AttributeSet at(XmlResourceParser p, String tag) throws Exception {
    for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
      if (ev == XmlPullParser.START_TAG && tag.equals(p.getName())) return Xml.asAttributeSet(p);
    }
    throw new IllegalStateException("no " + tag);
  }

  static boolean anims(MainActivity t, StringBuilder b) throws Exception {
    Resources r = t.getResources();
    AnimationSet set = new AnimationSet(t, at(r.getAnimation(R.anim.a2w_set), "set"));
    AlphaAnimation alpha = new AlphaAnimation(t, at(r.getAnimation(R.anim.a2w_set), "alpha"));
    ScaleAnimation scale = new ScaleAnimation(t, at(r.getAnimation(R.anim.a2w_set), "scale"));
    RotateAnimation rotate = new RotateAnimation(t, at(r.getAnimation(R.anim.a2w_set), "rotate"));
    TranslateAnimation translate = new TranslateAnimation(t, at(r.getAnimation(R.anim.a2w_set), "translate"));
    boolean attrs = set.getDuration() == 300 && set.getFillAfter() && alpha.getStartOffset() == 20 && alpha.getRepeatCount() == 2
        && alpha.getRepeatMode() == Animation.REVERSE;
    Transformation tr = new Transformation();
    alpha.initialize(10, 10, 100, 100);
    alpha.setStartOffset(0);
    alpha.setRepeatCount(0);
    alpha.setInterpolator(new android.view.animation.LinearInterpolator());
    alpha.setStartTime(0);
    alpha.setDuration(100);
    alpha.getTransformation(50, tr);
    boolean alphaOk = Math.abs(tr.getAlpha() - 0.5f) < 0.01f && tr.toShortString().startsWith("{alpha=");
    scale.initialize(100, 40, 200, 400);
    scale.setStartTime(0);
    scale.setDuration(100);
    Transformation st = new Transformation();
    scale.getTransformation(100, st);
    float[] v = new float[9];
    st.getMatrix().getValues(v);
    // scale x 2 about pivot (50% of 100, 25% of the parent's 400): x' = 2x - 50
    boolean scaleOk = Math.abs(v[0] - 2f) < 0.01f && Math.abs(v[2] + 50f) < 0.5f;
    translate.initialize(100, 40, 200, 400);
    translate.setStartTime(0);
    translate.setDuration(100);
    Transformation tt = new Transformation();
    translate.getTransformation(0, tt);
    tt.getMatrix().getValues(v);
    boolean translateOk = Math.abs(v[5] + 200f) < 0.5f;   // -50% of the parent's 400
    rotate.initialize(10, 10, 10, 10);
    rotate.setStartTime(0);
    rotate.setDuration(100);
    Transformation rt = new Transformation();
    rotate.getTransformation(100, rt);
    rt.getMatrix().getValues(v);
    boolean rotateOk = Math.abs(v[0]) < 0.01f && Math.abs(v[1] + 1f) < 0.01f;
    CycleInterpolator cycle = new CycleInterpolator(t, at(r.getAnimation(R.anim.a2w_cycle), "cycleInterpolator"));
    AnticipateInterpolator anticipate = new AnticipateInterpolator(t, at(r.getAnimation(R.anim.a2w_anticipate), "anticipateInterpolator"));
    boolean interp = Math.abs(cycle.getInterpolation(1f / 12f) - 1f) < 0.01f && Math.abs(anticipate.getInterpolation(0.5f) - 0.5f * 0.5f * (5 * 0.5f - 4)) < 0.001f;
    Animation backdrop = new AlphaAnimation(0, 1);
    backdrop.setShowBackdrop(true);
    backdrop.setBackdropColor(Color.GREEN);
    boolean bd = backdrop.getShowBackdrop() && backdrop.getBackdropColor() == Color.GREEN;

    DrawableContainer dc = new DrawableContainer();
    DrawableContainer.DrawableContainerState state = (DrawableContainer.DrawableContainerState) dc.getConstantState();
    int i0 = state.addChild(new ColorDrawable(Color.RED));
    int i1 = state.addChild(new ColorDrawable(Color.BLUE));
    state.setConstantSize(true);
    state.setEnterFadeDuration(100);
    dc.selectDrawable(1);
    Drawable copy = state.newDrawable();
    boolean container = i0 == 0 && i1 == 1 && state.getChildCount() == 2 && state.getChildren().length == 2 && dc.getCurrent() == state.getChild(1)
        && state.isConstantSize() && state.getEnterFadeDuration() == 100 && state.canConstantState() && copy instanceof DrawableContainer
        && ((DrawableContainer.DrawableContainerState) copy.getConstantState()).getChildCount() == 2;
    boolean ok = attrs && alphaOk && scaleOk && translateOk && rotateOk && interp && bd && container;
    b.append(ok ? " anims" : " anims?" + attrs + alphaOk + scaleOk + translateOk + rotateOk + interp + bd + container
        + " " + set.getDuration() + "/" + alpha.getStartOffset() + "/" + tr.getAlpha() + "/" + java.util.Arrays.toString(v));
    return ok;
  }

  static boolean res(MainActivity t, StringBuilder b) throws Exception {
    AssetManager am = t.getAssets();
    InputStream in = am.open("certs/ca.pem");
    boolean asset = in instanceof AssetManager.AssetInputStream && in.markSupported();
    int first = in.read();
    in.mark(100);
    int second = in.read();
    in.reset();
    asset &= in.read() == second && in.available() > 0 && in.skip(5) == 5;
    in.close();
    XmlResourceParser mp = am.openXmlResourceParser("AndroidManifest.xml");
    String pkg = null;
    for (int ev = mp.getEventType(); ev != XmlPullParser.END_DOCUMENT && pkg == null; ev = mp.next()) {
      if (ev == XmlPullParser.START_TAG && "manifest".equals(mp.getName())) pkg = mp.getAttributeValue(null, "package");
    }
    mp.close();
    boolean manifest = t.getPackageName().equals(pkg);
    boolean source = Resources.getAttributeSetSourceResId(t.getResources().getXml(R.xml.wallpaper)) == R.xml.wallpaper;
    Exception cause = new Exception("cause");
    boolean nf = new Resources.NotFoundException("x", cause).getCause() == cause;
    FontScaleConverter fsc = FontScaleConverter.forScale(2f);
    boolean font = fsc != null && fsc.convertSpToDp(8) > 8 && fsc.convertSpToDp(100) < 200 && FontScaleConverter.isNonLinearFontScalingActive(2f)
        && !FontScaleConverter.isNonLinearFontScalingActive(1f);
    // an OBB: data, then the footer (version 1: package version, flags, salt, the package name), its size and signature
    byte[] name = "com.a2w.obb".getBytes("UTF-8");
    ByteBuffer footer = ByteBuffer.allocate(24 + name.length + 8).order(ByteOrder.LITTLE_ENDIAN);
    footer.putInt(1).putInt(7).putInt(ObbInfo.OBB_OVERLAY).putLong(0x1122334455667788L).putInt(name.length).put(name);
    footer.putInt(24 + name.length).putInt(0x01059983);
    File obb = new File(t.getCacheDir(), "main.7.com.a2w.obb.obb");
    try (FileOutputStream o = new FileOutputStream(obb)) {
      o.write(new byte[64]);
      o.write(footer.array());
    }
    ObbInfo info = ObbScanner.getObbInfo(obb.getPath());
    boolean obbOk = "com.a2w.obb".equals(info.packageName) && info.version == 7 && info.flags == ObbInfo.OBB_OVERLAY && info.toString().contains("com.a2w.obb");
    boolean bad = false;
    try { ObbScanner.getObbInfo(new File(t.getCacheDir(), "passed.txt").getPath()); } catch (java.io.IOException e) { bad = true; } catch (IllegalArgumentException e) { bad = true; }
    boolean ok = asset && manifest && source && nf && font && obbOk && bad;
    b.append(ok ? " res" : " res?" + asset + manifest + source + nf + font + obbOk + bad + " " + pkg + "/" + first);
    return ok;
  }
}

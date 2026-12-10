package android.text.style;

import android.text.TextPaint;
import android.view.View;

/** Text that reacts to a tap (with LinkMovementMethod): drawn underlined in the link colour. */
public abstract class ClickableSpan extends CharacterStyle implements UpdateAppearance {
  private static int sIdCounter = 0;
  private final int mId = sIdCounter++;
  public abstract void onClick(View widget);
  /** (hidden in AOSP) the span's id: accessibility copies of the span find it by this */
  public int getId() { return mId; }
  @Override public void updateDrawState(TextPaint ds) {
    ds.setColor(ds.linkColor != 0 ? ds.linkColor : 0xff33b5e5);
    ds.setUnderlineText(true);
  }
  @Override public String toString() { return "ClickableSpan{}"; }
}

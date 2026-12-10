package android.view.accessibility;

import android.graphics.Color;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.Locale;

/** Caption settings: the platform's defaults (captions off, the white-on-black preset, normal size), which never change. */
public class CaptioningManager {
  private static final float DEFAULT_FONT_SCALE = 1;
  private final ArrayList<CaptioningChangeListener> mListeners = new ArrayList<>();
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CaptioningManager(a2w.Hidden hidden) { }
  public final boolean isEnabled() { return false; }
  public final Locale getLocale() { return null; }
  public final float getFontScale() { return DEFAULT_FONT_SCALE; }
  public CaptionStyle getUserStyle() { return CaptionStyle.DEFAULT; }
  public final boolean isSystemAudioCaptioningEnabled() { return false; }
  public final boolean isSystemAudioCaptioningUiEnabled() { return false; }
  public boolean isCallCaptioningEnabled() { return false; }
  public void addCaptioningChangeListener(CaptioningChangeListener listener) {
    if (!mListeners.contains(listener)) mListeners.add(listener);
  }
  public void removeCaptioningChangeListener(CaptioningChangeListener listener) { mListeners.remove(listener); }

  public static final class CaptionStyle {
    public static final int EDGE_TYPE_DEPRESSED = 4;
    public static final int EDGE_TYPE_DROP_SHADOW = 2;
    public static final int EDGE_TYPE_NONE = 0;
    public static final int EDGE_TYPE_OUTLINE = 1;
    public static final int EDGE_TYPE_RAISED = 3;
    public static final int EDGE_TYPE_UNSPECIFIED = -1;
    private static final int COLOR_NONE_OPAQUE = 0x000000FF, COLOR_UNSPECIFIED = 0x00FFFFFF;
    /** the presets of the caption settings; DEFAULT is white on black */
    static final CaptionStyle WHITE_ON_BLACK = new CaptionStyle(Color.WHITE, Color.BLACK, EDGE_TYPE_NONE, Color.BLACK, COLOR_NONE_OPAQUE, null);
    static final CaptionStyle DEFAULT = WHITE_ON_BLACK;
    public final int foregroundColor, backgroundColor, edgeType, edgeColor, windowColor;
    private final boolean mHasForegroundColor, mHasBackgroundColor, mHasEdgeType, mHasEdgeColor, mHasWindowColor;
    private final String mRawTypeface;
    private Typeface mParsedTypeface;
    private CaptionStyle(int foregroundColor, int backgroundColor, int edgeType, int edgeColor, int windowColor, String rawTypeface) {
      mHasForegroundColor = hasColor(foregroundColor);
      mHasBackgroundColor = hasColor(backgroundColor);
      mHasEdgeType = edgeType != EDGE_TYPE_UNSPECIFIED;
      mHasEdgeColor = hasColor(edgeColor);
      mHasWindowColor = hasColor(windowColor);
      this.foregroundColor = mHasForegroundColor ? foregroundColor : Color.WHITE;
      this.backgroundColor = mHasBackgroundColor ? backgroundColor : Color.BLACK;
      this.edgeType = mHasEdgeType ? edgeType : EDGE_TYPE_NONE;
      this.edgeColor = mHasEdgeColor ? edgeColor : Color.BLACK;
      this.windowColor = mHasWindowColor ? windowColor : COLOR_NONE_OPAQUE;
      mRawTypeface = rawTypeface;
    }
    /** (AOSP's packing of colors in the settings) */
    static boolean hasColor(int packedColor) { return (packedColor >>> 24) != 0 || (packedColor & 0xFFFF00) == 0; }
    public boolean hasBackgroundColor() { return mHasBackgroundColor; }
    public boolean hasForegroundColor() { return mHasForegroundColor; }
    public boolean hasEdgeType() { return mHasEdgeType; }
    public boolean hasEdgeColor() { return mHasEdgeColor; }
    public boolean hasWindowColor() { return mHasWindowColor; }
    public Typeface getTypeface() {
      if (mParsedTypeface == null && mRawTypeface != null && !mRawTypeface.isEmpty()) mParsedTypeface = Typeface.create(mRawTypeface, Typeface.NORMAL);
      return mParsedTypeface;
    }
  }

  public static abstract class CaptioningChangeListener {
    public CaptioningChangeListener() { }
    public void onEnabledChanged(boolean enabled) { }
    public void onFontScaleChanged(float fontScale) { }
    public void onLocaleChanged(Locale locale) { }
    public void onSystemAudioCaptioningChanged(boolean enabled) { }
    public void onSystemAudioCaptioningUiChanged(boolean enabled) { }
    public void onUserStyleChanged(CaptionStyle userStyle) { }
  }
}

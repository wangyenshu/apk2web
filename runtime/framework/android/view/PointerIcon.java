package android.view;

import android.content.Context;

/** A mouse pointer shape (the page keeps its own cursor). */
public final class PointerIcon implements android.os.Parcelable {
  public static final int TYPE_DEFAULT = 1000;
  public static final int TYPE_NULL = 0, TYPE_ARROW = 1000, TYPE_CONTEXT_MENU = 1001, TYPE_HAND = 1002, TYPE_HELP = 1003, TYPE_WAIT = 1004,
      TYPE_CELL = 1006, TYPE_CROSSHAIR = 1007, TYPE_TEXT = 1008, TYPE_VERTICAL_TEXT = 1009, TYPE_ALIAS = 1010, TYPE_COPY = 1011,
      TYPE_NO_DROP = 1012, TYPE_ALL_SCROLL = 1013, TYPE_HORIZONTAL_DOUBLE_ARROW = 1014, TYPE_VERTICAL_DOUBLE_ARROW = 1015,
      TYPE_TOP_RIGHT_DIAGONAL_DOUBLE_ARROW = 1016, TYPE_TOP_LEFT_DIAGONAL_DOUBLE_ARROW = 1017, TYPE_ZOOM_IN = 1018, TYPE_ZOOM_OUT = 1019,
      TYPE_GRAB = 1020, TYPE_GRABBING = 1021, TYPE_HANDWRITING = 1022;
  /** (hidden) a custom icon's type */
  public static final int TYPE_CUSTOM = -1;
  private final int mType;
  private android.graphics.Bitmap mBitmap;
  private float mHotSpotX, mHotSpotY;
  private int mResourceId;
  private PointerIcon(int type) { mType = type; }
  public static PointerIcon getSystemIcon(Context context, int type) {
    if (context == null) throw new IllegalArgumentException("context must not be null");
    return new PointerIcon(type);
  }
  /** a custom icon: the bitmap and its hot spot (which must lie within it) */
  public static PointerIcon create(android.graphics.Bitmap bitmap, float hotSpotX, float hotSpotY) {
    if (bitmap == null) throw new IllegalArgumentException("bitmap must not be null");
    if (hotSpotX < 0 || hotSpotX >= bitmap.getWidth()) throw new IllegalArgumentException("x hotspot lies outside of the bitmap area");
    if (hotSpotY < 0 || hotSpotY >= bitmap.getHeight()) throw new IllegalArgumentException("y hotspot lies outside of the bitmap area");
    PointerIcon icon = new PointerIcon(TYPE_CUSTOM);
    icon.mBitmap = bitmap;
    icon.mHotSpotX = hotSpotX;
    icon.mHotSpotY = hotSpotY;
    return icon;
  }
  /** a custom icon from a pointer-icon resource (kept by its id: the page does not draw custom cursors) */
  public static PointerIcon load(android.content.res.Resources resources, int resourceId) {
    if (resources == null) throw new IllegalArgumentException("resources must not be null");
    PointerIcon icon = new PointerIcon(TYPE_CUSTOM);
    icon.mResourceId = resourceId;
    return icon;
  }
  @Override public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof PointerIcon)) return false;
    PointerIcon o = (PointerIcon) other;
    return mType == o.mType && mResourceId == o.mResourceId && mBitmap == o.mBitmap && mHotSpotX == o.mHotSpotX && mHotSpotY == o.mHotSpotY;
  }
  @Override public int hashCode() { return java.util.Objects.hash(mType, mResourceId, mHotSpotX, mHotSpotY); }
  @Override public String toString() {
    return "PointerIcon{type=" + typeToString(mType) + ", hotspotX=" + mHotSpotX + ", hotspotY=" + mHotSpotY + ", systemIconResourceId=0}";
  }
  /** (hidden) the type's name */
  public static String typeToString(int type) {
    switch (type) {
      case TYPE_CUSTOM: return "CUSTOM";
      case TYPE_NULL: return "NULL";
      case TYPE_ARROW: return "ARROW";
      case TYPE_CONTEXT_MENU: return "CONTEXT_MENU";
      case TYPE_HAND: return "HAND";
      case TYPE_HELP: return "HELP";
      case TYPE_WAIT: return "WAIT";
      case TYPE_CELL: return "CELL";
      case TYPE_CROSSHAIR: return "CROSSHAIR";
      case TYPE_TEXT: return "TEXT";
      case TYPE_VERTICAL_TEXT: return "VERTICAL_TEXT";
      case TYPE_ALIAS: return "ALIAS";
      case TYPE_COPY: return "COPY";
      case TYPE_NO_DROP: return "NO_DROP";
      case TYPE_ALL_SCROLL: return "ALL_SCROLL";
      case TYPE_HORIZONTAL_DOUBLE_ARROW: return "HORIZONTAL_DOUBLE_ARROW";
      case TYPE_VERTICAL_DOUBLE_ARROW: return "VERTICAL_DOUBLE_ARROW";
      case TYPE_TOP_RIGHT_DIAGONAL_DOUBLE_ARROW: return "TOP_RIGHT_DIAGONAL_DOUBLE_ARROW";
      case TYPE_TOP_LEFT_DIAGONAL_DOUBLE_ARROW: return "TOP_LEFT_DIAGONAL_DOUBLE_ARROW";
      case TYPE_ZOOM_IN: return "ZOOM_IN";
      case TYPE_ZOOM_OUT: return "ZOOM_OUT";
      case TYPE_GRAB: return "GRAB";
      case TYPE_GRABBING: return "GRABBING";
      case TYPE_HANDWRITING: return "HANDWRITING";
      default: return Integer.toString(type);
    }
  }
  public int getType() { return mType; }
  public int describeContents() { return 0; }
  public void writeToParcel(android.os.Parcel p, int f) { p.writeInt(mType); }
  public static final Creator<PointerIcon> CREATOR = new Creator<PointerIcon>() {
    public PointerIcon createFromParcel(android.os.Parcel p) { return new PointerIcon(p.readInt()); }
    public PointerIcon[] newArray(int n) { return new PointerIcon[n]; }
  };
}

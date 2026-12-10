package android.graphics;
public class PorterDuffColorFilter extends ColorFilter {
  public PorterDuffColorFilter(int color, PorterDuff.Mode mode) { pdColor = color; pdMode = mode; }
  @Override public boolean equals(Object object) {
    if (this == object) return true;
    if (object == null || getClass() != object.getClass()) return false;
    PorterDuffColorFilter other = (PorterDuffColorFilter) object;
    return pdColor == other.pdColor && pdMode == other.pdMode;
  }
  @Override public int hashCode() { return 31 * pdMode.hashCode() + pdColor; }
}

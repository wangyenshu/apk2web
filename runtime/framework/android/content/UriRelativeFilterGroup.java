// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.content;

public final class UriRelativeFilterGroup {
  public static final int ACTION_ALLOW = 0;
  public static final int ACTION_BLOCK = 1;
  /** (state of the property action, not part of the API) */ public int a2w$action;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UriRelativeFilterGroup(a2w.Hidden hidden) { }
  private final java.util.LinkedHashSet<UriRelativeFilter> mUriRelativeFilters = new java.util.LinkedHashSet<>();
  @a2w.Derived public UriRelativeFilterGroup(int action) { this((a2w.Hidden) null); this.a2w$action = action; }
  public void addUriRelativeFilter(android.content.UriRelativeFilter uriRelativeFilter) { java.util.Objects.requireNonNull(uriRelativeFilter); mUriRelativeFilters.add(uriRelativeFilter); }
  public boolean equals(java.lang.Object o) { if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    UriRelativeFilterGroup that = (UriRelativeFilterGroup) o;
    return a2w$action == that.a2w$action && mUriRelativeFilters.equals(that.mUriRelativeFilters); }
  @a2w.Derived public int getAction() { return this.a2w$action; }
  public java.util.Collection<android.content.UriRelativeFilter> getUriRelativeFilters() { return java.util.Collections.unmodifiableSet(mUriRelativeFilters); }
  public int hashCode() { return 31 * a2w$action + mUriRelativeFilters.hashCode(); }
  public boolean matchData(android.net.Uri data) { if (mUriRelativeFilters.isEmpty()) return false; for (UriRelativeFilter f : mUriRelativeFilters) if (!f.matchData(data)) return false; return true; }
  public java.lang.String toString() { return "UriRelativeFilterGroup { allow = " + (a2w$action == ACTION_ALLOW) + ", uri_filters = " + mUriRelativeFilters + ", }"; }
}

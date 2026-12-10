// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.content;

public final class UriRelativeFilter {
  public static final int FRAGMENT = 2;
  public static final int PATH = 0;
  public static final int QUERY = 1;
  /** (state of the property filter, not part of the API) */ public java.lang.String a2w$filter;
  /** (state of the property patternType, not part of the API) */ public int a2w$patternType;
  /** (state of the property uriPart, not part of the API) */ public int a2w$uriPart;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UriRelativeFilter(a2w.Hidden hidden) { }
  private static final class PatternMatcher extends android.os.PatternMatcher {
    PatternMatcher(String pattern, int type) { super(pattern, type); }
    @Override public boolean match(String str) { return str != null && super.match(str); }
  }
  /** the query matches when the whole of it or any of its parameters does (AOSP's rule) */
  private static boolean matchQuery(PatternMatcher pe, String query) {
    if (query == null) return false;
    if (pe.match(query)) return true;
    for (String param : query.split("&")) if (pe.match(param)) return true;
    return false;
  }
  @a2w.Derived public UriRelativeFilter(int uriPart, int patternType, java.lang.String filter) { this((a2w.Hidden) null); this.a2w$uriPart = uriPart; this.a2w$patternType = patternType; this.a2w$filter = filter; }
  @a2w.Derived public boolean equals(java.lang.Object o) { if (this == o) return true; if (!(o instanceof android.content.UriRelativeFilter)) return false; android.content.UriRelativeFilter x = (android.content.UriRelativeFilter) o; return true && java.util.Objects.equals(a2w$filter, x.a2w$filter) && java.util.Objects.equals(a2w$patternType, x.a2w$patternType) && java.util.Objects.equals(a2w$uriPart, x.a2w$uriPart); }
  @a2w.Derived public java.lang.String getFilter() { return this.a2w$filter; }
  @a2w.Derived public int getPatternType() { return this.a2w$patternType; }
  @a2w.Derived public int getUriPart() { return this.a2w$uriPart; }
  @a2w.Derived public int hashCode() { return java.util.Arrays.deepHashCode(new Object[]{a2w$filter, a2w$patternType, a2w$uriPart}); }
  public boolean matchData(android.net.Uri data) { PatternMatcher pe = new PatternMatcher(a2w$filter, a2w$patternType);
    switch (a2w$uriPart) {
      case PATH: return pe.match(data.getPath());
      case QUERY: return matchQuery(pe, data.getQuery());
      case FRAGMENT: return pe.match(data.getFragment());
      default: return false;
    } }
  @a2w.Derived public java.lang.String toString() { return "UriRelativeFilter{" + "filter=" + java.lang.String.valueOf(a2w$filter) + ", patternType=" + java.lang.String.valueOf(a2w$patternType) + ", uriPart=" + java.lang.String.valueOf(a2w$uriPart) + "}"; }
}

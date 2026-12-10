// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.content;

public final class ContextParams {
  /** (state of the property attributionTag, not part of the API) */ public java.lang.String a2w$attributionTag;
  /** (state of the property nextAttributionSource, not part of the API) */ public android.content.AttributionSource a2w$nextAttributionSource;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ContextParams(a2w.Hidden hidden) { }
  /** whether the context\u2019s attribution source is registered */
  public boolean a2w$register;
  @a2w.Derived public java.lang.String getAttributionTag() { return this.a2w$attributionTag; }
  @a2w.Derived public android.content.AttributionSource getNextAttributionSource() { return this.a2w$nextAttributionSource; }
  public boolean shouldRegisterAttributionSource() { return a2w$register; }

    public static final class Builder {
    private java.lang.String a2w$attributionTag;
    private android.content.AttributionSource a2w$nextAttributionSource;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    private boolean a2w$register;
    @a2w.Derived public Builder() { this((a2w.Hidden) null); }
    @a2w.Derived public Builder(android.content.ContextParams params) { this((a2w.Hidden) null); this.a2w$attributionTag = params.a2w$attributionTag; this.a2w$nextAttributionSource = params.a2w$nextAttributionSource; this.a2w$register = params.a2w$register; }
    @a2w.Derived public android.content.ContextParams build() { android.content.ContextParams x = new android.content.ContextParams((a2w.Hidden) null); x.a2w$attributionTag = this.a2w$attributionTag; x.a2w$nextAttributionSource = this.a2w$nextAttributionSource; x.a2w$register = this.a2w$register; return x; }
    @a2w.Derived public android.content.ContextParams.Builder setAttributionTag(java.lang.String attributionTag) { this.a2w$attributionTag = attributionTag; return this; }
    @a2w.Derived public android.content.ContextParams.Builder setNextAttributionSource(android.content.AttributionSource next) { this.a2w$nextAttributionSource = next; return this; }
    public android.content.ContextParams.Builder setShouldRegisterAttributionSource(boolean shouldRegister) { this.a2w$register = shouldRegister; return this; }
  }
}

// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

public final class ApplicationMediaCapabilities implements android.os.Parcelable {
  @a2w.Derived public static final android.os.Parcelable.Creator<android.media.ApplicationMediaCapabilities> CREATOR = new android.os.Parcelable.Creator<android.media.ApplicationMediaCapabilities>() { public android.media.ApplicationMediaCapabilities createFromParcel(android.os.Parcel in) { android.media.ApplicationMediaCapabilities x = new android.media.ApplicationMediaCapabilities((a2w.Hidden) null); x.a2w$supportedHdrTypes = (java.util.List<java.lang.String>) in.readValue(null); x.a2w$supportedVideoMimeTypes = (java.util.List<java.lang.String>) in.readValue(null); x.a2w$unsupportedHdrTypes = (java.util.List<java.lang.String>) in.readValue(null); x.a2w$unsupportedVideoMimeTypes = (java.util.List<java.lang.String>) in.readValue(null); return x; } public android.media.ApplicationMediaCapabilities[] newArray(int size) { return new android.media.ApplicationMediaCapabilities[size]; } };
  /** (state of the property supportedHdrTypes, not part of the API) */ public java.util.List<java.lang.String> a2w$supportedHdrTypes;
  /** (state of the property supportedVideoMimeTypes, not part of the API) */ public java.util.List<java.lang.String> a2w$supportedVideoMimeTypes;
  /** (state of the property unsupportedHdrTypes, not part of the API) */ public java.util.List<java.lang.String> a2w$unsupportedHdrTypes;
  /** (state of the property unsupportedVideoMimeTypes, not part of the API) */ public java.util.List<java.lang.String> a2w$unsupportedVideoMimeTypes;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ApplicationMediaCapabilities(a2w.Hidden hidden) { }
  /**
   * The capabilities in a media_capabilities.xml (as an app's manifest names in its property): format elements naming
   * HEVC, HDR10, HDR10Plus, Dolby-Vision, HLG or SlowMotion as supported or not.
   */
  public static android.media.ApplicationMediaCapabilities createFromXml(org.xmlpull.v1.XmlPullParser xmlParser) {
    Builder b = new Builder();
    try {
      int type;
      boolean root = false;
      while ((type = xmlParser.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
        if (type != org.xmlpull.v1.XmlPullParser.START_TAG) continue;
        String tag = xmlParser.getName();
        if ("media-capabilities".equals(tag)) { root = true; continue; }
        if (!"format".equals(tag)) continue;
        if (!root) throw new IllegalArgumentException("Invalid media capabilities: format outside media-capabilities");
        String name = xmlParser.getAttributeValue("http://schemas.android.com/apk/res/android", "name");
        if (name == null) name = xmlParser.getAttributeValue(null, "android:name");
        if (name == null) name = xmlParser.getAttributeValue(null, "name");
        String supported = xmlParser.getAttributeValue(null, "supported");
        if (name == null || supported == null) throw new IllegalArgumentException("Invalid format: a name and supported are required");
        boolean yes = Boolean.parseBoolean(supported);
        switch (name) {
          case "HEVC": if (yes) b.addSupportedVideoMimeType(MediaFormat.MIMETYPE_VIDEO_HEVC); else b.addUnsupportedVideoMimeType(MediaFormat.MIMETYPE_VIDEO_HEVC); break;
          case "HDR10": hdr(b, MediaFeature.HdrType.HDR10, yes); break;
          case "HDR10Plus": hdr(b, MediaFeature.HdrType.HDR10_PLUS, yes); break;
          case "Dolby-Vision": hdr(b, MediaFeature.HdrType.DOLBY_VISION, yes); break;
          case "HLG": hdr(b, MediaFeature.HdrType.HLG, yes); break;
          case "SlowMotion": b.a2w$slowMotion = yes; break;
          default: android.util.Log.w("ApplicationMediaCapabilities", "Invalid format name " + name);
        }
      }
    } catch (org.xmlpull.v1.XmlPullParserException | java.io.IOException e) {
      throw new IllegalArgumentException("Failed to parse the media capabilities", e);
    }
    return b.build();
  }
  private static void hdr(Builder b, String type, boolean supported) {
    if (supported) b.addSupportedHdrType(type); else b.addUnsupportedHdrType(type);
  }
  /** (whether slow motion was specified as supported) */
  boolean a2w$slowMotion;
  @a2w.Derived public int describeContents() { return 0; }
  @a2w.Derived public java.util.List<java.lang.String> getSupportedHdrTypes() { return this.a2w$supportedHdrTypes; }
  @a2w.Derived public java.util.List<java.lang.String> getSupportedVideoMimeTypes() { return this.a2w$supportedVideoMimeTypes; }
  @a2w.Derived public java.util.List<java.lang.String> getUnsupportedHdrTypes() { return this.a2w$unsupportedHdrTypes; }
  @a2w.Derived public java.util.List<java.lang.String> getUnsupportedVideoMimeTypes() { return this.a2w$unsupportedVideoMimeTypes; }
  /** whether the app specified the format (a video MIME type or an HDR type), supported or not */
  public boolean isFormatSpecified(java.lang.String format) {
    return contains(a2w$supportedVideoMimeTypes, format) || contains(a2w$unsupportedVideoMimeTypes, format)
        || contains(a2w$supportedHdrTypes, format) || contains(a2w$unsupportedHdrTypes, format);
  }
  /** whether the app supports the HDR type (false when it did not say) */
  public boolean isHdrTypeSupported(java.lang.String hdrType) { return contains(a2w$supportedHdrTypes, hdrType); }
  /** whether the app supports the video MIME type (false when it did not say) */
  public boolean isVideoMimeTypeSupported(java.lang.String videoMime) { return contains(a2w$supportedVideoMimeTypes, videoMime); }
  private static boolean contains(java.util.List<java.lang.String> l, java.lang.String s) {
    if (l == null || s == null) return false;
    for (java.lang.String x : l) if (x.equalsIgnoreCase(s)) return true;
    return false;
  }
  @a2w.Derived public java.lang.String toString() { return "ApplicationMediaCapabilities{" + "supportedHdrTypes=" + java.lang.String.valueOf(a2w$supportedHdrTypes) + ", supportedVideoMimeTypes=" + java.lang.String.valueOf(a2w$supportedVideoMimeTypes) + ", unsupportedHdrTypes=" + java.lang.String.valueOf(a2w$unsupportedHdrTypes) + ", unsupportedVideoMimeTypes=" + java.lang.String.valueOf(a2w$unsupportedVideoMimeTypes) + "}"; }
  @a2w.Derived public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeValue(a2w$supportedHdrTypes); dest.writeValue(a2w$supportedVideoMimeTypes); dest.writeValue(a2w$unsupportedHdrTypes); dest.writeValue(a2w$unsupportedVideoMimeTypes); }

  public static final class Builder {
    private java.util.List<java.lang.String> a2w$supportedHdrTypes = new java.util.ArrayList<>();
    private java.util.List<java.lang.String> a2w$supportedVideoMimeTypes = new java.util.ArrayList<>();
    private java.util.List<java.lang.String> a2w$unsupportedHdrTypes = new java.util.ArrayList<>();
    private java.util.List<java.lang.String> a2w$unsupportedVideoMimeTypes = new java.util.ArrayList<>();
    boolean a2w$slowMotion;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    @a2w.Derived public Builder() { this((a2w.Hidden) null); }
    @a2w.Derived public android.media.ApplicationMediaCapabilities.Builder addSupportedHdrType(java.lang.String hdrType) { this.a2w$supportedHdrTypes.add(hdrType); return this; }
    @a2w.Derived public android.media.ApplicationMediaCapabilities.Builder addSupportedVideoMimeType(java.lang.String codecMime) { this.a2w$supportedVideoMimeTypes.add(codecMime); return this; }
    @a2w.Derived public android.media.ApplicationMediaCapabilities.Builder addUnsupportedHdrType(java.lang.String hdrType) { this.a2w$unsupportedHdrTypes.add(hdrType); return this; }
    @a2w.Derived public android.media.ApplicationMediaCapabilities.Builder addUnsupportedVideoMimeType(java.lang.String codecMime) { this.a2w$unsupportedVideoMimeTypes.add(codecMime); return this; }
    @a2w.Derived public android.media.ApplicationMediaCapabilities build() { android.media.ApplicationMediaCapabilities x = new android.media.ApplicationMediaCapabilities((a2w.Hidden) null); x.a2w$slowMotion = this.a2w$slowMotion; x.a2w$supportedHdrTypes = new java.util.ArrayList<>(this.a2w$supportedHdrTypes); x.a2w$supportedVideoMimeTypes = new java.util.ArrayList<>(this.a2w$supportedVideoMimeTypes); x.a2w$unsupportedHdrTypes = new java.util.ArrayList<>(this.a2w$unsupportedHdrTypes); x.a2w$unsupportedVideoMimeTypes = new java.util.ArrayList<>(this.a2w$unsupportedVideoMimeTypes); return x; }
  }
}

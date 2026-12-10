// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.content;

public final class AttributionSource implements android.os.Parcelable {
  @a2w.Derived public static final android.os.Parcelable.Creator<android.content.AttributionSource> CREATOR = new android.os.Parcelable.Creator<android.content.AttributionSource>() { public android.content.AttributionSource createFromParcel(android.os.Parcel in) { android.content.AttributionSource x = new android.content.AttributionSource((a2w.Hidden) null); x.a2w$attributionTag = (java.lang.String) in.readValue(null); x.a2w$deviceId = (java.lang.Integer) in.readValue(null); x.a2w$next = (android.content.AttributionSource) in.readValue(null); x.a2w$packageName = (java.lang.String) in.readValue(null); x.a2w$pid = (java.lang.Integer) in.readValue(null); x.a2w$uid = (java.lang.Integer) in.readValue(null); return x; } public android.content.AttributionSource[] newArray(int size) { return new android.content.AttributionSource[size]; } };
  /** (state of the property attributionTag, not part of the API) */ public java.lang.String a2w$attributionTag;
  /** (state of the property deviceId, not part of the API) */ public int a2w$deviceId;
  /** (state of the property next, not part of the API) */ public android.content.AttributionSource a2w$next;
  /** (state of the property packageName, not part of the API) */ public java.lang.String a2w$packageName;
  /** (state of the property pid, not part of the API) */ public int a2w$pid;
  /** (state of the property uid, not part of the API) */ public int a2w$uid;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AttributionSource(a2w.Hidden hidden) { }
  public boolean checkCallingUid() { int callingUid = android.os.Binder.getCallingUid(); return callingUid == android.os.Process.ROOT_UID || callingUid == android.os.Process.SYSTEM_UID || callingUid == getUid(); }
  @a2w.Derived public int describeContents() { return 0; }
  public void enforceCallingUid() { if (!checkCallingUid()) {
      throw new SecurityException("Calling uid: " + android.os.Binder.getCallingUid() + " doesn't match source uid: " + getUid());
    } }
  @a2w.Derived public boolean equals(java.lang.Object o) { if (this == o) return true; if (!(o instanceof android.content.AttributionSource)) return false; android.content.AttributionSource x = (android.content.AttributionSource) o; return true && java.util.Objects.equals(a2w$attributionTag, x.a2w$attributionTag) && java.util.Objects.equals(a2w$deviceId, x.a2w$deviceId) && java.util.Objects.equals(a2w$next, x.a2w$next) && java.util.Objects.equals(a2w$packageName, x.a2w$packageName) && java.util.Objects.equals(a2w$pid, x.a2w$pid) && java.util.Objects.equals(a2w$uid, x.a2w$uid); }
  @a2w.Derived public java.lang.String getAttributionTag() { return this.a2w$attributionTag; }
  @a2w.Derived public int getDeviceId() { return this.a2w$deviceId; }
  @a2w.Derived public android.content.AttributionSource getNext() { return this.a2w$next; }
  @a2w.Derived public java.lang.String getPackageName() { return this.a2w$packageName; }
  @a2w.Derived public int getPid() { return this.a2w$pid; }
  @a2w.Derived public int getUid() { return this.a2w$uid; }
  @a2w.Derived public int hashCode() { return java.util.Arrays.deepHashCode(new Object[]{a2w$attributionTag, a2w$deviceId, a2w$next, a2w$packageName, a2w$pid, a2w$uid}); }
  public boolean isTrusted(android.content.Context context) { return getUid() == android.os.Process.myUid();   /* the app's own sources are the ones it can vouch for */ }
  public static android.content.AttributionSource myAttributionSource() { android.app.Application app = android.app.ActivityThread.currentApplication();
    return new Builder(android.os.Process.myUid()).setPid(android.os.Process.myPid()).setPackageName(app == null ? null : app.getPackageName()).build(); }
  @a2w.Derived public java.lang.String toString() { return "AttributionSource{" + "attributionTag=" + java.lang.String.valueOf(a2w$attributionTag) + ", deviceId=" + java.lang.String.valueOf(a2w$deviceId) + ", next=" + java.lang.String.valueOf(a2w$next) + ", packageName=" + java.lang.String.valueOf(a2w$packageName) + ", pid=" + java.lang.String.valueOf(a2w$pid) + ", uid=" + java.lang.String.valueOf(a2w$uid) + "}"; }
  @a2w.Derived public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeValue(a2w$attributionTag); dest.writeValue(a2w$deviceId); dest.writeValue(a2w$next); dest.writeValue(a2w$packageName); dest.writeValue(a2w$pid); dest.writeValue(a2w$uid); }

    public static final class Builder {
    private java.lang.String a2w$attributionTag;
    private int a2w$deviceId;
    private android.content.AttributionSource a2w$next;
    private java.lang.String a2w$packageName;
    private int a2w$pid;
    private int a2w$uid;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    @a2w.Derived public Builder(int uid) { this((a2w.Hidden) null); this.a2w$uid = uid; }
    @a2w.Derived public Builder(android.content.AttributionSource current) { this((a2w.Hidden) null); this.a2w$attributionTag = current.a2w$attributionTag; this.a2w$deviceId = current.a2w$deviceId; this.a2w$next = current.a2w$next; this.a2w$packageName = current.a2w$packageName; this.a2w$pid = current.a2w$pid; this.a2w$uid = current.a2w$uid; }
    @a2w.Derived public android.content.AttributionSource build() { android.content.AttributionSource x = new android.content.AttributionSource((a2w.Hidden) null); x.a2w$attributionTag = this.a2w$attributionTag; x.a2w$deviceId = this.a2w$deviceId; x.a2w$next = this.a2w$next; x.a2w$packageName = this.a2w$packageName; x.a2w$pid = this.a2w$pid; x.a2w$uid = this.a2w$uid; return x; }
    @a2w.Derived public android.content.AttributionSource.Builder setAttributionTag(java.lang.String value) { this.a2w$attributionTag = value; return this; }
    @a2w.Derived public android.content.AttributionSource.Builder setDeviceId(int deviceId) { this.a2w$deviceId = deviceId; return this; }
    @a2w.Derived public android.content.AttributionSource.Builder setNext(android.content.AttributionSource value) { this.a2w$next = value; return this; }
    @a2w.Derived public android.content.AttributionSource.Builder setPackageName(java.lang.String value) { this.a2w$packageName = value; return this; }
    @a2w.Derived public android.content.AttributionSource.Builder setPid(int value) { this.a2w$pid = value; return this; }
  }
}

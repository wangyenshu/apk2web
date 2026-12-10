// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.app;

public final class Person implements android.os.Parcelable {
  @a2w.Derived public static final android.os.Parcelable.Creator<android.app.Person> CREATOR = new android.os.Parcelable.Creator<android.app.Person>() { public android.app.Person createFromParcel(android.os.Parcel in) { android.app.Person x = new android.app.Person((a2w.Hidden) null); x.a2w$icon = (android.graphics.drawable.Icon) in.readValue(null); x.a2w$key = (java.lang.String) in.readValue(null); x.a2w$name = (java.lang.CharSequence) in.readValue(null); x.a2w$uri = (java.lang.String) in.readValue(null); x.a2w$bot = (java.lang.Boolean) in.readValue(null); x.a2w$important = (java.lang.Boolean) in.readValue(null); return x; } public android.app.Person[] newArray(int size) { return new android.app.Person[size]; } };
  /** (state of the property icon, not part of the API) */ public android.graphics.drawable.Icon a2w$icon;
  /** (state of the property key, not part of the API) */ public java.lang.String a2w$key;
  /** (state of the property name, not part of the API) */ public java.lang.CharSequence a2w$name;
  /** (state of the property uri, not part of the API) */ public java.lang.String a2w$uri;
  /** (state of the property bot, not part of the API) */ public boolean a2w$bot;
  /** (state of the property important, not part of the API) */ public boolean a2w$important;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Person(a2w.Hidden hidden) { }
  @a2w.Derived public int describeContents() { return 0; }
  @a2w.Derived public boolean equals(java.lang.Object obj) { if (this == obj) return true; if (!(obj instanceof android.app.Person)) return false; android.app.Person x = (android.app.Person) obj; return true && java.util.Objects.equals(a2w$icon, x.a2w$icon) && java.util.Objects.equals(a2w$key, x.a2w$key) && java.util.Objects.equals(a2w$name, x.a2w$name) && java.util.Objects.equals(a2w$uri, x.a2w$uri) && java.util.Objects.equals(a2w$bot, x.a2w$bot) && java.util.Objects.equals(a2w$important, x.a2w$important); }
  @a2w.Derived public android.graphics.drawable.Icon getIcon() { return this.a2w$icon; }
  @a2w.Derived public java.lang.String getKey() { return this.a2w$key; }
  @a2w.Derived public java.lang.CharSequence getName() { return this.a2w$name; }
  @a2w.Derived public java.lang.String getUri() { return this.a2w$uri; }
  /** @hide (AOSP's) the person as a contact URI: its URI, else "name:" and its name */
  public java.lang.String resolveToLegacyUri() {
    if (getUri() != null) return getUri();
    if (getName() != null) return "name:" + getName();
    return "";
  }
  @a2w.Derived public int hashCode() { return java.util.Arrays.deepHashCode(new Object[]{a2w$icon, a2w$key, a2w$name, a2w$uri, a2w$bot, a2w$important}); }
  @a2w.Derived public boolean isBot() { return this.a2w$bot; }
  @a2w.Derived public boolean isImportant() { return this.a2w$important; }
  public android.app.Person.Builder toBuilder() { return new Builder().setName(a2w$name).setIcon(a2w$icon).setUri(a2w$uri).setKey(a2w$key).setBot(a2w$bot).setImportant(a2w$important); }
  @a2w.Derived public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeValue(a2w$icon); dest.writeValue(a2w$key); dest.writeValue(a2w$name); dest.writeValue(a2w$uri); dest.writeValue(a2w$bot); dest.writeValue(a2w$important); }

    public static class Builder {
    private boolean a2w$bot;
    private android.graphics.drawable.Icon a2w$icon;
    private boolean a2w$important;
    private java.lang.String a2w$key;
    private java.lang.CharSequence a2w$name;
    private java.lang.String a2w$uri;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    @a2w.Derived public Builder() { this((a2w.Hidden) null); }
    @a2w.Derived public android.app.Person build() { android.app.Person x = new android.app.Person((a2w.Hidden) null); x.a2w$bot = this.a2w$bot; x.a2w$icon = this.a2w$icon; x.a2w$important = this.a2w$important; x.a2w$key = this.a2w$key; x.a2w$name = this.a2w$name; x.a2w$uri = this.a2w$uri; return x; }
    @a2w.Derived public android.app.Person.Builder setBot(boolean isBot) { this.a2w$bot = isBot; return this; }
    @a2w.Derived public android.app.Person.Builder setIcon(android.graphics.drawable.Icon icon) { this.a2w$icon = icon; return this; }
    @a2w.Derived public android.app.Person.Builder setImportant(boolean isImportant) { this.a2w$important = isImportant; return this; }
    @a2w.Derived public android.app.Person.Builder setKey(java.lang.String key) { this.a2w$key = key; return this; }
    @a2w.Derived public android.app.Person.Builder setName(java.lang.CharSequence name) { this.a2w$name = name; return this; }
    @a2w.Derived public android.app.Person.Builder setUri(java.lang.String uri) { this.a2w$uri = uri; return this; }
  }
}

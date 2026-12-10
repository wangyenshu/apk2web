// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

public final class KeyboardShortcutGroup implements android.os.Parcelable {
  @a2w.Derived public static final android.os.Parcelable.Creator<android.view.KeyboardShortcutGroup> CREATOR = new android.os.Parcelable.Creator<android.view.KeyboardShortcutGroup>() { public android.view.KeyboardShortcutGroup createFromParcel(android.os.Parcel in) { android.view.KeyboardShortcutGroup x = new android.view.KeyboardShortcutGroup((a2w.Hidden) null); x.a2w$items = (java.util.List<android.view.KeyboardShortcutInfo>) in.readValue(null); x.a2w$label = (java.lang.CharSequence) in.readValue(null); return x; } public android.view.KeyboardShortcutGroup[] newArray(int size) { return new android.view.KeyboardShortcutGroup[size]; } };
  /** (state of the property items, not part of the API) */ public java.util.List<android.view.KeyboardShortcutInfo> a2w$items;
  /** (state of the property label, not part of the API) */ public java.lang.CharSequence a2w$label;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyboardShortcutGroup(a2w.Hidden hidden) { }
  @a2w.Derived public KeyboardShortcutGroup(java.lang.CharSequence label) { this((a2w.Hidden) null); this.a2w$label = label; }
  @a2w.Derived public KeyboardShortcutGroup(java.lang.CharSequence label, java.util.List<android.view.KeyboardShortcutInfo> items) { this((a2w.Hidden) null); this.a2w$label = label; this.a2w$items = items; }
  public void addItem(android.view.KeyboardShortcutInfo item) { if (a2w$items == null) a2w$items = new java.util.ArrayList<>(); a2w$items.add(item); }
  @a2w.Derived public int describeContents() { return 0; }
  @a2w.Derived public java.util.List<android.view.KeyboardShortcutInfo> getItems() { return this.a2w$items; }
  @a2w.Derived public java.lang.CharSequence getLabel() { return this.a2w$label; }
  @a2w.Derived public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeValue(a2w$items); dest.writeValue(a2w$label); }
}

// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

public final class DragAndDropPermissions implements android.os.Parcelable {
  public static final android.os.Parcelable.Creator<android.view.DragAndDropPermissions> CREATOR = new android.os.Parcelable.Creator<android.view.DragAndDropPermissions>() {
    public DragAndDropPermissions createFromParcel(android.os.Parcel in) { in.readInt(); return new DragAndDropPermissions((a2w.Hidden) null); }
    public DragAndDropPermissions[] newArray(int size) { return new DragAndDropPermissions[size]; }
  };
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DragAndDropPermissions(a2w.Hidden hidden) { }
  public int describeContents() { return 0; }
  public void release() { /* the grants are the app's own: nothing to give back */ }
  public void writeToParcel(android.os.Parcel destination, int flags) { destination.writeInt(0); }
}

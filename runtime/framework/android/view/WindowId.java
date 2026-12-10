package android.view;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;

/** Identifies a window of the app (one per view root): equal for the views of one window, focus queries and observers. */
public class WindowId implements Parcelable {
  final View.AttachInfo mInfo;
  WindowId(View.AttachInfo info) { mInfo = info; }

  public static abstract class FocusObserver {
    public FocusObserver() {}
    public abstract void onFocusGained(WindowId token);
    public abstract void onFocusLost(WindowId token);
  }
  /** the window's focus (whether it has input focus) */
  public boolean isFocused() { return mInfo.hasWindowFocus; }
  public void registerFocusObserver(FocusObserver observer) {
    synchronized (mInfo) {
      if (mInfo.focusObservers == null) mInfo.focusObservers = new ArrayList<>();
      if (mInfo.focusObservers.contains(observer)) throw new IllegalStateException("Focus observer already registered with input token");
      mInfo.focusObservers.add(observer);
    }
  }
  public void unregisterFocusObserver(FocusObserver observer) {
    synchronized (mInfo) {
      if (mInfo.focusObservers == null || !mInfo.focusObservers.remove(observer)) throw new IllegalStateException("Focus observer not registered with input token");
    }
  }
  /** (a2w.ViewRoot) the window gained or lost focus */
  static void dispatchFocus(View.AttachInfo info, boolean focused) {
    ArrayList<FocusObserver> l;
    synchronized (info) {
      if (info.focusObservers == null) return;
      l = new ArrayList<>(info.focusObservers);
    }
    WindowId id = new WindowId(info);
    for (FocusObserver o : l) if (focused) o.onFocusGained(id); else o.onFocusLost(id);
  }
  @Override public boolean equals(Object otherObj) { return otherObj instanceof WindowId && ((WindowId) otherObj).mInfo == mInfo; }
  @Override public int hashCode() { return System.identityHashCode(mInfo); }
  @Override public String toString() { return "IntentSender{" + Integer.toHexString(System.identityHashCode(this)) + ": " + Integer.toHexString(hashCode()) + "}"; }
  @Override public int describeContents() { return 0; }
  /** (in the process: by reference) */
  @Override public void writeToParcel(Parcel out, int flags) { out.writeInt(Ref.put(mInfo)); }
  public static final Parcelable.Creator<WindowId> CREATOR = new Parcelable.Creator<WindowId>() {
    @Override public WindowId createFromParcel(Parcel in) {
      View.AttachInfo info = Ref.get(in.readInt());
      return info == null ? null : new WindowId(info);
    }
    @Override public WindowId[] newArray(int size) { return new WindowId[size]; }
  };
  private static final class Ref {
    static final java.util.HashMap<Integer, java.lang.ref.WeakReference<View.AttachInfo>> MAP = new java.util.HashMap<>();
    static synchronized int put(View.AttachInfo i) { int k = System.identityHashCode(i); MAP.put(k, new java.lang.ref.WeakReference<>(i)); return k; }
    static synchronized View.AttachInfo get(int k) { java.lang.ref.WeakReference<View.AttachInfo> r = MAP.get(k); return r == null ? null : r.get(); }
  }
}

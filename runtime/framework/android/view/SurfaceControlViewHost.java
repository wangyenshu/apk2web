// From the Android SDK's declaration (tools/genapi.sh), moved here and written for the runtime, after AOSP's
// SurfaceControlViewHost (platform/frameworks/base@cc8bb19595c6, Apache License 2.0): its window is an embedded
// window of the page's window system (a2w.Windows.addEmbedded) instead of a WindowlessWindowManager's.
package android.view;

import android.content.Context;
import android.content.res.Configuration;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;
import android.window.InputTransferToken;
import java.util.HashMap;
import java.util.Objects;

/**
 * A view hierarchy shown in another window's SurfaceView: setView makes it an embedded window, laid out at the size
 * given and drawn as the content of the host's layer; a SurfaceView showing the package (setChildSurfacePackage)
 * draws it and passes it its touches (and its keys while focused).
 */
public class SurfaceControlViewHost {
  private static final HashMap<IBinder, SurfaceControlViewHost> BY_TOKEN = new HashMap<>();

  private final Context mContext;
  private final Display mDisplay;
  private final InputTransferToken mHostToken;
  private final InputTransferToken mToken = new InputTransferToken();
  private SurfaceControl mSurfaceControl;
  private View mView;
  private a2w.ViewRoot mRoot;
  private boolean mReleased;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SurfaceControlViewHost(a2w.Hidden hidden) { this(null, null, (InputTransferToken) null); }

  public SurfaceControlViewHost(Context context, Display display, IBinder hostToken) {
    this(context, display, hostToken == null ? null : new InputTransferToken(hostToken));
  }

  public SurfaceControlViewHost(Context context, Display display, InputTransferToken hostInputTransferToken) {
    mContext = context;
    mDisplay = display;
    mHostToken = hostInputTransferToken;
    SurfaceControl.Layer l = new SurfaceControl.Layer("SurfaceControlViewHost");
    l.embeddedHost = this;
    mSurfaceControl = new SurfaceControl(l, "SurfaceControlViewHost");
    synchronized (BY_TOKEN) { BY_TOKEN.put(mToken.getToken(), this); }
  }

  @Override protected void finalize() throws Throwable {
    super.finalize();
  }

  /** a package of the host's layer to show in a SurfaceView (each a handle of its own, to release) */
  public SurfacePackage getSurfacePackage() {
    if (mReleased || mSurfaceControl == null) return null;
    return new SurfacePackage(new SurfaceControl(mSurfaceControl, "getSurfacePackage"), mToken, this);
  }

  /** the view becomes the embedded window's content, at the size given */
  public void setView(View view, int width, int height) {
    Objects.requireNonNull(view);
    // (ViewRootImpl takes the first view only)
    if (mReleased || mView != null) return;
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(width, height,
        WindowManager.LayoutParams.TYPE_APPLICATION, 0, android.graphics.PixelFormat.TRANSPARENT);
    lp.flags |= WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
    view.setLayoutParams(lp);
    mView = view;
    mRoot = a2w.Windows.addEmbedded(view, lp);
    mSurfaceControl.mLayer.embedded = mRoot;
    SurfaceControl.changed();
  }

  public View getView() { return mView; }

  /** the embedded window is laid out at the new size */
  public void relayout(int width, int height) {
    if (mView == null || mRoot == null) return;
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(width, height,
        WindowManager.LayoutParams.TYPE_APPLICATION, 0, android.graphics.PixelFormat.TRANSPARENT);
    lp.gravity = Gravity.TOP | Gravity.LEFT;
    try { a2w.Windows.update(mView, lp); } catch (IllegalArgumentException e) { /* released */ }
  }

  /** the embedded window goes away (its views detach) and its layer no longer shows anything */
  public void release() {
    if (mReleased) return;
    mReleased = true;
    synchronized (BY_TOKEN) { BY_TOKEN.remove(mToken.getToken()); }
    if (mView != null && a2w.Windows.rootOf(mView) != null) a2w.Windows.remove(mView);
    if (mSurfaceControl != null) {
      mSurfaceControl.mLayer.embedded = null;
      mSurfaceControl.release();
    }
    mRoot = null;
    SurfaceControl.changed();
  }

  /** the touch gesture in progress goes to the host instead (the embedded window's is cancelled) */
  @Deprecated
  public boolean transferTouchGestureToHost() {
    if (mRoot == null || mHostToken == null) return false;
    SurfaceView host = mSurfaceControl != null ? mSurfaceControl.mLayer.touchHost : null;
    return host != null && host.transferGesture();
  }

  /** (runtime) WindowManager.transferTouchGesture from an embedded window's token to its host's */
  public static boolean a2w$transferGesture(InputTransferToken from, InputTransferToken to) {
    SurfaceControlViewHost h;
    synchronized (BY_TOKEN) { h = BY_TOKEN.get(from.getToken()); }
    if (h == null || h.mHostToken == null || !h.mHostToken.equals(to)) return false;
    return h.transferTouchGestureToHost();
  }

  private void configurationChanged(Configuration c) {
    if (mView == null || mReleased) return;
    mView.dispatchConfigurationChanged(c);
    mView.requestLayout();
  }

  /** A package of an embedded window's layer, to show in a SurfaceView. */
  public static final class SurfacePackage implements Parcelable {
    private SurfaceControl mSurfaceControl;
    private final InputTransferToken mInputTransferToken;
    private final SurfaceControlViewHost mHost;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SurfacePackage(a2w.Hidden hidden) { this(null, null, null); }

    SurfacePackage(SurfaceControl sc, InputTransferToken token, SurfaceControlViewHost host) {
      mSurfaceControl = sc;
      mInputTransferToken = token;
      mHost = host;
    }

    /** another package of the same layer (with a handle of its own) */
    public SurfacePackage(SurfacePackage other) {
      SurfaceControl o = other.mSurfaceControl;
      if (o != null && o.isValid()) mSurfaceControl = new SurfaceControl(o, "SurfacePackage");
      mInputTransferToken = other.mInputTransferToken;
      mHost = other.mHost;
    }

    public SurfaceControl getSurfaceControl() { return mSurfaceControl; }

    public InputTransferToken getInputTransferToken() { return mInputTransferToken; }

    /** the embedded window is told of the new configuration (and lays out again) */
    public void notifyConfigurationChanged(Configuration c) {
      final SurfaceControlViewHost h = mHost;
      if (h != null) a2w.ViewRoot.mainHandler().post(() -> h.configurationChanged(c));
    }

    /** the host went away: the embedded window is released */
    public void notifyDetachedFromWindow() {
      final SurfaceControlViewHost h = mHost;
      if (h != null) a2w.ViewRoot.mainHandler().post(h::release);
    }

    /** releases this package's handle of the layer */
    public void release() {
      if (mSurfaceControl != null) mSurfaceControl.release();
      mSurfaceControl = null;
    }

    @Override public String toString() {
      return "{inputTransferToken=" + getInputTransferToken() + " remoteInterface=" + mHost + "}";
    }

    // ---- parcels: the package stays in the app (a registry number)
    private static final HashMap<Integer, SurfacePackage> sParceled = new HashMap<>();
    private static int sNext = 1;

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel out, int flags) {
      int id;
      synchronized (sParceled) { id = sNext++; sParceled.put(id, new SurfacePackage(this)); }
      out.writeInt(id);
    }

    public static final Creator<SurfacePackage> CREATOR = new Creator<SurfacePackage>() {
      @Override public SurfacePackage createFromParcel(Parcel in) {
        int id = in.readInt();
        SurfacePackage p;
        synchronized (sParceled) { p = sParceled.remove(id); }
        return p != null ? p : new SurfacePackage(null, null, null);
      }
      @Override public SurfacePackage[] newArray(int size) { return new SurfacePackage[size]; }
    };
  }
}

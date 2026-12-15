package android.service.wallpaper;

import android.app.Service;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import java.io.PrintWriter;
import java.util.ArrayList;

/**
 * A live wallpaper: the wallpaper manager ({@code a2w.Wallpapers}) binds the service with {@link #SERVICE_INTERFACE}
 * and attaches engines to it, one for the wallpaper behind the app's windows that show it, another for each preview.
 * An engine's surface is a {@link SurfaceView} filling its window (software canvases and GL, as a SurfaceView's), whose
 * holder is the engine's: {@link Engine#onCreate} gets it before the surface exists, then the surface callbacks and
 * visibility follow the window as on a device. Offsets and commands come from the app's
 * {@link WallpaperManager#setWallpaperOffsets} and {@link WallpaperManager#sendWallpaperCommand}; touches on a window
 * that shows the wallpaper reach an engine that asked for them (as the input dispatcher duplicates them).
 */
public abstract class WallpaperService extends Service {
  public static final String SERVICE_INTERFACE = "android.service.wallpaper.WallpaperService";
  public static final String SERVICE_META_DATA = "android.service.wallpaper";
  static final String TAG = "WallpaperService";

  private final ArrayList<Engine> mActiveEngines = new ArrayList<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public WallpaperService(a2w.Hidden hidden) { super(); }
  public WallpaperService() { super(); }

  @Override public void onCreate() { super.onCreate(); }

  @Override public void onDestroy() {
    super.onDestroy();
    for (Engine e : new ArrayList<>(mActiveEngines)) e.a2w$detach();
    mActiveEngines.clear();
  }

  /** the wallpaper manager's connection: it attaches engines (the app cannot bind its wallpaper itself) */
  @Override public final IBinder onBind(Intent intent) { return new Connection(this); }

  public abstract Engine onCreateEngine();

  @Override protected void dump(a2w.jdk.FileDescriptor fd, PrintWriter out, String[] args) {
    out.print("State of wallpaper "); out.print(this); out.println(":");
    for (Engine engine : new ArrayList<>(mActiveEngines)) {
      out.print("  Engine "); out.print(engine); out.println(":");
      engine.dump("    ", fd, out, args);
    }
  }

  /** @hide the binder the wallpaper manager gets from {@link #onBind} */
  public static final class Connection extends Binder {
    private final WallpaperService mService;
    Connection(WallpaperService s) { mService = s; }
    public WallpaperService service() { return mService; }
    /** a new engine (IWallpaperService.attach): created, and its {@link Engine#onCreate} run; the caller shows its view */
    public Engine attach(boolean preview, int which, int desiredWidth, int desiredHeight) {
      Engine e = mService.onCreateEngine();
      if (e == null) throw new IllegalStateException(mService + " created no engine");
      mService.mActiveEngines.add(e);
      e.a2w$attach(preview, which, desiredWidth, desiredHeight);
      return e;
    }
  }

  /** The surface the engine draws on: a SurfaceView in the wallpaper's window, passing it insets and touches. */
  final class EngineView extends SurfaceView {
    final Engine mEngine;
    EngineView(Context c, Engine e) { super(c); mEngine = e; }
    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
      if (!mEngine.mDestroyed) mEngine.onApplyWindowInsets(insets);
      return super.onApplyWindowInsets(insets);
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
      if (mEngine.mTouchEvents && !mEngine.mDestroyed) {
        mEngine.onTouchEvent(event);
        return true;
      }
      return false;
    }
  }

  public class Engine {
    final Handler mHandler = new Handler(Looper.getMainLooper());
    EngineView mView;
    SurfaceHolder mSurfaceHolder;
    boolean mInitializing = true, mCreated, mDestroyed, mSurfaceCreated, mVisible, mReportedVisible, mPreview;
    boolean mTouchEvents, mOffsetsEnabled = true, mOffsetsChanged = true, mRedrawPosted, mColorsPosted;
    int mWhich, mReqWidth, mReqHeight, mCurWidth, mCurHeight, mFormat;
    // (until an app sets them, the window manager's offsets: centered, no steps)
    float mPendingXOffset = 0.5f, mPendingYOffset = 0.5f, mPendingXStep = -1f, mPendingYStep = -1f;
    float mZoom;
    Context mDisplayContext;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Engine(a2w.Hidden hidden) { }
    public Engine() { }

    public SurfaceHolder getSurfaceHolder() { return mSurfaceHolder; }
    /** the width the wallpaper manager asks for (the display's, unless an app suggested more) */
    public int getDesiredMinimumWidth() { return mReqWidth; }
    public int getDesiredMinimumHeight() { return mReqHeight; }
    public boolean isVisible() { return mReportedVisible; }
    public boolean isPreview() { return mPreview; }
    public int getWallpaperFlags() { return mWhich; }
    /** the display's context, once attached */
    public Context getDisplayContext() { return mDisplayContext; }

    public void setTouchEventsEnabled(boolean enabled) { mTouchEvents = enabled; }
    public void setOffsetNotificationsEnabled(boolean enabled) {
      mOffsetsEnabled = enabled;
      if (enabled && mReportedVisible) doOffsetsChanged(true);
    }

    /** the engine's colors changed: onComputeColors is asked again (at most once a frame) and listeners hear of them */
    public void notifyColorsChanged() {
      if (mDestroyed || mColorsPosted) return;
      mColorsPosted = true;
      mHandler.post(() -> {
        mColorsPosted = false;
        if (mDestroyed) return;
        WallpaperColors colors;
        try { colors = onComputeColors(); } catch (RuntimeException e) { Log.w(TAG, "onComputeColors", e); return; }
        a2w.Wallpapers.colorsChanged(this, colors);
      });
    }

    public void onCreate(SurfaceHolder surfaceHolder) { }
    public void onDestroy() { }
    public void onVisibilityChanged(boolean visible) { }
    public void onApplyWindowInsets(WindowInsets insets) { }
    public void onTouchEvent(MotionEvent event) { }
    public void onOffsetsChanged(float xOffset, float yOffset, float xOffsetStep, float yOffsetStep, int xPixelOffset, int yPixelOffset) { }
    public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) { return null; }
    public void onDesiredSizeChanged(int desiredWidth, int desiredHeight) { }
    public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) { }
    public void onSurfaceRedrawNeeded(SurfaceHolder holder) { }
    public void onSurfaceCreated(SurfaceHolder holder) { }
    public void onSurfaceDestroyed(SurfaceHolder holder) { }
    public void onWallpaperFlagsChanged(int which) { }
    public void onZoomChanged(float zoom) { }
    public WallpaperColors onComputeColors() { return null; }

    protected void dump(String prefix, a2w.jdk.FileDescriptor fd, PrintWriter out, String[] args) {
      out.print(prefix); out.print("mInitializing="); out.print(mInitializing);
      out.print(" mDestroyed="); out.println(mDestroyed);
      out.print(prefix); out.print("mVisible="); out.print(mVisible);
      out.print(" mReportedVisible="); out.println(mReportedVisible);
      out.print(prefix); out.print("mCreated="); out.print(mCreated);
      out.print(" mSurfaceCreated="); out.print(mSurfaceCreated);
      out.print(" mIsCreating=false mDrawingAllowed=true"); out.println();
      out.print(prefix); out.print("mWidth="); out.print(mCurWidth);
      out.print(" mCurWidth="); out.print(mCurWidth);
      out.print(" mHeight="); out.print(mCurHeight);
      out.print(" mCurHeight="); out.println(mCurHeight);
      out.print(prefix); out.print("mType=2013 mWindowFlags=0x"); out.print(Integer.toHexString(windowFlags()));
      out.print(" mCurWindowFlags=0x"); out.println(Integer.toHexString(windowFlags()));
      out.print(prefix); out.print("mPendingXOffset="); out.print(mPendingXOffset);
      out.print(" mPendingXOffset="); out.println(mPendingXOffset);
      out.print(prefix); out.print("mPendingXOffsetStep="); out.print(mPendingXStep);
      out.print(" mPendingXOffsetStep="); out.println(mPendingXStep);
      out.print(prefix); out.print("mOffsetMessageEnqueued=false mPendingSync=false"); out.println();
      out.print(prefix); out.print("mZoom="); out.println(mZoom);
      out.print(prefix); out.print("mPreview="); out.print(mPreview);
      out.print(" mTouchEvents="); out.print(mTouchEvents);
      out.print(" mWallpaperFlags="); out.println(mWhich);
    }

    private int windowFlags() {
      int f = android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
      if (!mTouchEvents) f |= android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
      return f;
    }

    // ---------------------------------------------------------------- the wallpaper manager's side (hidden)

    /** @hide attaches the engine: its surface view (not yet in a window) and {@link #onCreate} */
    public void a2w$attach(boolean preview, int which, int desiredWidth, int desiredHeight) {
      mPreview = preview;
      mWhich = which;
      mReqWidth = desiredWidth;
      mReqHeight = desiredHeight;
      WallpaperService s = WallpaperService.this;
      try {
        android.hardware.display.DisplayManager dm = (android.hardware.display.DisplayManager) s.getSystemService(Context.DISPLAY_SERVICE);
        mDisplayContext = s.createDisplayContext(dm.getDisplay(android.view.Display.DEFAULT_DISPLAY));
      } catch (RuntimeException e) {
        mDisplayContext = s;
      }
      mView = new EngineView(s, this);
      mSurfaceHolder = mView.getHolder();
      // the engine hears of its surface before the callbacks the wallpaper adds (as AOSP's Engine.updateSurface)
      mSurfaceHolder.addCallback(new SurfaceHolder.Callback() {
        @Override public void surfaceCreated(SurfaceHolder holder) {
          if (mDestroyed) return;
          mSurfaceCreated = true;
          onSurfaceCreated(holder);
        }
        @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
          if (mDestroyed) return;
          mFormat = format;
          mCurWidth = width;
          mCurHeight = height;
          onSurfaceChanged(holder, format, width, height);
          postRedraw();
        }
        @Override public void surfaceDestroyed(SurfaceHolder holder) {
          if (!mSurfaceCreated) return;
          mSurfaceCreated = false;
          onSurfaceDestroyed(holder);
        }
      });
      onCreate(mSurfaceHolder);
      mInitializing = false;
      mCreated = true;
    }

    /** after the surface's changes have reached every callback: the engine, then the Callback2s, redraw */
    private void postRedraw() {
      if (mRedrawPosted) return;
      mRedrawPosted = true;
      mHandler.post(() -> {
        mRedrawPosted = false;
        if (mDestroyed || !mSurfaceCreated) return;
        onSurfaceRedrawNeeded(mSurfaceHolder);
        for (SurfaceHolder.Callback c : android.view.ViewHooks.surfaceCallbacks(mView)) {
          if (c instanceof SurfaceHolder.Callback2) ((SurfaceHolder.Callback2) c).surfaceRedrawNeeded(mSurfaceHolder);
        }
        reportVisibility();
        if (mReportedVisible) doOffsetsChanged(false);
      });
    }

    /** visible once the window shows and the surface exists (then the offsets, if they changed) */
    private void reportVisibility() {
      boolean visible = mVisible && mSurfaceCreated;
      if (mDestroyed || visible == mReportedVisible) return;
      mReportedVisible = visible;
      onVisibilityChanged(visible);
      if (visible) doOffsetsChanged(false);
    }

    /** @hide the engine's surface view, for the wallpaper manager's window */
    public View a2w$view() { return mView; }

    /** @hide shown or hidden (the window's visibility follows; reported once the surface exists) */
    public void a2w$setVisible(boolean visible) {
      mVisible = visible;
      reportVisibility();
    }

    /** @hide WallpaperManager.setWallpaperOffsets / setWallpaperOffsetSteps */
    public void a2w$offsets(float x, float y, float xStep, float yStep) {
      if (x == mPendingXOffset && y == mPendingYOffset && xStep == mPendingXStep && yStep == mPendingYStep) return;
      mPendingXOffset = x;
      mPendingYOffset = y;
      mPendingXStep = xStep;
      mPendingYStep = yStep;
      mOffsetsChanged = true;
      if (mReportedVisible) doOffsetsChanged(true);
    }

    private void doOffsetsChanged(boolean always) {
      if (mDestroyed || !mOffsetsEnabled || !(always || mOffsetsChanged)) return;
      if (!mSurfaceCreated || !mReportedVisible) {
        mOffsetsChanged = true;
        return;
      }
      mOffsetsChanged = false;
      // the surface wider (taller) than the screen moves by the offset's share of the difference
      int availw = mReqWidth - mCurWidth, availh = mReqHeight - mCurHeight;
      int xPixels = availw > 0 ? -(int) (availw * mPendingXOffset + .5f) : 0;
      int yPixels = availh > 0 ? -(int) (availh * mPendingYOffset + .5f) : 0;
      onOffsetsChanged(mPendingXOffset, mPendingYOffset, mPendingXStep, mPendingYStep, xPixels, yPixels);
    }

    /** @hide WallpaperManager.sendWallpaperCommand */
    public Bundle a2w$command(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
      if (mDestroyed) return null;
      return onCommand(action, x, y, z, extras, resultRequested);
    }

    /** @hide a touch on a window that shows the wallpaper (screen coordinates) */
    public void a2w$touch(MotionEvent event) {
      if (!mDestroyed && mTouchEvents && mReportedVisible) onTouchEvent(event);
    }

    /** @hide WallpaperManager.suggestDesiredDimensions */
    public void a2w$desiredSize(int width, int height) {
      if (mDestroyed || (width == mReqWidth && height == mReqHeight)) return;
      mReqWidth = width;
      mReqHeight = height;
      onDesiredSizeChanged(width, height);
      mOffsetsChanged = true;
      if (mReportedVisible) doOffsetsChanged(false);
    }

    /** @hide which wallpapers (system, lock) the engine is */
    public void a2w$setWallpaperFlags(int which) {
      if (mDestroyed || which == mWhich) return;
      mWhich = which;
      onWallpaperFlagsChanged(which);
    }

    /** @hide the launcher's zoom (0: none, 1: fully zoomed out) */
    public void a2w$setZoom(float zoom) {
      if (mDestroyed || zoom == mZoom) return;
      mZoom = zoom;
      onZoomChanged(zoom);
    }

    /** @hide detached: hidden, its window removed (its surface destroyed), {@link #onDestroy} */
    public void a2w$detach() {
      if (mDestroyed) return;
      if (mReportedVisible) {
        mReportedVisible = false;
        onVisibilityChanged(false);
      }
      if (mView != null && mView.isAttachedToWindow()) {
        try {
          a2w.Windows.manager().removeView(mView.getRootView());
        } catch (RuntimeException e) {
          Log.w(TAG, "removing the wallpaper's window", e);
        }
      }
      mDestroyed = true;
      WallpaperService.this.mActiveEngines.remove(this);
      if (mCreated) onDestroy();
      mCreated = false;
    }

  }
}

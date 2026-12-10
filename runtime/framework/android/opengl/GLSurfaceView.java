package android.opengl;

import android.content.Context;
import android.util.AttributeSet;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import a2w.Windows;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * GLSurfaceView over the page's WebGL canvas. The renderer runs on the main thread from the
 * frame loop (the emulated native code owns the GL context, so there is no GL thread). The app's configuration
 * chooser, context and window surface factories run when the surface is made, and its GL wrapper and debug flags
 * wrap the GL the renderer gets.
 */
public class GLSurfaceView extends SurfaceView implements SurfaceHolder.Callback, Windows.FrameClient {
  public static final int RENDERMODE_WHEN_DIRTY = 0, RENDERMODE_CONTINUOUSLY = 1, DEBUG_CHECK_GL_ERROR = 1, DEBUG_LOG_GL_CALLS = 2;
  public interface Renderer {
    void onSurfaceCreated(GL10 gl, EGLConfig config);
    void onSurfaceChanged(GL10 gl, int width, int height);
    void onDrawFrame(GL10 gl);
  }
  public interface EGLConfigChooser { EGLConfig chooseConfig(javax.microedition.khronos.egl.EGL10 egl, javax.microedition.khronos.egl.EGLDisplay display); }
  /** makes the renderer's EGL context (an app's factory asks for the client version it wants, say) */
  public interface EGLContextFactory {
    javax.microedition.khronos.egl.EGLContext createContext(javax.microedition.khronos.egl.EGL10 egl, javax.microedition.khronos.egl.EGLDisplay display,
        EGLConfig eglConfig);
    void destroyContext(javax.microedition.khronos.egl.EGL10 egl, javax.microedition.khronos.egl.EGLDisplay display,
        javax.microedition.khronos.egl.EGLContext context);
  }
  /** makes the renderer's window surface */
  public interface EGLWindowSurfaceFactory {
    javax.microedition.khronos.egl.EGLSurface createWindowSurface(javax.microedition.khronos.egl.EGL10 egl,
        javax.microedition.khronos.egl.EGLDisplay display, EGLConfig config, Object nativeWindow);
    void destroySurface(javax.microedition.khronos.egl.EGL10 egl, javax.microedition.khronos.egl.EGLDisplay display,
        javax.microedition.khronos.egl.EGLSurface surface);
  }
  public interface GLWrapper { javax.microedition.khronos.opengles.GL wrap(javax.microedition.khronos.opengles.GL gl); }
  /** what renderers get: every GL interface, calling the static bindings (GLImpl, generated) */
  static final GL10 GL = new GLImpl();
  /** (for EGLContext.getGL) */
  public static javax.microedition.khronos.opengles.GL gl() { return GL; }
  static final EGLConfig CONFIG = new EGLConfig() {};
  Renderer mRenderer;
  int mRenderMode = RENDERMODE_CONTINUOUSLY;
  boolean mPaused, mCreated, mRequestRender = true, mAttached;
  int mSurfaceW = -1, mSurfaceH = -1, mPlaceX = -1, mPlaceY = -1;
  final int[] mLoc = new int[2];

  public GLSurfaceView(Context c) { super(c); init(); }
  public GLSurfaceView(Context c, AttributeSet a) { super(c, a); init(); }
  private void init() { getHolder().addCallback(this); }
  public void setRenderer(Renderer r) {
    if (mRenderer != null) throw new IllegalStateException("setRenderer has already been called for this instance.");
    mRenderer = r;
    if (mAttached) Windows.addFrameClient(this);
  }
  /** a version 3 context reports OpenGL ES 3.0 (its calls are WebGL 2's) */
  public void setEGLContextClientVersion(int v) { mClientVersion = v; GLBridge.setClientVersion(v); }
  private int mClientVersion = 1;
  /** RGB 888 with or without a 16-bit depth buffer (AOSP's SimpleEGLConfigChooser) */
  public void setEGLConfigChooser(boolean depth) { setEGLConfigChooser(8, 8, 8, 0, depth ? 16 : 0, 0); }
  /** a configuration with these sizes: exact colors, at least the depth and stencil (AOSP's ComponentSizeChooser) */
  public void setEGLConfigChooser(int r, int g, int b, int a, int d, int st) {
    setEGLConfigChooser((egl, display) -> {
      int[] spec = {0x3024, r, 0x3023, g, 0x3022, b, 0x3021, a, 0x3025, d, 0x3026, st, 0x3040, mClientVersion >= 2 ? 4 : 1, 0x3038};
      int[] num = new int[1];
      if (!egl.eglChooseConfig(display, spec, null, 0, num)) throw new IllegalArgumentException("eglChooseConfig failed");
      if (num[0] <= 0) throw new IllegalArgumentException("No configs match configSpec");
      EGLConfig[] configs = new EGLConfig[num[0]];
      egl.eglChooseConfig(display, spec, configs, num[0], num);
      int[] v = new int[1];
      for (EGLConfig c : configs) {
        int dd = egl.eglGetConfigAttrib(display, c, 0x3025, v) ? v[0] : 0;
        int ss = egl.eglGetConfigAttrib(display, c, 0x3026, v) ? v[0] : 0;
        if (dd < d || ss < st) continue;
        int rr = egl.eglGetConfigAttrib(display, c, 0x3024, v) ? v[0] : 0;
        int gg = egl.eglGetConfigAttrib(display, c, 0x3023, v) ? v[0] : 0;
        int bb = egl.eglGetConfigAttrib(display, c, 0x3022, v) ? v[0] : 0;
        int aa = egl.eglGetConfigAttrib(display, c, 0x3021, v) ? v[0] : 0;
        if (rr == r && gg == g && bb == b && aa == a) return c;
      }
      return configs[0];
    });
  }
  public void setEGLConfigChooser(EGLConfigChooser c) { checkRenderThreadState(); mChooser = c; }
  public void setEGLContextFactory(EGLContextFactory f) { checkRenderThreadState(); mContextFactory = f; }
  public void setEGLWindowSurfaceFactory(EGLWindowSurfaceFactory f) { checkRenderThreadState(); mSurfaceFactory = f; }
  public void setGLWrapper(GLWrapper w) { mGLWrapper = w; }
  /** DEBUG_CHECK_GL_ERROR and DEBUG_LOG_GL_CALLS wrap the renderer's GL with GLDebugHelper's wrappers */
  public void setDebugFlags(int f) { mDebugFlags = f; }
  public int getDebugFlags() { return mDebugFlags; }
  private EGLConfigChooser mChooser;
  private EGLContextFactory mContextFactory;
  private EGLWindowSurfaceFactory mSurfaceFactory;
  private GLWrapper mGLWrapper;
  private int mDebugFlags;
  private EGLConfig mConfig = CONFIG;
  private javax.microedition.khronos.opengles.GL mGL = GL;
  private javax.microedition.khronos.egl.EGLDisplay mDisplay;
  private javax.microedition.khronos.egl.EGLContext mEglContext;
  private javax.microedition.khronos.egl.EGLSurface mEglSurface;
  private java.util.ArrayList<Runnable> mFinishDrawing = new java.util.ArrayList<>();
  private void checkRenderThreadState() {
    if (mRenderer != null) throw new IllegalStateException("setRenderer has already been called for this instance.");
  }
  /** the chooser's configuration, the factories' context and surface, the wrapped GL (when the surface is made) */
  private void createEgl() {
    javax.microedition.khronos.egl.EGL10 egl = (javax.microedition.khronos.egl.EGL10) javax.microedition.khronos.egl.EGLContext.getEGL();
    mDisplay = egl.eglGetDisplay(javax.microedition.khronos.egl.EGL10.EGL_DEFAULT_DISPLAY);
    egl.eglInitialize(mDisplay, new int[2]);
    if (mChooser != null) mConfig = mChooser.chooseConfig(egl, mDisplay);
    if (mContextFactory != null) mEglContext = mContextFactory.createContext(egl, mDisplay, mConfig);
    if (mSurfaceFactory != null) mEglSurface = mSurfaceFactory.createWindowSurface(egl, mDisplay, mConfig, getHolder());
    if (mEglContext != null || mEglSurface != null) {
      egl.eglMakeCurrent(mDisplay, mEglSurface != null ? mEglSurface : javax.microedition.khronos.egl.EGL10.EGL_NO_SURFACE,
          mEglSurface != null ? mEglSurface : javax.microedition.khronos.egl.EGL10.EGL_NO_SURFACE,
          mEglContext != null ? mEglContext : egl.eglGetCurrentContext());
    }
    javax.microedition.khronos.opengles.GL gl = GL;
    if (mGLWrapper != null) gl = mGLWrapper.wrap(gl);
    if ((mDebugFlags & (DEBUG_CHECK_GL_ERROR | DEBUG_LOG_GL_CALLS)) != 0) {
      int configFlags = (mDebugFlags & DEBUG_CHECK_GL_ERROR) != 0 ? GLDebugHelper.CONFIG_CHECK_GL_ERROR : 0;
      java.io.Writer log = (mDebugFlags & DEBUG_LOG_GL_CALLS) != 0 ? new android.util.LogWriter(android.util.Log.VERBOSE, "GLSurfaceView") : null;
      gl = GLDebugHelper.wrap(gl, configFlags, log);
    }
    mGL = gl;
  }
  private void destroyEgl() {
    javax.microedition.khronos.egl.EGL10 egl = (javax.microedition.khronos.egl.EGL10) javax.microedition.khronos.egl.EGLContext.getEGL();
    if (mEglSurface != null && mSurfaceFactory != null) mSurfaceFactory.destroySurface(egl, mDisplay, mEglSurface);
    if (mEglContext != null && mContextFactory != null) mContextFactory.destroyContext(egl, mDisplay, mEglContext);
    mEglSurface = null;
    mEglContext = null;
  }
  public void setPreserveEGLContextOnPause(boolean p) {}
  public boolean getPreserveEGLContextOnPause() { return true; }
  public void setRenderMode(int m) { mRenderMode = m; if (m == RENDERMODE_CONTINUOUSLY) Windows.scheduleFrame(false); }
  public int getRenderMode() { return mRenderMode; }
  public void requestRender() { mRequestRender = true; Windows.scheduleFrame(false); }
  public void queueEvent(Runnable r) { a2w.ViewRoot.mainHandler().post(r); }
  public void onPause() { mPaused = true; }
  public void onResume() { mPaused = false; mRequestRender = true; Windows.scheduleFrame(false); }
  public void surfaceCreated(SurfaceHolder h) {}
  public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {}
  public void surfaceDestroyed(SurfaceHolder h) {}
  /** draws a frame now (the caller waits for it, as for the render thread's) */
  public void surfaceRedrawNeeded(SurfaceHolder h) {
    mRequestRender = true;
    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) onFrame(android.os.SystemClock.uptimeMillis());
    else Windows.scheduleFrame(false);
  }
  /** a frame is requested; the callback runs once it is drawn */
  public void surfaceRedrawNeededAsync(SurfaceHolder h, Runnable finishDrawing) {
    mFinishDrawing.add(finishDrawing);
    requestRender();
  }
  @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); mAttached = true; if (mRenderer != null) Windows.addFrameClient(this); }
  @Override protected void onDetachedFromWindow() {
    mAttached = false;
    Windows.removeFrameClient(this);
    if (mCreated) { destroyEgl(); mCreated = false; mSurfaceW = mSurfaceH = -1; }
    super.onDetachedFromWindow();
  }

  /** Windows.FrameClient: render one frame; true while continuous rendering wants more frames */
  public boolean onFrame(long now) {
    if (mRenderer == null || mPaused) return false;
    int w = getWidth(), h = getHeight();
    if (w <= 0 || h <= 0) return true;
    getLocationOnScreen(mLoc);
    if (mLoc[0] != mPlaceX || mLoc[1] != mPlaceY || w != mSurfaceW || h != mSurfaceH) {
      mPlaceX = mLoc[0]; mPlaceY = mLoc[1];
      a2w.Host.glPlace(mPlaceX, mPlaceY, w, h);
    }
    if (!mCreated) {
      mCreated = true;
      createEgl();
      mRenderer.onSurfaceCreated((GL10) mGL, mConfig);
    }
    if (w != mSurfaceW || h != mSurfaceH) {
      mSurfaceW = w; mSurfaceH = h;
      mRenderer.onSurfaceChanged((GL10) mGL, w, h);
      mRequestRender = true;
    }
    if (mRenderMode == RENDERMODE_CONTINUOUSLY && !a2w.Host.frameDue(now)) return true;
    if (mRenderMode == RENDERMODE_CONTINUOUSLY || mRequestRender) {
      mRequestRender = false;
      mRenderer.onDrawFrame((GL10) mGL);
      if (!mFinishDrawing.isEmpty()) {
        java.util.ArrayList<Runnable> done = mFinishDrawing;
        mFinishDrawing = new java.util.ArrayList<>();
        for (Runnable r : done) r.run();
      }
    }
    return mRenderMode == RENDERMODE_CONTINUOUSLY;
  }
}

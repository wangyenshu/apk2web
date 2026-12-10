package android.graphics;

import android.view.Surface;
import java.util.concurrent.Executor;

/**
 * Renders a content RenderNode into a Surface: each frame request syncs the node and draws it on the surface's canvas
 * (cleared to transparent unless opaque, then posted), as HWUI's render thread does. Frames are drawn when requested;
 * a frame commit callback runs once the frame is posted. Light source geometry and alpha are kept (the runtime's
 * RenderNodes draw no shadows).
 */
public class HardwareRenderer {
  public static final int SYNC_OK = 0;
  public static final int SYNC_REDRAW_REQUESTED = 1 << 0;
  public static final int SYNC_LOST_SURFACE_REWARD_IF_FOUND = 1 << 1;
  public static final int SYNC_CONTEXT_IS_STOPPED = 1 << 2;
  public static final int SYNC_FRAME_DROPPED = 1 << 3;
  private static boolean sDrawingEnabled = true;

  private final RenderNode mRootNode;
  private RenderNode mContent;
  private Surface mSurface;
  private boolean mOpaque = true, mStopped, mDestroyed;
  private String mName = "HardwareRenderer";
  private float mLightX, mLightY, mLightZ, mLightRadius, mAmbientShadowAlpha, mSpotShadowAlpha;
  private final FrameRenderRequest mRenderRequest = new FrameRenderRequest();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public HardwareRenderer(a2w.Hidden hidden) { this(); }
  public HardwareRenderer() {
    mRootNode = new RenderNode("rootNode");
    mRootNode.setClipToBounds(false);
  }

  public void destroy() {
    mDestroyed = true;
    mSurface = null;
  }
  public void setName(String name) { mName = name; }

  public void setLightSourceGeometry(float lightX, float lightY, float lightZ, float lightRadius) {
    validateFinite(lightX, "lightX");
    validateFinite(lightY, "lightY");
    validatePositive(lightZ, "lightZ");
    validatePositive(lightRadius, "lightRadius");
    mLightX = lightX; mLightY = lightY; mLightZ = lightZ; mLightRadius = lightRadius;
  }
  public void setLightSourceAlpha(float ambientShadowAlpha, float spotShadowAlpha) {
    validateAlpha(ambientShadowAlpha, "ambientShadowAlpha");
    validateAlpha(spotShadowAlpha, "spotShadowAlpha");
    mAmbientShadowAlpha = ambientShadowAlpha; mSpotShadowAlpha = spotShadowAlpha;
  }

  public void setContentRoot(RenderNode content) { mContent = content; }

  public void setSurface(Surface surface) { setSurface(surface, false); }
  /** @hide */
  public void setSurface(Surface surface, boolean discardBuffer) {
    if (surface != null && !surface.isValid()) throw new IllegalArgumentException("Surface is invalid. surface.isValid() == false.");
    mSurface = surface;
  }

  public FrameRenderRequest createRenderRequest() {
    mRenderRequest.reset();
    return mRenderRequest;
  }

  public void clearContent() { mContent = null; }
  public void setOpaque(boolean opaque) { mOpaque = opaque; }
  public boolean isOpaque() { return mOpaque; }
  public void start() { mStopped = false; }
  public void stop() { mStopped = true; }
  public void notifyFramePending() { }
  public static void setDrawingEnabled(boolean drawingEnabled) { sDrawingEnabled = drawingEnabled; }
  public static boolean isDrawingEnabled() { return sDrawingEnabled; }

  /** a frame: the content drawn on the surface */
  private int syncAndDrawFrame() {
    if (mStopped || mDestroyed) return SYNC_CONTEXT_IS_STOPPED;
    Surface s = mSurface;
    if (s == null || !s.isValid()) return SYNC_LOST_SURFACE_REWARD_IF_FOUND;
    if (!sDrawingEnabled) return SYNC_FRAME_DROPPED;
    Canvas c;
    try {
      c = s.lockHardwareCanvas();
    } catch (RuntimeException e) {
      return SYNC_LOST_SURFACE_REWARD_IF_FOUND;
    }
    if (c == null) return SYNC_LOST_SURFACE_REWARD_IF_FOUND;
    try {
      if (!mOpaque) c.drawColor(0, PorterDuff.Mode.CLEAR);
      RenderNode content = mContent;
      if (content != null) c.drawRenderNode(content);
    } finally {
      s.unlockCanvasAndPost(c);
    }
    return SYNC_OK;
  }

  /** what a frame is drawn with */
  public final class FrameRenderRequest {
    private boolean mWaitForPresent;
    private long mVsyncTime;
    private Executor mCommitExecutor;
    private Runnable mCommitCallback;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public FrameRenderRequest(a2w.Hidden hidden) { }
    private FrameRenderRequest() { }

    private void reset() {
      mWaitForPresent = false;
      mCommitExecutor = null;
      mCommitCallback = null;
      mVsyncTime = android.view.animation.AnimationUtils.currentAnimationTimeMillis() * 1_000_000L;
    }
    public FrameRenderRequest setVsyncTime(long vsyncTime) { mVsyncTime = vsyncTime; return this; }
    public FrameRenderRequest setFrameCommitCallback(Executor executor, Runnable frameCommitCallback) {
      mCommitExecutor = executor;
      mCommitCallback = frameCommitCallback;
      return this;
    }
    public FrameRenderRequest setWaitForPresent(boolean shouldWait) { mWaitForPresent = shouldWait; return this; }
    public int syncAndDraw() {
      int result = syncAndDrawFrame();
      Executor e = mCommitExecutor;
      Runnable r = mCommitCallback;
      mCommitExecutor = null;
      mCommitCallback = null;
      if (e != null && r != null) e.execute(r);   // (the frame is committed or dropped: the callback runs either way)
      return result;
    }
  }

  private static void validateAlpha(float alpha, String argumentName) {
    if (!(alpha >= 0.0f && alpha <= 1.0f)) {
      throw new IllegalArgumentException(argumentName + " must be a valid alpha, " + alpha + " is not in the range of 0.0f to 1.0f");
    }
  }
  private static void validateFinite(float f, String argumentName) {
    if (!Float.isFinite(f)) throw new IllegalArgumentException(argumentName + " must be finite, given=" + f);
  }
  private static void validatePositive(float f, String argumentName) {
    if (!(Float.isFinite(f) && f >= 0.0f)) throw new IllegalArgumentException(argumentName + " must be a finite positive, given=" + f);
  }
}

package android.media.effect;

import android.opengl.EGL14;
import android.opengl.EGLContext;
import android.opengl.GLES20;

/**
 * The GL context effects run in (AOSP's: made in the current context, whose framebuffer, program and array buffer
 * bindings an effect restores after drawing).
 */
public class EffectContext {
  private static final int GL_STATE_FBO = 0, GL_STATE_PROGRAM = 1, GL_STATE_ARRAYBUFFER = 2, GL_STATE_COUNT = 3;
  private final EffectFactory mFactory;
  private final int[] mOldState = new int[GL_STATE_COUNT];
  private EGLContext mGlContext;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EffectContext(a2w.Hidden hidden) { mFactory = new EffectFactory(this); }
  private EffectContext() { mFactory = new EffectFactory(this); }

  public static EffectContext createWithCurrentGlContext() {
    EffectContext result = new EffectContext();
    EGLContext current = EGL14.eglGetCurrentContext();
    if (current == null || current.equals(EGL14.EGL_NO_CONTEXT)) {
      throw new RuntimeException("Attempting to initialize EffectContext with no active GL context!");
    }
    result.mGlContext = current;
    return result;
  }

  public EffectFactory getFactory() { return mFactory; }

  /** the context's resources go (its effects should be released first, as on a device) */
  public void release() { mGlContext = null; }

  final void assertValidGLState() {
    EGLContext current = EGL14.eglGetCurrentContext();
    boolean any = current != null && !current.equals(EGL14.EGL_NO_CONTEXT);
    if (mGlContext == null || !any || !mGlContext.equals(current)) {
      if (any) throw new RuntimeException("Applying effect in wrong GL context!");
      throw new RuntimeException("Attempting to apply effect without valid GL context!");
    }
  }

  final void saveGLState() {
    GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, mOldState, GL_STATE_FBO);
    GLES20.glGetIntegerv(GLES20.GL_CURRENT_PROGRAM, mOldState, GL_STATE_PROGRAM);
    GLES20.glGetIntegerv(GLES20.GL_ARRAY_BUFFER_BINDING, mOldState, GL_STATE_ARRAYBUFFER);
  }

  final void restoreGLState() {
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, mOldState[GL_STATE_FBO]);
    GLES20.glUseProgram(mOldState[GL_STATE_PROGRAM]);
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, mOldState[GL_STATE_ARRAYBUFFER]);
  }
}

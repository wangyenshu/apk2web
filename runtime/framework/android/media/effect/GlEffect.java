package android.media.effect;

import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;

/**
 * @hide An effect drawn with GLES 2 in the current context, as AOSP's filter framework (filterfw) runs its image
 * filters: each pass is a fragment program (AOSP's filters' shaders) drawing a quad from its input textures
 * ({@code tex_sampler_N}) into a texture through a framebuffer, with filterfw's vertex shader, source region (texture
 * coordinates) and target region. The result goes to the output texture, which is (re)allocated at the result's size;
 * the framebuffer, program and array buffer bindings are restored afterwards (EffectContext).
 */
public abstract class GlEffect extends Effect {
  private final EffectContext mContext;
  private final String mName;
  private EffectUpdateListener mListener;
  private boolean mReleased;
  private int mFramebuffer, mQuadBuffer, mTemp;
  private final HashMap<String, Shader> mShaders = new HashMap<>();
  private final java.util.ArrayList<Shader> mOwnShaders = new java.util.ArrayList<>();
  private Shader mCopy;

  protected GlEffect(EffectContext context, String name) {
    mContext = context;
    mName = name;
  }

  @Override public String getName() { return mName; }

  @Override public void setUpdateListener(EffectUpdateListener listener) { mListener = listener; }
  protected EffectUpdateListener updateListener() { return mListener; }

  @Override public void setParameter(String parameterKey, Object value) {
    if (!onParameter(parameterKey, value)) {
      throw new IllegalArgumentException("Unknown input port '" + parameterKey + "' on filter '" + filterName() + "' (" + filterName() + ")!");
    }
  }
  /** the filter's parameter (its field port), or false: no such parameter */
  protected abstract boolean onParameter(String key, Object value);
  /** the AOSP filter's name, for messages */
  protected String filterName() { return getClass().getSimpleName().replace("Effect", "Filter"); }

  @Override public void apply(int inputTexId, int width, int height, int outputTexId) {
    if (mReleased) throw new IllegalStateException("The effect " + mName + " has been released");
    mContext.assertValidGLState();
    mContext.saveGLState();
    try {
      if (mFramebuffer == 0) {
        int[] ids = new int[1];
        GLES20.glGenFramebuffers(1, ids, 0);
        mFramebuffer = ids[0];
        GLES20.glGenBuffers(1, ids, 0);
        mQuadBuffer = ids[0];
        GLES20.glGenTextures(1, ids, 0);
        mTemp = ids[0];
      }
      int[] size = outputSize(width, height);
      // the filter's result in a texture of its own (the input may be the output), then copied to the output
      allocate(mTemp, size[0], size[1]);
      process(inputTexId, width, height, mTemp, size[0], size[1]);
      allocate(outputTexId, size[0], size[1]);
      if (mCopy == null) mCopy = newShader(null);
      mCopy.draw(new int[] {mTemp}, outputTexId, size[0], size[1]);
    } finally {
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
      mContext.restoreGLState();
    }
  }

  /** the result's size (the input's, unless the effect crops or rotates) */
  protected int[] outputSize(int width, int height) { return new int[] {width, height}; }

  /** the filter: the input texture to the output (allocated at the result's size) */
  protected abstract void process(int input, int width, int height, int output, int outWidth, int outHeight);

  @Override public void release() {
    if (mReleased) return;
    mReleased = true;
    for (Shader s : mShaders.values()) if (s.mProgram != 0) GLES20.glDeleteProgram(s.mProgram);
    for (Shader s : mOwnShaders) if (s.mProgram != 0) GLES20.glDeleteProgram(s.mProgram);
    mShaders.clear();
    mOwnShaders.clear();
    if (mFramebuffer != 0) {
      GLES20.glDeleteFramebuffers(1, new int[] {mFramebuffer}, 0);
      GLES20.glDeleteBuffers(1, new int[] {mQuadBuffer}, 0);
      GLES20.glDeleteTextures(1, new int[] {mTemp}, 0);
      mFramebuffer = 0;
    }
    onRelease();
  }
  protected void onRelease() {}

  // ---------------------------------------------------------------- filterfw's pieces

  /** a texture of the size, RGBA */
  protected static void allocate(int tex, int width, int height) {
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex);
    GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
    params();
  }
  private static void params() {
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
  }
  /** a new texture (Frame.setInts: each int's low byte is red) */
  protected static int texture(int width, int height, int[] rgba) {
    int[] id = new int[1];
    GLES20.glGenTextures(1, id, 0);
    ByteBuffer b = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN);
    for (int i = 0; i < width * height; i++) b.putInt(rgba[i]);
    b.position(0);
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
    GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, b);
    params();
    return id[0];
  }
  /** a new texture from a bitmap (Frame.setBitmap) */
  protected static int texture(Bitmap bitmap) {
    int[] id = new int[1];
    GLES20.glGenTextures(1, id, 0);
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
    params();
    return id[0];
  }
  protected static void delete(int tex) { if (tex != 0) GLES20.glDeleteTextures(1, new int[] {tex}, 0); }

  /** the texture's pixels (Frame.getInts: each int's low byte is red) */
  protected int[] pixels(int tex, int width, int height) {
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, mFramebuffer);
    GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex, 0);
    ByteBuffer b = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN);
    GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, b);
    int[] out = new int[width * height];
    b.position(0);
    for (int i = 0; i < out.length; i++) out[i] = b.getInt();
    return out;
  }

  private static final String VERTEX =
      "attribute vec4 a_position;\n"
      + "attribute vec2 a_texcoord;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  gl_Position = a_position;\n"
      + "  v_texcoord = a_texcoord;\n"
      + "}\n";
  private static final String IDENTITY =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  gl_FragColor = texture2D(tex_sampler_0, v_texcoord);\n"
      + "}\n";

  /** the effect's program for a fragment shader (null: filterfw's identity program) */
  protected Shader shader(String fragment) {
    String key = fragment == null ? IDENTITY : fragment;
    Shader s = mShaders.get(key);
    if (s == null) mShaders.put(key, s = new Shader(key));
    return s;
  }

  /** a program of its own (its regions are the caller's), for a fragment shader (null: the identity program) */
  protected Shader newShader(String fragment) {
    Shader s = new Shader(fragment == null ? IDENTITY : fragment);
    mOwnShaders.add(s);
    return s;
  }

  /** filterfw's tile_size port, which the page ignores (programs draw whole frames) */
  protected static boolean tileSize(String key, Object value) {
    if (!"tile_size".equals(key)) return false;
    intValue(key, value);
    return true;
  }

  /** a program (filterfw's ShaderProgram): uniforms, source and target regions, drawing into a texture */
  protected final class Shader {
    final int mProgram;
    private final HashMap<String, float[]> mValues = new HashMap<>();
    /** the quads' corners (x0 y0 .. x3 y3): where the texture is read, where it is drawn (0 to 1 each way) */
    private float[] mSource = {0, 0, 1, 0, 0, 1, 1, 1}, mTarget = {0, 0, 1, 0, 0, 1, 1, 1};
    private boolean mClears;

    Shader(String fragment) {
      int vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX), fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment);
      mProgram = GLES20.glCreateProgram();
      GLES20.glAttachShader(mProgram, vs);
      GLES20.glAttachShader(mProgram, fs);
      GLES20.glBindAttribLocation(mProgram, 0, "a_position");
      GLES20.glBindAttribLocation(mProgram, 1, "a_texcoord");
      GLES20.glLinkProgram(mProgram);
      int[] ok = new int[1];
      GLES20.glGetProgramiv(mProgram, GLES20.GL_LINK_STATUS, ok, 0);
      GLES20.glDeleteShader(vs);
      GLES20.glDeleteShader(fs);
      if (ok[0] == 0) throw new RuntimeException("Could not link program: " + GLES20.glGetProgramInfoLog(mProgram));
    }
    private int compile(int type, String src) {
      int s = GLES20.glCreateShader(type);
      GLES20.glShaderSource(s, src);
      GLES20.glCompileShader(s);
      int[] ok = new int[1];
      GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
      if (ok[0] == 0) throw new RuntimeException("Could not compile shader: " + GLES20.glGetShaderInfoLog(s));
      return s;
    }

    /** setHostValue: a float, a vec2/vec3/vec4 or a mat3 (9 floats, by columns) */
    public Shader set(String name, float... value) { mValues.put(name, value.clone()); return this; }
    public Shader setSourceRect(float x, float y, float w, float h) { mSource = new float[] {x, y, x + w, y, x, y + h, x + w, y + h}; return this; }
    public Shader setSourceRegion(float[] quad) { mSource = quad.clone(); return this; }
    public Shader setTargetRegion(float[] quad) { mTarget = quad.clone(); return this; }
    public Shader setClearsOutput(boolean clears) { mClears = clears; return this; }

    /** draws the inputs (tex_sampler_0, 1...) into the output texture, of the size */
    public void draw(int[] inputs, int output, int width, int height) {
      GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, mFramebuffer);
      GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, output, 0);
      GLES20.glViewport(0, 0, width, height);
      GLES20.glDisable(GLES20.GL_BLEND);
      GLES20.glDisable(GLES20.GL_DEPTH_TEST);
      GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
      GLES20.glDisable(GLES20.GL_CULL_FACE);
      if (mClears) {
        GLES20.glClearColor(0, 0, 0, 0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
      }
      GLES20.glUseProgram(mProgram);
      for (int i = 0; i < inputs.length; i++) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + i);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, inputs[i]);
        params();
        int loc = GLES20.glGetUniformLocation(mProgram, "tex_sampler_" + i);
        if (loc >= 0) GLES20.glUniform1i(loc, i);
      }
      for (java.util.Map.Entry<String, float[]> e : mValues.entrySet()) {
        int loc = GLES20.glGetUniformLocation(mProgram, e.getKey());
        if (loc < 0) continue;
        float[] v = e.getValue();
        switch (v.length) {
          case 1: GLES20.glUniform1f(loc, v[0]); break;
          case 2: GLES20.glUniform2fv(loc, 1, v, 0); break;
          case 3: GLES20.glUniform3fv(loc, 1, v, 0); break;
          case 4: GLES20.glUniform4fv(loc, 1, v, 0); break;
          case 9: GLES20.glUniformMatrix3fv(loc, 1, false, v, 0); break;
          default: GLES20.glUniform1fv(loc, v.length, v, 0); break;
        }
      }
      // the quad: target corners in clip space, source corners as texture coordinates
      float[] quad = new float[16];
      for (int i = 0; i < 4; i++) {
        quad[i * 4] = mTarget[i * 2] * 2 - 1;
        quad[i * 4 + 1] = mTarget[i * 2 + 1] * 2 - 1;
        quad[i * 4 + 2] = mSource[i * 2];
        quad[i * 4 + 3] = mSource[i * 2 + 1];
      }
      FloatBuffer fb = ByteBuffer.allocateDirect(quad.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
      fb.put(quad).position(0);
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, mQuadBuffer);
      GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, quad.length * 4, fb, GLES20.GL_DYNAMIC_DRAW);
      GLES20.glEnableVertexAttribArray(0);
      GLES20.glEnableVertexAttribArray(1);
      GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 16, 0);
      GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, 16, 8);
      GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
      GLES20.glDisableVertexAttribArray(0);
      GLES20.glDisableVertexAttribArray(1);
    }
  }

  // ---------------------------------------------------------------- parameter values (filterfw's field ports)

  protected static float floatValue(String key, Object v) {
    if (v instanceof Float || v instanceof Integer || v instanceof Short || v instanceof Byte || v instanceof Long) return ((Number) v).floatValue();
    throw badType(key, v, "float");
  }
  protected static int intValue(String key, Object v) {
    if (v instanceof Integer || v instanceof Short || v instanceof Byte) return ((Number) v).intValue();
    throw badType(key, v, "int");
  }
  protected static boolean boolValue(String key, Object v) {
    if (v instanceof Boolean) return (Boolean) v;
    throw badType(key, v, "boolean");
  }
  private static IllegalArgumentException badType(String key, Object v, String type) {
    return new IllegalArgumentException("Can not set " + type + " field " + key + " to " + (v == null ? "null" : v.getClass().getName()));
  }

  /** the aspect ratio's scale for vignettes (Documentary, Lomoish, Fisheye, Vignette) */
  protected static float[] aspect(int width, int height) {
    return width > height ? new float[] {1f, (float) height / width} : new float[] {(float) width / height, 1f};
  }
}

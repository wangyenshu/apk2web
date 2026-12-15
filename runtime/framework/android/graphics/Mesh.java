package android.graphics;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.nio.ShortBuffer;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int16Array;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * android.graphics.Mesh: vertices (copied from the buffer, as the platform copies them to a CPU-side buffer), optional
 * 16-bit indices and the uniform values of its MeshSpecification's program, drawn by Canvas.drawMesh.
 */
public class Mesh {
  public static final int TRIANGLES = 0;
  public static final int TRIANGLE_STRIP = 1;

  final MeshSpecification spec;
  final int mode;
  final byte[] vertices;
  final int vertexCount;
  final short[] indices;
  final RectF bounds;
  final AgslUniforms uniforms;

  public Mesh(MeshSpecification meshSpec, int mode, Buffer vertexBuffer, int vertexCount, RectF bounds) {
    this(meshSpec, mode, vertexBuffer, vertexCount, null, bounds, false);
  }
  public Mesh(MeshSpecification meshSpec, int mode, Buffer vertexBuffer, int vertexCount, ShortBuffer indexBuffer, RectF bounds) {
    this(meshSpec, mode, vertexBuffer, vertexCount, indexBuffer, bounds, true);
  }
  private Mesh(MeshSpecification meshSpec, int mode, Buffer vertexBuffer, int vertexCount, ShortBuffer indexBuffer, RectF bounds,
      boolean indexed) {
    if (mode != TRIANGLES && mode != TRIANGLE_STRIP) throw new IllegalArgumentException("Invalid value passed in for mode parameter");
    if (indexed && indexBuffer == null) throw new NullPointerException();
    String name = mode == TRIANGLES ? "triangles" : "triangle-strip";
    long size = (long) meshSpec.stride * vertexCount;
    byte[] data = bytes(vertexBuffer);
    if (data.length == 0) throw new IllegalArgumentException("VertexBuffer is required.");
    if (vertexCount < 0 || size > data.length) {
      throw new IllegalArgumentException("The vertex buffer offset and vertex count reads beyond the end of the vertex buffer.");
    }
    short[] idx = null;
    if (indexed) {
      int count = indexBuffer.capacity() - indexBuffer.position();
      if (count < 3) throw new IllegalArgumentException(name + " mode requires at least 3 indices but index count is " + count + ".");
      idx = new short[count];
      indexBuffer.duplicate().get(idx);
    } else if (vertexCount < 3) {
      throw new IllegalArgumentException(name + " mode requires at least 3 vertices but vertex count is " + vertexCount + ".");
    }
    this.spec = meshSpec;
    this.mode = mode;
    this.vertices = java.util.Arrays.copyOf(data, (int) size);
    this.vertexCount = vertexCount;
    this.indices = idx;
    this.bounds = new RectF(bounds);
    this.uniforms = meshSpec.uniforms.copy();
  }

  /** a buffer's elements from its position, as the bytes a native buffer of them holds (little-endian) */
  private static byte[] bytes(Buffer b) {
    if (b instanceof ByteBuffer) {
      ByteBuffer d = ((ByteBuffer) b).duplicate();
      byte[] r = new byte[d.remaining()];
      d.get(r);
      return r;
    }
    int n = b.remaining();
    ByteBuffer out;
    if (b instanceof FloatBuffer) {
      FloatBuffer f = ((FloatBuffer) b).duplicate();
      out = ByteBuffer.allocate(n * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      while (f.hasRemaining()) out.putFloat(f.get());
    } else if (b instanceof IntBuffer) {
      IntBuffer f = ((IntBuffer) b).duplicate();
      out = ByteBuffer.allocate(n * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      while (f.hasRemaining()) out.putInt(f.get());
    } else if (b instanceof ShortBuffer) {
      ShortBuffer f = ((ShortBuffer) b).duplicate();
      out = ByteBuffer.allocate(n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      while (f.hasRemaining()) out.putShort(f.get());
    } else if (b instanceof CharBuffer) {
      CharBuffer f = ((CharBuffer) b).duplicate();
      out = ByteBuffer.allocate(n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      while (f.hasRemaining()) out.putChar(f.get());
    } else if (b instanceof LongBuffer) {
      LongBuffer f = ((LongBuffer) b).duplicate();
      out = ByteBuffer.allocate(n * 8).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      while (f.hasRemaining()) out.putLong(f.get());
    } else if (b instanceof DoubleBuffer) {
      DoubleBuffer f = ((DoubleBuffer) b).duplicate();
      out = ByteBuffer.allocate(n * 8).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      while (f.hasRemaining()) out.putDouble(f.get());
    } else {
      throw new IllegalArgumentException("unsupported buffer type");
    }
    return out.array();
  }

  public void setColorUniform(String uniformName, int color) { uniforms.color(uniformName, color); }
  public void setColorUniform(String uniformName, long color) { uniforms.color(uniformName, color); }
  public void setColorUniform(String uniformName, Color color) { uniforms.color(uniformName, color); }
  public void setFloatUniform(String uniformName, float value) { uniforms.floats(uniformName, value, 0, 0, 0, 1); }
  public void setFloatUniform(String uniformName, float value1, float value2) { uniforms.floats(uniformName, value1, value2, 0, 0, 2); }
  public void setFloatUniform(String uniformName, float value1, float value2, float value3) {
    uniforms.floats(uniformName, value1, value2, value3, 0, 3);
  }
  public void setFloatUniform(String uniformName, float value1, float value2, float value3, float value4) {
    uniforms.floats(uniformName, value1, value2, value3, value4, 4);
  }
  public void setFloatUniform(String uniformName, float[] values) { uniforms.floats(uniformName, values, false); }
  public void setIntUniform(String uniformName, int value) { uniforms.ints(uniformName, value, 0, 0, 0, 1); }
  public void setIntUniform(String uniformName, int value1, int value2) { uniforms.ints(uniformName, value1, value2, 0, 0, 2); }
  public void setIntUniform(String uniformName, int value1, int value2, int value3) {
    uniforms.ints(uniformName, value1, value2, value3, 0, 3);
  }
  public void setIntUniform(String uniformName, int value1, int value2, int value3, int value4) {
    uniforms.ints(uniformName, value1, value2, value3, value4, 4);
  }
  public void setIntUniform(String uniformName, int[] values) { uniforms.ints(uniformName, values); }

  /** Skia's blend mode order (the page's blend function numbers them so) */
  private static final java.util.List<String> MODES = java.util.Arrays.asList("CLEAR", "SRC", "DST", "SRC_OVER", "DST_OVER",
      "SRC_IN", "DST_IN", "SRC_OUT", "DST_OUT", "SRC_ATOP", "DST_ATOP", "XOR", "PLUS", "MODULATE", "SCREEN", "OVERLAY", "DARKEN",
      "LIGHTEN", "COLOR_DODGE", "COLOR_BURN", "HARD_LIGHT", "SOFT_LIGHT", "DIFFERENCE", "EXCLUSION", "MULTIPLY", "HUE",
      "SATURATION", "COLOR", "LUMINOSITY");
  /** draws on the page's canvas context with the paint (Canvas.drawMesh): the mesh's color is blended with the paint's */
  void draw(JSObject ctx, BlendMode blendMode, Paint paint) {
    if (spec.program < 0) return;
    int m = MODES.indexOf((blendMode == null ? BlendMode.MODULATE : blendMode).name());
    draw(ctx, spec.program, Int8Array.copyFromJavaArray(vertices), vertexCount,
        indices == null ? null : Int16Array.copyFromJavaArray(indices), mode, uniforms.js(), m, paint.js());
  }
  @JSBody(params = {"c", "id", "bytes", "count", "indices", "mode", "u", "blend", "p"},
      script = "if (globalThis.HW && HW.meshDraw) HW.meshDraw(c, id, bytes, count, indices, mode, u, blend, p);")
  private static native void draw(JSObject c, int id, Int8Array bytes, int count, Int16Array indices, int mode, JSObject u, int blend,
      JSObject p);
}

package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.HardwareBufferRenderer;
import android.graphics.Matrix;
import android.graphics.Mesh;
import android.graphics.MeshSpecification;
import android.graphics.Paint;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.hardware.HardwareBuffer;
import android.util.Log;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.function.Consumer;

/** RuntimeShader (AGSL programs with uniforms and child shaders), RenderEffect's runtime shader, Mesh and drawMesh. */
final class AgslChecks {
  static final String TITLE = "RuntimeShader and Mesh: AGSL programs, uniforms, child shaders, runtime shader effects, meshes";

  static final String SPLIT = "layout(color) uniform half4 left;\n"
      + "uniform float split;\n"
      + "half4 main(float2 p) {\n"
      + "  return p.x < split ? left : half4(0, 0, 1, 1);   // blue on the right\n"
      + "}\n";
  static final String SWIZZLE = "uniform shader img;\n"
      + "half4 main(float2 p) { return img.eval(p).bgra; }\n";
  static final String MODE = "uniform int mode;\n"
      + "uniform float2 size;\n"
      + "half4 main(float2 fragCoord) {\n"
      + "  float2 uv = fragCoord / size;\n"
      + "  float one = 1;   // SkSL's int-to-float conversions\n"
      + "  if (mode == 1) return half4(0, uv.x > 0.5 ? one : 0, 0, 1);\n"
      + "  return half4(1, 0, 0, 1);\n"
      + "}\n";

  static String hex(int c) { return Integer.toHexString(c); }
  static boolean iae(Runnable r) {
    try { r.run(); return false; } catch (IllegalArgumentException e) { return true; }
  }
  static Bitmap fill(int w, int h, Shader s) {
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Paint p = new Paint();
    p.setShader(s);
    new Canvas(b).drawRect(0, 0, w, h, p);
    return b;
  }
  /** a RenderNode recorded by the callback, rendered through a HardwareBufferRenderer and read back */
  static Bitmap render(int w, int h, Consumer<RecordingCanvas> draw, RenderEffect effect) {
    RenderNode node = new RenderNode("agsl");
    node.setPosition(0, 0, w, h);
    if (effect != null) node.setRenderEffect(effect);
    RecordingCanvas rc = node.beginRecording();
    draw.accept(rc);
    node.endRecording();
    HardwareBuffer hb = HardwareBuffer.create(w, h, HardwareBuffer.RGBA_8888, 1,
        HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE | HardwareBuffer.USAGE_GPU_COLOR_OUTPUT);
    HardwareBufferRenderer r = new HardwareBufferRenderer(hb);
    r.setContentRoot(node);
    r.obtainRenderRequest().draw(Runnable::run, res -> { });
    Bitmap out = Bitmap.wrapHardwareBuffer(hb, null).copy(Bitmap.Config.ARGB_8888, false);
    r.close();
    return out;
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      // uniforms: a color one and a float, read where they are declared
      RuntimeShader split = new RuntimeShader(SPLIT);
      split.setColorUniform("left", Color.RED);
      split.setFloatUniform("split", 20f);
      Bitmap s1 = fill(40, 10, split);
      boolean uniforms = s1.getPixel(5, 5) == Color.RED && s1.getPixel(35, 5) == Color.BLUE;
      b.append(uniforms ? " uniforms" : " uniforms?" + hex(s1.getPixel(5, 5)) + "/" + hex(s1.getPixel(35, 5)));

      // the local matrix moves the program's coordinates; a uniform change re-renders
      split.setLocalMatrix(new Matrix() {{ setTranslate(10, 0); }});
      split.setColorUniform("left", Color.GREEN);
      Bitmap s2 = fill(40, 10, split);
      boolean local = s2.getPixel(25, 5) == Color.GREEN && s2.getPixel(35, 5) == Color.BLUE;
      b.append(local ? " local" : " local?" + hex(s2.getPixel(25, 5)) + "/" + hex(s2.getPixel(35, 5)));

      // the builder's checks
      boolean checks = iae(() -> split.setFloatUniform("missing", 1f))
          && iae(() -> split.setFloatUniform("left", 1f, 0f, 0f, 1f))       // a color uniform
          && iae(() -> split.setColorUniform("split", Color.RED))           // not a color uniform
          && iae(() -> split.setFloatUniform("split", 1f, 2f))              // the size
          && iae(() -> split.setIntUniform("split", 1))                     // not an int
          && iae(() -> split.setInputShader("img", new BitmapShader(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888),
              Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)))
          && iae(() -> new RuntimeShader("half4 notMain(float2 p) { return half4(1); }"))
          && iae(() -> new RuntimeShader("half4 main(float2 p) { return undefinedThing; }"));
      boolean npe = false;
      try { new RuntimeShader(null); } catch (NullPointerException e) { npe = true; }
      checks &= npe;
      b.append(checks ? " checks" : " checks?");

      // int and float2 uniforms, int literals where floats are wanted
      RuntimeShader mode = new RuntimeShader(MODE);
      mode.setIntUniform("mode", 1);
      mode.setFloatUniform("size", 40f, 10f);
      Bitmap s3 = fill(40, 10, mode);
      boolean ints = s3.getPixel(5, 5) == Color.BLACK && s3.getPixel(35, 5) == Color.GREEN;
      b.append(ints ? " ints" : " ints?" + hex(s3.getPixel(5, 5)) + "/" + hex(s3.getPixel(35, 5)));

      // a child shader sampled with eval()
      Bitmap red = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
      red.eraseColor(Color.RED);
      RuntimeShader swizzle = new RuntimeShader(SWIZZLE);
      swizzle.setInputShader("img", new BitmapShader(red, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
      Bitmap s4 = fill(8, 8, swizzle);
      boolean child = s4.getPixel(4, 4) == Color.BLUE;
      b.append(child ? " child" : " child?" + hex(s4.getPixel(4, 4)));

      // a runtime shader effect: the node's content is the named child
      RuntimeShader gbra = new RuntimeShader("uniform shader content;\nhalf4 main(float2 p) { return content.eval(p).gbra; }\n");
      Bitmap s5 = render(10, 10, c -> c.drawColor(Color.GREEN), RenderEffect.createRuntimeShaderEffect(gbra, "content"));
      boolean effect = s5.getPixel(5, 5) == Color.RED;
      b.append(effect ? " effect" : " effect?" + hex(s5.getPixel(5, 5)));

      // a mesh: a triangle in the paint's color (the mesh's white MODULATEd), and a uniform color with DST
      MeshSpecification.Attribute[] attrs = {new MeshSpecification.Attribute(MeshSpecification.TYPE_FLOAT2, 0, "position")};
      MeshSpecification.Varying[] vary = {new MeshSpecification.Varying(MeshSpecification.TYPE_FLOAT2, "uv")};
      String vs = "Varyings main(const Attributes attributes) {\n"
          + "  Varyings v;\n  v.position = attributes.position;\n  v.uv = attributes.position / 20;\n  return v;\n}\n";
      String fs = "uniform float4 tint;\n"
          + "float2 main(const Varyings varyings, out float4 color) {\n"
          + "  color = tint;\n  return varyings.position;\n}\n";
      MeshSpecification spec = MeshSpecification.make(attrs, 8, vary, vs, fs);
      FloatBuffer tri = ByteBuffer.allocateDirect(6 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
      tri.put(new float[] {0, 0, 20, 0, 0, 20}).rewind();
      Mesh m1 = new Mesh(spec, Mesh.TRIANGLES, tri, 3, new RectF(0, 0, 20, 20));
      m1.setFloatUniform("tint", 1, 1, 1, 1);
      Paint green = new Paint();
      green.setColor(Color.GREEN);
      Bitmap s6 = render(20, 20, c -> c.drawMesh(m1, null, green), null);
      boolean mesh = s6.getPixel(3, 3) == Color.GREEN && s6.getPixel(17, 17) == 0;
      b.append(mesh ? " mesh" : " mesh?" + hex(s6.getPixel(3, 3)) + "/" + hex(s6.getPixel(17, 17)));

      // indexed: the square as two triangles, the uniform's blue kept by DST
      ByteBuffer quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder());
      quad.asFloatBuffer().put(new float[] {0, 0, 20, 0, 20, 20, 0, 20});
      ShortBuffer idx = ShortBuffer.wrap(new short[] {0, 1, 2, 0, 2, 3});
      Mesh m2 = new Mesh(spec, Mesh.TRIANGLES, quad, 4, idx, new RectF(0, 0, 20, 20));
      m2.setFloatUniform("tint", 0, 0, 1, 1);
      Bitmap s7 = render(20, 20, c -> c.drawMesh(m2, BlendMode.DST, green), null);
      boolean indexed = s7.getPixel(3, 3) == Color.BLUE && s7.getPixel(17, 17) == Color.BLUE;
      b.append(indexed ? " indexed" : " indexed?" + hex(s7.getPixel(3, 3)) + "/" + hex(s7.getPixel(17, 17)));

      // the specification's and the mesh's checks; software canvases refuse meshes
      boolean meshChecks = iae(() -> MeshSpecification.make(attrs, 6, vary, vs, fs))
          && iae(() -> MeshSpecification.make(attrs, 8, new MeshSpecification.Varying[] {
              new MeshSpecification.Varying(MeshSpecification.TYPE_FLOAT2, "position")}, vs, fs))
          && iae(() -> MeshSpecification.make(new MeshSpecification.Attribute[] {
              new MeshSpecification.Attribute(MeshSpecification.TYPE_FLOAT4, 0, "position")}, 8, vary, vs, fs))
          && iae(() -> MeshSpecification.make(attrs, 8, vary, "Varyings nope(const Attributes a) { Varyings v; return v; }", fs))
          && iae(() -> new Mesh(spec, Mesh.TRIANGLES, tri, 2, new RectF()))
          && iae(() -> new Mesh(spec, Mesh.TRIANGLES, tri, 4, new RectF()))
          && iae(() -> new Mesh(spec, 5, tri, 3, new RectF()))
          && iae(() -> m1.setFloatUniform("tint", 1f))
          && iae(() -> m1.setIntUniform("tint", 1, 1, 1, 1));
      boolean software = false;
      try { new Canvas(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)).drawMesh(m1, null, green); }
      catch (RuntimeException e) { software = !(e instanceof IllegalArgumentException); }
      meshChecks &= software && "Attribute{mType=1, mOffset=0, mName='position'}".equals(attrs[0].toString());
      b.append(meshChecks ? " meshChecks" : " meshChecks?" + software);

      t.check(TITLE, uniforms && local && checks && ints && child && effect && mesh && indexed && meshChecks, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "agsl", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}

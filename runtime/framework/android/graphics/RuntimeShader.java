package android.graphics;

import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Float32Array;

/**
 * android.graphics.RuntimeShader: an AGSL program the page translates to GLSL ES and runs with WebGL 2 (hw.js
 * agslCompile/agslStyle). The program's uniforms and child shaders are read from it when it compiles, so the
 * setters check names, types and sizes as Skia's builder does; the values and children travel with the paint.
 * Where the page has no WebGL 2 the shader compiles (its declarations are still checked) and draws with the
 * paint's color.
 */
public class RuntimeShader extends Shader {
  final int program;
  final AgslUniforms uniforms;
  final Map<String, Shader> children = new LinkedHashMap<>();
  private int changes;

  public RuntimeShader(String shader) {
    if (shader == null) throw new NullPointerException("RuntimeShader requires a non-null AGSL string");
    String json = compile(shader);
    try {
      JSONObject o = new JSONObject(json);
      if (o.has("error")) throw new IllegalArgumentException(o.getString("error"));
      program = o.optInt("id", -1);
      uniforms = new AgslUniforms(o.getJSONArray("uniforms"));
      JSONArray cs = o.getJSONArray("children");
      for (int i = 0; i < cs.length(); i++) children.put(cs.getString(i), null);
    } catch (org.json.JSONException e) {
      throw new IllegalArgumentException(e.getMessage());
    }
  }
  /** a copy sharing the program, its uniform values and children (RenderEffect's input is set on the copy) */
  RuntimeShader(RuntimeShader from) {
    program = from.program;
    uniforms = from.uniforms.copy();
    children.putAll(from.children);
    local = from.local;
  }
  /** whether the program declares a child shader with that name */
  boolean hasChild(String name) { return children.containsKey(name); }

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

  public void setInputShader(String shaderName, Shader shader) {
    if (shaderName == null) throw new NullPointerException("The shaderName parameter must not be null");
    if (shader == null) throw new NullPointerException("The shader parameter must not be null");
    if (!children.containsKey(shaderName)) throw new IllegalArgumentException("unable to find shader named " + shaderName);
    children.put(shaderName, shader);
    changes++;
  }
  /** samples the bitmap's own pixels (the page's bitmaps have no other color space or alpha form to skip) */
  public void setInputBuffer(String shaderName, BitmapShader shader) {
    if (shaderName == null) throw new NullPointerException("The shaderName parameter must not be null");
    if (shader == null) throw new NullPointerException("The shader parameter must not be null");
    setInputShader(shaderName, shader);
  }

  @Override int version() {
    int v = (gen * 961 + changes) * 31 + uniforms.changes;
    for (Shader s : children.values()) v = v * 31 + (s == null ? 0 : s.version());
    return v;
  }
  @Override JSObject js() {
    if (program < 0) return null;
    JSObject ch = AgslUniforms.newObject();
    for (Map.Entry<String, Shader> e : children.entrySet()) {
      JSObject c = e.getValue() == null ? null : e.getValue().js();
      if (c != null) AgslUniforms.put(ch, e.getKey(), c);
    }
    return runtime(localJs(), program, uniforms.js(), ch);
  }

  @JSBody(params = "src", script = "return globalThis.HW && HW.agslCompile ? HW.agslCompile(src)"
      + " : JSON.stringify({id: -1, uniforms: [], children: []});")
  private static native String compile(String src);
  @JSBody(params = {"m", "id", "u", "ch"}, script = "return {k: 7, m: m, id: id, u: u, ch: ch, tx: 0, ty: 0};")
  private static native JSObject runtime(Float32Array m, int id, JSObject u, JSObject ch);
}

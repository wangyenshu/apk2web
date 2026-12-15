package android.graphics;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.typedarrays.Int32Array;

/**
 * (not part of the API) the uniforms an AGSL program declares, as the page read them when it compiled the program,
 * and the values set on them: RuntimeShader's and Mesh's setters, with Skia's builder checks (name, int or float,
 * color or not, size).
 */
final class AgslUniforms {
  /** a uniform's GLSL type, its element count (arrays) and whether it is a layout(color) uniform */
  static final class Uniform {
    final String type;
    final int count;
    final boolean color;
    Uniform(String type, int count, boolean color) { this.type = type; this.count = count; this.color = color; }
    boolean isInt() { return type.equals("int") || type.startsWith("ivec"); }
    int values() {
      int n;
      switch (type) {
        case "float": case "int": n = 1; break;
        case "vec2": case "ivec2": n = 2; break;
        case "vec3": case "ivec3": n = 3; break;
        case "vec4": case "ivec4": case "mat2": n = 4; break;
        case "mat3": n = 9; break;
        case "mat4": n = 16; break;
        default: n = 0;
      }
      return n * count;
    }
  }

  final Map<String, Uniform> declared = new LinkedHashMap<>();
  final Map<String, float[]> floats = new HashMap<>();
  final Map<String, int[]> ints = new HashMap<>();
  int changes;

  AgslUniforms() {}
  AgslUniforms(JSONArray us) throws JSONException {
    for (int i = 0; i < us.length(); i++) {
      org.json.JSONObject u = us.getJSONObject(i);
      declared.put(u.getString("n"), new Uniform(u.getString("t"), u.optInt("c", 1), u.optBoolean("color")));
    }
  }
  AgslUniforms copy() {
    AgslUniforms c = new AgslUniforms();
    c.declared.putAll(declared);
    c.floats.putAll(floats);
    c.ints.putAll(ints);
    return c;
  }

  void color(String name, int color) { floats(name, Color.valueOf(color).getComponents(), true); }
  void color(String name, long color) {
    floats(name, Color.valueOf(color).convert(ColorSpace.get(ColorSpace.Named.EXTENDED_SRGB)).getComponents(), true);
  }
  void color(String name, Color color) {
    if (color == null) throw new NullPointerException("The color parameter must not be null");
    floats(name, color.convert(ColorSpace.get(ColorSpace.Named.EXTENDED_SRGB)).getComponents(), true);
  }
  void floats(String name, float v1, float v2, float v3, float v4, int count) {
    if (name == null) throw new NullPointerException("The uniformName parameter must not be null");
    floats(name, java.util.Arrays.copyOf(new float[] {v1, v2, v3, v4}, count), false);
  }
  void floats(String name, float[] values, boolean isColor) {
    if (name == null) throw new NullPointerException("The uniformName parameter must not be null");
    if (values == null) throw new NullPointerException("The uniform values parameter must not be null");
    Uniform u = declared.get(name);
    if (u == null) throw new IllegalArgumentException("unable to find uniform named " + name);
    if (isColor != u.color) {
      throw new IllegalArgumentException(isColor
          ? "attempting to set a non-color uniform using the setColorUniform APIs: " + name
          : "attempting to set a color uniform using the non-color specific APIs: " + name);
    }
    if (u.isInt()) throw new IllegalArgumentException("attempting to set a int uniform using the setUniform APIs: " + name);
    sizeCheck(u, values.length);
    floats.put(name, values.clone());
    changes++;
  }
  void ints(String name, int v1, int v2, int v3, int v4, int count) {
    if (name == null) throw new NullPointerException("The uniformName parameter must not be null");
    ints(name, java.util.Arrays.copyOf(new int[] {v1, v2, v3, v4}, count));
  }
  void ints(String name, int[] values) {
    if (name == null) throw new NullPointerException("The uniformName parameter must not be null");
    if (values == null) throw new NullPointerException("The uniform values parameter must not be null");
    Uniform u = declared.get(name);
    if (u == null) throw new IllegalArgumentException("unable to find uniform named " + name);
    if (!u.isInt()) throw new IllegalArgumentException("attempting to set a non-int uniform using the setIntUniform APIs: " + name);
    sizeCheck(u, values.length);
    ints.put(name, values.clone());
    changes++;
  }
  private static void sizeCheck(Uniform u, int n) {
    if (u.values() != n) {
      throw new IllegalArgumentException("mismatch in byte size for uniform [expected: " + u.values() * 4 + " actual: " + n * 4 + "]");
    }
  }

  /** the values by name, for the page */
  JSObject js() {
    JSObject o = newObject();
    for (Map.Entry<String, float[]> e : floats.entrySet()) put(o, e.getKey(), Float32Array.copyFromJavaArray(e.getValue()));
    for (Map.Entry<String, int[]> e : ints.entrySet()) put(o, e.getKey(), Int32Array.copyFromJavaArray(e.getValue()));
    return o;
  }
  @JSBody(script = "return {};")
  static native JSObject newObject();
  @JSBody(params = {"o", "k", "v"}, script = "o[k] = v;")
  static native void put(JSObject o, String k, JSObject v);
}

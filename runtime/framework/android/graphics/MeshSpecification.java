package android.graphics;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.teavm.jso.JSBody;

/**
 * android.graphics.MeshSpecification: the vertex layout and the AGSL vertex and fragment programs of a Mesh, checked
 * as SkMeshSpecification::Make checks them and compiled by the page into one WebGL 2 program (hw.js meshCompile).
 */
public class MeshSpecification {
  public static final int ALPHA_TYPE_UNKNOWN = 0;
  public static final int ALPHA_TYPE_OPAQUE = 1;
  public static final int ALPHA_TYPE_PREMULTIPLIED = 2;
  public static final int ALPHA_TYPE_UNPREMULTIPLIED = 3;
  public static final int TYPE_FLOAT = 0;
  public static final int TYPE_FLOAT2 = 1;
  public static final int TYPE_FLOAT3 = 2;
  public static final int TYPE_FLOAT4 = 3;
  public static final int TYPE_UBYTE4 = 4;

  private static final int MAX_ATTRIBUTES = 8, MAX_STRIDE = 1024, MAX_VARYINGS = 6;

  public static class Attribute {
    private final int mType;
    private final int mOffset;
    private final String mName;
    public Attribute(int type, int offset, String name) {
      mType = type;
      mOffset = offset;
      mName = name;
    }
    public int getType() { return mType; }
    public int getOffset() { return mOffset; }
    public String getName() { return mName; }
    @Override public String toString() { return "Attribute{mType=" + mType + ", mOffset=" + mOffset + ", mName='" + mName + '\'' + '}'; }
  }

  public static class Varying {
    private final int mType;
    private final String mName;
    public Varying(int type, String name) {
      mType = type;
      mName = name;
    }
    public int getType() { return mType; }
    public String getName() { return mName; }
    @Override public String toString() { return "Varying{mType=" + mType + ", mName='" + mName + '\'' + '}'; }
  }

  final int program;
  final int stride;
  final AgslUniforms uniforms;

  private MeshSpecification(int program, int stride, AgslUniforms uniforms) {
    this.program = program;
    this.stride = stride;
    this.uniforms = uniforms;
  }

  public static MeshSpecification make(Attribute[] attributes, int vertexStride, Varying[] varyings, String vertexShader,
      String fragmentShader) {
    return make(attributes, vertexStride, varyings, vertexShader, fragmentShader, ColorSpace.get(ColorSpace.Named.SRGB),
        ALPHA_TYPE_PREMULTIPLIED);
  }
  public static MeshSpecification make(Attribute[] attributes, int vertexStride, Varying[] varyings, String vertexShader,
      String fragmentShader, ColorSpace colorSpace) {
    return make(attributes, vertexStride, varyings, vertexShader, fragmentShader, colorSpace, ALPHA_TYPE_PREMULTIPLIED);
  }
  /** the color space is the one the fragment's colors are in: the page draws in sRGB, so it is not converted */
  public static MeshSpecification make(Attribute[] attributes, int vertexStride, Varying[] varyings, String vertexShader,
      String fragmentShader, ColorSpace colorSpace, int alphaType) {
    if (attributes == null || varyings == null || vertexShader == null || fragmentShader == null) throw new NullPointerException();
    if (colorSpace == null) throw new NullPointerException("colorSpace must not be null");
    String error = check(attributes, vertexStride, varyings, alphaType);
    if (error != null) throw new IllegalArgumentException(error);
    try {
      JSONObject spec = new JSONObject();
      JSONArray as = new JSONArray(), vs = new JSONArray();
      for (Attribute a : attributes) as.put(new JSONObject().put("type", a.getType()).put("offset", a.getOffset()).put("name", a.getName()));
      for (Varying v : varyings) vs.put(new JSONObject().put("type", v.getType()).put("name", v.getName()));
      spec.put("attributes", as).put("varyings", vs).put("stride", vertexStride).put("alphaType", alphaType);
      JSONObject o = new JSONObject(compile(spec.toString(), vertexShader, fragmentShader));
      if (o.has("error")) throw new IllegalArgumentException(o.getString("error"));
      return new MeshSpecification(o.optInt("id", -1), vertexStride, new AgslUniforms(o.getJSONArray("uniforms")));
    } catch (JSONException e) {
      throw new IllegalArgumentException(e.getMessage());
    }
  }

  private static int size(int type) { return type == TYPE_UBYTE4 ? 4 : 4 * (type + 1); }
  private static boolean identifier(String s) { return s != null && s.matches("[A-Za-z_][A-Za-z0-9_]*"); }
  /** SkMeshSpecification::Make's checks of the layout */
  private static String check(Attribute[] attributes, int stride, Varying[] varyings, int alphaType) {
    if (attributes.length == 0) return "At least 1 attribute is required.";
    if (attributes.length > MAX_ATTRIBUTES) return "A maximum of " + MAX_ATTRIBUTES + " attributes is allowed.";
    if (stride <= 0 || (stride & 3) != 0 || stride > MAX_STRIDE) {
      return "Vertex stride must be a non-zero multiple of 4 less than or equal to " + MAX_STRIDE + ".";
    }
    java.util.Set<String> names = new java.util.HashSet<>();
    for (Attribute a : attributes) {
      if (a == null) throw new NullPointerException();
      if (a.getType() < TYPE_FLOAT || a.getType() > TYPE_UBYTE4) return "Invalid attribute type.";
      if ((a.getOffset() & 3) != 0) return "Attribute offset must be a multiple of 4.";
      if (a.getOffset() < 0 || a.getOffset() >= stride || a.getOffset() + size(a.getType()) > stride) {
        return "Attribute offset plus size cannot exceed stride.";
      }
      if (!identifier(a.getName())) return "\"" + a.getName() + "\" is not a valid attribute name.";
      if (!names.add(a.getName())) return "Attribute name \"" + a.getName() + "\" is used more than once.";
    }
    if (varyings.length > MAX_VARYINGS) return "A maximum of " + MAX_VARYINGS + " varyings is allowed.";
    names.clear();
    for (Varying v : varyings) {
      if (v == null) throw new NullPointerException();
      if (v.getType() < 0 || v.getType() > 7) return "Invalid varying type.";
      if ("position".equals(v.getName())) return "Varying \"position\" is reserved.";
      if (!identifier(v.getName())) return "\"" + v.getName() + "\" is not a valid varying name.";
      if (!names.add(v.getName())) return "Varying name \"" + v.getName() + "\" is used more than once.";
    }
    if (alphaType < ALPHA_TYPE_UNKNOWN || alphaType > ALPHA_TYPE_UNPREMULTIPLIED) return "Invalid alpha type.";
    return null;
  }

  @JSBody(params = {"spec", "vs", "fs"}, script = "return globalThis.HW && HW.meshCompile ? HW.meshCompile(spec, vs, fs)"
      + " : JSON.stringify({id: -1, uniforms: []});")
  private static native String compile(String spec, String vs, String fs);
}

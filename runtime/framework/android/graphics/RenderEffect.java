package android.graphics;

/**
 * An effect applied to what a RenderNode or View draws: a tree of image filters, evaluated on the page as offscreen
 * bitmaps (blur with the canvas's blur filter). Runtime shaders (AGSL) cannot run on the page: their effect passes the
 * input through.
 */
public final class RenderEffect {
  static final int BITMAP = 0, BLEND = 1, BLUR = 2, CHAIN = 3, COLOR_FILTER = 4, OFFSET = 5, RUNTIME_SHADER = 6, SHADER = 7;
  final int kind;
  RenderEffect a, b;
  float x, y;
  Bitmap bitmap;
  Rect src, dst;
  BlendMode mode;
  ColorFilter filter;
  Shader shader;
  String childName;
  Shader.TileMode edge;
  private RenderEffect(int kind) { this.kind = kind; }

  public static RenderEffect createOffsetEffect(float offsetX, float offsetY) { return createOffsetEffect(offsetX, offsetY, null); }
  public static RenderEffect createOffsetEffect(float offsetX, float offsetY, RenderEffect input) {
    RenderEffect e = new RenderEffect(OFFSET);
    e.x = offsetX; e.y = offsetY; e.a = input;
    return e;
  }
  public static RenderEffect createBlurEffect(float radiusX, float radiusY, RenderEffect inputEffect, Shader.TileMode edgeTreatment) {
    RenderEffect e = new RenderEffect(BLUR);
    e.x = radiusX; e.y = radiusY; e.a = inputEffect; e.edge = edgeTreatment;
    return e;
  }
  public static RenderEffect createBlurEffect(float radiusX, float radiusY, Shader.TileMode edgeTreatment) {
    return createBlurEffect(radiusX, radiusY, null, edgeTreatment);
  }
  public static RenderEffect createBitmapEffect(Bitmap bitmap) {
    float right = bitmap.getWidth(), bottom = bitmap.getHeight();
    return createBitmapEffect(bitmap, new Rect(0, 0, (int) right, (int) bottom), new Rect(0, 0, (int) right, (int) bottom));
  }
  public static RenderEffect createBitmapEffect(Bitmap bitmap, Rect src, Rect dst) {
    RenderEffect e = new RenderEffect(BITMAP);
    e.bitmap = bitmap;
    e.src = src == null ? new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight()) : new Rect(src);
    e.dst = new Rect(dst);
    return e;
  }
  public static RenderEffect createColorFilterEffect(ColorFilter colorFilter, RenderEffect renderEffect) {
    RenderEffect e = new RenderEffect(COLOR_FILTER);
    e.filter = colorFilter; e.a = renderEffect;
    return e;
  }
  public static RenderEffect createColorFilterEffect(ColorFilter colorFilter) { return createColorFilterEffect(colorFilter, null); }
  public static RenderEffect createBlendModeEffect(RenderEffect dst, RenderEffect src, BlendMode blendMode) {
    RenderEffect e = new RenderEffect(BLEND);
    e.a = dst; e.b = src; e.mode = blendMode;
    return e;
  }
  public static RenderEffect createChainEffect(RenderEffect outer, RenderEffect inner) {
    RenderEffect e = new RenderEffect(CHAIN);
    e.a = outer; e.b = inner;
    return e;
  }
  public static RenderEffect createShaderEffect(Shader shader) {
    RenderEffect e = new RenderEffect(SHADER);
    e.shader = shader;
    return e;
  }
  public static RenderEffect createRuntimeShaderEffect(RuntimeShader shader, String uniformShaderName) {
    if (shader == null) throw new NullPointerException("RuntimeShader must not be null");
    if (uniformShaderName == null) throw new NullPointerException("uniformShaderName must not be null");
    RenderEffect e = new RenderEffect(RUNTIME_SHADER);
    e.shader = shader;
    e.childName = uniformShaderName;
    return e;
  }

  /** (not part of the API) the effect applied to an image: a new bitmap of the same size */
  public Bitmap apply(Bitmap content) {
    int w = content.getWidth(), h = content.getHeight();
    Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(out);
    switch (kind) {
      case OFFSET: c.drawBitmap(input(a, content), x, y, null); break;
      case BLUR: {
        Bitmap in = input(a, content);
        float sigma = (x + y) / 2;
        if (sigma > 0) Canvas.jsFilter(c.ctx, "blur(" + sigma + "px)");
        c.drawBitmap(in, 0, 0, null);
        Canvas.jsFilter(c.ctx, "none");
        break;
      }
      case BITMAP: c.drawBitmap(bitmap, src, new RectF(dst), null); break;
      case COLOR_FILTER: {
        Paint p = new Paint();
        p.setColorFilter(filter);
        c.drawBitmap(input(a, content), 0, 0, p);
        break;
      }
      case BLEND: {
        c.drawBitmap(input(a, content), 0, 0, null);
        Paint p = new Paint();
        if (mode != null) p.setBlendMode(mode);
        c.drawBitmap(input(b, content), 0, 0, p);
        break;
      }
      case CHAIN: return input(a, input(b, content));
      case SHADER: {
        Paint p = new Paint();
        p.setShader(shader);
        c.drawRect(0, 0, w, h, p);
        break;
      }
      case RUNTIME_SHADER: {
        // the content as the named child of a copy of the program, which then fills the bitmap
        RuntimeShader rs = new RuntimeShader((RuntimeShader) shader);
        if (rs.hasChild(childName)) rs.setInputShader(childName, new BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        Paint p = new Paint();
        p.setShader(rs);
        c.drawRect(0, 0, w, h, p);
        break;
      }
      default: c.drawBitmap(content, 0, 0, null); break;
    }
    return out;
  }
  private static Bitmap input(RenderEffect e, Bitmap content) { return e == null ? content : e.apply(content); }
}

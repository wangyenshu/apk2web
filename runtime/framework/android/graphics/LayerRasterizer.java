// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/** (removed in API 26) The layers are kept; drawing ignores rasterizers, as Android did from API 21. */
public class LayerRasterizer extends Rasterizer {
  private final java.util.ArrayList<Object[]> mLayers = new java.util.ArrayList<>();
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LayerRasterizer(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public LayerRasterizer() { this((a2w.Hidden) null); }
  public void addLayer(Paint paint) { addLayer(paint, 0, 0); }
  public void addLayer(Paint paint, float dx, float dy) { mLayers.add(new Object[] {new Paint(paint), dx, dy}); }
}

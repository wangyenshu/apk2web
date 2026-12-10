// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.hardware.lights;

public abstract class LightsManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LightsManager(a2w.Hidden hidden) { }
  public abstract android.hardware.lights.LightState getLightState(android.hardware.lights.Light p0);
  public abstract java.util.List<android.hardware.lights.Light> getLights();
  public abstract android.hardware.lights.LightsManager.LightsSession openSession();

  public static abstract class LightsSession implements java.lang.AutoCloseable {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public LightsSession(a2w.Hidden hidden) { }
    public abstract void close();
    public abstract void requestLights(android.hardware.lights.LightsRequest p0);
  }
}

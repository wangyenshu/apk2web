// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service.
package android.hardware.camera2;

import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.camera2.impl.A2wCameras;
import android.hardware.camera2.impl.CameraDeviceImpl;
import android.hardware.camera2.impl.CameraMetadataNative;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * The page's cameras (a2w.CameraHost, browser cameras): their ids and characteristics, opening one (with the app's
 * CAMERA permission; the browser may ask the user too), and their availability as the app opens and closes them. A
 * camera whose track has a torch has a flash unit: its torch turns on through a stream of its own while the app does
 * not have the camera open.
 */
public final class CameraManager {
  private static final Object sLock = new Object();
  /** the clients using the cameras now ({the client, its eviction}), by camera id */
  private static final HashMap<String, Object[]> sOpen = new HashMap<>();
  private static final ArrayList<Object[]> sAvailabilityCallbacks = new ArrayList<>();
  private static final ArrayList<Object[]> sTorchCallbacks = new ArrayList<>();
  private final Context mContext;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CameraManager(a2w.Hidden hidden) { this(a2w.ActivityThread.baseContext()); }
  /** @hide */
  public CameraManager(Context context) { mContext = context; }

  public String[] getCameraIdList() throws CameraAccessException {
    List<A2wCameras.Info> l = A2wCameras.cameras();
    String[] ids = new String[l.size()];
    for (int i = 0; i < ids.length; i++) ids[i] = l.get(i).id;
    return ids;
  }

  private static A2wCameras.Info camera(String cameraId) {
    if (cameraId == null) throw new IllegalArgumentException("cameraId was null");
    A2wCameras.Info c = A2wCameras.camera(cameraId);
    if (c == null) throw new IllegalArgumentException("Camera id " + cameraId + " is not a valid camera id");
    return c;
  }

  public CameraCharacteristics getCameraCharacteristics(String cameraId) throws CameraAccessException {
    return new CameraCharacteristics(A2wCameras.characteristics(camera(cameraId)));
  }
  /** @hide (the characteristics, overriding the app's compatibility settings: none here) */
  public CameraCharacteristics getCameraCharacteristics(String cameraId, boolean overrideToPortrait) throws CameraAccessException {
    return getCameraCharacteristics(cameraId);
  }

  /** no camera extensions (night, HDR, bokeh) */
  public CameraExtensionCharacteristics getCameraExtensionCharacteristics(String cameraId) throws CameraAccessException {
    camera(cameraId);
    return new CameraExtensionCharacteristics(cameraId);
  }

  public boolean isCameraDeviceSetupSupported(String cameraId) throws CameraAccessException {
    if (cameraId == null) throw new IllegalArgumentException("Camera ID was null");
    camera(cameraId);
    return false;
  }
  public CameraDevice.CameraDeviceSetup getCameraDeviceSetup(String cameraId) throws CameraAccessException {
    if (!isCameraDeviceSetupSupported(cameraId)) throw new UnsupportedOperationException("CameraDeviceSetup is not supported for Camera ID: " + cameraId);
    return null;
  }

  /** (no pairs of cameras stream together) */
  public java.util.Set<java.util.Set<String>> getConcurrentCameraIds() throws CameraAccessException { return new java.util.HashSet<>(); }
  public boolean isConcurrentSessionConfigurationSupported(java.util.Map<String, android.hardware.camera2.params.SessionConfiguration> cameraIdAndSessionConfig)
      throws CameraAccessException {
    if (cameraIdAndSessionConfig == null) throw new IllegalArgumentException("cameraIdAndSessionConfig was null");
    int size = cameraIdAndSessionConfig.size();
    if (size == 0) throw new IllegalArgumentException("camera id and session combination is empty");
    throw new IllegalArgumentException("The camera ids " + cameraIdAndSessionConfig.keySet() + " cannot stream concurrently");
  }

  // ------------------------------------------------------------------ opening
  public void openCamera(String cameraId, CameraDevice.StateCallback callback, Handler handler) throws CameraAccessException {
    if (handler == null) {
      if (Looper.myLooper() == null) throw new IllegalArgumentException("Handler argument is null, but no looper exists in the calling thread");
      handler = new Handler();
    }
    final Handler h = handler;
    openCameraForUid(cameraId, callback, r -> h.post(r));
  }
  public void openCamera(String cameraId, Executor executor, CameraDevice.StateCallback callback) throws CameraAccessException {
    if (executor == null) throw new IllegalArgumentException("executor was null");
    openCameraForUid(cameraId, callback, executor);
  }
  private void openCameraForUid(String cameraId, CameraDevice.StateCallback callback, Executor executor) throws CameraAccessException {
    if (callback == null) throw new IllegalArgumentException("callback was null");
    A2wCameras.Info info = camera(cameraId);
    if (mContext.checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
      throw new SecurityException("validateClientPermissionsLocked:1325: Caller \"" + mContext.getPackageName() + "\" (PID "
          + android.os.Process.myPid() + ", UID " + android.os.Process.myUid() + ") cannot open camera \"" + cameraId + "\" without camera permission");
    }
    CameraCharacteristics characteristics = getCameraCharacteristics(cameraId);
    final CameraDeviceImpl[] holder = new CameraDeviceImpl[1];
    CameraDeviceImpl device = new CameraDeviceImpl(info, characteristics, callback, executor, () -> a2w$release(cameraId, holder[0]));
    holder[0] = device;
    // the newer client takes the camera (the same app, the same priority): the older one is disconnected
    a2w$claim(cameraId, device, device::a2w$disconnect, true);
    device.open();
  }

  /**
   * (runtime) a client (a camera device, a legacy camera) takes the camera: the client using it is evicted, or the
   * claim fails when the new client does not evict (the legacy API's open of a camera in use). The camera's app op is
   * active while it is taken (the privacy indicator's).
   */
  public static boolean a2w$claim(String cameraId, Object owner, Runnable evicted, boolean evict) {
    Object[] old;
    synchronized (sLock) {
      old = sOpen.get(cameraId);
      if (old != null && !evict) return false;
      sOpen.put(cameraId, new Object[] {owner, evicted});
    }
    if (old != null) {
      ((Runnable) old[1]).run();
    } else {
      availability(cameraId, false);
      Context c = a2w.ActivityThread.baseContext();
      c.getSystemService(android.app.AppOpsManager.class).startOpNoThrow(android.app.AppOpsManager.OPSTR_CAMERA, android.os.Process.myUid(),
          c.getOpPackageName(), null, "camera " + cameraId);
    }
    return true;
  }
  /** (runtime) the client is done with the camera (if it still has it) */
  public static void a2w$release(String cameraId, Object owner) {
    boolean last;
    synchronized (sLock) {
      Object[] cur = sOpen.get(cameraId);
      last = cur != null && cur[0] == owner;
      if (last) sOpen.remove(cameraId);
    }
    if (last) {
      Context c = a2w.ActivityThread.baseContext();
      c.getSystemService(android.app.AppOpsManager.class).finishOp(android.app.AppOpsManager.OPSTR_CAMERA, android.os.Process.myUid(), c.getOpPackageName(), null);
      availability(cameraId, true);
    }
  }
  private static boolean isOpen(String cameraId) { synchronized (sLock) { return sOpen.containsKey(cameraId); } }

  // ------------------------------------------------------------------ availability and torch callbacks
  private static void availability(String cameraId, boolean available) {
    ArrayList<Object[]> l;
    synchronized (sLock) { l = new ArrayList<>(sAvailabilityCallbacks); }
    for (Object[] e : l) {
      AvailabilityCallback cb = (AvailabilityCallback) e[0];
      ((Executor) e[1]).execute(() -> { if (available) cb.onCameraAvailable(cameraId); else cb.onCameraUnavailable(cameraId); });
    }
    // a camera with a flash unit: its torch goes with the camera (off when the app closes it)
    A2wCameras.Info info = A2wCameras.camera(cameraId);
    if (info == null || !info.torch) return;
    if (!available) torchOff(cameraId);
    torchUpdate(cameraId, available ? 0 : -1);
  }
  /** the torch callbacks: on (1), off (0) or unavailable (-1) */
  private static void torchUpdate(String cameraId, int state) {
    ArrayList<Object[]> l;
    synchronized (sLock) { l = new ArrayList<>(sTorchCallbacks); }
    for (Object[] e : l) {
      TorchCallback cb = (TorchCallback) e[0];
      ((Executor) e[1]).execute(() -> { if (state < 0) cb.onTorchModeUnavailable(cameraId); else cb.onTorchModeChanged(cameraId, state == 1); });
    }
  }
  /** the streams that hold the torches on, by camera id */
  private static final HashMap<String, Integer> sTorches = new HashMap<>();
  private static boolean torchOff(String cameraId) {
    Integer host;
    synchronized (sLock) { host = sTorches.remove(cameraId); }
    if (host == null) return false;
    a2w.CameraHost.torch(host, false);
    a2w.CameraHost.stop(host);
    return true;
  }
  private static Executor executor(Handler handler) {
    if (handler == null) {
      Looper l = Looper.myLooper();
      if (l == null) throw new IllegalArgumentException("No handler given, and current thread has no looper!");
      handler = new Handler(l);
    }
    final Handler h = handler;
    return r -> h.post(r);
  }
  public void registerAvailabilityCallback(AvailabilityCallback callback, Handler handler) { registerAvailabilityCallback(executor(handler), callback); }
  public void registerAvailabilityCallback(Executor executor, AvailabilityCallback callback) {
    if (executor == null) throw new IllegalArgumentException("executor was null");
    synchronized (sLock) {
      for (Object[] e : sAvailabilityCallbacks) if (e[0] == callback) return;
      sAvailabilityCallbacks.add(new Object[] {callback, executor});
    }
    // the cameras' current status, as the service reports it to a new listener
    for (A2wCameras.Info c : A2wCameras.cameras()) {
      boolean open = isOpen(c.id);
      executor.execute(() -> { if (open) callback.onCameraUnavailable(c.id); else callback.onCameraAvailable(c.id); });
    }
  }
  public void unregisterAvailabilityCallback(AvailabilityCallback callback) {
    synchronized (sLock) { sAvailabilityCallbacks.removeIf(e -> e[0] == callback); }
  }
  public void registerTorchCallback(TorchCallback callback, Handler handler) { registerTorchCallback(executor(handler), callback); }
  public void registerTorchCallback(Executor executor, TorchCallback callback) {
    if (executor == null) throw new IllegalArgumentException("executor was null");
    synchronized (sLock) {
      for (Object[] e : sTorchCallbacks) if (e[0] == callback) return;
      sTorchCallbacks.add(new Object[] {callback, executor});
    }
    // the torch of each camera with a flash unit: unavailable while the camera is open, else on or off
    for (A2wCameras.Info c : A2wCameras.cameras()) {
      if (!c.torch) continue;
      boolean open = isOpen(c.id), on;
      synchronized (sLock) { on = sTorches.containsKey(c.id); }
      executor.execute(() -> { if (open) callback.onTorchModeUnavailable(c.id); else callback.onTorchModeChanged(c.id, on); });
    }
  }
  public void unregisterTorchCallback(TorchCallback callback) {
    synchronized (sLock) { sTorchCallbacks.removeIf(e -> e[0] == callback); }
  }

  private static A2wCameras.Info flash(String cameraId) {
    A2wCameras.Info c = camera(cameraId);
    if (!c.torch) throw new IllegalArgumentException("Camera " + cameraId + " does not have a flash unit");
    return c;
  }
  /** the torch of a camera with a flash unit (a stream of the camera with its torch on), while the camera is not open */
  public void setTorchMode(String cameraId, boolean enabled) throws CameraAccessException {
    A2wCameras.Info c = flash(cameraId);
    if (isOpen(cameraId)) throw new CameraAccessException(CameraAccessException.CAMERA_IN_USE, "Torch for camera \"" + cameraId + "\" is not available due to an existing camera user");
    boolean was;
    synchronized (sLock) { was = sTorches.containsKey(cameraId); }
    if (enabled == was) return;
    if (enabled) {
      String r = a2w.CameraHost.start(c.index, 320, 240, 15);
      int host = 0;
      try { if (r != null && !r.isEmpty()) host = new org.json.JSONObject(r).getInt("id"); } catch (org.json.JSONException e) { }
      if (host <= 0) throw new CameraAccessException(CameraAccessException.CAMERA_ERROR, "Torch for camera \"" + cameraId + "\" cannot be turned on");
      a2w.CameraHost.torch(host, true);
      synchronized (sLock) { sTorches.put(cameraId, host); }
    } else {
      torchOff(cameraId);
    }
    torchUpdate(cameraId, enabled ? 1 : 0);
  }
  /** (the browser's torches have one level: no strength control) */
  public void turnOnTorchWithStrengthLevel(String cameraId, int torchStrength) throws CameraAccessException {
    flash(cameraId);
    throw new IllegalArgumentException("Camera " + cameraId + " does not support torch strength level control");
  }
  public int getTorchStrengthLevel(String cameraId) throws CameraAccessException {
    flash(cameraId);
    throw new IllegalArgumentException("Camera " + cameraId + " does not support torch strength level control");
  }

  /** @hide a camera's orientation by the device's fold state (no foldable here) */
  public abstract static class DeviceStateListener {
    public abstract void onDeviceStateChanged(boolean folded);
  }
  /** @hide whether a physical camera is hidden behind a logical one (none here) */
  public static boolean isHiddenPhysicalCamera(String cameraId) { return false; }

  public abstract static class AvailabilityCallback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public AvailabilityCallback(a2w.Hidden hidden) { }
    public AvailabilityCallback() { this((a2w.Hidden) null); }
    public void onCameraAccessPrioritiesChanged() { }
    public void onCameraAvailable(String cameraId) { }
    public void onCameraUnavailable(String cameraId) { }
    public void onPhysicalCameraAvailable(String cameraId, String physicalCameraId) { }
    public void onPhysicalCameraUnavailable(String cameraId, String physicalCameraId) { }
  }

  public abstract static class TorchCallback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public TorchCallback(a2w.Hidden hidden) { }
    public TorchCallback() { this((a2w.Hidden) null); }
    public void onTorchModeChanged(String cameraId, boolean enabled) { }
    public void onTorchModeUnavailable(String cameraId) { }
    public void onTorchStrengthLevelChanged(String cameraId, int newStrengthLevel) { }
  }
}

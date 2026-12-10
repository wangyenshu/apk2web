package a2w;

import android.app.admin.DevicePolicyDrawableResource;
import android.app.admin.DevicePolicyManager;
import android.app.admin.DevicePolicyResources;
import android.app.admin.DevicePolicyStringResource;
import android.app.admin.ParcelableResource;
import android.content.Intent;
import android.os.RemoteException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * (not API) The device management resources (AOSP's DeviceManagementResourcesProvider in DevicePolicyManagerService):
 * drawables and strings the device management role holder updates, by id, then style or source. Kept for the
 * process's life (AOSP keeps them in an XML file); updating them takes UPDATE_DEVICE_MANAGEMENT_RESOURCES and
 * broadcasts ACTION_DEVICE_POLICY_RESOURCE_UPDATED with the ids changed.
 */
public final class DevicePolicyResourceStore {
  private static DevicePolicyResourceStore sInstance;
  public static synchronized DevicePolicyResourceStore get() {
    if (sInstance == null) sInstance = new DevicePolicyResourceStore();
    return sInstance;
  }
  private DevicePolicyResourceStore() {}

  private static final String PERMISSION = "android.permission.UPDATE_DEVICE_MANAGEMENT_RESOURCES";
  /** drawable id -> style -> resource (those given no source) */
  private final HashMap<String, Map<String, ParcelableResource>> mDrawablesForStyle = new HashMap<>();
  /** drawable id -> source -> resource */
  private final HashMap<String, Map<String, ParcelableResource>> mDrawablesForSource = new HashMap<>();
  private final HashMap<String, ParcelableResource> mStrings = new HashMap<>();

  private static void enforce() {
    if (ActivityThread.baseContext().checkSelfPermission(PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      throw new SecurityException("Caller does not hold " + PERMISSION);
    }
  }
  private static void updated(int type, List<String> ids) {
    if (ids.isEmpty()) return;
    Intent i = new Intent(DevicePolicyManager.ACTION_DEVICE_POLICY_RESOURCE_UPDATED)
        .putExtra(DevicePolicyManager.EXTRA_RESOURCE_TYPE, type)
        .putExtra(DevicePolicyManager.EXTRA_RESOURCE_IDS, ids.toArray(new String[0]))
        .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY | Intent.FLAG_RECEIVER_FOREGROUND);
    ActivityThread.baseContext().sendBroadcast(i);
  }

  public void setDrawables(List<DevicePolicyDrawableResource> drawables) throws RemoteException {
    enforce();
    ArrayList<String> changed = new ArrayList<>();
    synchronized (this) {
      for (DevicePolicyDrawableResource d : drawables) {
        boolean bySource = !DevicePolicyResources.UNDEFINED.equals(d.getDrawableSource());
        Map<String, ParcelableResource> m = (bySource ? mDrawablesForSource : mDrawablesForStyle).computeIfAbsent(d.getDrawableId(), k -> new HashMap<>());
        ParcelableResource old = m.put(bySource ? d.getDrawableSource() : d.getDrawableStyle(), d.getResource());
        if (!d.getResource().equals(old) && !changed.contains(d.getDrawableId())) changed.add(d.getDrawableId());
      }
    }
    updated(DevicePolicyManager.EXTRA_RESOURCE_TYPE_DRAWABLE, changed);
  }

  public void resetDrawables(List<String> drawableIds) throws RemoteException {
    enforce();
    ArrayList<String> changed = new ArrayList<>();
    synchronized (this) {
      for (String id : new HashSet<>(drawableIds)) {
        boolean a = mDrawablesForStyle.remove(id) != null, b = mDrawablesForSource.remove(id) != null;
        if (a || b) changed.add(id);
      }
    }
    updated(DevicePolicyManager.EXTRA_RESOURCE_TYPE_DRAWABLE, changed);
  }

  /** the updated drawable for the source, else for the style, else null */
  public synchronized ParcelableResource getDrawable(String drawableId, String drawableStyle, String drawableSource) throws RemoteException {
    Map<String, ParcelableResource> s = mDrawablesForSource.get(drawableId);
    if (s != null && s.containsKey(drawableSource)) return s.get(drawableSource);
    Map<String, ParcelableResource> t = mDrawablesForStyle.get(drawableId);
    return t == null ? null : t.get(drawableStyle);
  }

  public void setStrings(List<DevicePolicyStringResource> strings) throws RemoteException {
    enforce();
    ArrayList<String> changed = new ArrayList<>();
    synchronized (this) {
      for (DevicePolicyStringResource s : strings) {
        ParcelableResource old = mStrings.put(s.getStringId(), s.getResource());
        if (!s.getResource().equals(old) && !changed.contains(s.getStringId())) changed.add(s.getStringId());
      }
    }
    updated(DevicePolicyManager.EXTRA_RESOURCE_TYPE_STRING, changed);
  }

  public void resetStrings(List<String> stringIds) throws RemoteException {
    enforce();
    ArrayList<String> changed = new ArrayList<>();
    synchronized (this) {
      for (String id : new HashSet<>(stringIds)) if (mStrings.remove(id) != null) changed.add(id);
    }
    updated(DevicePolicyManager.EXTRA_RESOURCE_TYPE_STRING, changed);
  }

  public synchronized ParcelableResource getString(String stringId) throws RemoteException {
    return mStrings.get(stringId);
  }
}

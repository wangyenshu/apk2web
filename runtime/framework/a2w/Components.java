package a2w;

import android.app.Activity;
import android.app.AppComponentFactory;
import android.app.Application;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ContentProvider;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.util.Log;

/**
 * Makes the app's components as LoadedApk and ActivityThread do: through the manifest's android:appComponentFactory
 * (AppComponentFactory.DEFAULT without one). A component that cannot be made is null (the caller logs it).
 */
public final class Components {
  private Components() {}
  private static final String TAG = "ActivityThread";
  private static AppComponentFactory sFactory;

  public static AppComponentFactory factory() {
    if (sFactory == null) {
      String name = ApplicationInfo.app().appComponentFactory;
      AppComponentFactory f = null;
      if (name != null) {
        Object o = Reflection.newInstance(name, new Class<?>[0]);
        if (o instanceof AppComponentFactory) f = (AppComponentFactory) o;
        else Log.e("LoadedApk", "Unable to instantiate appComponentFactory " + name);
      }
      sFactory = f != null ? f : AppComponentFactory.DEFAULT;
      // LoadedApk asks for the class loader once (the page has the one; the answer is not used)
      try { sFactory.instantiateClassLoader(loader(), ApplicationInfo.app()); } catch (Throwable t) { Host.uncaught(t); }
    }
    return sFactory;
  }
  static ClassLoader loader() { return Components.class.getClassLoader(); }

  public static Application application(String cls) {
    try { return factory().instantiateApplication(loader(), cls); }
    catch (Exception e) { Log.e(TAG, "Unable to instantiate application " + cls + ": " + e); return null; }
  }
  public static Activity activity(String cls, Intent intent) {
    try { return factory().instantiateActivity(loader(), cls, intent); }
    catch (Exception e) { Log.e(TAG, "Unable to instantiate activity " + cls + ": " + e); return null; }
  }
  public static Service service(String cls, Intent intent) {
    try { return factory().instantiateService(loader(), cls, intent); }
    catch (Exception e) { Log.e(TAG, "Unable to instantiate service " + cls + ": " + e); return null; }
  }
  public static BroadcastReceiver receiver(String cls, Intent intent) {
    try { return factory().instantiateReceiver(loader(), cls, intent); }
    catch (Exception e) { Log.e(TAG, "Unable to instantiate receiver " + cls + ": " + e); return null; }
  }
  public static ContentProvider provider(String cls) {
    try { return factory().instantiateProvider(loader(), cls); }
    catch (Exception e) { Log.e(TAG, "Unable to get provider " + cls + ": " + e); return null; }
  }
}

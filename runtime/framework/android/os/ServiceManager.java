package android.os;

/**
 * android.os.ServiceManager (hidden): the binder services the ported framework classes look up by name (the
 * notification service's listener side, a2w.NotificationListeners; the app widget service, a2w.AppWidgetService;
 * the text services, a2w.TextServicesService;
 * slices, a2w.SliceService; backup, a2w.BackupManagerService); other names answer null.
 */
public final class ServiceManager {
  private ServiceManager() {}
  public static IBinder getService(String name) {
    if ("notification".equals(name)) return a2w.NotificationListeners.get();
    if ("appwidget".equals(name)) return a2w.AppWidgetService.get();
    if ("textservices".equals(name)) return a2w.TextServicesService.get();
    if ("slice".equals(name)) return a2w.SliceService.get();
    if ("speech_recognition".equals(name)) return a2w.RecognitionManager.get();
    if ("backup".equals(name)) return a2w.BackupManagerService.get();
    return null;
  }
  public static IBinder checkService(String name) { return getService(name); }
  public static IBinder getServiceOrThrow(String name) throws ServiceNotFoundException {
    IBinder b = getService(name);
    if (b == null) throw new ServiceNotFoundException(name);
    return b;
  }
  /** (AOSP's) a service that isn't published */
  public static class ServiceNotFoundException extends Exception {
    public ServiceNotFoundException(String name) { super("No service published for: " + name); }
  }
  public static void addService(String name, IBinder service) {}
  public static String[] listServices() { return new String[0]; }
}

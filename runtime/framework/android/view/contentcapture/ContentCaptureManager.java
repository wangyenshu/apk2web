package android.view.contentcapture;

import android.content.ComponentName;
import android.content.Context;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * The content capture manager of a device without a content capture service: the platform hands none out
 * (getSystemService answers null, as SystemServiceRegistry does when no service is set), and one made by the runtime
 * reports content capture disabled, its main session dropping what it's told, and data sharing failing.
 */
public final class ContentCaptureManager {
  /** (hidden) */
  public static final boolean DEBUG = false;
  public static final int DATA_SHARE_ERROR_UNKNOWN = 1;
  public static final int DATA_SHARE_ERROR_CONCURRENT_REQUEST = 2;
  public static final int DATA_SHARE_ERROR_TIMEOUT_INTERRUPTED = 3;
  /** (hidden) the service's result codes */
  public static final int RESULT_CODE_OK = 0, RESULT_CODE_TRUE = 1, RESULT_CODE_FALSE = 2, RESULT_CODE_SECURITY_EXCEPTION = -1;
  /** (hidden) a session id that is none */
  public static final int NO_SESSION_ID = 0;
  /** (hidden) the DeviceConfig property of the logging level, and its levels */
  public static final String DEVICE_CONFIG_PROPERTY_LOGGING_LEVEL = "logging_level";
  public static final int LOGGING_LEVEL_OFF = 0, LOGGING_LEVEL_DEBUG = 1, LOGGING_LEVEL_VERBOSE = 2;

  private final Context mContext;
  private MainContentCaptureSession mMainSession;

  /** (hidden) the manager of the context's app */
  public ContentCaptureManager(Context context) { mContext = Objects.requireNonNull(context); }

  /** (hidden) the session of the app's activity: disabled, with no service to send to */
  public ContentCaptureSession getMainContentCaptureSession() {
    synchronized (this) {
      if (mMainSession == null) mMainSession = new MainContentCaptureSession();
      return mMainSession;
    }
  }

  /** no service is set */
  public ComponentName getServiceComponentName() { return null; }
  /** (hidden) no service, so no settings of its own */
  public static ComponentName getServiceSettingsComponentName() { return null; }
  /** content capture is off without a service */
  public boolean isContentCaptureEnabled() { return false; }
  /** what a service would capture: nothing, as content capture is off */
  public Set<ContentCaptureCondition> getContentCaptureConditions() { return null; }
  /** the app's choice, which doesn't turn on a service the device doesn't have */
  public void setContentCaptureEnabled(boolean enabled) {
    if (!enabled) getMainContentCaptureSession().setDisabled(true);
  }
  /** no service holds the app's data: nothing to remove */
  public void removeData(DataRemovalRequest request) { Objects.requireNonNull(request); }
  /** no service takes the data: the adapter hears the request fail */
  public void shareData(DataShareRequest request, Executor executor, DataShareWriteAdapter dataShareWriteAdapter) {
    Objects.requireNonNull(request);
    Objects.requireNonNull(dataShareWriteAdapter);
    Objects.requireNonNull(executor);
    executor.execute(() -> dataShareWriteAdapter.onError(DATA_SHARE_ERROR_UNKNOWN));
  }
}

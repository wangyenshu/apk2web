package android.app.slice;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

/**
 * Metrics of a slice's display and touches (AOSP's write them to the platform's metrics logger; there is none in the
 * page, so they go to the log, at debug level, with the same category, type and fields).
 *
 * @deprecated Slice framework has been deprecated, it will not receive any updates from {@link android.os.Build.VERSION_CODES#S}
 * and forward. If you are looking for a framework that sends displayable data from one app to another, consider using
 * {@link android.app.appsearch.AppSearchManager}.
 */
@Deprecated
public class SliceMetrics {
  private static final String TAG = "SliceMetrics";
  private final String mAuthority, mPath;

  public SliceMetrics(Context context, Uri uri) {
    mAuthority = uri.getAuthority();
    mPath = uri.getPath();
  }

  /** the slice became visible */
  public void logVisible() { write("open", null); }

  /** the slice is no longer visible */
  public void logHidden() { write("close", null); }

  /** an action of the slice (or of its sub-slice) was touched */
  public void logTouch(int actionType, Uri subSlice) { write("action " + actionType, subSlice); }

  private synchronized void write(String type, Uri subSlice) {
    if (!Log.isLoggable(TAG, Log.DEBUG)) return;
    Log.d(TAG, "slice " + type + ": " + mAuthority + mPath
        + (subSlice == null ? "" : " sub-slice " + subSlice.getAuthority() + subSlice.getPath()));
  }
}

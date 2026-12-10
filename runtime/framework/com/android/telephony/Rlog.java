package com.android.telephony;

import android.util.Log;

/**
 * The telephony stack's logging (AOSP's com.android.telephony.Rlog): the radio log buffer is the page's log here;
 * personal information is hidden unless the tag logs verbose.
 * @hide
 */
public final class Rlog {
  private Rlog() {}
  public static int v(String tag, String msg) { return Log.v(tag, msg); }
  public static int v(String tag, String msg, Throwable tr) { return Log.v(tag, msg, tr); }
  public static int d(String tag, String msg) { return Log.d(tag, msg); }
  public static int d(String tag, String msg, Throwable tr) { return Log.d(tag, msg, tr); }
  public static int i(String tag, String msg) { return Log.i(tag, msg); }
  public static int i(String tag, String msg, Throwable tr) { return Log.i(tag, msg, tr); }
  public static int w(String tag, String msg) { return Log.w(tag, msg); }
  public static int w(String tag, String msg, Throwable tr) { return Log.w(tag, msg, tr); }
  public static int w(String tag, Throwable tr) { return Log.w(tag, tr); }
  public static int e(String tag, String msg) { return Log.e(tag, msg); }
  public static int e(String tag, String msg, Throwable tr) { return Log.e(tag, msg, tr); }
  public static int println(int priority, String tag, String msg) { return Log.println(priority, tag, msg); }
  public static boolean isLoggable(String tag, int level) { return Log.isLoggable(tag, level); }

  /** the value as it may be logged: itself when the tag logs verbose, else a hash of it */
  public static String pii(String tag, Object pii) {
    String val = String.valueOf(pii);
    if (pii == null || android.text.TextUtils.isEmpty(val) || isLoggable(tag, Log.VERBOSE)) return val;
    return "[" + secureHash(val.getBytes()) + "]";
  }
  /** the value, or a hash of it when it must not be logged */
  public static String pii(boolean enablePiiLogging, Object pii) {
    String val = String.valueOf(pii);
    if (pii == null || android.text.TextUtils.isEmpty(val) || enablePiiLogging) return val;
    return "[" + secureHash(val.getBytes()) + "]";
  }
  private static String secureHash(byte[] input) {
    try {
      byte[] h = a2w.jdk.MessageDigest.getInstance("SHA-1").digest(input);
      return android.util.Base64.encodeToString(h, android.util.Base64.URL_SAFE | android.util.Base64.NO_PADDING | android.util.Base64.NO_WRAP);
    } catch (Exception e) {
      return "####";
    }
  }
}

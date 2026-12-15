package android.telecom;

/**
 * @hide The parts of Telecom's log helper (AOSP's android.telecom.Log) its data classes' toString uses: personal
 * information redacted as on a user build.
 */
public final class Log {
  private Log() {}

  /** "***" for anything but null (logged as it is only on debug builds) */
  public static String pii(Object pii) { return pii == null ? String.valueOf(pii) : "***"; }

  /** (Connection.toLogSafePhoneNumber) each character but '-', '@' and '.' as 'x', as Uri.toSafeString does */
  public static String toLogSafePhoneNumber(String number) {
    if (number == null) return "";
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < number.length(); i++) {
      char c = number.charAt(i);
      b.append(c == '-' || c == '@' || c == '.' ? c : 'x');
    }
    return b.toString();
  }
}

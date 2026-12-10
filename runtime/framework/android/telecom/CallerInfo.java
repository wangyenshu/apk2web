package android.telecom;

/**
 * The hidden android.telecom.CallerInfo, as much of it as CallLog.addCall reads: the contact a call's number matched.
 * Nothing makes one on the page (there are no calls); CallLog takes it from its callers.
 * @hide
 */
public class CallerInfo {
  public String phoneNumber;
  public String normalizedNumber;
  public String name;
  private long contactIdOrZero;

  public CallerInfo() { }

  public String getName() { return name; }
  public String getPhoneNumber() { return phoneNumber; }
  public long getContactId() { return contactIdOrZero; }
  public void setContactId(long id) { contactIdOrZero = id; }
}

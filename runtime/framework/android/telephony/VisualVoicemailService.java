// From the Android SDK's declaration (tools/genapi.sh), moved here to implement it.
package android.telephony;

public abstract class VisualVoicemailService extends android.app.Service {
  public static final java.lang.String SERVICE_INTERFACE = "android.telephony.VisualVoicemailService";
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VisualVoicemailService(a2w.Hidden hidden) { super(); }
  public VisualVoicemailService() { this((a2w.Hidden) null); }
  @a2w.Absent public android.os.IBinder onBind(android.content.Intent intent) { return null; }
  public abstract void onCellServiceConnected(android.telephony.VisualVoicemailService.VisualVoicemailTask p0, android.telecom.PhoneAccountHandle p1);
  public abstract void onSimRemoved(android.telephony.VisualVoicemailService.VisualVoicemailTask p0, android.telecom.PhoneAccountHandle p1);
  public abstract void onSmsReceived(android.telephony.VisualVoicemailService.VisualVoicemailTask p0, android.telephony.VisualVoicemailSms p1);
  public abstract void onStopped(android.telephony.VisualVoicemailService.VisualVoicemailTask p0);


  public static class VisualVoicemailTask {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public VisualVoicemailTask(a2w.Hidden hidden) { }
    public boolean equals(java.lang.Object obj) { return this == obj; }
    @a2w.Absent public final void finish() {  }
    public int hashCode() { return System.identityHashCode(this); }
  }
}

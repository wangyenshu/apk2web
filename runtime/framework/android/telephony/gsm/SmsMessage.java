// From the Android SDK's declaration (tools/genapi.sh), moved here to implement it.
package android.telephony.gsm;

public class SmsMessage {
  public static final int ENCODING_16BIT = 3;
  public static final int ENCODING_7BIT = 1;
  public static final int ENCODING_8BIT = 2;
  public static final int ENCODING_UNKNOWN = 0;
  public static final int MAX_USER_DATA_BYTES = 140;
  public static final int MAX_USER_DATA_SEPTETS = 160;
  public static final int MAX_USER_DATA_SEPTETS_WITH_HEADER = 153;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SmsMessage(a2w.Hidden hidden) { }
  @Deprecated public SmsMessage() { this((a2w.Hidden) null); }
  @a2w.Absent public static int[] calculateLength(java.lang.CharSequence messageBody, boolean use7bitOnly) { return new int[0]; }
  @a2w.Absent public static int[] calculateLength(java.lang.String messageBody, boolean use7bitOnly) { return new int[0]; }
  @a2w.Absent public static android.telephony.gsm.SmsMessage createFromPdu(byte[] pdu) { return null; }
  @a2w.Absent public java.lang.String getDisplayMessageBody() { return null; }
  @a2w.Absent public java.lang.String getDisplayOriginatingAddress() { return null; }
  @a2w.Absent public java.lang.String getEmailBody() { return null; }
  @a2w.Absent public java.lang.String getEmailFrom() { return null; }
  @a2w.Absent public int getIndexOnSim() { return 0; }
  @a2w.Absent public java.lang.String getMessageBody() { return null; }
  @a2w.Absent public android.telephony.gsm.SmsMessage.MessageClass getMessageClass() { return null; }
  @a2w.Absent public java.lang.String getOriginatingAddress() { return null; }
  @a2w.Absent public byte[] getPdu() { return new byte[0]; }
  @a2w.Absent public int getProtocolIdentifier() { return 0; }
  @a2w.Absent public java.lang.String getPseudoSubject() { return null; }
  @a2w.Absent public java.lang.String getServiceCenterAddress() { return null; }
  @a2w.Absent public int getStatus() { return 0; }
  @a2w.Absent public int getStatusOnSim() { return 0; }
  @a2w.Absent public static android.telephony.gsm.SmsMessage.SubmitPdu getSubmitPdu(java.lang.String scAddress, java.lang.String destinationAddress, java.lang.String message, boolean statusReportRequested) { return null; }
  @a2w.Absent public static android.telephony.gsm.SmsMessage.SubmitPdu getSubmitPdu(java.lang.String scAddress, java.lang.String destinationAddress, short destinationPort, byte[] data, boolean statusReportRequested) { return null; }
  @a2w.Absent public static int getTPLayerLengthForPDU(java.lang.String pdu) { return 0; }
  @a2w.Absent public long getTimestampMillis() { return 0L; }
  @a2w.Absent public byte[] getUserData() { return new byte[0]; }
  @a2w.Absent public boolean isCphsMwiMessage() { return false; }
  @a2w.Absent public boolean isEmail() { return false; }
  @a2w.Absent public boolean isMWIClearMessage() { return false; }
  @a2w.Absent public boolean isMWISetMessage() { return false; }
  @a2w.Absent public boolean isMwiDontStore() { return false; }
  @a2w.Absent public boolean isReplace() { return false; }
  @a2w.Absent public boolean isReplyPathPresent() { return false; }
  @a2w.Absent public boolean isStatusReportMessage() { return false; }

    public enum MessageClass {
    CLASS_0, CLASS_1, CLASS_2, CLASS_3, UNKNOWN;
  }

    public static class SubmitPdu {
    public byte[] encodedMessage;
    public byte[] encodedScAddress;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SubmitPdu(a2w.Hidden hidden) { }
    @Deprecated public SubmitPdu() { this((a2w.Hidden) null); }
    public java.lang.String toString() { return getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(this)); }
  }
}

package a2w.jdk.javax.net.ssl;

/** javax.net.ssl.SSLEngineResult. */
public class SSLEngineResult {
  /** (the API's order: the ordinals matter) */
  public static enum Status { BUFFER_UNDERFLOW, BUFFER_OVERFLOW, OK, CLOSED }

  /** (the API's order: the ordinals matter) */
  public static enum HandshakeStatus { NOT_HANDSHAKING, FINISHED, NEED_TASK, NEED_WRAP, NEED_UNWRAP, NEED_UNWRAP_AGAIN }

  private final Status status;
  private final HandshakeStatus handshakeStatus;
  private final int bytesConsumed, bytesProduced;
  private final long sequenceNumber;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLEngineResult(a2w.Hidden hidden) { this(Status.OK, HandshakeStatus.NOT_HANDSHAKING, 0, 0); }

  public SSLEngineResult(Status status, HandshakeStatus handshakeStatus, int bytesConsumed, int bytesProduced) {
    this(status, handshakeStatus, bytesConsumed, bytesProduced, -1);
  }

  public SSLEngineResult(Status status, HandshakeStatus handshakeStatus, int bytesConsumed, int bytesProduced, long sequenceNumber) {
    if (status == null || handshakeStatus == null || bytesConsumed < 0 || bytesProduced < 0) throw new IllegalArgumentException("Invalid Parameter(s)");
    this.status = status;
    this.handshakeStatus = handshakeStatus;
    this.bytesConsumed = bytesConsumed;
    this.bytesProduced = bytesProduced;
    this.sequenceNumber = sequenceNumber;
  }

  public final Status getStatus() { return status; }
  public final HandshakeStatus getHandshakeStatus() { return handshakeStatus; }
  public final int bytesConsumed() { return bytesConsumed; }
  public final int bytesProduced() { return bytesProduced; }
  public final long sequenceNumber() { return sequenceNumber; }

  @Override public String toString() {
    return "Status = " + status + " HandshakeStatus = " + handshakeStatus + "\nbytesConsumed = " + bytesConsumed + " bytesProduced = " + bytesProduced
        + (sequenceNumber == -1 ? "" : " sequenceNumber = " + Long.toUnsignedString(sequenceNumber));
  }
}

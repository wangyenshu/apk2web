package a2w.jdk.security.cert;

/** java.security.cert.CertPathValidatorException: the path, the index of the certificate that failed, and why. */
public class CertPathValidatorException extends java.security.GeneralSecurityException {
  private static final long serialVersionUID = -3083180014971893139L;
  private final int index;
  private final CertPath certPath;
  private final Reason reason;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertPathValidatorException(a2w.Hidden hidden) { this(null, null); }
  public CertPathValidatorException() { this(null, null); }
  public CertPathValidatorException(String msg) { this(msg, null); }
  public CertPathValidatorException(Throwable cause) { this(cause == null ? null : cause.toString(), cause); }
  public CertPathValidatorException(String msg, Throwable cause) { this(msg, cause, null, -1); }
  public CertPathValidatorException(String msg, Throwable cause, CertPath certPath, int index) {
    this(msg, cause, certPath, index, BasicReason.UNSPECIFIED);
  }
  public CertPathValidatorException(String msg, Throwable cause, CertPath certPath, int index, Reason reason) {
    super(msg, cause);
    if (certPath == null && index != -1) throw new IllegalArgumentException();
    if (index < -1 || certPath != null && index >= certPath.getCertificates().size()) throw new IndexOutOfBoundsException();
    if (reason == null) throw new NullPointerException("reason can't be null");
    this.certPath = certPath;
    this.index = index;
    this.reason = reason;
  }
  public CertPath getCertPath() { return certPath; }
  public int getIndex() { return index; }
  public Reason getReason() { return reason; }

  public static interface Reason extends java.io.Serializable { }

  public static enum BasicReason implements Reason {
    UNSPECIFIED, EXPIRED, NOT_YET_VALID, REVOKED, UNDETERMINED_REVOCATION_STATUS, INVALID_SIGNATURE, ALGORITHM_CONSTRAINED
  }
}

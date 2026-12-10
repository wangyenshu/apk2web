package a2w.jdk.security.cert;

import java.io.ObjectStreamException;
import java.util.Iterator;
import java.util.List;

/** java.security.cert.CertPath: paths compare by type and certificates. */
public abstract class CertPath implements java.io.Serializable {
  private static final long serialVersionUID = 6068470306649138683L;
  private final String type;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertPath(a2w.Hidden hidden) { type = null; }
  protected CertPath(String type) { this.type = type; }

  public String getType() { return type; }
  public abstract Iterator<String> getEncodings();
  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof CertPath)) return false;
    CertPath o = (CertPath) other;
    return o.getType().equals(type) && getCertificates().equals(o.getCertificates());
  }
  public int hashCode() { return 31 * type.hashCode() + getCertificates().hashCode(); }
  public String toString() {
    StringBuilder sb = new StringBuilder("\n" + type + " Cert Path: length = " + getCertificates().size() + ".\n");
    sb.append("[\n");
    int i = 1;
    for (Certificate c : getCertificates()) {
      sb.append("=========================================================Certificate ").append(i++).append(" start.\n");
      sb.append(c.toString());
      sb.append("\n=========================================================Certificate ").append(i - 1).append(" end.\n\n\n");
    }
    sb.append("\n]");
    return sb.toString();
  }
  public abstract byte[] getEncoded() throws CertificateEncodingException;
  public abstract byte[] getEncoded(String encoding) throws CertificateEncodingException;
  public abstract List<? extends Certificate> getCertificates();

  protected Object writeReplace() throws ObjectStreamException {
    try {
      return new CertPathRep(type, getEncoded());
    } catch (CertificateException e) {
      throw new a2w.jdk.io.NotSerializableException("java.security.cert.CertPath: " + type + ": " + e.getMessage());
    }
  }

  /** a path's serialized form: its type and default encoding */
  protected static class CertPathRep implements java.io.Serializable {
    private static final long serialVersionUID = 3015633072427920915L;
    private final String type;
    private final byte[] data;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public CertPathRep(a2w.Hidden hidden) { type = null; data = null; }
    protected CertPathRep(String type, byte[] data) { this.type = type; this.data = data; }
    protected Object readResolve() throws ObjectStreamException {
      try {
        return CertificateFactory.getInstance(type).generateCertPath(new java.io.ByteArrayInputStream(data));
      } catch (CertificateException e) {
        throw new a2w.jdk.io.NotSerializableException("java.security.cert.CertPath: " + type + ": " + e.getMessage());
      }
    }
  }
}

package a2w.jdk.security.cert;

import a2w.crypto.Der;
import java.io.IOException;
import java.util.List;

/** java.security.cert.PolicyQualifierInfo: a qualifier of a certificate policy (its OID and encoded qualifier) */
public class PolicyQualifierInfo {
  private final byte[] encoded;
  private final String id;
  private final byte[] qualifier;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PolicyQualifierInfo(a2w.Hidden hidden) { encoded = null; id = null; qualifier = null; }
  public PolicyQualifierInfo(byte[] encoded) throws IOException {
    this.encoded = encoded.clone();
    Der.Value v = Der.read(this.encoded);
    v.expect(Der.SEQUENCE);
    List<Der.Value> c = v.children();
    id = c.get(0).oid();
    qualifier = c.size() > 1 ? c.get(1).encoded() : null;
  }
  public final String getPolicyQualifierId() { return id; }
  public final byte[] getEncoded() { return encoded.clone(); }
  public final byte[] getPolicyQualifier() { return qualifier == null ? null : qualifier.clone(); }
  public String toString() {
    return "PolicyQualifierInfo: [\n  qualifierID: " + id + "\n  qualifier: " + (qualifier == null ? "null" : a2w.crypto.jca.X509.hexOf(qualifier)) + "\n]";
  }
}

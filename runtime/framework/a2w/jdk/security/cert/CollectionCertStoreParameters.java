package a2w.jdk.security.cert;

import java.util.Collection;
import java.util.Collections;

/** java.security.cert.CollectionCertStoreParameters */
public class CollectionCertStoreParameters implements CertStoreParameters {
  private final Collection<?> coll;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CollectionCertStoreParameters(a2w.Hidden hidden) { this(); }
  public CollectionCertStoreParameters(Collection<?> collection) {
    if (collection == null) throw new NullPointerException();
    coll = collection;
  }
  public CollectionCertStoreParameters() { coll = Collections.EMPTY_SET; }
  public Collection<?> getCollection() { return coll; }
  public Object clone() {
    try {
      return super.clone();
    } catch (CloneNotSupportedException e) {
      throw new InternalError(e.toString(), e);
    }
  }
  public String toString() { return "CollectionCertStoreParameters: [\n  collection: " + coll + "\n]"; }
}

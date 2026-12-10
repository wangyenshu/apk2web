package a2w.jdk.security.cert;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** java.security.cert.PKIXRevocationChecker */
public abstract class PKIXRevocationChecker extends PKIXCertPathChecker {
  private URI ocspResponder;
  private X509Certificate ocspResponderCert;
  private List<Extension> ocspExtensions = Collections.emptyList();
  private Map<X509Certificate, byte[]> ocspResponses = Collections.emptyMap();
  private Set<Option> options = Collections.emptySet();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PKIXRevocationChecker(a2w.Hidden hidden) { super(hidden); }
  protected PKIXRevocationChecker() { }

  public void setOcspResponder(URI uri) { ocspResponder = uri; }
  public URI getOcspResponder() { return ocspResponder; }
  public void setOcspResponderCert(X509Certificate cert) { ocspResponderCert = cert; }
  public X509Certificate getOcspResponderCert() { return ocspResponderCert; }
  public void setOcspExtensions(List<Extension> extensions) {
    ocspExtensions = extensions == null ? Collections.<Extension>emptyList() : new ArrayList<>(extensions);
  }
  public List<Extension> getOcspExtensions() { return Collections.unmodifiableList(ocspExtensions); }
  public void setOcspResponses(Map<X509Certificate, byte[]> responses) {
    if (responses == null) {
      ocspResponses = Collections.<X509Certificate, byte[]>emptyMap();
    } else {
      Map<X509Certificate, byte[]> copy = new HashMap<>(responses.size());
      for (Map.Entry<X509Certificate, byte[]> e : responses.entrySet()) copy.put(e.getKey(), e.getValue().clone());
      ocspResponses = copy;
    }
  }
  public Map<X509Certificate, byte[]> getOcspResponses() {
    Map<X509Certificate, byte[]> copy = new HashMap<>(ocspResponses.size());
    for (Map.Entry<X509Certificate, byte[]> e : ocspResponses.entrySet()) copy.put(e.getKey(), e.getValue().clone());
    return copy;
  }
  public void setOptions(Set<Option> options) { this.options = options == null ? Collections.<Option>emptySet() : new HashSet<>(options); }
  public Set<Option> getOptions() { return Collections.unmodifiableSet(options); }
  public abstract List<CertPathValidatorException> getSoftFailExceptions();

  public PKIXRevocationChecker clone() {
    PKIXRevocationChecker copy = (PKIXRevocationChecker) super.clone();
    copy.ocspExtensions = new ArrayList<>(ocspExtensions);
    copy.ocspResponses = new HashMap<>(ocspResponses);
    for (Map.Entry<X509Certificate, byte[]> e : copy.ocspResponses.entrySet()) e.setValue(e.getValue().clone());
    copy.options = new HashSet<>(options);
    return copy;
  }

  public enum Option { ONLY_END_ENTITY, PREFER_CRLS, NO_FALLBACK, SOFT_FAIL }
}

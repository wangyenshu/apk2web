package a2w.jdk.javax.net.ssl;

import a2w.jdk.security.AlgorithmConstraints;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** javax.net.ssl.SSLParameters: copies in and out, as the JDK's does. */
public class SSLParameters {
  private String[] cipherSuites, protocols;
  private boolean wantClientAuth, needClientAuth;
  private String identificationAlgorithm;
  private AlgorithmConstraints algorithmConstraints;
  private Map<Integer, SNIServerName> sniNames;
  private Map<Integer, SNIMatcher> sniMatchers;
  private boolean preferLocalCipherSuites;
  private boolean enableRetransmissions = true;
  private int maximumPacketSize;
  private String[] applicationProtocols = new String[0];
  private String[] signatureSchemes, namedGroups;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLParameters(a2w.Hidden hidden) { }

  public SSLParameters() { }
  public SSLParameters(String[] cipherSuites) { setCipherSuites(cipherSuites); }
  public SSLParameters(String[] cipherSuites, String[] protocols) {
    setCipherSuites(cipherSuites);
    setProtocols(protocols);
  }

  private static String[] clone(String[] s) { return s == null ? null : s.clone(); }

  public String[] getCipherSuites() { return clone(cipherSuites); }
  public void setCipherSuites(String[] cipherSuites) { this.cipherSuites = clone(cipherSuites); }
  public String[] getProtocols() { return clone(protocols); }
  public void setProtocols(String[] protocols) { this.protocols = clone(protocols); }

  public boolean getWantClientAuth() { return wantClientAuth; }
  public void setWantClientAuth(boolean wantClientAuth) {
    this.wantClientAuth = wantClientAuth;
    this.needClientAuth = false;
  }
  public boolean getNeedClientAuth() { return needClientAuth; }
  public void setNeedClientAuth(boolean needClientAuth) {
    this.wantClientAuth = false;
    this.needClientAuth = needClientAuth;
  }

  public AlgorithmConstraints getAlgorithmConstraints() { return algorithmConstraints; }
  public void setAlgorithmConstraints(AlgorithmConstraints constraints) { this.algorithmConstraints = constraints; }

  public String getEndpointIdentificationAlgorithm() { return identificationAlgorithm; }
  public void setEndpointIdentificationAlgorithm(String algorithm) { this.identificationAlgorithm = algorithm; }

  public final void setServerNames(List<SNIServerName> serverNames) {
    if (serverNames == null) {
      sniNames = null;
      return;
    }
    Map<Integer, SNIServerName> m = new LinkedHashMap<>();
    for (SNIServerName n : serverNames) {
      if (m.put(n.getType(), n) != null) throw new IllegalArgumentException("Duplicated server name of type " + n.getType());
    }
    sniNames = m;
  }
  public final List<SNIServerName> getServerNames() {
    return sniNames == null ? null : Collections.unmodifiableList(new ArrayList<>(sniNames.values()));
  }

  public final void setSNIMatchers(Collection<SNIMatcher> matchers) {
    if (matchers == null) {
      sniMatchers = null;
      return;
    }
    Map<Integer, SNIMatcher> m = new LinkedHashMap<>();
    for (SNIMatcher x : matchers) {
      if (m.put(x.getType(), x) != null) throw new IllegalArgumentException("Duplicated server name of type " + x.getType());
    }
    sniMatchers = m;
  }
  public final Collection<SNIMatcher> getSNIMatchers() {
    return sniMatchers == null ? null : Collections.unmodifiableList(new ArrayList<>(sniMatchers.values()));
  }

  public final void setUseCipherSuitesOrder(boolean honorOrder) { this.preferLocalCipherSuites = honorOrder; }
  public final boolean getUseCipherSuitesOrder() { return preferLocalCipherSuites; }

  public void setEnableRetransmissions(boolean enableRetransmissions) { this.enableRetransmissions = enableRetransmissions; }
  public boolean getEnableRetransmissions() { return enableRetransmissions; }

  public void setMaximumPacketSize(int maximumPacketSize) {
    if (maximumPacketSize < 0) throw new IllegalArgumentException("The maximum packet size cannot be negative");
    this.maximumPacketSize = maximumPacketSize;
  }
  public int getMaximumPacketSize() { return maximumPacketSize; }

  public String[] getApplicationProtocols() { return applicationProtocols.clone(); }
  public void setApplicationProtocols(String[] protocols) {
    if (protocols == null) throw new IllegalArgumentException("protocols was null");
    String[] p = protocols.clone();
    for (String s : p) {
      if (s == null || s.isEmpty()) throw new IllegalArgumentException("An element of protocols was null/empty");
    }
    applicationProtocols = p;
  }

  public String[] getSignatureSchemes() { return clone(signatureSchemes); }
  public void setSignatureSchemes(String[] signatureSchemes) { this.signatureSchemes = checked(signatureSchemes, "signatureSchemes"); }
  public String[] getNamedGroups() { return clone(namedGroups); }
  public void setNamedGroups(String[] namedGroups) { this.namedGroups = checked(namedGroups, "namedGroups"); }

  private static String[] checked(String[] a, String what) {
    if (a == null) return null;
    List<String> l = new ArrayList<>();
    for (String s : a) {
      if (s == null || s.trim().isEmpty()) throw new IllegalArgumentException("An element of " + what + " is null or blank");
      if (l.contains(s)) throw new IllegalArgumentException("Duplicate element of " + what + ": " + s);
      l.add(s);
    }
    return l.toArray(new String[0]);
  }
}

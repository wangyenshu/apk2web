package com.android.org.conscrypt;

import a2w.jdk.security.PublicKey;
import a2w.jdk.security.cert.TrustAnchor;
import a2w.jdk.security.cert.X509Certificate;
import a2w.jdk.javax.security.auth.x500.X500Principal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Conscrypt's TrustedCertificateIndex: trust anchors by subject, for the issuer and the anchor of a certificate. */
public final class TrustedCertificateIndex {
  private final Map<X500Principal, List<TrustAnchor>> subjectToTrustAnchors = new HashMap<>();

  public TrustedCertificateIndex() {}

  public TrustedCertificateIndex(Set<TrustAnchor> anchors) { index(anchors); }

  private void index(Set<TrustAnchor> anchors) {
    for (TrustAnchor a : anchors) index(a);
  }

  public TrustAnchor index(X509Certificate cert) {
    TrustAnchor anchor = new TrustAnchor(cert, null);
    index(anchor);
    return anchor;
  }

  public void index(TrustAnchor anchor) {
    X500Principal subject = anchor.getTrustedCert() != null ? anchor.getTrustedCert().getSubjectX500Principal() : anchor.getCA();
    synchronized (subjectToTrustAnchors) {
      List<TrustAnchor> anchors = subjectToTrustAnchors.computeIfAbsent(subject, k -> new ArrayList<>(1));
      // the same certificate (by encoding) once
      if (anchor.getTrustedCert() != null) {
        for (TrustAnchor a : anchors) if (anchor.getTrustedCert().equals(a.getTrustedCert())) return;
      }
      anchors.add(anchor);
    }
  }

  public void reset() {
    synchronized (subjectToTrustAnchors) {
      subjectToTrustAnchors.clear();
    }
  }

  public void reset(Set<TrustAnchor> anchors) {
    synchronized (subjectToTrustAnchors) {
      reset();
      index(anchors);
    }
  }

  private static PublicKey keyOf(TrustAnchor a) { return a.getTrustedCert() != null ? a.getTrustedCert().getPublicKey() : a.getCAPublicKey(); }

  /** the anchor that issued cert: its subject is cert's issuer and cert's signature verifies with its key */
  public TrustAnchor findByIssuerAndSignature(X509Certificate cert) {
    X500Principal issuer = cert.getIssuerX500Principal();
    synchronized (subjectToTrustAnchors) {
      List<TrustAnchor> anchors = subjectToTrustAnchors.get(issuer);
      if (anchors == null) return null;
      for (TrustAnchor a : anchors) {
        try {
          cert.verify(keyOf(a));
          return a;
        } catch (Exception ignored) {
          // the next one
        }
      }
    }
    return null;
  }

  /** the anchor with cert's subject and public key */
  public TrustAnchor findBySubjectAndPublicKey(X509Certificate cert) {
    X500Principal subject = cert.getSubjectX500Principal();
    synchronized (subjectToTrustAnchors) {
      List<TrustAnchor> anchors = subjectToTrustAnchors.get(subject);
      if (anchors == null) return null;
      for (TrustAnchor a : anchors) {
        PublicKey k = keyOf(a);
        if (k != null && Arrays.equals(k.getEncoded(), cert.getPublicKey().getEncoded())) return a;
      }
    }
    return null;
  }

  /** every anchor that issued cert */
  public Set<TrustAnchor> findAllByIssuerAndSignature(X509Certificate cert) {
    Set<TrustAnchor> result = new LinkedHashSet<>();
    synchronized (subjectToTrustAnchors) {
      List<TrustAnchor> anchors = subjectToTrustAnchors.get(cert.getIssuerX500Principal());
      if (anchors == null) return result;
      for (TrustAnchor a : anchors) {
        try {
          cert.verify(keyOf(a));
          result.add(a);
        } catch (Exception ignored) {
          // not this one
        }
      }
    }
    return result;
  }
}

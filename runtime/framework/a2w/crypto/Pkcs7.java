package a2w.crypto;

import a2w.jdk.MessageDigest;
import a2w.jdk.security.Signature;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateFactory;
import a2w.jdk.security.cert.X509Certificate;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * (not API) PKCS #7 / CMS SignedData verification, as JAR signature blocks (META-INF/*.RSA, *.DSA, *.EC) need it: the
 * signer infos' signatures are checked with the certificates the block carries, over the detached content (the
 * signature file) or the block's own, through signed attributes (their message digest) when there are some.
 */
public final class Pkcs7 {
  private Pkcs7() {}

  static final String SIGNED_DATA = "1.2.840.113549.1.7.2", MESSAGE_DIGEST = "1.2.840.113549.1.9.4", CONTENT_TYPE = "1.2.840.113549.1.9.3";

  /** {digest OID, MessageDigest name, Signature prefix} */
  private static final String[][] DIGESTS = {
      {"1.3.14.3.2.26", "SHA-1", "SHA1"}, {"2.16.840.1.101.3.4.2.4", "SHA-224", "SHA224"}, {"2.16.840.1.101.3.4.2.1", "SHA-256", "SHA256"},
      {"2.16.840.1.101.3.4.2.2", "SHA-384", "SHA384"}, {"2.16.840.1.101.3.4.2.3", "SHA-512", "SHA512"}, {"1.2.840.113549.2.5", "MD5", "MD5"},
  };
  /** {signature OID, Signature name or "*with<KEY>" for a key algorithm whose digest the signer info names} */
  private static final String[][] SIGNATURES = {
      {"1.2.840.113549.1.1.1", "*withRSA"}, {"1.2.840.113549.1.1.4", "MD5withRSA"}, {"1.2.840.113549.1.1.5", "SHA1withRSA"},
      {"1.2.840.113549.1.1.14", "SHA224withRSA"}, {"1.2.840.113549.1.1.11", "SHA256withRSA"}, {"1.2.840.113549.1.1.12", "SHA384withRSA"},
      {"1.2.840.113549.1.1.13", "SHA512withRSA"},
      {"1.2.840.10045.2.1", "*withECDSA"}, {"1.2.840.10045.4.1", "SHA1withECDSA"}, {"1.2.840.10045.4.3.1", "SHA224withECDSA"},
      {"1.2.840.10045.4.3.2", "SHA256withECDSA"}, {"1.2.840.10045.4.3.3", "SHA384withECDSA"}, {"1.2.840.10045.4.3.4", "SHA512withECDSA"},
      {"1.2.840.10040.4.1", "*withDSA"}, {"1.2.840.10040.4.3", "SHA1withDSA"}, {"2.16.840.1.101.3.4.3.1", "SHA224withDSA"},
      {"2.16.840.1.101.3.4.3.2", "SHA256withDSA"},
  };

  private static String[] digest(String oid) {
    for (String[] d : DIGESTS) if (d[0].equals(oid)) return d;
    return null;
  }

  /** the certificates a SignedData block carries, in their order */
  public static List<X509Certificate> certificates(byte[] block) throws GeneralSecurityException {
    try {
      Der.Value signedData = signedData(block);
      List<X509Certificate> certs = new ArrayList<>();
      CertificateFactory cf = CertificateFactory.getInstance("X.509");
      for (Der.Value v : signedData.children()) {
        if (!v.isContext(0)) continue;
        for (Der.Value c : v.children()) certs.add((X509Certificate) cf.generateCertificate(new ByteArrayInputStream(c.encoded())));
      }
      return certs;
    } catch (IOException e) {
      throw new GeneralSecurityException("Malformed PKCS #7 block: " + e.getMessage(), e);
    }
  }

  private static Der.Value signedData(byte[] block) throws IOException {
    Der.Value info = Der.read(block);
    List<Der.Value> c = info.children();
    if (c.size() < 2 || !SIGNED_DATA.equals(c.get(0).oid()) || !c.get(1).isContext(0)) throw new IOException("not a SignedData");
    return c.get(1).child(0);
  }

  /**
   * The certificate chain (the signer's certificate first, then its issuers among the block's certificates) of the
   * first signer info whose signature verifies over the content: the detached content given, else the block's own.
   */
  public static X509Certificate[] verify(byte[] block, byte[] detached) throws GeneralSecurityException {
    Der.Value sd;
    try {
      sd = signedData(block);
    } catch (IOException e) {
      throw new GeneralSecurityException("Malformed PKCS #7 block: " + e.getMessage(), e);
    }
    List<X509Certificate> certs = certificates(block);
    try {
      List<Der.Value> parts = sd.children();
      Der.Value encap = parts.get(2);
      byte[] content = detached;
      String contentType = encap.child(0).oid();
      if (content == null) {
        List<Der.Value> ec = encap.children();
        if (ec.size() < 2) throw new GeneralSecurityException("No content to verify");
        content = ec.get(1).child(0).content();
      }
      Der.Value signerInfos = parts.get(parts.size() - 1);
      GeneralSecurityException failure = null;
      for (Der.Value si : signerInfos.children()) {
        try {
          X509Certificate signer = verifySigner(si, certs, content, contentType);
          if (signer != null) return chain(signer, certs);
        } catch (GeneralSecurityException e) {
          failure = e;
        }
      }
      if (failure != null) throw failure;
      throw new GeneralSecurityException("Failed to verify signature: no verified SignerInfos");
    } catch (IOException | RuntimeException e) {
      throw new GeneralSecurityException("Malformed PKCS #7 block: " + e.getMessage(), e);
    }
  }

  private static X509Certificate verifySigner(Der.Value si, List<X509Certificate> certs, byte[] content, String contentType)
      throws IOException, GeneralSecurityException {
    List<Der.Value> f = si.children();
    int i = 1;
    Der.Value sid = f.get(i++);
    X509Certificate signer = null;
    if (sid.isContext(0)) {
      // a subject key identifier
      byte[] ski = sid.content();
      for (X509Certificate c : certs) {
        byte[] ext = c.getExtensionValue("2.5.29.14");
        if (ext != null && Arrays.equals(Der.read(Der.read(ext).content()).content(), ski)) { signer = c; break; }
      }
    } else {
      byte[] issuer = sid.child(0).encoded();
      BigInteger serial = sid.child(1).integer();
      for (X509Certificate c : certs) {
        if (c.getSerialNumber().equals(serial) && Arrays.equals(c.getIssuerX500Principal().getEncoded(), issuer)) { signer = c; break; }
      }
    }
    if (signer == null) throw new GeneralSecurityException("Signer certificate not found in the block");
    String[] dig = digest(f.get(i++).child(0).oid());
    if (dig == null) throw new GeneralSecurityException("Unsupported digest algorithm");
    Der.Value signedAttrs = null;
    if (f.get(i).isContext(0)) signedAttrs = f.get(i++);
    String sigOid = f.get(i++).child(0).oid();
    byte[] signature = f.get(i).octets();
    String alg = null;
    for (String[] s : SIGNATURES) if (s[0].equals(sigOid)) alg = s[1].startsWith("*") ? dig[2] + s[1].substring(1) : s[1];
    if (alg == null) throw new GeneralSecurityException("Unsupported signature algorithm " + sigOid);
    byte[] signed = content;
    if (signedAttrs != null) {
      byte[] md = null;
      String type = null;
      for (Der.Value attr : signedAttrs.children()) {
        String oid = attr.child(0).oid();
        if (MESSAGE_DIGEST.equals(oid)) md = attr.child(1).child(0).octets();
        else if (CONTENT_TYPE.equals(oid)) type = attr.child(1).child(0).oid();
      }
      if (md == null) throw new GeneralSecurityException("Signed attributes without a message digest");
      if (type != null && !type.equals(contentType)) throw new GeneralSecurityException("Content type mismatch");
      if (!MessageDigest.isEqual(md, MessageDigest.getInstance(dig[1]).digest(content))) {
        throw new GeneralSecurityException("Message digest mismatch");
      }
      signed = signedAttrs.encoded();
      signed[0] = 0x31;   // their DER as a SET OF, not the [0] they are tagged with
    }
    Signature s = Signature.getInstance(alg);
    s.initVerify(signer.getPublicKey());
    s.update(signed);
    if (!s.verify(signature)) throw new GeneralSecurityException("Signature verification failed");
    return signer;
  }

  /** the signer's certificate, then each issuer the block carries, until a self-signed one or one not there */
  private static X509Certificate[] chain(X509Certificate signer, List<X509Certificate> certs) {
    List<X509Certificate> chain = new ArrayList<>();
    chain.add(signer);
    X509Certificate c = signer;
    while (!c.getIssuerX500Principal().equals(c.getSubjectX500Principal())) {
      X509Certificate next = null;
      for (X509Certificate k : certs) {
        if (!chain.contains(k) && k.getSubjectX500Principal().equals(c.getIssuerX500Principal())) { next = k; break; }
      }
      if (next == null) break;
      chain.add(next);
      c = next;
    }
    return chain.toArray(new X509Certificate[0]);
  }

  /** for callers that hold certificates as the general type */
  public static Certificate[] asCertificates(X509Certificate[] chain) {
    return chain == null ? null : Arrays.copyOf(chain, chain.length, Certificate[].class);
  }
}

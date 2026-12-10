package a2w.crypto.jca;

import a2w.crypto.Der;
import a2w.crypto.X500Name;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.javax.security.auth.x500.X500Principal;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.Principal;
import a2w.jdk.security.Provider;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.SignatureException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.cert.CRL;
import a2w.jdk.security.cert.CRLException;
import a2w.jdk.security.cert.CertPath;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateEncodingException;
import a2w.jdk.security.cert.CertificateException;
import a2w.jdk.security.cert.CertificateExpiredException;
import a2w.jdk.security.cert.CertificateFactorySpi;
import a2w.jdk.security.cert.CertificateNotYetValidException;
import a2w.jdk.security.cert.CertificateParsingException;
import a2w.jdk.security.cert.X509CRL;
import a2w.jdk.security.cert.X509CRLEntry;
import a2w.jdk.security.cert.X509Certificate;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * X.509: certificates, CRLs and certificate paths decoded from DER (and PEM, and PKCS#7 bundles), AndroidOpenSSL's
 * CertificateFactory, and the extension and name decoding X509Certificate's own methods share.
 */
public final class X509 {
  private X509() {}

  // ------------------------------------------------------------------ reading

  /** one DER value from a stream: exactly its bytes (so that a stream can carry several) */
  public static byte[] readDer(InputStream in) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    int tag = in.read();
    if (tag < 0) throw new IOException("End of stream");
    out.write(tag);
    int len = in.read();
    if (len < 0) throw new IOException("Truncated DER value");
    out.write(len);
    if (len >= 0x80) {
      int n = len & 0x7f;
      if (n == 0 || n > 4) throw new IOException("Unsupported DER length");
      len = 0;
      for (int i = 0; i < n; i++) {
        int b = in.read();
        if (b < 0) throw new IOException("Truncated DER length");
        out.write(b);
        len = (len << 8) | b;
      }
      if (len < 0) throw new IOException("DER length too large");
    }
    byte[] content = new byte[len];
    int off = 0;
    while (off < len) {
      int n = in.read(content, off, len - off);
      if (n < 0) throw new IOException("Truncated DER value");
      off += n;
    }
    out.write(content, 0, len);
    return out.toByteArray();
  }

  /** the next item of a stream: {"DER", bytes}, {"PEM type", bytes}, or null at its end */
  static Object[] readItem(InputStream in) throws IOException {
    if (!in.markSupported()) throw new IOException("mark not supported");
    int c;
    while (true) {
      in.mark(1);
      c = in.read();
      if (c < 0) return null;
      if (c != ' ' && c != '\t' && c != '\r' && c != '\n') break;
    }
    if (c != '-') {
      in.reset();
      if (c == 0x30) return new Object[] {"DER", readDer(in)};
      // a base64 certificate without its PEM lines
      return new Object[] {"BASE64", base64(readRest(in))};
    }
    // -----BEGIN TYPE-----
    StringBuilder line = new StringBuilder("-");
    while ((c = in.read()) >= 0 && c != '\n') line.append((char) c);
    String begin = line.toString().trim();
    if (!begin.startsWith("-----BEGIN ") || !begin.endsWith("-----")) throw new IOException("Not a PEM header: " + begin);
    String type = begin.substring(11, begin.length() - 5);
    StringBuilder body = new StringBuilder();
    while (true) {
      line.setLength(0);
      while ((c = in.read()) >= 0 && c != '\n') line.append((char) c);
      String l = line.toString().trim();
      if (l.startsWith("-----END ")) break;
      if (c < 0) throw new IOException("Missing PEM footer for " + type);
      if (l.indexOf(':') > 0) continue;   // RFC 1421 headers
      body.append(l);
    }
    return new Object[] {type, base64(body.toString())};
  }

  private static String readRest(InputStream in) throws IOException {
    StringBuilder sb = new StringBuilder();
    int c;
    while ((c = in.read()) >= 0) sb.append((char) c);
    return sb.toString();
  }

  /** base64 (MIME: line breaks and other whitespace skipped) */
  static byte[] base64(String s) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    int acc = 0, bits = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      int v;
      if (c >= 'A' && c <= 'Z') v = c - 'A';
      else if (c >= 'a' && c <= 'z') v = c - 'a' + 26;
      else if (c >= '0' && c <= '9') v = c - '0' + 52;
      else if (c == '+' || c == '-') v = 62;
      else if (c == '/' || c == '_') v = 63;
      else if (c == '=') break;
      else if (c == ' ' || c == '\t' || c == '\r' || c == '\n') continue;
      else throw new IOException("Invalid base64 character '" + c + "'");
      acc = (acc << 6) | v;
      bits += 6;
      if (bits >= 8) {
        bits -= 8;
        out.write((acc >> bits) & 0xff);
      }
    }
    return out.toByteArray();
  }

  static InputStream markable(InputStream in) { return in.markSupported() ? in : new java.io.BufferedInputStream(in); }

  // ------------------------------------------------------------------ names, times, algorithms

  static Date time(Der.Value v) throws IOException {
    String s = v.string();
    int year, i;
    if (v.tag == Der.UTC_TIME) {
      year = Integer.parseInt(s.substring(0, 2));
      year += year >= 50 ? 1900 : 2000;
      i = 2;
    } else if (v.tag == Der.GENERALIZED_TIME) {
      year = Integer.parseInt(s.substring(0, 4));
      i = 4;
    } else {
      throw new IOException("Not a time: tag " + v.tag);
    }
    java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
    c.clear();
    int month = Integer.parseInt(s.substring(i, i + 2)), day = Integer.parseInt(s.substring(i + 2, i + 4));
    int hour = Integer.parseInt(s.substring(i + 4, i + 6)), minute = Integer.parseInt(s.substring(i + 6, i + 8));
    int j = i + 8, second = 0, millis = 0;
    if (j + 1 < s.length() && Character.isDigit(s.charAt(j))) { second = Integer.parseInt(s.substring(j, j + 2)); j += 2; }
    if (j < s.length() && (s.charAt(j) == '.' || s.charAt(j) == ',')) {
      int k = j + 1;
      while (k < s.length() && Character.isDigit(s.charAt(k))) k++;
      String frac = (s.substring(j + 1, k) + "000").substring(0, 3);
      millis = Integer.parseInt(frac);
      j = k;
    }
    c.set(year, month - 1, day, hour, minute, second);
    c.set(java.util.Calendar.MILLISECOND, millis);
    long t = c.getTimeInMillis();
    if (j < s.length() && (s.charAt(j) == '+' || s.charAt(j) == '-')) {
      int off = Integer.parseInt(s.substring(j + 1, j + 3)) * 60 + Integer.parseInt(s.substring(j + 3, j + 5));
      t -= (s.charAt(j) == '+' ? 1 : -1) * off * 60000L;
    }
    return new Date(t);
  }

  static final Map<String, String> SIG_ALGS = new LinkedHashMap<>();
  static {
    SIG_ALGS.put("1.2.840.113549.1.1.4", "MD5withRSA");
    SIG_ALGS.put("1.2.840.113549.1.1.5", "SHA1withRSA");
    SIG_ALGS.put("1.2.840.113549.1.1.14", "SHA224withRSA");
    SIG_ALGS.put("1.2.840.113549.1.1.11", "SHA256withRSA");
    SIG_ALGS.put("1.2.840.113549.1.1.12", "SHA384withRSA");
    SIG_ALGS.put("1.2.840.113549.1.1.13", "SHA512withRSA");
    SIG_ALGS.put("1.2.840.113549.1.1.10", "RSASSA-PSS");
    SIG_ALGS.put("1.2.840.10045.4.1", "SHA1withECDSA");
    SIG_ALGS.put("1.2.840.10045.4.3.1", "SHA224withECDSA");
    SIG_ALGS.put("1.2.840.10045.4.3.2", "SHA256withECDSA");
    SIG_ALGS.put("1.2.840.10045.4.3.3", "SHA384withECDSA");
    SIG_ALGS.put("1.2.840.10045.4.3.4", "SHA512withECDSA");
    SIG_ALGS.put("1.2.840.10040.4.3", "SHA1withDSA");
    SIG_ALGS.put("2.16.840.1.101.3.4.3.1", "SHA224withDSA");
    SIG_ALGS.put("2.16.840.1.101.3.4.3.2", "SHA256withDSA");
    SIG_ALGS.put("1.3.101.112", "Ed25519");
  }
  static String sigAlgName(String oid) { String n = SIG_ALGS.get(oid); return n != null ? n : oid; }

  /** the signature engine for an algorithm identifier (RSASSA-PSS takes its parameters) */
  static a2w.jdk.security.Signature signature(String oid, byte[] params, Object provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    String name = sigAlgName(oid);
    String engine = name;
    a2w.jdk.security.spec.PSSParameterSpec pss = null;
    if (name.equals("RSASSA-PSS")) {
      try {
        a2w.jdk.security.AlgorithmParameters p = a2w.jdk.security.AlgorithmParameters.getInstance("PSS");
        p.init(params);
        pss = p.getParameterSpec(a2w.jdk.security.spec.PSSParameterSpec.class);
        engine = pss.getDigestAlgorithm().replace("-", "") + "withRSA/PSS";
      } catch (IOException | a2w.jdk.security.spec.InvalidParameterSpecException e) {
        throw new NoSuchAlgorithmException("Invalid PSS parameters: " + e.getMessage());
      }
    }
    a2w.jdk.security.Signature s = provider instanceof Provider ? a2w.jdk.security.Signature.getInstance(engine, (Provider) provider)
        : provider instanceof String ? a2w.jdk.security.Signature.getInstance(engine, (String) provider) : a2w.jdk.security.Signature.getInstance(engine);
    if (pss != null) {
      try {
        s.setParameter(pss);
      } catch (a2w.jdk.sec.InvalidAlgorithmParameterException e) {
        throw new NoSuchAlgorithmException(e.getMessage());
      }
    }
    return s;
  }

  public static String hexOf(byte[] b) { return hex(b); }
  /** a DER UTCTime or GeneralizedTime */
  public static Date timeOf(byte[] der) throws IOException { return time(Der.read(der)); }

  static String hex(byte[] b) {
    StringBuilder sb = new StringBuilder();
    for (byte x : b) sb.append(Character.forDigit((x >> 4) & 0xf, 16)).append(Character.forDigit(x & 0xf, 16));
    return sb.toString();
  }

  /** a public key of an algorithm the providers don't implement (DSA, EdDSA, XDH, DH): its algorithm and encoding */
  public static final class OtherPublicKey implements PublicKey {
    private static final long serialVersionUID = 1L;
    private final String algorithm;
    private final byte[] encoded;
    OtherPublicKey(String algorithm, byte[] encoded) { this.algorithm = algorithm; this.encoded = encoded; }
    public String getAlgorithm() { return algorithm; }
    public String getFormat() { return "X.509"; }
    public byte[] getEncoded() { return encoded.clone(); }
    public boolean equals(Object o) { return o instanceof PublicKey && Arrays.equals(encoded, ((PublicKey) o).getEncoded()); }
    public int hashCode() { return Arrays.hashCode(encoded); }
  }

  public static PublicKey publicKeyOf(byte[] spki) throws IOException { return publicKey(spki); }

  static PublicKey publicKey(byte[] spki) throws IOException {
    try {
      return Keys.decodePublic(spki);
    } catch (a2w.jdk.sec.spec.InvalidKeySpecException e) {
      String oid = Der.read(spki).child(0).child(0).oid();
      String alg;
      switch (oid) {
        case "1.2.840.10040.4.1": alg = "DSA"; break;
        case "1.3.101.112": alg = "Ed25519"; break;
        case "1.3.101.113": alg = "Ed448"; break;
        case "1.3.101.110": alg = "XDH"; break;
        case "1.2.840.113549.1.3.1": alg = "DH"; break;
        default: alg = oid;
      }
      return new OtherPublicKey(alg, spki);
    }
  }

  // ------------------------------------------------------------------ extensions

  /** an extension: critical or not, and its extnValue's contents */
  static final class Ext {
    final boolean critical;
    final byte[] value;
    Ext(boolean critical, byte[] value) { this.critical = critical; this.value = value; }
  }

  static Map<String, Ext> extensions(Der.Value seq) throws IOException {
    Map<String, Ext> m = new LinkedHashMap<>();
    for (Der.Value e : seq.children()) {
      List<Der.Value> c = e.children();
      String oid = c.get(0).oid();
      boolean critical = c.size() > 2 && c.get(1).tag == Der.BOOLEAN && c.get(1).bool();
      m.put(oid, new Ext(critical, c.get(c.size() - 1).octets()));
    }
    return m;
  }

  /** the extensions OpenSSL handles (any other critical one is "unsupported") */
  static final Set<String> HANDLED = new HashSet<>(Arrays.asList("2.5.29.14", "2.5.29.15", "2.5.29.17", "2.5.29.18", "2.5.29.19",
      "2.5.29.30", "2.5.29.31", "2.5.29.32", "2.5.29.33", "2.5.29.35", "2.5.29.36", "2.5.29.37", "2.5.29.46", "2.5.29.54",
      "1.3.6.1.5.5.7.1.1", "1.3.6.1.5.5.7.1.14", "2.5.29.20", "2.5.29.21", "2.5.29.24", "2.5.29.27", "2.5.29.28", "2.5.29.29"));

  static Set<String> oids(Map<String, Ext> ext, boolean critical) {
    if (ext == null || ext.isEmpty()) return null;
    Set<String> r = new TreeSet<>();
    for (Map.Entry<String, Ext> e : ext.entrySet()) if (e.getValue().critical == critical) r.add(e.getKey());
    return r;
  }

  static byte[] extensionValue(Map<String, Ext> ext, String oid) {
    if (ext == null || oid == null) return null;
    Ext e = ext.get(oid);
    return e == null ? null : Der.octets(e.value);
  }

  /** GeneralNames as X509Certificate.getSubjectAlternativeNames lists them */
  public static Collection<List<?>> generalNames(byte[] value) throws CertificateParsingException {
    if (value == null) return null;
    try {
      List<List<?>> r = new ArrayList<>();
      for (Der.Value g : Der.read(value).children()) {
        int type = g.tag & 0x1f;
        Object v;
        switch (type) {
          case 1: case 2: case 6: {
            StringBuilder sb = new StringBuilder();
            for (byte b : g.content()) sb.append((char) (b & 0xff));
            v = sb.toString();
            break;
          }
          case 4: v = new X500Principal(X500Name.decode(Der.read(g.content()))).getName(); break;
          case 7: v = ipString(g.content()); break;
          case 8: v = Der.read(Der.tlv(Der.OID, g.content())).oid(); break;
          default: v = g.encoded();
        }
        r.add(Collections.unmodifiableList(Arrays.asList(type, v)));
      }
      return Collections.unmodifiableCollection(r);
    } catch (IOException | RuntimeException e) {
      throw new CertificateParsingException(e.getMessage());
    }
  }

  /** from getExtensionValue's form (the extnValue OCTET STRING) */
  public static Collection<List<?>> generalNamesOf(byte[] extensionValue) throws CertificateParsingException {
    return extensionValue == null ? null : generalNames(unwrap(extensionValue));
  }
  public static List<String> extendedKeyUsageOf(byte[] extensionValue) throws CertificateParsingException {
    return extensionValue == null ? null : extendedKeyUsage(unwrap(extensionValue));
  }
  static byte[] unwrap(byte[] octetString) throws CertificateParsingException {
    try {
      return Der.read(octetString).octets();
    } catch (IOException e) {
      throw new CertificateParsingException(e.getMessage());
    }
  }

  static String ipString(byte[] a) {
    if (a.length == 4) return (a[0] & 0xff) + "." + (a[1] & 0xff) + "." + (a[2] & 0xff) + "." + (a[3] & 0xff);
    if (a.length == 16) {
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < 16; i += 2) {
        if (i > 0) sb.append(':');
        sb.append(Integer.toHexString(((a[i] & 0xff) << 8) | (a[i + 1] & 0xff)));
      }
      return sb.toString();
    }
    return hex(a);
  }

  static List<String> extendedKeyUsage(byte[] value) throws CertificateParsingException {
    if (value == null) return null;
    try {
      List<String> r = new ArrayList<>();
      for (Der.Value o : Der.read(value).children()) r.add(o.oid());
      return Collections.unmodifiableList(r);
    } catch (IOException e) {
      throw new CertificateParsingException(e.getMessage());
    }
  }

  // ------------------------------------------------------------------ certificates

  /** an X.509 certificate (Conscrypt's OpenSSLX509Certificate's answers) */
  public static final class Cert extends X509Certificate {
    private static final long serialVersionUID = 1L;
    private final byte[] encoded, tbs, signature;
    private final int version;
    private final BigInteger serial;
    private final String sigAlgOid;
    private final byte[] sigAlgParams;
    private final byte[] tbsSigAlg, outerSigAlg;
    private final X500Principal issuer, subject;
    private final Date notBefore, notAfter;
    private final PublicKey publicKey;
    private final boolean[] issuerUid, subjectUid;
    private final Map<String, Ext> ext;

    public Cert(byte[] der) throws CertificateParsingException {
      super();
      try {
        Der.Value cert = Der.read(der);
        cert.expect(Der.SEQUENCE);
        List<Der.Value> c = cert.children();
        if (c.size() != 3) throw new IOException("A certificate has three parts");
        Der.Value t = c.get(0);
        t.expect(Der.SEQUENCE);
        encoded = der.clone();
        tbs = t.encoded();
        outerSigAlg = c.get(1).encoded();
        sigAlgOid = c.get(1).child(0).oid();
        sigAlgParams = c.get(1).children().size() > 1 ? c.get(1).child(1).encoded() : null;
        signature = c.get(2).bits();
        List<Der.Value> f = t.children();
        int i = 0;
        if (f.get(0).isContext(0)) {
          version = f.get(0).child(0).intValue() + 1;
          i++;
        } else {
          version = 1;
        }
        serial = f.get(i++).integer();
        tbsSigAlg = f.get(i++).encoded();
        issuer = new X500Principal(X500Name.decode(f.get(i++)));
        List<Der.Value> validity = f.get(i++).children();
        notBefore = time(validity.get(0));
        notAfter = time(validity.get(1));
        subject = new X500Principal(X500Name.decode(f.get(i++)));
        publicKey = publicKey(f.get(i++).encoded());
        boolean[] iu = null, su = null;
        Map<String, Ext> e = null;
        for (; i < f.size(); i++) {
          Der.Value x = f.get(i);
          if (x.isContext(1)) iu = bitArray(x);
          else if (x.isContext(2)) su = bitArray(x);
          else if (x.isContext(3)) e = extensions(x.child(0));
        }
        issuerUid = iu;
        subjectUid = su;
        ext = e;
      } catch (IOException | RuntimeException e) {
        throw new CertificateParsingException("Unable to parse the certificate: " + e.getMessage());
      }
    }

    static boolean[] bitArray(Der.Value v) {
      byte[] c = v.content();
      int unused = c[0] & 0xff;
      int n = (c.length - 1) * 8 - unused;
      boolean[] r = new boolean[Math.max(n, 0)];
      for (int i = 0; i < r.length; i++) r[i] = (c[1 + i / 8] & (0x80 >> (i % 8))) != 0;
      return r;
    }

    public void checkValidity() throws CertificateExpiredException, CertificateNotYetValidException { checkValidity(new Date()); }
    public void checkValidity(Date date) throws CertificateExpiredException, CertificateNotYetValidException {
      if (date.before(notBefore)) throw new CertificateNotYetValidException("Certificate not valid until " + notBefore + " (compared to " + date + ")");
      if (date.after(notAfter)) throw new CertificateExpiredException("Certificate expired at " + notAfter + " (compared to " + date + ")");
    }
    public int getVersion() { return version; }
    public BigInteger getSerialNumber() { return serial; }
    public Principal getIssuerDN() { return issuer; }
    public Principal getSubjectDN() { return subject; }
    public X500Principal getIssuerX500Principal() { return issuer; }
    public X500Principal getSubjectX500Principal() { return subject; }
    public Date getNotBefore() { return (Date) notBefore.clone(); }
    public Date getNotAfter() { return (Date) notAfter.clone(); }
    public byte[] getTBSCertificate() { return tbs.clone(); }
    public byte[] getSignature() { return signature.clone(); }
    public String getSigAlgName() { return sigAlgName(sigAlgOid); }
    public String getSigAlgOID() { return sigAlgOid; }
    public byte[] getSigAlgParams() { return sigAlgParams == null ? null : sigAlgParams.clone(); }
    public boolean[] getIssuerUniqueID() { return issuerUid == null ? null : issuerUid.clone(); }
    public boolean[] getSubjectUniqueID() { return subjectUid == null ? null : subjectUid.clone(); }
    public boolean[] getKeyUsage() {
      Ext e = ext == null ? null : ext.get("2.5.29.15");
      if (e == null) return null;
      try {
        boolean[] b = bitArray(Der.read(e.value));
        return b.length >= 9 ? b : Arrays.copyOf(b, 9);
      } catch (IOException x) {
        return null;
      }
    }
    public List<String> getExtendedKeyUsage() throws CertificateParsingException {
      Ext e = ext == null ? null : ext.get("2.5.29.37");
      return e == null ? null : extendedKeyUsage(e.value);
    }
    public int getBasicConstraints() {
      Ext e = ext == null ? null : ext.get("2.5.29.19");
      if (e == null) return -1;
      try {
        List<Der.Value> c = Der.read(e.value).children();
        boolean ca = !c.isEmpty() && c.get(0).tag == Der.BOOLEAN && c.get(0).bool();
        if (!ca) return -1;
        for (Der.Value v : c) if (v.tag == Der.INTEGER) return v.intValue();
        return Integer.MAX_VALUE;
      } catch (IOException | ArithmeticException x) {
        return -1;
      }
    }
    public Collection<List<?>> getSubjectAlternativeNames() throws CertificateParsingException {
      Ext e = ext == null ? null : ext.get("2.5.29.17");
      return e == null ? null : generalNames(e.value);
    }
    public Collection<List<?>> getIssuerAlternativeNames() throws CertificateParsingException {
      Ext e = ext == null ? null : ext.get("2.5.29.18");
      return e == null ? null : generalNames(e.value);
    }
    public Set<String> getCriticalExtensionOIDs() { return oids(ext, true); }
    public Set<String> getNonCriticalExtensionOIDs() { return oids(ext, false); }
    public byte[] getExtensionValue(String oid) { return extensionValue(ext, oid); }
    public boolean hasUnsupportedCriticalExtension() {
      if (ext == null) return false;
      for (Map.Entry<String, Ext> e : ext.entrySet()) if (e.getValue().critical && !HANDLED.contains(e.getKey())) return true;
      return false;
    }
    public byte[] getEncoded() { return encoded.clone(); }
    public PublicKey getPublicKey() { return publicKey; }

    private void verify(PublicKey key, Object provider) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException,
        NoSuchProviderException, SignatureException {
      if (!Arrays.equals(tbsSigAlg, outerSigAlg)) throw new CertificateException("Signature algorithm mismatch");
      a2w.jdk.security.Signature s = signature(sigAlgOid, sigAlgParams, provider);
      s.initVerify(key);
      s.update(tbs);
      if (!s.verify(signature)) throw new SignatureException("Signature verification failed");
    }
    public void verify(PublicKey key) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException, NoSuchProviderException, SignatureException {
      verify(key, (Object) null);
    }
    public void verify(PublicKey key, String sigProvider) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException,
        NoSuchProviderException, SignatureException {
      verify(key, (Object) sigProvider);
    }
    public void verify(PublicKey key, Provider sigProvider) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException,
        SignatureException {
      try {
        verify(key, (Object) sigProvider);
      } catch (NoSuchProviderException e) {
        throw new NoSuchAlgorithmException(e.getMessage());
      }
    }

    public String toString() {
      StringBuilder sb = new StringBuilder("[\n[\n");
      sb.append("  Version: V").append(version).append('\n');
      sb.append("  Subject: ").append(subject).append('\n');
      sb.append("  Signature Algorithm: ").append(getSigAlgName()).append(", OID = ").append(sigAlgOid).append("\n\n");
      sb.append("  Key:  ").append(publicKey.getAlgorithm()).append(" public key").append('\n');
      sb.append("  Validity: [From: ").append(notBefore).append(",\n               To: ").append(notAfter).append("]\n");
      sb.append("  Issuer: ").append(issuer).append('\n');
      sb.append("  SerialNumber: [    ").append(serial.toString(16)).append("]\n");
      if (ext != null) {
        sb.append("\nCertificate Extensions: ").append(ext.size()).append('\n');
        int i = 1;
        for (Map.Entry<String, Ext> e : ext.entrySet()) {
          sb.append('[').append(i++).append("]: ObjectId: ").append(e.getKey()).append(e.getValue().critical ? " Criticality=true" : " Criticality=false").append('\n');
        }
      }
      sb.append("]\n  Algorithm: [").append(getSigAlgName()).append("]\n  Signature:\n").append(hex(signature)).append("\n\n]");
      return sb.toString();
    }
  }

  // ------------------------------------------------------------------ CRLs

  public static final class Crl extends X509CRL {
    private final byte[] encoded, tbs, signature;
    private final int version;
    private final String sigAlgOid;
    private final byte[] sigAlgParams;
    private final X500Principal issuer;
    private final Date thisUpdate, nextUpdate;
    private final Map<BigInteger, CrlEntry> revoked = new LinkedHashMap<>();
    private final Map<String, Ext> ext;

    public Crl(byte[] der) throws CRLException {
      try {
        Der.Value crl = Der.read(der);
        crl.expect(Der.SEQUENCE);
        List<Der.Value> c = crl.children();
        Der.Value t = c.get(0);
        encoded = der.clone();
        tbs = t.encoded();
        sigAlgOid = c.get(1).child(0).oid();
        sigAlgParams = c.get(1).children().size() > 1 ? c.get(1).child(1).encoded() : null;
        signature = c.get(2).bits();
        List<Der.Value> f = t.children();
        int i = 0;
        if (f.get(0).tag == Der.INTEGER) version = f.get(i++).intValue() + 1;
        else version = 1;
        i++;   // signature
        issuer = new X500Principal(X500Name.decode(f.get(i++)));
        thisUpdate = time(f.get(i++));
        Date next = null;
        if (i < f.size() && (f.get(i).tag == Der.UTC_TIME || f.get(i).tag == Der.GENERALIZED_TIME)) next = time(f.get(i++));
        nextUpdate = next;
        Map<String, Ext> e = null;
        X500Principal entryIssuer = issuer;
        for (; i < f.size(); i++) {
          Der.Value x = f.get(i);
          if (x.tag == Der.SEQUENCE) {
            for (Der.Value r : x.children()) {
              CrlEntry entry = new CrlEntry(r, entryIssuer, issuer);
              if (entry.certIssuer != null) entryIssuer = entry.certIssuer;
              revoked.put(entry.serial, entry);
            }
          } else if (x.isContext(0)) {
            e = extensions(x.child(0));
          }
        }
        ext = e;
      } catch (IOException | RuntimeException e) {
        throw new CRLException("Unable to parse the CRL: " + e.getMessage());
      }
    }

    public boolean isRevoked(Certificate cert) {
      if (!(cert instanceof X509Certificate)) return false;
      X509Certificate x = (X509Certificate) cert;
      CrlEntry e = revoked.get(x.getSerialNumber());
      return e != null && e.issuer.equals(x.getIssuerX500Principal());
    }
    public byte[] getEncoded() { return encoded.clone(); }
    public void verify(PublicKey key) throws CRLException, NoSuchAlgorithmException, InvalidKeyException, NoSuchProviderException, SignatureException {
      verify(key, (Object) null);
    }
    public void verify(PublicKey key, String sigProvider) throws CRLException, NoSuchAlgorithmException, InvalidKeyException, NoSuchProviderException,
        SignatureException {
      verify(key, (Object) sigProvider);
    }
    public void verify(PublicKey key, Provider sigProvider) throws CRLException, NoSuchAlgorithmException, InvalidKeyException, SignatureException {
      try {
        verify(key, (Object) sigProvider);
      } catch (NoSuchProviderException e) {
        throw new NoSuchAlgorithmException(e.getMessage());
      }
    }
    private void verify(PublicKey key, Object provider) throws NoSuchAlgorithmException, InvalidKeyException, NoSuchProviderException, SignatureException {
      a2w.jdk.security.Signature s = signature(sigAlgOid, sigAlgParams, provider);
      s.initVerify(key);
      s.update(tbs);
      if (!s.verify(signature)) throw new SignatureException("Signature verification failed");
    }
    public int getVersion() { return version; }
    public Principal getIssuerDN() { return issuer; }
    public X500Principal getIssuerX500Principal() { return issuer; }
    public Date getThisUpdate() { return (Date) thisUpdate.clone(); }
    public Date getNextUpdate() { return nextUpdate == null ? null : (Date) nextUpdate.clone(); }
    public X509CRLEntry getRevokedCertificate(BigInteger serialNumber) { return revoked.get(serialNumber); }
    public Set<? extends X509CRLEntry> getRevokedCertificates() {
      if (revoked.isEmpty()) return null;
      return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(revoked.values()));
    }
    public byte[] getTBSCertList() { return tbs.clone(); }
    public byte[] getSignature() { return signature.clone(); }
    public String getSigAlgName() { return sigAlgName(sigAlgOid); }
    public String getSigAlgOID() { return sigAlgOid; }
    public byte[] getSigAlgParams() { return sigAlgParams == null ? null : sigAlgParams.clone(); }
    public Set<String> getCriticalExtensionOIDs() { return oids(ext, true); }
    public Set<String> getNonCriticalExtensionOIDs() { return oids(ext, false); }
    public byte[] getExtensionValue(String oid) { return extensionValue(ext, oid); }
    public boolean hasUnsupportedCriticalExtension() {
      if (ext == null) return false;
      for (Map.Entry<String, Ext> e : ext.entrySet()) if (e.getValue().critical && !HANDLED.contains(e.getKey())) return true;
      return false;
    }
    public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("X.509 CRL v").append(version).append('\n');
      sb.append("Signature Algorithm: ").append(getSigAlgName()).append(", OID=").append(sigAlgOid).append('\n');
      sb.append("Issuer: ").append(issuer).append('\n');
      sb.append("\nThis Update: ").append(thisUpdate).append('\n');
      sb.append(nextUpdate == null ? "NULL\n" : "Next Update: " + nextUpdate + "\n");
      if (revoked.isEmpty()) {
        sb.append("\nNO certificates have been revoked\n");
      } else {
        sb.append("\nRevoked Certificates: ").append(revoked.size());
        int i = 1;
        for (CrlEntry e : revoked.values()) sb.append("\n[").append(i++).append("] ").append(e);
      }
      return sb.toString();
    }
  }

  public static final class CrlEntry extends X509CRLEntry {
    final BigInteger serial;
    private final Date date;
    private final byte[] encoded;
    private final Map<String, Ext> ext;
    final X500Principal certIssuer, issuer;
    private final X500Principal crlIssuer;

    CrlEntry(Der.Value v, X500Principal previousIssuer, X500Principal crlIssuer) throws IOException {
      List<Der.Value> c = v.children();
      serial = c.get(0).integer();
      date = time(c.get(1));
      encoded = v.encoded();
      ext = c.size() > 2 ? extensions(c.get(2)) : null;
      Ext ci = ext == null ? null : ext.get("2.5.29.29");
      X500Principal p = null;
      if (ci != null) {
        for (Der.Value g : Der.read(ci.value).children()) {
          if ((g.tag & 0x1f) == 4) { p = new X500Principal(X500Name.decode(Der.read(g.content()))); break; }
        }
      }
      certIssuer = p;
      issuer = p != null ? p : previousIssuer;
      this.crlIssuer = crlIssuer;
    }
    public byte[] getEncoded() { return encoded.clone(); }
    public BigInteger getSerialNumber() { return serial; }
    public X500Principal getCertificateIssuer() { return issuer.equals(crlIssuer) ? null : issuer; }
    public Date getRevocationDate() { return (Date) date.clone(); }
    public boolean hasExtensions() { return ext != null && !ext.isEmpty(); }
    public Set<String> getCriticalExtensionOIDs() { return oids(ext, true); }
    public Set<String> getNonCriticalExtensionOIDs() { return oids(ext, false); }
    public byte[] getExtensionValue(String oid) { return extensionValue(ext, oid); }
    public boolean hasUnsupportedCriticalExtension() {
      if (ext == null) return false;
      for (Map.Entry<String, Ext> e : ext.entrySet()) if (e.getValue().critical && !HANDLED.contains(e.getKey())) return true;
      return false;
    }
    public String toString() {
      return "SerialNumber: [" + serial.toString(16) + "]  On: " + date.toString() + (hasExtensions() ? "\n    CRL Entry Extensions: " + ext.size() : "");
    }
  }

  /** CRLReason from a reasonCode extension (an ENUMERATED) */
  public static a2w.jdk.security.cert.CRLReason reason(byte[] extensionValue) {
    if (extensionValue == null) return null;
    try {
      byte[] inner = Der.read(extensionValue).octets();
      Der.Value e = Der.read(inner);
      int code = new BigInteger(e.content()).intValue();
      a2w.jdk.security.cert.CRLReason[] all = a2w.jdk.security.cert.CRLReason.values();
      return code >= 0 && code < all.length ? all[code] : a2w.jdk.security.cert.CRLReason.UNSPECIFIED;
    } catch (IOException | RuntimeException x) {
      return null;
    }
  }

  // ------------------------------------------------------------------ certificate paths

  static final List<String> ENCODINGS = Collections.unmodifiableList(Arrays.asList("PkiPath", "PKCS7"));

  public static final class Path extends CertPath {
    private static final long serialVersionUID = 1L;
    private final List<X509Certificate> certs;
    public Path(List<? extends Certificate> certs) throws CertificateException {
      super("X.509");
      List<X509Certificate> l = new ArrayList<>();
      for (Object c : certs) {
        if (!(c instanceof X509Certificate)) throw new CertificateException("Certificate not X.509 type: " + (c == null ? null : c.getClass().getName()));
        l.add((X509Certificate) c);
      }
      this.certs = Collections.unmodifiableList(l);
    }
    public List<? extends Certificate> getCertificates() { return certs; }
    public Iterator<String> getEncodings() { return ENCODINGS.iterator(); }
    public byte[] getEncoded() throws CertificateEncodingException { return getEncoded("PkiPath"); }
    public byte[] getEncoded(String encoding) throws CertificateEncodingException {
      if ("PkiPath".equals(encoding)) {
        byte[][] parts = new byte[certs.size()][];
        for (int i = 0; i < parts.length; i++) parts[i] = certs.get(certs.size() - 1 - i).getEncoded();
        return Der.seq(parts);
      }
      if ("PKCS7".equals(encoding)) {
        byte[][] parts = new byte[certs.size()][];
        for (int i = 0; i < parts.length; i++) parts[i] = certs.get(i).getEncoded();
        return pkcs7(parts);
      }
      throw new CertificateEncodingException("Unsupported encoding: " + encoding);
    }
  }

  /** a degenerate PKCS#7 SignedData carrying certificates */
  static byte[] pkcs7(byte[][] certs) {
    byte[] signedData = Der.seq(Der.integer(1), Der.set(), Der.seq(Der.oid("1.2.840.113549.1.7.1")), Der.ctx(0, true, Der.cat(certs)), Der.set());
    return Der.seq(Der.oid("1.2.840.113549.1.7.2"), Der.ctx(0, true, signedData));
  }

  /** the certificates ([0]) or CRLs ([1]) of a PKCS#7 SignedData, or null when the DER is not one */
  static List<byte[]> pkcs7Items(byte[] der, int which) throws IOException {
    Der.Value v = Der.read(der);
    List<Der.Value> c = v.children();
    if (c.isEmpty() || c.get(0).tag != Der.OID || !c.get(0).oid().equals("1.2.840.113549.1.7.2")) return null;
    List<byte[]> r = new ArrayList<>();
    if (c.size() < 2) return r;
    for (Der.Value x : c.get(1).child(0).children()) {
      if (x.isContext(which)) for (Der.Value item : x.children()) r.add(item.encoded());
    }
    return r;
  }

  // ------------------------------------------------------------------ CertificateFactory

  public static final class Factory extends CertificateFactorySpi {
    /** the certificate items of a stream until its end (or just the first) */
    private static List<byte[]> items(InputStream in, boolean crls, boolean one) throws IOException {
      List<byte[]> r = new ArrayList<>();
      in = markable(in);
      while (true) {
        Object[] item = readItem(in);
        if (item == null) break;
        String type = (String) item[0];
        byte[] der = (byte[]) item[1];
        if (type.equals("PKCS7") || type.equals("DER") || type.equals("BASE64") || type.equals("CMS")) {
          List<byte[]> p = pkcs7Items(der, crls ? 1 : 0);
          if (p != null) {
            r.addAll(p);
            if (one) break;
            continue;
          }
        }
        r.add(der);
        if (one) break;
      }
      return r;
    }

    public Certificate engineGenerateCertificate(InputStream in) throws CertificateException {
      if (in == null) throw new CertificateException("inStream == null");
      try {
        List<byte[]> l = items(in, false, true);
        if (l.isEmpty()) throw new CertificateException("Unable to parse the certificate: no data");
        return new Cert(l.get(0));
      } catch (IOException e) {
        throw new CertificateException(e.getMessage(), e);
      }
    }

    public Collection<? extends Certificate> engineGenerateCertificates(InputStream in) throws CertificateException {
      if (in == null) throw new CertificateException("inStream == null");
      try {
        List<Certificate> r = new ArrayList<>();
        for (byte[] d : items(in, false, false)) r.add(new Cert(d));
        return r;
      } catch (IOException e) {
        throw new CertificateException(e.getMessage(), e);
      }
    }

    public CRL engineGenerateCRL(InputStream in) throws CRLException {
      if (in == null) throw new CRLException("inStream == null");
      try {
        List<byte[]> l = items(in, true, true);
        if (l.isEmpty()) throw new CRLException("Unable to parse the CRL: no data");
        return new Crl(l.get(0));
      } catch (IOException e) {
        throw new CRLException(e.getMessage(), e);
      }
    }

    public Collection<? extends CRL> engineGenerateCRLs(InputStream in) throws CRLException {
      if (in == null) throw new CRLException("inStream == null");
      try {
        List<CRL> r = new ArrayList<>();
        for (byte[] d : items(in, true, false)) r.add(new Crl(d));
        return r;
      } catch (IOException e) {
        throw new CRLException(e.getMessage(), e);
      }
    }

    public CertPath engineGenerateCertPath(InputStream in) throws CertificateException { return engineGenerateCertPath(in, "PkiPath"); }

    public CertPath engineGenerateCertPath(InputStream in, String encoding) throws CertificateException {
      if (in == null) throw new CertificateException("inStream == null");
      try {
        byte[] der = readDer(in);
        List<Certificate> certs = new ArrayList<>();
        if ("PkiPath".equals(encoding)) {
          List<Der.Value> c = Der.read(der).children();
          for (int i = c.size() - 1; i >= 0; i--) certs.add(new Cert(c.get(i).encoded()));
        } else if ("PKCS7".equals(encoding)) {
          List<byte[]> items = pkcs7Items(der, 0);
          if (items == null) throw new CertificateException("Not a PKCS#7 SignedData");
          for (byte[] d : items) certs.add(new Cert(d));
        } else {
          throw new CertificateException("Invalid encoding: " + encoding);
        }
        return new Path(certs);
      } catch (IOException e) {
        throw new CertificateException(e.getMessage(), e);
      }
    }

    public CertPath engineGenerateCertPath(List<? extends Certificate> certificates) throws CertificateException { return new Path(certificates); }

    public Iterator<String> engineGetCertPathEncodings() { return ENCODINGS.iterator(); }
  }
}

package a2w.crypto.jca;

import a2w.crypto.Ec;
import a2w.crypto.Hkdf;
import a2w.crypto.Macs;
import a2w.crypto.X25519;
import a2w.jdk.MessageDigest;
import a2w.jdk.crypto.spec.GCMParameterSpec;
import a2w.jdk.crypto.spec.IvParameterSpec;
import a2w.jdk.crypto.spec.SecretKeySpec;
import a2w.jdk.javax.net.ssl.SSLException;
import a2w.jdk.javax.net.ssl.SSLHandshakeException;
import a2w.jdk.javax.net.ssl.SSLProtocolException;
import a2w.jdk.javax.security.auth.x500.X500Principal;
import a2w.jdk.sec.Key;
import a2w.jdk.security.Principal;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.Signature;
import a2w.jdk.security.cert.CertificateException;
import a2w.jdk.security.cert.X509Certificate;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A TLS 1.2 and 1.3 connection without I/O, as Conscrypt (BoringSSL) speaks it: records in, records out. The
 * SSLEngine and SSLSocket implementations feed it whole records and send what it produces. Key exchange: ECDHE over
 * X25519, P-256 and P-384, and RSA key transport (TLS 1.2); authentication with RSA (PKCS #1, PSS) and ECDSA
 * certificates, both ways; AES-GCM, ChaCha20-Poly1305 and (TLS 1.2) AES-CBC with HMAC-SHA1; HelloRetryRequest, SNI,
 * ALPN, the extended master secret, KeyUpdate, close_notify. No renegotiation and no session resumption.
 */
public final class TlsConnection {

  // ------------------------------------------------------------------ the protocol's numbers and names

  static final int TLS12 = 0x0303, TLS13 = 0x0304;
  static final int CT_CCS = 20, CT_ALERT = 21, CT_HANDSHAKE = 22, CT_APP = 23;
  static final int HT_CLIENT_HELLO = 1, HT_SERVER_HELLO = 2, HT_NEW_SESSION_TICKET = 4, HT_END_OF_EARLY_DATA = 5,
      HT_ENCRYPTED_EXTENSIONS = 8, HT_CERTIFICATE = 11, HT_SERVER_KEY_EXCHANGE = 12, HT_CERTIFICATE_REQUEST = 13,
      HT_SERVER_HELLO_DONE = 14, HT_CERTIFICATE_VERIFY = 15, HT_CLIENT_KEY_EXCHANGE = 16, HT_FINISHED = 20,
      HT_KEY_UPDATE = 24, HT_MESSAGE_HASH = 254;
  static final int EXT_SERVER_NAME = 0, EXT_SUPPORTED_GROUPS = 10, EXT_EC_POINT_FORMATS = 11, EXT_SIGNATURE_ALGORITHMS = 13,
      EXT_ALPN = 16, EXT_EXTENDED_MASTER_SECRET = 23, EXT_SUPPORTED_VERSIONS = 43, EXT_COOKIE = 44, EXT_KEY_SHARE = 51,
      EXT_RENEGOTIATION_INFO = 0xff01;
  static final int ALERT_CLOSE_NOTIFY = 0, ALERT_UNEXPECTED_MESSAGE = 10, ALERT_BAD_RECORD_MAC = 20, ALERT_RECORD_OVERFLOW = 22,
      ALERT_HANDSHAKE_FAILURE = 40, ALERT_BAD_CERTIFICATE = 42, ALERT_UNSUPPORTED_CERTIFICATE = 43, ALERT_CERTIFICATE_UNKNOWN = 46,
      ALERT_ILLEGAL_PARAMETER = 47, ALERT_DECODE_ERROR = 50, ALERT_DECRYPT_ERROR = 51, ALERT_PROTOCOL_VERSION = 70,
      ALERT_INTERNAL_ERROR = 80, ALERT_INAPPROPRIATE_FALLBACK = 86, ALERT_USER_CANCELED = 90, ALERT_MISSING_EXTENSION = 109,
      ALERT_UNRECOGNIZED_NAME = 112, ALERT_CERTIFICATE_REQUIRED = 116, ALERT_NO_APPLICATION_PROTOCOL = 120;
  static final int GROUP_X25519 = 0x001d, GROUP_P256 = 0x0017, GROUP_P384 = 0x0018;
  static final int[] GROUPS = {GROUP_X25519, GROUP_P256, GROUP_P384};
  public static final int MAX_PLAINTEXT = 16384;
  /** a record's largest size: header, plaintext and the most expansion (SSL3_RT_MAX_PACKET_SIZE) */
  public static final int MAX_RECORD = 16709;

  static String alertName(int a) {
    switch (a) {
      case 0: return "close_notify";
      case 10: return "unexpected_message";
      case 20: return "bad_record_mac";
      case 22: return "record_overflow";
      case 40: return "handshake_failure";
      case 42: return "bad_certificate";
      case 43: return "unsupported_certificate";
      case 44: return "certificate_revoked";
      case 45: return "certificate_expired";
      case 46: return "certificate_unknown";
      case 47: return "illegal_parameter";
      case 48: return "unknown_ca";
      case 49: return "access_denied";
      case 50: return "decode_error";
      case 51: return "decrypt_error";
      case 70: return "protocol_version";
      case 71: return "insufficient_security";
      case 80: return "internal_error";
      case 86: return "inappropriate_fallback";
      case 90: return "user_canceled";
      case 109: return "missing_extension";
      case 110: return "unsupported_extension";
      case 112: return "unrecognized_name";
      case 116: return "certificate_required";
      case 120: return "no_application_protocol";
      default: return "alert(" + a + ")";
    }
  }

  /** a cipher suite: its key exchange (null in TLS 1.3), record protection and hash */
  public static final class Suite {
    public final int id;
    public final String name, kx, cipher, hash;
    final boolean tls13;
    final int keyLen, fixedIvLen, macLen;
    Suite(int id, String name, String kx, String cipher, String hash) {
      this.id = id; this.name = name; this.kx = kx; this.cipher = cipher; this.hash = hash;
      tls13 = kx == null;
      keyLen = cipher.startsWith("AES_128") ? 16 : 32;
      macLen = cipher.endsWith("CBC") ? 20 : 0;
      fixedIvLen = tls13 || cipher.startsWith("CHACHA") ? 12 : cipher.endsWith("GCM") ? 4 : 0;
    }
    boolean aead() { return macLen == 0; }
  }

  public static final Suite[] SUITES = {
      new Suite(0x1301, "TLS_AES_128_GCM_SHA256", null, "AES_128_GCM", "SHA-256"),
      new Suite(0x1302, "TLS_AES_256_GCM_SHA384", null, "AES_256_GCM", "SHA-384"),
      new Suite(0x1303, "TLS_CHACHA20_POLY1305_SHA256", null, "CHACHA20_POLY1305", "SHA-256"),
      new Suite(0xc02b, "TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256", "ECDHE_ECDSA", "AES_128_GCM", "SHA-256"),
      new Suite(0xc02f, "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256", "ECDHE_RSA", "AES_128_GCM", "SHA-256"),
      new Suite(0xc02c, "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384", "ECDHE_ECDSA", "AES_256_GCM", "SHA-384"),
      new Suite(0xc030, "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384", "ECDHE_RSA", "AES_256_GCM", "SHA-384"),
      new Suite(0xcca9, "TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256", "ECDHE_ECDSA", "CHACHA20_POLY1305", "SHA-256"),
      new Suite(0xcca8, "TLS_ECDHE_RSA_WITH_CHACHA20_POLY1305_SHA256", "ECDHE_RSA", "CHACHA20_POLY1305", "SHA-256"),
      new Suite(0xc009, "TLS_ECDHE_ECDSA_WITH_AES_128_CBC_SHA", "ECDHE_ECDSA", "AES_128_CBC", "SHA-256"),
      new Suite(0xc00a, "TLS_ECDHE_ECDSA_WITH_AES_256_CBC_SHA", "ECDHE_ECDSA", "AES_256_CBC", "SHA-256"),
      new Suite(0xc013, "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA", "ECDHE_RSA", "AES_128_CBC", "SHA-256"),
      new Suite(0xc014, "TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA", "ECDHE_RSA", "AES_256_CBC", "SHA-256"),
      new Suite(0x009c, "TLS_RSA_WITH_AES_128_GCM_SHA256", "RSA", "AES_128_GCM", "SHA-256"),
      new Suite(0x009d, "TLS_RSA_WITH_AES_256_GCM_SHA384", "RSA", "AES_256_GCM", "SHA-384"),
      new Suite(0x002f, "TLS_RSA_WITH_AES_128_CBC_SHA", "RSA", "AES_128_CBC", "SHA-256"),
      new Suite(0x0035, "TLS_RSA_WITH_AES_256_CBC_SHA", "RSA", "AES_256_CBC", "SHA-256"),
  };
  public static final String SCSV = "TLS_EMPTY_RENEGOTIATION_INFO_SCSV";
  static final int SCSV_ID = 0x00ff, FALLBACK_SCSV_ID = 0x5600;

  public static Suite suite(String name) {
    for (Suite s : SUITES) if (s.name.equals(name)) return s;
    return null;
  }
  static Suite suite(int id) {
    for (Suite s : SUITES) if (s.id == id) return s;
    return null;
  }

  /** a signature scheme: its code, JCA algorithm and key */
  static final class Scheme {
    final int code;
    final String jca, keyType, curve;   // curve: TLS 1.3's binding of an ECDSA scheme
    final boolean tls13;
    Scheme(int code, String jca, String keyType, String curve, boolean tls13) {
      this.code = code; this.jca = jca; this.keyType = keyType; this.curve = curve; this.tls13 = tls13;
    }
  }
  static final Scheme[] SCHEMES = {
      new Scheme(0x0403, "SHA256withECDSA", "EC", "secp256r1", true),
      new Scheme(0x0804, "SHA256withRSA/PSS", "RSA", null, true),
      new Scheme(0x0401, "SHA256withRSA", "RSA", null, false),
      new Scheme(0x0503, "SHA384withECDSA", "EC", "secp384r1", true),
      new Scheme(0x0805, "SHA384withRSA/PSS", "RSA", null, true),
      new Scheme(0x0501, "SHA384withRSA", "RSA", null, false),
      new Scheme(0x0603, "SHA512withECDSA", "EC", "secp521r1", true),
      new Scheme(0x0806, "SHA512withRSA/PSS", "RSA", null, true),
      new Scheme(0x0601, "SHA512withRSA", "RSA", null, false),
      new Scheme(0x0203, "SHA1withECDSA", "EC", null, false),
      new Scheme(0x0201, "SHA1withRSA", "RSA", null, false),
  };
  static Scheme scheme(int code) {
    for (Scheme s : SCHEMES) if (s.code == code) return s;
    return null;
  }
  /** the JCA names of signature scheme codes (ExtendedSSLSession's signature algorithms) */
  static String[] schemeNames(int[] codes) {
    List<String> l = new ArrayList<>();
    for (int c : codes) {
      Scheme s = scheme(c);
      if (s != null) l.add(s.jca.replace("/PSS", "andMGF1"));
    }
    return l.toArray(new String[0]);
  }

  // ------------------------------------------------------------------ what the JSSE layer supplies

  /** the key manager, trust manager and ALPN selector of the socket or engine */
  public interface Callbacks {
    String chooseClientAlias(String[] keyTypes, Principal[] issuers);
    String chooseServerAlias(String keyType, Principal[] issuers);
    X509Certificate[] certificateChain(String alias);
    PrivateKey privateKey(String alias);
    void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException;
    void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException;
    /** the protocol a server picks from the client's (null: none, "": no ALPN) */
    String selectApplicationProtocol(List<String> offered) throws SSLHandshakeException;
  }

  public static final class Config {
    public boolean client;
    public List<String> protocols = new ArrayList<>(), suites = new ArrayList<>();
    public boolean needClientAuth, wantClientAuth, useCipherSuitesOrder;
    public String serverName;
    public List<String> applicationProtocols = new ArrayList<>();
    public SecureRandom random;
    public Callbacks callbacks;
    /** a server's SNIMatchers: whether a requested host name is recognized (null: any) */
    public java.util.function.Predicate<String> serverNameMatcher;
  }

  // ------------------------------------------------------------------ state

  private final Config cfg;
  private final SecureRandom random;
  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final ByteArrayOutputStream appIn = new ByteArrayOutputStream();
  private byte[] appInBuf = new byte[0];
  private int appInPos;
  private final ByteArrayOutputStream hsIn = new ByteArrayOutputStream();
  private final ByteArrayOutputStream transcript = new ByteArrayOutputStream();

  private enum St {
    START, C_WAIT_SH, C_WAIT_EE, C_WAIT_CERT_CR, C_WAIT_CERT, C_WAIT_CV, C_WAIT_FINISHED,
    C12_WAIT_CERT, C12_WAIT_SKE, C12_WAIT_CR_SHD, C12_WAIT_CCS, C12_WAIT_FINISHED,
    S_WAIT_CH, S_WAIT_CERT, S_WAIT_CV, S_WAIT_FINISHED, S12_WAIT_CERT, S12_WAIT_CKE, S12_WAIT_CV, S12_WAIT_CCS, S12_WAIT_FINISHED,
    CONNECTED
  }
  private St state = St.START;
  private boolean started, failed, inboundClosed, outboundClosed, closeSent;
  private SSLException failure;

  // negotiated
  int version;
  Suite suite;
  private byte[] clientRandom, serverRandom, sessionId = new byte[0];
  private int group;
  private Object ecdhePrivate;   // byte[] (X25519) or BigInteger[] {d, x, y} with its curve
  private Ec.Curve ecdheCurve;
  private byte[] cookie;
  private boolean hrrDone, emsAgreed, secureRenegotiation, certRequested, sentClientCertificate;
  String applicationProtocol;
  String requestedServerName;
  int[] peerSchemes = new int[0], peerCertSchemes;
  X509Certificate[] peerCertificates, localCertificates;
  private PrivateKey localKey;
  private X509Certificate[] clientChainForVerify;
  private List<String> offeredProtocols;

  // TLS 1.3 secrets
  private byte[] handshakeSecret, masterSecret13, clientHsTraffic, serverHsTraffic, clientAppTraffic, serverAppTraffic, exporterMaster;
  // TLS 1.2
  private byte[] masterSecret, preMasterSecret;

  private Protection readProt, writeProt;
  private Protection pendingRead12, pendingWrite12;

  public TlsConnection(Config cfg) {
    this.cfg = cfg;
    this.random = cfg.random != null ? cfg.random : new SecureRandom();
  }

  // ------------------------------------------------------------------ the JSSE layer's view

  public synchronized boolean isHandshakeComplete() { return state == St.CONNECTED; }
  public synchronized boolean isStarted() { return started; }
  public synchronized boolean isFailed() { return failed; }
  public synchronized boolean isInboundClosed() { return inboundClosed; }
  public synchronized boolean isOutboundClosed() { return outboundClosed; }
  public synchronized int pendingOutput() { return out.size(); }
  public synchronized byte[] takeOutput() {
    byte[] b = out.toByteArray();
    out.reset();
    return b;
  }
  /** at most n bytes of the records to send, whole records only (none if the first doesn't fit) */
  public synchronized byte[] takeOutput(int n) {
    byte[] all = out.toByteArray();
    int p = 0;
    while (p + 5 <= all.length) {
      int len = 5 + (((all[p + 3] & 0xff) << 8) | (all[p + 4] & 0xff));
      if (p + len > n) break;
      p += len;
    }
    out.reset();
    out.write(all, p, all.length - p);
    return Arrays.copyOf(all, p);
  }
  public synchronized int availableAppData() { return appInBuf.length - appInPos + appIn.size(); }
  public synchronized int readAppData(byte[] b, int off, int len) {
    if (appInPos >= appInBuf.length) {
      appInBuf = appIn.toByteArray();
      appIn.reset();
      appInPos = 0;
    }
    int n = Math.min(len, appInBuf.length - appInPos);
    System.arraycopy(appInBuf, appInPos, b, off, n);
    appInPos += n;
    return n;
  }
  public synchronized SSLException failure() { return failure; }
  public String version() { return version == TLS13 ? "TLSv1.3" : version == TLS12 ? "TLSv1.2" : "NONE"; }
  public String suiteName() { return suite == null ? "SSL_NULL_WITH_NULL_NULL" : suite.name; }
  public byte[] sessionId() { return sessionId.clone(); }
  /** the waiting side: true when the handshake needs the peer's records */
  public synchronized boolean needsInput() { return started && state != St.CONNECTED && !failed && out.size() == 0; }

  /** the record's length from its header (5 bytes), or -1 for a header that is no TLS record */
  public static int recordLength(byte[] h, int off) {
    int type = h[off] & 0xff;
    if (type < 20 || type > 24 || h[off + 1] != 3) return -1;
    return 5 + (((h[off + 3] & 0xff) << 8) | (h[off + 4] & 0xff));
  }

  // ------------------------------------------------------------------ starting, writing and closing

  public synchronized void beginHandshake() throws SSLException {
    if (started) return;
    started = true;
    if (cfg.client) {
      try {
        sendClientHello();
        state = St.C_WAIT_SH;
      } catch (SSLException e) {
        throw fail(ALERT_INTERNAL_ERROR, e);
      }
    } else {
      state = St.S_WAIT_CH;
    }
  }

  public synchronized void writeApplicationData(byte[] b, int off, int len) throws SSLException {
    if (failed) throw failure;
    if (outboundClosed) throw new SSLException("Connection closed by peer");
    if (state != St.CONNECTED) throw new IllegalStateException("Handshake not completed");
    while (len > 0) {
      int n = Math.min(len, MAX_PLAINTEXT);
      writeRecord(CT_APP, Arrays.copyOfRange(b, off, off + n));
      off += n;
      len -= n;
    }
  }

  /** sends close_notify (once) */
  public synchronized void closeOutbound() {
    if (closeSent) return;
    closeSent = true;
    outboundClosed = true;
    if (!started || failed) return;
    try {
      writeRecord(CT_ALERT, new byte[] {1, ALERT_CLOSE_NOTIFY});
    } catch (SSLException e) {
      // nothing more to send
    }
  }
  public synchronized void closeInbound() { inboundClosed = true; }

  // ------------------------------------------------------------------ records

  /** the record protection of one direction */
  private final class Protection {
    final Suite s;
    final int ver;
    final byte[] key, iv, macKey;
    long seq;
    Protection(Suite s, int ver, byte[] key, byte[] iv, byte[] macKey) { this.s = s; this.ver = ver; this.key = key; this.iv = iv; this.macKey = macKey; }

    private byte[] seqBytes() { return be(seq, 8); }
    private byte[] nonce12() {
      byte[] n = iv.clone();
      for (int i = 0; i < 8; i++) n[11 - i] ^= (byte) (seq >>> (8 * i));
      return n;
    }
    private CipherImpl aead(int mode, byte[] nonce) throws SSLException {
      try {
        CipherImpl c;
        if (s.cipher.startsWith("CHACHA")) {
          c = new CipherImpl("CHACHA20", "POLY1305", "NoPadding");
          c.engineInit(mode, new SecretKeySpec(key, "ChaCha20"), new IvParameterSpec(nonce), random);
        } else {
          c = new CipherImpl("AES", "GCM", "NoPadding");
          c.engineInit(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce), random);
        }
        return c;
      } catch (Exception e) {
        throw new SSLException("Record protection failed", e);
      }
    }

    byte[] seal(int type, byte[] data) throws SSLException {
      try {
        byte[] rec;
        if (ver == TLS13) {
          byte[] inner = Arrays.copyOf(data, data.length + 1);
          inner[data.length] = (byte) type;
          int len = inner.length + 16;
          byte[] hdr = {CT_APP, 3, 3, (byte) (len >> 8), (byte) len};
          CipherImpl c = aead(1, nonce12());
          c.engineUpdateAAD(hdr, 0, 5);
          rec = cat(hdr, c.engineDoFinal(inner, 0, inner.length));
        } else if (s.aead()) {
          byte[] aad = cat(seqBytes(), new byte[] {(byte) type, 3, 3}, be(data.length, 2));
          byte[] explicit = s.cipher.startsWith("CHACHA") ? new byte[0] : seqBytes();
          byte[] nonce = s.cipher.startsWith("CHACHA") ? nonce12() : cat(iv, explicit);
          CipherImpl c = aead(1, nonce);
          c.engineUpdateAAD(aad, 0, aad.length);
          byte[] ct = cat(explicit, c.engineDoFinal(data, 0, data.length));
          rec = cat(new byte[] {(byte) type, 3, 3}, be(ct.length, 2), ct);
        } else {
          Macs.Hmac mac = new Macs.Hmac("SHA-1", macKey);
          byte[] m = cat(seqBytes(), new byte[] {(byte) type, 3, 3}, be(data.length, 2), data);
          mac.update(m, 0, m.length);
          byte[] tag = mac.doFinal();
          int padLen = 16 - (data.length + tag.length + 1) % 16;
          if (padLen == 16) padLen = 0;
          byte[] plain = new byte[data.length + tag.length + padLen + 1];
          System.arraycopy(data, 0, plain, 0, data.length);
          System.arraycopy(tag, 0, plain, data.length, tag.length);
          Arrays.fill(plain, data.length + tag.length, plain.length, (byte) padLen);
          byte[] recIv = new byte[16];
          random.nextBytes(recIv);
          CipherImpl c = new CipherImpl("AES", "CBC", "NoPadding");
          c.engineInit(1, new SecretKeySpec(key, "AES"), new IvParameterSpec(recIv), random);
          byte[] ct = cat(recIv, c.engineDoFinal(plain, 0, plain.length));
          rec = cat(new byte[] {(byte) type, 3, 3}, be(ct.length, 2), ct);
        }
        seq++;
        return rec;
      } catch (SSLException e) {
        throw e;
      } catch (Exception e) {
        throw new SSLException("Record protection failed", e);
      }
    }

    /** the record's plaintext; its content type in [0] of the result (type, data...) */
    byte[] open(int type, byte[] body) throws SSLException {
      try {
        byte[] r;
        if (ver == TLS13) {
          if (type != CT_APP) throw alert(ALERT_UNEXPECTED_MESSAGE, "Unexpected unprotected record");
          byte[] hdr = {(byte) type, 3, 3, (byte) (body.length >> 8), (byte) body.length};
          CipherImpl c = aead(2, nonce12());
          c.engineUpdateAAD(hdr, 0, 5);
          byte[] inner;
          try {
            inner = c.engineDoFinal(body, 0, body.length);
          } catch (Exception e) {
            throw alert(ALERT_BAD_RECORD_MAC, "Bad record MAC");
          }
          int i = inner.length - 1;
          while (i >= 0 && inner[i] == 0) i--;
          if (i < 0) throw alert(ALERT_UNEXPECTED_MESSAGE, "Record without a content type");
          r = new byte[i + 1];
          r[0] = inner[i];
          System.arraycopy(inner, 0, r, 1, i);
        } else if (s.aead()) {
          boolean chacha = s.cipher.startsWith("CHACHA");
          int explicit = chacha ? 0 : 8;
          if (body.length < explicit + 16) throw alert(ALERT_BAD_RECORD_MAC, "Bad record MAC");
          byte[] nonce = chacha ? nonce12() : cat(iv, Arrays.copyOf(body, 8));
          int ptLen = body.length - explicit - 16;
          byte[] aad = cat(seqBytes(), new byte[] {(byte) type, 3, 3}, be(ptLen, 2));
          CipherImpl c = aead(2, nonce);
          c.engineUpdateAAD(aad, 0, aad.length);
          byte[] pt;
          try {
            pt = c.engineDoFinal(body, explicit, body.length - explicit);
          } catch (Exception e) {
            throw alert(ALERT_BAD_RECORD_MAC, "Bad record MAC");
          }
          r = cat(new byte[] {(byte) type}, pt);
        } else {
          if (body.length < 16 + 32 || body.length % 16 != 0) throw alert(ALERT_BAD_RECORD_MAC, "Bad record MAC");
          CipherImpl c = new CipherImpl("AES", "CBC", "NoPadding");
          c.engineInit(2, new SecretKeySpec(key, "AES"), new IvParameterSpec(Arrays.copyOf(body, 16)), random);
          byte[] plain = c.engineDoFinal(body, 16, body.length - 16);
          int pad = plain[plain.length - 1] & 0xff;
          boolean ok = pad + 1 + 20 <= plain.length;
          if (ok) for (int i = plain.length - 1 - pad; i < plain.length; i++) ok &= (plain[i] & 0xff) == pad;
          int dataLen = ok ? plain.length - pad - 1 - 20 : 0;
          Macs.Hmac mac = new Macs.Hmac("SHA-1", macKey);
          byte[] m = cat(seqBytes(), new byte[] {(byte) type, 3, 3}, be(dataLen, 2), Arrays.copyOf(plain, dataLen));
          mac.update(m, 0, m.length);
          byte[] tag = mac.doFinal();
          ok &= MessageDigest.isEqual(tag, Arrays.copyOfRange(plain, dataLen, dataLen + 20));
          if (!ok) throw alert(ALERT_BAD_RECORD_MAC, "Bad record MAC");
          r = cat(new byte[] {(byte) type}, Arrays.copyOf(plain, dataLen));
        }
        seq++;
        return r;
      } catch (SSLException e) {
        throw e;
      } catch (Exception e) {
        throw new SSLException("Record protection failed", e);
      }
    }
  }

  private void writeRecord(int type, byte[] data) throws SSLException {
    byte[] rec;
    if (writeProt != null) {
      rec = writeProt.seal(type, data);
    } else {
      int ver = type == CT_HANDSHAKE && data.length > 0 && data[0] == HT_CLIENT_HELLO && !hrrDone ? 0x0301 : TLS12;
      rec = cat(new byte[] {(byte) type, (byte) (ver >> 8), (byte) ver}, be(data.length, 2), data);
    }
    out.write(rec, 0, rec.length);
  }

  /** one handshake message: its header written and added to the transcript */
  private void sendHandshake(int type, byte[] body) throws SSLException {
    byte[] msg = cat(new byte[] {(byte) type}, be(body.length, 3), body);
    transcript.write(msg, 0, msg.length);
    for (int off = 0; off < msg.length; off += MAX_PLAINTEXT) {
      writeRecord(CT_HANDSHAKE, Arrays.copyOfRange(msg, off, Math.min(msg.length, off + MAX_PLAINTEXT)));
    }
  }

  /** a whole record from the peer */
  public synchronized void receiveRecord(byte[] rec) throws SSLException {
    if (failed) throw failure;
    try {
      if (rec.length < 5) throw alert(ALERT_DECODE_ERROR, "Truncated record");
      int type = rec[0] & 0xff, len = ((rec[3] & 0xff) << 8) | (rec[4] & 0xff);
      if (len != rec.length - 5) throw alert(ALERT_DECODE_ERROR, "Bad record length");
      if (len > MAX_PLAINTEXT + 2048) throw alert(ALERT_RECORD_OVERFLOW, "Record too long");
      if (rec[1] != 3) throw alert(ALERT_PROTOCOL_VERSION, "Not a TLS record");
      if (!started) beginHandshake();
      byte[] body = Arrays.copyOfRange(rec, 5, rec.length);
      if (type == CT_CCS) {
        // TLS 1.3's compatibility ChangeCipherSpec is ignored; TLS 1.2's activates the read protection
        if (body.length != 1 || body[0] != 1) throw alert(ALERT_UNEXPECTED_MESSAGE, "Bad ChangeCipherSpec");
        if (state == St.C12_WAIT_CCS || state == St.S12_WAIT_CCS) {
          if (hsIn.size() > 0) throw alert(ALERT_UNEXPECTED_MESSAGE, "ChangeCipherSpec inside a handshake message");
          readProt = pendingRead12;
          state = state == St.C12_WAIT_CCS ? St.C12_WAIT_FINISHED : St.S12_WAIT_FINISHED;
          return;
        }
        if (state != St.CONNECTED && (version == TLS13 || hrrDone)) return;
        throw alert(ALERT_UNEXPECTED_MESSAGE, "Unexpected ChangeCipherSpec");
      }
      byte[] plain;
      if (readProt != null) {
        plain = readProt.open(type, body);
        type = plain[0] & 0xff;
        body = Arrays.copyOfRange(plain, 1, plain.length);
      }
      if (body.length > MAX_PLAINTEXT) throw alert(ALERT_RECORD_OVERFLOW, "Plaintext too long");
      switch (type) {
        case CT_ALERT:
          if (body.length != 2) throw alert(ALERT_DECODE_ERROR, "Bad alert");
          if (body[1] == ALERT_CLOSE_NOTIFY) {
            inboundClosed = true;
            if (state != St.CONNECTED) {
              failed = true;
              failure = new SSLHandshakeException("Connection closed by peer");
              outboundClosed = true;
              throw failure;
            }
            return;
          }
          if (body[0] == 1 && body[1] == ALERT_USER_CANCELED) return;
          failed = true;
          inboundClosed = outboundClosed = true;
          String msg = "Received fatal alert: " + alertName(body[1] & 0xff);
          failure = state != St.CONNECTED ? new SSLHandshakeException(msg) : new SSLException(msg);
          throw failure;
        case CT_HANDSHAKE:
          if (body.length == 0) throw alert(ALERT_UNEXPECTED_MESSAGE, "Empty handshake record");
          hsIn.write(body, 0, body.length);
          processHandshakeMessages();
          return;
        case CT_APP:
          if (state != St.CONNECTED) throw alert(ALERT_UNEXPECTED_MESSAGE, "Application data before the handshake completed");
          if (hsIn.size() > 0) throw alert(ALERT_UNEXPECTED_MESSAGE, "Application data inside a handshake message");
          if (!inboundClosed) appIn.write(body, 0, body.length);
          return;
        default:
          throw alert(ALERT_UNEXPECTED_MESSAGE, "Unexpected record type " + type);
      }
    } catch (Alert a) {
      throw fail(a.code, a);
    } catch (SSLException e) {
      if (failed) throw e;
      throw fail(ALERT_INTERNAL_ERROR, e);
    } catch (RuntimeException e) {
      throw fail(ALERT_INTERNAL_ERROR, new SSLException(e.toString(), e));
    }
  }

  /** a failure we answer with an alert */
  private static final class Alert extends SSLProtocolException {
    final int code;
    Alert(int code, String msg) { super(msg); this.code = code; }
  }
  private static Alert alert(int code, String msg) { return new Alert(code, msg); }

  private SSLException fail(int code, SSLException e) {
    if (!failed) {
      failed = true;
      try {
        if (started) writeRecord(CT_ALERT, new byte[] {2, (byte) code});
      } catch (SSLException x) {
        // nothing more to send
      }
      closeSent = outboundClosed = inboundClosed = true;
      boolean handshaking = state != St.CONNECTED;
      String msg = e.getMessage() == null ? alertName(code) : e.getMessage();
      if (handshaking && !(e instanceof SSLHandshakeException)) {
        SSLHandshakeException h = new SSLHandshakeException(msg);
        h.initCause(e);
        failure = h;
      } else {
        failure = e;
      }
    }
    return failure;
  }

  private void processHandshakeMessages() throws SSLException {
    while (true) {
      byte[] buf = hsIn.toByteArray();
      if (buf.length < 4) return;
      int len = ((buf[1] & 0xff) << 16) | ((buf[2] & 0xff) << 8) | (buf[3] & 0xff);
      if (len > 0x20000) throw alert(ALERT_DECODE_ERROR, "Handshake message too long");
      if (buf.length < 4 + len) return;
      byte[] msg = Arrays.copyOf(buf, 4 + len);
      hsIn.reset();
      hsIn.write(buf, 4 + len, buf.length - 4 - len);
      handle(msg[0] & 0xff, msg);
      if (failed) return;
    }
  }

  // ------------------------------------------------------------------ the handshake

  private void handle(int type, byte[] msg) throws SSLException {
    Reader r = new Reader(msg, 4, msg.length);
    switch (state) {
      case S_WAIT_CH:
        expect(type, HT_CLIENT_HELLO);
        serverOnClientHello(msg, r);
        return;
      case C_WAIT_SH:
        expect(type, HT_SERVER_HELLO);
        clientOnServerHello(msg, r);
        return;
      case C_WAIT_EE:
        expect(type, HT_ENCRYPTED_EXTENSIONS);
        addTranscript(msg);
        clientOnEncryptedExtensions(r);
        state = St.C_WAIT_CERT_CR;
        return;
      case C_WAIT_CERT_CR:
        if (type == HT_CERTIFICATE_REQUEST) {
          addTranscript(msg);
          onCertificateRequest13(r);
          state = St.C_WAIT_CERT;
          return;
        }
        // falls through to the certificate
      case C_WAIT_CERT:
        expect(type, HT_CERTIFICATE);
        addTranscript(msg);
        peerCertificates = readCertificates13(r);
        if (peerCertificates.length == 0) throw alert(ALERT_DECODE_ERROR, "Server sent no certificate");
        state = St.C_WAIT_CV;
        return;
      case C_WAIT_CV:
        expect(type, HT_CERTIFICATE_VERIFY);
        verifyCertificateVerify13(r, "TLS 1.3, server CertificateVerify", peerCertificates[0]);
        addTranscript(msg);
        checkServerTrusted();
        state = St.C_WAIT_FINISHED;
        return;
      case C_WAIT_FINISHED:
        expect(type, HT_FINISHED);
        clientOnFinished13(msg, r);
        return;
      case S_WAIT_CERT:
        expect(type, HT_CERTIFICATE);
        addTranscript(msg);
        peerCertificates = readCertificates13(r);
        if (peerCertificates.length == 0) {
          peerCertificates = null;
          if (cfg.needClientAuth) throw alert(ALERT_CERTIFICATE_REQUIRED, "Client sent no certificate");
          state = St.S_WAIT_FINISHED;
        } else {
          state = St.S_WAIT_CV;
        }
        return;
      case S_WAIT_CV:
        expect(type, HT_CERTIFICATE_VERIFY);
        verifyCertificateVerify13(r, "TLS 1.3, client CertificateVerify", peerCertificates[0]);
        addTranscript(msg);
        checkClientTrusted();
        state = St.S_WAIT_FINISHED;
        return;
      case S_WAIT_FINISHED:
        expect(type, HT_FINISHED);
        serverOnFinished13(msg, r);
        return;
      case C12_WAIT_CERT:
        expect(type, HT_CERTIFICATE);
        addTranscript(msg);
        peerCertificates = readCertificates12(r);
        if (peerCertificates.length == 0) throw alert(ALERT_DECODE_ERROR, "Server sent no certificate");
        checkServerTrusted();
        state = suite.kx.equals("RSA") ? St.C12_WAIT_CR_SHD : St.C12_WAIT_SKE;
        return;
      case C12_WAIT_SKE:
        expect(type, HT_SERVER_KEY_EXCHANGE);
        clientOnServerKeyExchange(r);
        addTranscript(msg);
        state = St.C12_WAIT_CR_SHD;
        return;
      case C12_WAIT_CR_SHD:
        if (type == HT_CERTIFICATE_REQUEST && !certRequested) {
          addTranscript(msg);
          onCertificateRequest12(r);
          return;
        }
        expect(type, HT_SERVER_HELLO_DONE);
        addTranscript(msg);
        clientSecondFlight12();
        state = St.C12_WAIT_CCS;
        return;
      case C12_WAIT_FINISHED:
        expect(type, HT_FINISHED);
        checkFinished12(r, "server finished");
        addTranscript(msg);
        state = St.CONNECTED;
        return;
      case S12_WAIT_CERT:
        if (type == HT_CERTIFICATE) {
          addTranscript(msg);
          peerCertificates = readCertificates12(r);
          if (peerCertificates.length == 0) {
            peerCertificates = null;
            if (cfg.needClientAuth) throw alert(ALERT_HANDSHAKE_FAILURE, "Client sent no certificate");
          }
          state = St.S12_WAIT_CKE;
          return;
        }
        state = St.S12_WAIT_CKE;
        // falls through
      case S12_WAIT_CKE:
        expect(type, HT_CLIENT_KEY_EXCHANGE);
        serverOnClientKeyExchange(r);
        addTranscript(msg);
        // the extended master secret's session hash ends with the ClientKeyExchange
        computeMasterSecret12();
        keys12();
        state = peerCertificates != null ? St.S12_WAIT_CV : St.S12_WAIT_CCS;
        return;
      case S12_WAIT_CV:
        expect(type, HT_CERTIFICATE_VERIFY);
        verifyCertificateVerify12(r);
        addTranscript(msg);
        checkClientTrusted();
        state = St.S12_WAIT_CCS;
        return;
      case S12_WAIT_FINISHED:
        expect(type, HT_FINISHED);
        checkFinished12(r, "client finished");
        addTranscript(msg);
        writeRecord(CT_CCS, new byte[] {1});
        writeProt = pendingWrite12;
        sendHandshake(HT_FINISHED, finished12("server finished"));
        state = St.CONNECTED;
        return;
      case CONNECTED:
        postHandshake(type, r);
        return;
      default:
        throw alert(ALERT_UNEXPECTED_MESSAGE, "Unexpected handshake message " + type + " in " + state);
    }
  }

  private static void expect(int type, int wanted) throws SSLException {
    if (type != wanted) throw alert(ALERT_UNEXPECTED_MESSAGE, "Unexpected handshake message " + type + ", expected " + wanted);
  }
  private void addTranscript(byte[] msg) { transcript.write(msg, 0, msg.length); }
  private byte[] transcriptHash() { return MessageDigest.newDigest(suite.hash).digest(transcript.toByteArray()); }

  private void postHandshake(int type, Reader r) throws SSLException {
    if (version == TLS13 && type == HT_NEW_SESSION_TICKET) return;   // no resumption
    if (version == TLS13 && type == HT_KEY_UPDATE) {
      int requested = r.u8();
      r.end();
      byte[] secret = cfg.client ? serverAppTraffic : clientAppTraffic;
      secret = expandLabel(secret, "traffic upd", new byte[0], secret.length);
      if (cfg.client) serverAppTraffic = secret; else clientAppTraffic = secret;
      readProt = protection13(secret);
      if (requested == 1 && !outboundClosed) updateKeys(false);
      return;
    }
    if (version == TLS12 && type == 0) {
      // HelloRequest: renegotiation is refused, as BoringSSL's clients do by default
      writeRecord(CT_ALERT, new byte[] {1, 100});
      return;
    }
    if (version == TLS12 && type == HT_CLIENT_HELLO) {
      writeRecord(CT_ALERT, new byte[] {1, 100});   // no_renegotiation
      return;
    }
    throw alert(ALERT_UNEXPECTED_MESSAGE, "Unexpected post-handshake message " + type);
  }

  /** TLS 1.3's KeyUpdate: new write keys (and, when asked, the peer's) */
  public synchronized void updateKeys(boolean requestPeer) throws SSLException {
    if (version != TLS13 || state != St.CONNECTED) return;
    sendHandshake(HT_KEY_UPDATE, new byte[] {(byte) (requestPeer ? 1 : 0)});
    byte[] secret = cfg.client ? clientAppTraffic : serverAppTraffic;
    secret = expandLabel(secret, "traffic upd", new byte[0], secret.length);
    if (cfg.client) clientAppTraffic = secret; else serverAppTraffic = secret;
    writeProt = protection13(secret);
  }

  // ------------------------------------------------------------------ the client

  private List<Integer> enabledVersions() {
    List<Integer> v = new ArrayList<>();
    if (cfg.protocols.contains("TLSv1.3")) v.add(TLS13);
    if (cfg.protocols.contains("TLSv1.2")) v.add(TLS12);
    return v;
  }

  private List<Suite> enabledSuites() {
    List<Suite> l = new ArrayList<>();
    for (String n : cfg.suites) {
      Suite s = suite(n);
      if (s != null) l.add(s);
    }
    return l;
  }

  private void sendClientHello() throws SSLException {
    List<Integer> versions = enabledVersions();
    if (versions.isEmpty()) throw new SSLHandshakeException("No appropriate protocol (protocol is disabled or cipher suites are inappropriate)");
    if (clientRandom == null) {
      clientRandom = new byte[32];
      random.nextBytes(clientRandom);
      sessionId = new byte[32];
      random.nextBytes(sessionId);
    }
    Writer w = new Writer();
    w.u16(TLS12);
    w.raw(clientRandom);
    w.vec8(sessionId);
    Writer suites = new Writer();
    for (Suite s : enabledSuites()) {
      if (s.tls13 ? versions.contains(TLS13) : versions.contains(TLS12)) suites.u16(s.id);
    }
    if (suites.size() == 0) throw new SSLHandshakeException("No appropriate protocol (protocol is disabled or cipher suites are inappropriate)");
    if (versions.contains(TLS12) && cfg.suites.contains(SCSV)) suites.u16(SCSV_ID);
    if (cfg.suites.contains("TLS_FALLBACK_SCSV")) suites.u16(FALLBACK_SCSV_ID);
    w.vec16(suites.bytes());
    w.vec8(new byte[] {0});
    Writer ext = new Writer();
    if (cfg.serverName != null) {
      Writer n = new Writer();
      n.u8(0);
      n.vec16(cfg.serverName.getBytes(StandardCharsets.US_ASCII));
      ext.ext(EXT_SERVER_NAME, vec16(n.bytes()));
    }
    if (versions.contains(TLS12)) ext.ext(EXT_EXTENDED_MASTER_SECRET, new byte[0]);
    Writer groups = new Writer();
    for (int g : GROUPS) groups.u16(g);
    ext.ext(EXT_SUPPORTED_GROUPS, vec16(groups.bytes()));
    if (versions.contains(TLS12)) ext.ext(EXT_EC_POINT_FORMATS, new byte[] {1, 0});
    Writer sigs = new Writer();
    for (Scheme s : SCHEMES) sigs.u16(s.code);
    ext.ext(EXT_SIGNATURE_ALGORITHMS, vec16(sigs.bytes()));
    if (!cfg.applicationProtocols.isEmpty()) ext.ext(EXT_ALPN, alpn(cfg.applicationProtocols));
    if (versions.contains(TLS13)) {
      if (group == 0) group = GROUP_X25519;
      Writer ks = new Writer();
      ks.u16(group);
      ks.vec16(newKeyShare(group));
      ext.ext(EXT_KEY_SHARE, vec16(ks.bytes()));
      Writer sv = new Writer();
      for (int v : versions) sv.u16(v);
      ext.ext(EXT_SUPPORTED_VERSIONS, vec8(sv.bytes()));
      if (cookie != null) ext.ext(EXT_COOKIE, vec16(cookie));
    }
    w.vec16(ext.bytes());
    sendHandshake(HT_CLIENT_HELLO, w.bytes());
  }

  private static byte[] alpn(List<String> protocols) {
    Writer l = new Writer();
    for (String p : protocols) l.vec8(p.getBytes(StandardCharsets.UTF_8));
    return vec16(l.bytes());
  }

  private static final byte[] HRR_RANDOM = unhex("cf21ad74e59a6111be1d8c021e65b891c2a211167abb8c5e079e09e2c8a8339c");
  private static final byte[] DOWNGRADE_12 = {'D', 'O', 'W', 'N', 'G', 'R', 'D', 1};

  private void clientOnServerHello(byte[] msg, Reader r) throws SSLException {
    int legacy = r.u16();
    byte[] rnd = r.bytes(32);
    byte[] echo = r.vec8();
    int suiteId = r.u16();
    int comp = r.u8();
    java.util.Map<Integer, Reader> ext = r.remaining() > 0 ? r.extensions() : new java.util.HashMap<>();
    r.end();
    int ver = legacy;
    if (ext.containsKey(EXT_SUPPORTED_VERSIONS)) {
      ver = ext.get(EXT_SUPPORTED_VERSIONS).u16();
      if (ver != TLS13) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad supported_versions");
    }
    List<Integer> versions = enabledVersions();
    if (!versions.contains(ver)) throw alert(ALERT_PROTOCOL_VERSION, "Unsupported protocol version " + Integer.toHexString(ver));
    Suite s = suite(suiteId);
    if (s == null || !cfg.suites.contains(s.name) || s.tls13 != (ver == TLS13)) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad cipher suite " + Integer.toHexString(suiteId));
    if (comp != 0) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad compression method");
    if (ver == TLS13) {
      if (!Arrays.equals(echo, sessionId)) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad legacy_session_id_echo");
      if (Arrays.equals(rnd, HRR_RANDOM)) {
        if (hrrDone) throw alert(ALERT_UNEXPECTED_MESSAGE, "Second HelloRetryRequest");
        hrrDone = true;
        suite = s;
        version = TLS13;
        Reader ks = ext.get(EXT_KEY_SHARE);
        if (ks == null && !ext.containsKey(EXT_COOKIE)) throw alert(ALERT_ILLEGAL_PARAMETER, "HelloRetryRequest changes nothing");
        if (ks != null) {
          int g = ks.u16();
          if (g == group || !contains(GROUPS, g)) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad HelloRetryRequest group");
          group = g;
        }
        cookie = ext.containsKey(EXT_COOKIE) ? ext.get(EXT_COOKIE).vec16() : null;
        // the transcript restarts with the first ClientHello's hash
        byte[] ch1 = MessageDigest.newDigest(s.hash).digest(transcript.toByteArray());
        transcript.reset();
        byte[] mh = cat(new byte[] {(byte) HT_MESSAGE_HASH, 0, 0, (byte) ch1.length}, ch1);
        transcript.write(mh, 0, mh.length);
        addTranscript(msg);
        writeRecord(CT_CCS, new byte[] {1});
        sendClientHello();
        return;
      }
      if (hrrDone && s != suite) throw alert(ALERT_ILLEGAL_PARAMETER, "Cipher suite changed after HelloRetryRequest");
      suite = s;
      version = TLS13;
      serverRandom = rnd;
      Reader ks = ext.get(EXT_KEY_SHARE);
      if (ks == null) throw alert(ALERT_MISSING_EXTENSION, "No key_share");
      int g = ks.u16();
      byte[] pub = ks.vec16();
      if (g != group) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad key_share group");
      byte[] shared = agree(g, pub);
      addTranscript(msg);
      deriveHandshakeSecrets(shared);
      readProt = protection13(serverHsTraffic);
      state = St.C_WAIT_EE;
      return;
    }
    // TLS 1.2
    if (versions.contains(TLS13) && Arrays.equals(Arrays.copyOfRange(rnd, 24, 32), DOWNGRADE_12)) {
      throw alert(ALERT_ILLEGAL_PARAMETER, "Downgrade from TLS 1.3 detected");
    }
    if (hrrDone) throw alert(ALERT_ILLEGAL_PARAMETER, "TLS 1.2 after HelloRetryRequest");
    version = TLS12;
    suite = s;
    serverRandom = rnd;
    sessionId = echo;
    emsAgreed = ext.containsKey(EXT_EXTENDED_MASTER_SECRET);
    secureRenegotiation = ext.containsKey(EXT_RENEGOTIATION_INFO);
    if (ext.containsKey(EXT_ALPN)) applicationProtocol = alpnSelected(ext.get(EXT_ALPN));
    addTranscript(msg);
    state = St.C12_WAIT_CERT;
  }

  private String alpnSelected(Reader r) throws SSLException {
    Reader l = new Reader(r.vec16());
    String p = new String(l.vec8(), StandardCharsets.UTF_8);
    l.end();
    if (!cfg.applicationProtocols.contains(p)) throw alert(ALERT_ILLEGAL_PARAMETER, "Server selected an unoffered protocol");
    return p;
  }

  private void clientOnEncryptedExtensions(Reader r) throws SSLException {
    java.util.Map<Integer, Reader> ext = r.extensions();
    r.end();
    if (ext.containsKey(EXT_ALPN)) applicationProtocol = alpnSelected(ext.get(EXT_ALPN));
  }

  private Principal[] issuers(List<byte[]> names) {
    List<Principal> l = new ArrayList<>();
    for (byte[] n : names) {
      try {
        l.add(new X500Principal(n));
      } catch (RuntimeException e) {
        // skipped
      }
    }
    return l.toArray(new Principal[0]);
  }

  private void onCertificateRequest13(Reader r) throws SSLException {
    byte[] ctx = r.vec8();
    java.util.Map<Integer, Reader> ext = r.extensions();
    r.end();
    if (ctx.length != 0) throw alert(ALERT_ILLEGAL_PARAMETER, "Unexpected certificate_request_context");
    int[] schemes = ext.containsKey(EXT_SIGNATURE_ALGORITHMS) ? u16List(ext.get(EXT_SIGNATURE_ALGORITHMS).vec16()) : null;
    if (schemes == null) throw alert(ALERT_MISSING_EXTENSION, "CertificateRequest without signature_algorithms");
    List<byte[]> cas = new ArrayList<>();
    if (ext.containsKey(47)) {
      Reader l = new Reader(ext.get(47).vec16());
      while (l.remaining() > 0) cas.add(l.vec16());
    }
    certRequested = true;
    pickClientCertificate(schemes, cas);
  }

  private void pickClientCertificate(int[] schemes, List<byte[]> cas) {
    peerCertSchemes = schemes;
    List<String> types = new ArrayList<>();
    for (int c : schemes) {
      Scheme s = scheme(c);
      if (s != null && !types.contains(s.keyType)) types.add(s.keyType);
    }
    String alias = types.isEmpty() ? null : cfg.callbacks.chooseClientAlias(types.toArray(new String[0]), issuers(cas));
    if (alias != null) {
      X509Certificate[] chain = cfg.callbacks.certificateChain(alias);
      PrivateKey key = cfg.callbacks.privateKey(alias);
      if (chain != null && chain.length > 0 && key != null) {
        localCertificates = chain;
        localKey = key;
      }
    }
  }

  private X509Certificate[] readCertificates13(Reader r) throws SSLException {
    byte[] ctx = r.vec8();
    if (ctx.length != 0) throw alert(ALERT_ILLEGAL_PARAMETER, "Unexpected certificate_request_context");
    Reader l = new Reader(r.vec24());
    r.end();
    List<X509Certificate> certs = new ArrayList<>();
    while (l.remaining() > 0) {
      certs.add(certificate(l.vec24()));
      l.vec16();   // the entry's extensions
    }
    return certs.toArray(new X509Certificate[0]);
  }

  private X509Certificate[] readCertificates12(Reader r) throws SSLException {
    Reader l = new Reader(r.vec24());
    r.end();
    List<X509Certificate> certs = new ArrayList<>();
    while (l.remaining() > 0) certs.add(certificate(l.vec24()));
    return certs.toArray(new X509Certificate[0]);
  }

  private static X509Certificate certificate(byte[] der) throws SSLException {
    try {
      return new X509.Cert(der);
    } catch (CertificateException e) {
      throw alert(ALERT_BAD_CERTIFICATE, "Bad certificate: " + e.getMessage());
    }
  }

  private void checkServerTrusted() throws SSLException {
    String authType = version == TLS13 ? "GENERIC" : suite.kx;
    try {
      cfg.callbacks.checkServerTrusted(peerCertificates.clone(), authType);
    } catch (CertificateException e) {
      SSLHandshakeException h = new SSLHandshakeException(e.toString());
      h.initCause(e);
      fail(ALERT_CERTIFICATE_UNKNOWN, h);
      throw failure;
    }
  }

  private void checkClientTrusted() throws SSLException {
    String authType = peerCertificates[0].getPublicKey().getAlgorithm();
    if (version == TLS13) authType = "GENERIC";
    try {
      cfg.callbacks.checkClientTrusted(peerCertificates.clone(), authType);
    } catch (CertificateException e) {
      SSLHandshakeException h = new SSLHandshakeException(e.toString());
      h.initCause(e);
      fail(ALERT_CERTIFICATE_UNKNOWN, h);
      throw failure;
    }
  }

  private void clientOnFinished13(byte[] msg, Reader r) throws SSLException {
    byte[] verify = r.bytes(r.remaining());
    byte[] expected = finished13(serverHsTraffic);
    if (!MessageDigest.isEqual(verify, expected)) throw alert(ALERT_DECRYPT_ERROR, "Bad server Finished");
    addTranscript(msg);
    deriveApplicationSecrets();
    writeRecord(CT_CCS, new byte[] {1});
    writeProt = protection13(clientHsTraffic);
    if (certRequested) {
      sendCertificate13();
      if (localCertificates != null) sendCertificateVerify13("TLS 1.3, client CertificateVerify", peerCertSchemes);
    }
    sendHandshake(HT_FINISHED, finished13(clientHsTraffic));
    deriveResumption();
    readProt = protection13(serverAppTraffic);
    writeProt = protection13(clientAppTraffic);
    state = St.CONNECTED;
  }

  private void sendCertificate13() throws SSLException {
    Writer w = new Writer();
    w.vec8(new byte[0]);
    Writer l = new Writer();
    if (localCertificates != null) {
      for (X509Certificate c : localCertificates) {
        l.vec24(encoded(c));
        l.vec16(new byte[0]);
      }
    }
    w.vec24(l.bytes());
    sendHandshake(HT_CERTIFICATE, w.bytes());
    sentClientCertificate = localCertificates != null;
  }

  private static byte[] encoded(X509Certificate c) throws SSLException {
    try {
      return c.getEncoded();
    } catch (CertificateException e) {
      throw new SSLException("Unable to encode the certificate", e);
    }
  }

  // ---------------- TLS 1.2 client

  private void clientOnServerKeyExchange(Reader r) throws SSLException {
    int start = r.pos;
    int curveType = r.u8();
    if (curveType != 3) throw alert(ALERT_ILLEGAL_PARAMETER, "Unsupported curve type");
    int g = r.u16();
    if (!contains(GROUPS, g)) throw alert(ALERT_ILLEGAL_PARAMETER, "Unsupported group " + g);
    byte[] pub = r.vec8();
    byte[] params = Arrays.copyOfRange(r.buf, start, r.pos);
    int code = r.u16();
    byte[] sig = r.vec16();
    r.end();
    Scheme s = scheme(code);
    if (s == null) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad signature scheme " + Integer.toHexString(code));
    if (!s.keyType.equals(suite.kx.endsWith("ECDSA") ? "EC" : "RSA")) throw alert(ALERT_ILLEGAL_PARAMETER, "Signature scheme does not match the cipher suite");
    if (!verify(s, peerCertificates[0].getPublicKey(), cat(clientRandom, serverRandom, params), sig)) {
      throw alert(ALERT_DECRYPT_ERROR, "Bad ServerKeyExchange signature");
    }
    group = g;
    newKeyShareHolder = newKeyShare(g);
    preMasterSecret = agree(g, pub);
  }
  private byte[] newKeyShareHolder;

  private void onCertificateRequest12(Reader r) throws SSLException {
    r.vec8();   // certificate types
    int[] schemes = u16List(r.vec16());
    List<byte[]> cas = new ArrayList<>();
    Reader l = new Reader(r.vec16());
    while (l.remaining() > 0) cas.add(l.vec16());
    r.end();
    certRequested = true;
    pickClientCertificate(schemes, cas);
  }

  private void clientSecondFlight12() throws SSLException {
    if (certRequested) {
      Writer l = new Writer();
      if (localCertificates != null) for (X509Certificate c : localCertificates) l.vec24(encoded(c));
      sendHandshake(HT_CERTIFICATE, vec24(l.bytes()));
      sentClientCertificate = localCertificates != null;
    }
    if (suite.kx.equals("RSA")) {
      preMasterSecret = new byte[48];
      random.nextBytes(preMasterSecret);
      preMasterSecret[0] = 3;
      preMasterSecret[1] = 3;
      byte[] enc;
      try {
        CipherImpl c = new CipherImpl("RSA", "ECB", "PKCS1Padding");
        c.engineInit(1, peerCertificates[0].getPublicKey(), random);
        enc = c.engineDoFinal(preMasterSecret, 0, preMasterSecret.length);
      } catch (Exception e) {
        throw alert(ALERT_ILLEGAL_PARAMETER, "Unable to encrypt the premaster secret: " + e.getMessage());
      }
      sendHandshake(HT_CLIENT_KEY_EXCHANGE, vec16(enc));
    } else {
      sendHandshake(HT_CLIENT_KEY_EXCHANGE, vec8(newKeyShareHolder));
    }
    computeMasterSecret12();
    if (sentClientCertificate) {
      Scheme s = pickScheme(peerCertSchemes, localKey, false);
      if (s == null) throw alert(ALERT_HANDSHAKE_FAILURE, "No signature scheme for the client certificate");
      byte[] sig = sign(s, localKey, transcript.toByteArray());
      Writer w = new Writer();
      w.u16(s.code);
      w.vec16(sig);
      sendHandshake(HT_CERTIFICATE_VERIFY, w.bytes());
    }
    keys12();
    writeRecord(CT_CCS, new byte[] {1});
    writeProt = pendingWrite12;
    sendHandshake(HT_FINISHED, finished12("client finished"));
  }

  // ------------------------------------------------------------------ the server

  private void serverOnClientHello(byte[] msg, Reader r) throws SSLException {
    int legacy = r.u16();
    byte[] rnd = r.bytes(32);
    byte[] sid = r.vec8();
    int[] suiteIds = u16List(r.vec16());
    byte[] comps = r.vec8();
    java.util.Map<Integer, Reader> ext = r.remaining() > 0 ? r.extensions() : new java.util.HashMap<>();
    r.end();
    boolean noCompression = false;
    for (byte c : comps) noCompression |= c == 0;
    if (!noCompression) throw alert(ALERT_ILLEGAL_PARAMETER, "No null compression");
    List<Integer> mine = enabledVersions();
    int ver = 0;
    if (ext.containsKey(EXT_SUPPORTED_VERSIONS)) {
      int[] offered = u8u16List(ext.get(EXT_SUPPORTED_VERSIONS));
      for (int v : mine) if (contains(offered, v)) { ver = v; break; }
    } else if (legacy >= TLS12 && mine.contains(TLS12)) {
      ver = TLS12;
    }
    if (ver == 0) throw alert(ALERT_PROTOCOL_VERSION, "Client requested protocol " + Integer.toHexString(legacy) + " is not enabled or supported");
    // RFC 7507: a client's fallback to a lower version than ours
    if (contains(suiteIds, FALLBACK_SCSV_ID) && !mine.isEmpty() && ver < mine.get(0)) throw alert(ALERT_INAPPROPRIATE_FALLBACK, "Inappropriate fallback");
    if (hrrDone) {
      if (ver != TLS13) throw alert(ALERT_ILLEGAL_PARAMETER, "Protocol changed after HelloRetryRequest");
      if (!Arrays.equals(rnd, clientRandom)) throw alert(ALERT_ILLEGAL_PARAMETER, "Random changed after HelloRetryRequest");
    }
    clientRandom = rnd;
    sessionId = sid;
    peerSchemes = ext.containsKey(EXT_SIGNATURE_ALGORITHMS) ? u16List(ext.get(EXT_SIGNATURE_ALGORITHMS).vec16())
        : new int[] {0x0201, 0x0203};
    if (ext.containsKey(EXT_SERVER_NAME)) {
      Reader l = new Reader(ext.get(EXT_SERVER_NAME).vec16());
      while (l.remaining() > 0) {
        int t = l.u8();
        byte[] n = l.vec16();
        if (t == 0) requestedServerName = new String(n, StandardCharsets.US_ASCII);
      }
      if (requestedServerName != null && cfg.serverNameMatcher != null && !cfg.serverNameMatcher.test(requestedServerName)) {
        throw alert(ALERT_UNRECOGNIZED_NAME, "Unrecognized server name indication");
      }
    }
    offeredProtocols = null;
    if (ext.containsKey(EXT_ALPN)) {
      offeredProtocols = new ArrayList<>();
      Reader l = new Reader(ext.get(EXT_ALPN).vec16());
      while (l.remaining() > 0) offeredProtocols.add(new String(l.vec8(), StandardCharsets.UTF_8));
    }
    // the suite: the client's preference unless ours is asked for, and one our certificate can serve
    List<Suite> candidates = new ArrayList<>();
    List<Suite> enabled = enabledSuites();
    if (cfg.useCipherSuitesOrder) {
      for (Suite s : enabled) if (contains(suiteIds, s.id)) candidates.add(s);
    } else {
      for (int id : suiteIds) {
        Suite s = suite(id);
        if (s != null && enabled.contains(s)) candidates.add(s);
      }
    }
    if (ver == TLS13) {
      serverHello13(msg, ext, sid, candidates);
    } else {
      if (hrrDone) throw alert(ALERT_ILLEGAL_PARAMETER, "TLS 1.2 after HelloRetryRequest");
      secureRenegotiation = contains(suiteIds, SCSV_ID) || ext.containsKey(EXT_RENEGOTIATION_INFO);
      emsAgreed = ext.containsKey(EXT_EXTENDED_MASTER_SECRET);
      int[] groups = ext.containsKey(EXT_SUPPORTED_GROUPS) ? u16List(ext.get(EXT_SUPPORTED_GROUPS).vec16()) : new int[] {GROUP_P256};
      serverHello12(msg, groups, candidates);
    }
  }

  private String selectProtocol() throws SSLException {
    if (offeredProtocols == null) return null;
    String p = cfg.callbacks.selectApplicationProtocol(offeredProtocols);
    if (p == null) throw alert(ALERT_NO_APPLICATION_PROTOCOL, "No application protocol in common");
    return p.isEmpty() ? null : p;
  }

  /** the server's certificate for a key type, and the issuers the client named (none here) */
  private boolean chooseServerCertificate(String keyType) {
    String alias = cfg.callbacks.chooseServerAlias(keyType, null);
    if (alias == null) return false;
    X509Certificate[] chain = cfg.callbacks.certificateChain(alias);
    PrivateKey key = cfg.callbacks.privateKey(alias);
    if (chain == null || chain.length == 0 || key == null) return false;
    localCertificates = chain;
    localKey = key;
    return true;
  }

  private void serverHello13(byte[] msg, java.util.Map<Integer, Reader> ext, byte[] sid, List<Suite> candidates) throws SSLException {
    Suite s = null;
    for (Suite c : candidates) if (c.tls13) { s = c; break; }
    if (s == null) throw alert(ALERT_HANDSHAKE_FAILURE, "No cipher suites in common");
    if (hrrDone && s != suite) throw alert(ALERT_ILLEGAL_PARAMETER, "Cipher suite changed after HelloRetryRequest");
    if (!ext.containsKey(EXT_KEY_SHARE) || !ext.containsKey(EXT_SUPPORTED_GROUPS)) throw alert(ALERT_MISSING_EXTENSION, "No key_share");
    int[] groups = u16List(ext.get(EXT_SUPPORTED_GROUPS).vec16());
    Reader ksl = new Reader(ext.get(EXT_KEY_SHARE).vec16());
    int shareGroup = 0;
    byte[] sharePub = null;
    java.util.Map<Integer, byte[]> shares = new java.util.HashMap<>();
    while (ksl.remaining() > 0) {
      int g = ksl.u16();
      shares.put(g, ksl.vec16());
    }
    for (int g : GROUPS) if (shares.containsKey(g)) { shareGroup = g; sharePub = shares.get(g); break; }
    if (shareGroup == 0) {
      int g = 0;
      for (int x : GROUPS) if (contains(groups, x)) { g = x; break; }
      if (g == 0 || hrrDone) throw alert(hrrDone ? ALERT_ILLEGAL_PARAMETER : ALERT_HANDSHAKE_FAILURE, "No key share in common");
      // HelloRetryRequest
      suite = s;
      version = TLS13;
      hrrDone = true;
      byte[] ch1 = MessageDigest.newDigest(s.hash).digest(msg);
      transcript.reset();
      byte[] mh = cat(new byte[] {(byte) HT_MESSAGE_HASH, 0, 0, (byte) ch1.length}, ch1);
      transcript.write(mh, 0, mh.length);
      Writer w = new Writer();
      w.u16(TLS12);
      w.raw(HRR_RANDOM);
      w.vec8(sid);
      w.u16(s.id);
      w.u8(0);
      Writer e = new Writer();
      e.ext(EXT_SUPPORTED_VERSIONS, be(TLS13, 2));
      e.ext(EXT_KEY_SHARE, be(g, 2));
      w.vec16(e.bytes());
      sendHandshake(HT_SERVER_HELLO, w.bytes());
      if (sid.length > 0) writeRecord(CT_CCS, new byte[] {1});
      group = g;
      return;
    }
    if (hrrDone && shareGroup != group) throw alert(ALERT_ILLEGAL_PARAMETER, "Key share group changed after HelloRetryRequest");
    suite = s;
    version = TLS13;
    group = shareGroup;
    // the certificate, by the client's signature schemes
    boolean certOk = false;
    boolean ec = false, rsa = false;
    for (int c : peerSchemes) {
      Scheme sc = scheme(c);
      if (sc != null && sc.tls13) {
        if (sc.keyType.equals("EC")) ec = true; else rsa = true;
      }
    }
    if (ec) certOk = chooseServerCertificate("EC");
    if (!certOk && rsa) certOk = chooseServerCertificate("RSA");
    if (!certOk) throw alert(ALERT_HANDSHAKE_FAILURE, "No certificate for the client's signature algorithms");
    applicationProtocol = selectProtocol();
    addTranscript(msg);
    serverRandom = new byte[32];
    random.nextBytes(serverRandom);
    byte[] myShare = newKeyShare(group);
    byte[] shared = agree(group, sharePub);
    Writer w = new Writer();
    w.u16(TLS12);
    w.raw(serverRandom);
    w.vec8(sid);
    w.u16(s.id);
    w.u8(0);
    Writer e = new Writer();
    e.ext(EXT_SUPPORTED_VERSIONS, be(TLS13, 2));
    Writer ks = new Writer();
    ks.u16(group);
    ks.vec16(myShare);
    e.ext(EXT_KEY_SHARE, ks.bytes());
    w.vec16(e.bytes());
    sendHandshake(HT_SERVER_HELLO, w.bytes());
    if (!hrrDone && sid.length > 0) writeRecord(CT_CCS, new byte[] {1});
    deriveHandshakeSecrets(shared);
    writeProt = protection13(serverHsTraffic);
    readProt = protection13(clientHsTraffic);
    Writer ee = new Writer();
    if (requestedServerName != null) ee.ext(EXT_SERVER_NAME, new byte[0]);
    if (applicationProtocol != null) ee.ext(EXT_ALPN, alpn(Collections.singletonList(applicationProtocol)));
    sendHandshake(HT_ENCRYPTED_EXTENSIONS, vec16(ee.bytes()));
    if (cfg.needClientAuth || cfg.wantClientAuth) {
      Writer cr = new Writer();
      cr.vec8(new byte[0]);
      Writer ce = new Writer();
      Writer sigs = new Writer();
      for (Scheme sc : SCHEMES) if (sc.tls13) sigs.u16(sc.code);
      ce.ext(EXT_SIGNATURE_ALGORITHMS, vec16(sigs.bytes()));
      cr.vec16(ce.bytes());
      sendHandshake(HT_CERTIFICATE_REQUEST, cr.bytes());
      certRequested = true;
    }
    Writer cert = new Writer();
    cert.vec8(new byte[0]);
    Writer l = new Writer();
    for (X509Certificate c : localCertificates) {
      l.vec24(encoded(c));
      l.vec16(new byte[0]);
    }
    cert.vec24(l.bytes());
    sendHandshake(HT_CERTIFICATE, cert.bytes());
    sendCertificateVerify13("TLS 1.3, server CertificateVerify", peerSchemes);
    sendHandshake(HT_FINISHED, finished13(serverHsTraffic));
    deriveApplicationSecrets();
    writeProt = protection13(serverAppTraffic);
    state = certRequested ? St.S_WAIT_CERT : St.S_WAIT_FINISHED;
  }

  private void serverOnFinished13(byte[] msg, Reader r) throws SSLException {
    byte[] verify = r.bytes(r.remaining());
    if (!MessageDigest.isEqual(verify, finished13(clientHsTraffic))) throw alert(ALERT_DECRYPT_ERROR, "Bad client Finished");
    addTranscript(msg);
    deriveResumption();
    readProt = protection13(clientAppTraffic);
    state = St.CONNECTED;
  }

  private void serverHello12(byte[] msg, int[] groups, List<Suite> candidates) throws SSLException {
    Suite chosen = null;
    for (Suite s : candidates) {
      if (s.tls13) continue;
      String keyType = s.kx.equals("ECDHE_ECDSA") ? "EC" : "RSA";
      if (s.kx.startsWith("ECDHE")) {
        boolean shared = false;
        for (int g : GROUPS) shared |= contains(groups, g);
        if (!shared) continue;
      }
      if (chooseServerCertificate(keyType)) {
        chosen = s;
        break;
      }
    }
    if (chosen == null) throw alert(ALERT_HANDSHAKE_FAILURE, "No cipher suites in common");
    suite = chosen;
    version = TLS12;
    applicationProtocol = selectProtocol();
    addTranscript(msg);
    serverRandom = new byte[32];
    random.nextBytes(serverRandom);
    if (enabledVersions().contains(TLS13)) System.arraycopy(DOWNGRADE_12, 0, serverRandom, 24, 8);
    sessionId = new byte[32];
    random.nextBytes(sessionId);
    Writer w = new Writer();
    w.u16(TLS12);
    w.raw(serverRandom);
    w.vec8(sessionId);
    w.u16(suite.id);
    w.u8(0);
    Writer e = new Writer();
    if (secureRenegotiation) e.ext(EXT_RENEGOTIATION_INFO, new byte[] {0});
    if (emsAgreed) e.ext(EXT_EXTENDED_MASTER_SECRET, new byte[0]);
    if (suite.kx.startsWith("ECDHE")) e.ext(EXT_EC_POINT_FORMATS, new byte[] {1, 0});
    if (applicationProtocol != null) e.ext(EXT_ALPN, alpn(Collections.singletonList(applicationProtocol)));
    w.vec16(e.bytes());
    sendHandshake(HT_SERVER_HELLO, w.bytes());
    Writer l = new Writer();
    for (X509Certificate c : localCertificates) l.vec24(encoded(c));
    sendHandshake(HT_CERTIFICATE, vec24(l.bytes()));
    if (suite.kx.startsWith("ECDHE")) {
      int g = 0;
      for (int x : GROUPS) if (contains(groups, x)) { g = x; break; }
      group = g;
      byte[] pub = newKeyShare(g);
      Writer p = new Writer();
      p.u8(3);
      p.u16(g);
      p.vec8(pub);
      byte[] params = p.bytes();
      Scheme s = pickScheme(peerSchemes, localKey, false);
      if (s == null) throw alert(ALERT_HANDSHAKE_FAILURE, "No signature algorithm in common");
      byte[] sig = sign(s, localKey, cat(clientRandom, serverRandom, params));
      Writer ske = new Writer();
      ske.raw(params);
      ske.u16(s.code);
      ske.vec16(sig);
      sendHandshake(HT_SERVER_KEY_EXCHANGE, ske.bytes());
    }
    if (cfg.needClientAuth || cfg.wantClientAuth) {
      Writer cr = new Writer();
      cr.vec8(new byte[] {1, 64});   // rsa_sign, ecdsa_sign
      Writer sigs = new Writer();
      for (Scheme sc : SCHEMES) sigs.u16(sc.code);
      cr.vec16(sigs.bytes());
      cr.vec16(new byte[0]);
      sendHandshake(HT_CERTIFICATE_REQUEST, cr.bytes());
      certRequested = true;
    }
    sendHandshake(HT_SERVER_HELLO_DONE, new byte[0]);
    state = certRequested ? St.S12_WAIT_CERT : St.S12_WAIT_CKE;
  }

  private void serverOnClientKeyExchange(Reader r) throws SSLException {
    if (suite.kx.equals("RSA")) {
      byte[] enc = r.vec16();
      r.end();
      byte[] fallback = new byte[48];
      random.nextBytes(fallback);
      fallback[0] = 3;
      fallback[1] = 3;
      byte[] pms = null;
      try {
        a2w.jdk.crypto.Cipher c = a2w.jdk.crypto.Cipher.getInstance("RSA/ECB/PKCS1Padding");
        c.init(a2w.jdk.crypto.Cipher.DECRYPT_MODE, localKey);
        pms = c.doFinal(enc);
      } catch (Exception e) {
        pms = null;
      }
      // a bad premaster secret goes on as a random one (Bleichenbacher's attack learns nothing)
      preMasterSecret = pms != null && pms.length == 48 && pms[0] == 3 && pms[1] == 3 ? pms : fallback;
    } else {
      byte[] pub = r.vec8();
      r.end();
      preMasterSecret = agree(group, pub);
    }
  }

  private void verifyCertificateVerify12(Reader r) throws SSLException {
    int code = r.u16();
    byte[] sig = r.vec16();
    r.end();
    Scheme s = scheme(code);
    if (s == null) throw alert(ALERT_ILLEGAL_PARAMETER, "Unsupported signature scheme");
    if (!verify(s, peerCertificates[0].getPublicKey(), transcript.toByteArray(), sig)) throw alert(ALERT_DECRYPT_ERROR, "Bad CertificateVerify");
  }

  // ------------------------------------------------------------------ TLS 1.2's secrets

  private byte[] prf(byte[] secret, String label, byte[] seed, int length) {
    byte[] s = cat(label.getBytes(StandardCharsets.US_ASCII), seed);
    Macs.Hmac h = new Macs.Hmac(suite.hash, secret);
    byte[] out = new byte[length], a = s;
    for (int off = 0; off < length; ) {
      h.update(a, 0, a.length);
      a = h.doFinal();
      byte[] ax = cat(a, s);
      h.update(ax, 0, ax.length);
      byte[] p = h.doFinal();
      int n = Math.min(p.length, length - off);
      System.arraycopy(p, 0, out, off, n);
      off += n;
    }
    return out;
  }

  private void computeMasterSecret12() {
    if (emsAgreed) {
      masterSecret = prf(preMasterSecret, "extended master secret", transcriptHash(), 48);
    } else {
      masterSecret = prf(preMasterSecret, "master secret", cat(clientRandom, serverRandom), 48);
    }
    preMasterSecret = null;
  }

  private void keys12() {
    int macLen = suite.macLen, keyLen = suite.keyLen, ivLen = suite.fixedIvLen;
    byte[] kb = prf(masterSecret, "key expansion", cat(serverRandom, clientRandom), 2 * (macLen + keyLen + ivLen));
    int p = 0;
    byte[] cMac = Arrays.copyOfRange(kb, p, p += macLen), sMac = Arrays.copyOfRange(kb, p, p += macLen);
    byte[] cKey = Arrays.copyOfRange(kb, p, p += keyLen), sKey = Arrays.copyOfRange(kb, p, p += keyLen);
    byte[] cIv = Arrays.copyOfRange(kb, p, p += ivLen), sIv = Arrays.copyOfRange(kb, p, p += ivLen);
    Protection c = new Protection(suite, TLS12, cKey, cIv, cMac), s = new Protection(suite, TLS12, sKey, sIv, sMac);
    pendingWrite12 = cfg.client ? c : s;
    pendingRead12 = cfg.client ? s : c;
  }

  private byte[] finished12(String label) { return prf(masterSecret, label, transcriptHash(), 12); }

  private void checkFinished12(Reader r, String label) throws SSLException {
    byte[] v = r.bytes(r.remaining());
    if (!MessageDigest.isEqual(v, finished12(label))) throw alert(ALERT_DECRYPT_ERROR, "Bad Finished");
  }

  // ------------------------------------------------------------------ TLS 1.3's secrets

  private byte[] expandLabel(byte[] secret, String label, byte[] context, int length) {
    byte[] l = ("tls13 " + label).getBytes(StandardCharsets.US_ASCII);
    byte[] info = cat(be(length, 2), new byte[] {(byte) l.length}, l, new byte[] {(byte) context.length}, context);
    return Hkdf.expand(suite.hash, secret, info, length);
  }
  private byte[] deriveSecret(byte[] secret, String label, byte[] messages) {
    return expandLabel(secret, label, MessageDigest.newDigest(suite.hash).digest(messages), hashLen());
  }
  private int hashLen() { return MessageDigest.newDigest(suite.hash).getDigestLength(); }

  private void deriveHandshakeSecrets(byte[] shared) {
    int n = hashLen();
    byte[] early = Hkdf.extract(suite.hash, new byte[n], new byte[n]);
    byte[] derived = deriveSecret(early, "derived", new byte[0]);
    handshakeSecret = Hkdf.extract(suite.hash, derived, shared);
    byte[] t = transcript.toByteArray();
    clientHsTraffic = deriveSecret(handshakeSecret, "c hs traffic", t);
    serverHsTraffic = deriveSecret(handshakeSecret, "s hs traffic", t);
  }

  private void deriveApplicationSecrets() {
    int n = hashLen();
    byte[] derived = deriveSecret(handshakeSecret, "derived", new byte[0]);
    masterSecret13 = Hkdf.extract(suite.hash, derived, new byte[n]);
    byte[] t = transcript.toByteArray();
    clientAppTraffic = deriveSecret(masterSecret13, "c ap traffic", t);
    serverAppTraffic = deriveSecret(masterSecret13, "s ap traffic", t);
    exporterMaster = deriveSecret(masterSecret13, "exp master", t);
  }
  private void deriveResumption() {
    // no resumption: the secret isn't kept
  }

  private Protection protection13(byte[] secret) {
    return new Protection(suite, TLS13, expandLabel(secret, "key", new byte[0], suite.keyLen), expandLabel(secret, "iv", new byte[0], 12), null);
  }

  private byte[] finished13(byte[] base) {
    byte[] key = expandLabel(base, "finished", new byte[0], hashLen());
    Macs.Hmac h = new Macs.Hmac(suite.hash, key);
    byte[] th = transcriptHash();
    h.update(th, 0, th.length);
    return h.doFinal();
  }

  /** RFC 5705 / RFC 8446 7.5: keying material from the connection's secrets */
  public synchronized byte[] exportKeyingMaterial(String label, byte[] context, int length) throws SSLException {
    if (state != St.CONNECTED) return null;
    if (version == TLS13) {
      byte[] secret = expandLabel(exporterMaster, label, MessageDigest.newDigest(suite.hash).digest(new byte[0]), hashLen());
      byte[] ctx = MessageDigest.newDigest(suite.hash).digest(context == null ? new byte[0] : context);
      return expandLabel(secret, "exporter", ctx, length);
    }
    byte[] seed = cat(clientRandom, serverRandom);
    if (context != null) seed = cat(seed, be(context.length, 2), context);
    return prf(masterSecret, label, seed, length);
  }

  // ------------------------------------------------------------------ CertificateVerify, signatures

  private void sendCertificateVerify13(String context, int[] schemes) throws SSLException {
    Scheme s = pickScheme(schemes, localKey, true);
    if (s == null) throw alert(ALERT_HANDSHAKE_FAILURE, "No signature algorithm in common for the certificate's key");
    byte[] content = cat(spaces64(), context.getBytes(StandardCharsets.US_ASCII), new byte[] {0}, transcriptHash());
    Writer w = new Writer();
    w.u16(s.code);
    w.vec16(sign(s, localKey, content));
    sendHandshake(HT_CERTIFICATE_VERIFY, w.bytes());
  }

  private void verifyCertificateVerify13(Reader r, String context, X509Certificate cert) throws SSLException {
    int code = r.u16();
    byte[] sig = r.vec16();
    r.end();
    Scheme s = scheme(code);
    if (s == null || !s.tls13) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad signature scheme " + Integer.toHexString(code));
    byte[] content = cat(spaces64(), context.getBytes(StandardCharsets.US_ASCII), new byte[] {0}, transcriptHash());
    if (!verify(s, cert.getPublicKey(), content, sig)) throw alert(ALERT_DECRYPT_ERROR, "Bad CertificateVerify signature");
  }

  private static byte[] spaces64() {
    byte[] b = new byte[64];
    Arrays.fill(b, (byte) 0x20);
    return b;
  }

  /** a scheme the peer accepts for the key (TLS 1.3: PSS for RSA, the curve's own hash for EC) */
  private Scheme pickScheme(int[] peer, PrivateKey key, boolean tls13) {
    String keyType = key.getAlgorithm().equalsIgnoreCase("RSA") ? "RSA" : "EC";
    String curve = null;
    if (key instanceof a2w.jdk.security.interfaces.ECKey) {
      int bits = ((a2w.jdk.security.interfaces.ECKey) key).getParams().getCurve().getField().getFieldSize();
      curve = bits == 256 ? "secp256r1" : bits == 384 ? "secp384r1" : bits == 521 ? "secp521r1" : null;
    }
    for (Scheme s : SCHEMES) {
      if (!s.keyType.equals(keyType) || !contains(peer, s.code)) continue;
      if (tls13 && (!s.tls13 || s.curve != null && !s.curve.equals(curve))) continue;
      return s;
    }
    return null;
  }

  private byte[] sign(Scheme s, PrivateKey key, byte[] content) throws SSLException {
    try {
      Signature sig = Signature.getInstance(s.jca);
      sig.initSign(key);
      sig.update(content);
      return sig.sign();
    } catch (Exception e) {
      throw alert(ALERT_INTERNAL_ERROR, "Unable to sign with " + s.jca + ": " + e);
    }
  }

  private static boolean verify(Scheme s, PublicKey key, byte[] content, byte[] signature) {
    try {
      Signature sig = Signature.getInstance(s.jca);
      sig.initVerify(key);
      sig.update(content);
      return sig.verify(signature);
    } catch (Exception e) {
      return false;
    }
  }

  // ------------------------------------------------------------------ key shares

  private byte[] newKeyShare(int g) {
    if (g == GROUP_X25519) {
      byte[] k = new byte[32];
      random.nextBytes(k);
      ecdhePrivate = k;
      return X25519.publicKey(k);
    }
    ecdheCurve = Ec.byName(g == GROUP_P256 ? "secp256r1" : "secp384r1");
    BigInteger[] k = Ec.generate(ecdheCurve, random);
    ecdhePrivate = k;
    return Ec.encodePoint(ecdheCurve, k[1], k[2]);
  }

  private byte[] agree(int g, byte[] peer) throws SSLException {
    try {
      if (g == GROUP_X25519) {
        if (peer.length != 32) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad X25519 key share");
        if (!(ecdhePrivate instanceof byte[])) throw alert(ALERT_INTERNAL_ERROR, "No X25519 key share");
        byte[] s = X25519.scalarMult((byte[]) ecdhePrivate, peer);
        if (X25519.isZero(s)) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad X25519 key share");
        return s;
      }
      Ec.Curve c = ecdheCurve;
      if (!(ecdhePrivate instanceof BigInteger[]) || c == null) throw alert(ALERT_INTERNAL_ERROR, "No EC key share");
      BigInteger[] q = Ec.decodePoint(c, peer);
      if (!Ec.onCurve(c, q[0], q[1])) throw alert(ALERT_ILLEGAL_PARAMETER, "Bad EC key share");
      return Ec.agree(c, ((BigInteger[]) ecdhePrivate)[0], q);
    } catch (SSLException e) {
      throw e;
    } catch (RuntimeException e) {
      throw alert(ALERT_ILLEGAL_PARAMETER, "Bad key share: " + e.getMessage());
    }
  }

  // ------------------------------------------------------------------ encoding

  static final class Writer {
    private final ByteArrayOutputStream o = new ByteArrayOutputStream();
    void u8(int v) { o.write(v); }
    void u16(int v) { o.write(v >> 8); o.write(v); }
    void u24(int v) { o.write(v >> 16); o.write(v >> 8); o.write(v); }
    void raw(byte[] b) { o.write(b, 0, b.length); }
    void vec8(byte[] b) { u8(b.length); raw(b); }
    void vec16(byte[] b) { u16(b.length); raw(b); }
    void vec24(byte[] b) { u24(b.length); raw(b); }
    void ext(int type, byte[] body) { u16(type); vec16(body); }
    int size() { return o.size(); }
    byte[] bytes() { return o.toByteArray(); }
  }
  static byte[] vec8(byte[] b) { return cat(new byte[] {(byte) b.length}, b); }
  static byte[] vec16(byte[] b) { return cat(be(b.length, 2), b); }
  static byte[] vec24(byte[] b) { return cat(be(b.length, 3), b); }

  static final class Reader {
    final byte[] buf;
    int pos;
    final int end;
    Reader(byte[] b) { this(b, 0, b.length); }
    Reader(byte[] b, int pos, int end) { buf = b; this.pos = pos; this.end = end; }
    int remaining() { return end - pos; }
    private void need(int n) throws SSLException { if (n < 0 || pos + n > end) throw alert(ALERT_DECODE_ERROR, "Truncated message"); }
    int u8() throws SSLException { need(1); return buf[pos++] & 0xff; }
    int u16() throws SSLException { need(2); int v = ((buf[pos] & 0xff) << 8) | (buf[pos + 1] & 0xff); pos += 2; return v; }
    int u24() throws SSLException { need(3); int v = ((buf[pos] & 0xff) << 16) | ((buf[pos + 1] & 0xff) << 8) | (buf[pos + 2] & 0xff); pos += 3; return v; }
    byte[] bytes(int n) throws SSLException { need(n); byte[] r = Arrays.copyOfRange(buf, pos, pos + n); pos += n; return r; }
    byte[] vec8() throws SSLException { return bytes(u8()); }
    byte[] vec16() throws SSLException { return bytes(u16()); }
    byte[] vec24() throws SSLException { return bytes(u24()); }
    void end() throws SSLException { if (pos != end) throw alert(ALERT_DECODE_ERROR, "Trailing data in message"); }
    java.util.Map<Integer, Reader> extensions() throws SSLException {
      Reader l = new Reader(vec16());
      java.util.Map<Integer, Reader> m = new java.util.LinkedHashMap<>();
      while (l.remaining() > 0) {
        int t = l.u16();
        byte[] body = l.vec16();
        if (m.containsKey(t)) throw alert(ALERT_ILLEGAL_PARAMETER, "Duplicate extension " + t);
        m.put(t, new Reader(body));
      }
      return m;
    }
  }

  static int[] u16List(byte[] b) throws SSLException {
    if (b.length % 2 != 0) throw alert(ALERT_DECODE_ERROR, "Bad list");
    int[] r = new int[b.length / 2];
    for (int i = 0; i < r.length; i++) r[i] = ((b[2 * i] & 0xff) << 8) | (b[2 * i + 1] & 0xff);
    return r;
  }
  private static int[] u8u16List(Reader r) throws SSLException { return u16List(r.vec8()); }
  static boolean contains(int[] a, int v) {
    for (int x : a) if (x == v) return true;
    return false;
  }
  static byte[] be(long v, int n) {
    byte[] r = new byte[n];
    for (int i = n - 1; i >= 0; i--, v >>>= 8) r[i] = (byte) v;
    return r;
  }
  static byte[] cat(byte[]... parts) {
    int n = 0;
    for (byte[] p : parts) n += p.length;
    byte[] r = new byte[n];
    int off = 0;
    for (byte[] p : parts) {
      System.arraycopy(p, 0, r, off, p.length);
      off += p.length;
    }
    return r;
  }
  static byte[] unhex(String s) {
    byte[] b = new byte[s.length() / 2];
    for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
    return b;
  }
}

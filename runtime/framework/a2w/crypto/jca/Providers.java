package a2w.crypto.jca;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.Security;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The installed providers, as on Android: AndroidOpenSSL (Conscrypt's algorithms) first, then BC (Bouncy Castle's: the
 * extra cipher modes and paddings; an app targeting API 28 or later may not ask BC by name for the algorithms Android P
 * took from it), and the lookup of an engine's implementation in them.
 */
public final class Providers {
  private Providers() {}
  public static final String[] DEFAULT = {"com.android.org.conscrypt.OpenSSLProvider", "sun.security.provider.CertPathProvider",
      "android.security.keystore2.AndroidKeyStoreBCWorkaroundProvider", "com.android.org.bouncycastle.jce.provider.BouncyCastleProvider",
      "com.android.org.conscrypt.JSSEProvider", "android.security.keystore2.AndroidKeyStoreProvider"};
  private static ArrayList<Provider> sInstalled;

  public static synchronized List<Provider> installed() {
    if (sInstalled == null) {
      sInstalled = new ArrayList<>(Arrays.asList(openssl(), certPath(), AndroidKeyStore.workaround(), bc(), jsse(), AndroidKeyStore.provider()));
    }
    return sInstalled;
  }
  public static void changed() { }

  public static final class Found {
    public final Object spi;
    public final Provider provider;
    Found(Object spi, Provider provider) { this.spi = spi; this.provider = provider; }
  }

  public static Found find(String type, String algorithm) throws NoSuchAlgorithmException {
    if (algorithm == null) throw new NullPointerException("null algorithm name");
    NoSuchAlgorithmException failure = null;
    for (Provider p : Security.getProviders()) {
      Provider.Service s = p.getService(type, algorithm);
      if (s == null) continue;
      try {
        return new Found(s.newInstance(null), p);
      } catch (NoSuchAlgorithmException e) {
        failure = e;
      }
    }
    if (failure != null) throw failure;
    throw new NoSuchAlgorithmException(algorithm + " " + type + " not available");
  }

  public static Found find(String type, String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    if (provider == null || provider.isEmpty()) throw new IllegalArgumentException("missing provider");
    Provider p = Security.getProvider(provider);
    if (p == null) throw new NoSuchProviderException("no such provider: " + provider);
    return find(type, algorithm, p);
  }

  public static Found find(String type, String algorithm, Provider provider) throws NoSuchAlgorithmException {
    if (provider == null) throw new IllegalArgumentException("missing provider");
    if (algorithm == null) throw new NullPointerException("null algorithm name");
    checkBouncyCastleDeprecation(provider, type, algorithm);
    Provider.Service s = provider.getService(type, algorithm);
    if (s == null) throw new NoSuchAlgorithmException("no such algorithm: " + algorithm + " for provider " + provider.getName());
    return new Found(s.newInstance(null), provider);
  }

  /**
   * sun.security.jca.Providers.checkBouncyCastleDeprecation: from API 28 the BC provider asked by name no longer offers
   * the algorithms Conscrypt has; apps targeting 27 or lower get them with a warning.
   */
  public static void checkBouncyCastleDeprecation(Provider provider, String type, String algorithm) throws NoSuchAlgorithmException {
    if (!"BC".equals(provider.getName()) || !(provider instanceof Builtin) || !conscryptHas(type, algorithm)) return;
    String key = type.toUpperCase(Locale.ENGLISH) + "." + algorithm.toUpperCase(Locale.ENGLISH);
    int target = targetSdk();
    if (target <= 27) {
      android.util.Log.w("Providers", "Returning BC provider implementation for " + key + " for an app targeting API " + target
          + ". This algorithm is deprecated and will be removed for apps targeting API 28.");
      return;
    }
    throw new NoSuchAlgorithmException("The BC provider no longer provides an implementation for " + key
        + ".  Please see https://android-developers.googleblog.com/2018/03/cryptography-changes-in-android-p.html for more details.");
  }

  /** the algorithms Android P took from BC: the ones Conscrypt also has */
  private static boolean conscryptHas(String type, String algorithm) {
    if (sConscrypt == null) sConscrypt = openssl();
    if (sConscrypt.getService(type, algorithm) != null) return true;
    if (!type.equals("Cipher")) return false;
    String prefix = algorithm.toUpperCase(Locale.ENGLISH) + "/";
    for (Provider.Service s : sConscrypt.getServices()) {
      if (s.getType().equals("Cipher") && s.getAlgorithm().toUpperCase(Locale.ENGLISH).startsWith(prefix)) return true;
    }
    return false;
  }
  private static Provider sConscrypt;

  private static int targetSdk() {
    try {
      return android.content.pm.ApplicationInfo.app().targetSdkVersion;
    } catch (Throwable t) {
      return android.os.Build.VERSION_CODES.VANILLA_ICE_CREAM;
    }
  }

  // ------------------------------------------------------------------ the providers

  /** a provider whose services make their implementations directly */
  static final class Builtin extends Provider {
    private static final long serialVersionUID = 1L;
    /** the SupportedKeyClasses and SupportedKeyFormats of a type's and algorithm's services (or null) */
    java.util.function.BiFunction<String, String, String[]> keyConstraints;
    Builtin(String name, double version, String info) { super(name, version, info); }
    void add(String type, String algorithm, Supplier<Object> make, String... aliases) {
      Map<String, String> attrs = new HashMap<>();
      String[] c = keyConstraints == null ? null : keyConstraints.apply(type, algorithm);
      if (c != null && c[0] != null) attrs.put("SupportedKeyClasses", c[0]);
      if (c != null && c[1] != null) attrs.put("SupportedKeyFormats", c[1]);
      putService(new Svc(this, type, algorithm, aliases, attrs, param -> make.get()));
    }
    /** a service whose implementation takes the newInstance parameter (CertStore) */
    void addWithParameter(String type, String algorithm, Maker make, String... aliases) {
      putService(new Svc(this, type, algorithm, aliases, new HashMap<>(), make));
    }
  }

  interface Maker { Object make(Object param) throws Exception; }

  static final class Svc extends Provider.Service {
    private final Maker make;
    Svc(Provider p, String type, String algorithm, String[] aliases, Map<String, String> attrs, Maker make) {
      super(p, type, algorithm, "a2w.crypto.jca." + type + "." + algorithm, Arrays.asList(aliases), attrs);
      this.make = make;
    }
    @Override public Object newInstance(Object param) throws NoSuchAlgorithmException {
      try {
        return make.make(param);
      } catch (RuntimeException e) {
        throw e;
      } catch (Exception e) {
        throw new NoSuchAlgorithmException("Error constructing implementation (algorithm: " + getAlgorithm() + ", provider: "
            + getProvider().getName() + ", class: " + getClassName() + ")", e);
      }
    }
  }

  private static final String CONSCRYPT = "com.android.org.conscrypt.";

  /** the keys Conscrypt's implementations take (its OpenSSLProvider's key constraints): not Android Keystore keys */
  static String[] conscryptKeys(String type, String algorithm) {
    switch (type) {
      case "Cipher":
        if (algorithm.toUpperCase(Locale.ENGLISH).startsWith("RSA")) {
          return new String[] {CONSCRYPT + "OpenSSLRSAPrivateKey|java.security.interfaces.RSAPrivateKey|" + CONSCRYPT
              + "OpenSSLRSAPublicKey|java.security.interfaces.RSAPublicKey", null};
        }
        return new String[] {null, "RAW"};
      case "Mac":
        return new String[] {null, "RAW"};
      case "Signature":
        if (algorithm.toUpperCase(Locale.ENGLISH).contains("RSA") || algorithm.toUpperCase(Locale.ENGLISH).contains("ECDSA")) {
          return new String[] {CONSCRYPT + "OpenSSLKeyHolder|java.security.interfaces.RSAPrivateKey|java.security.interfaces.ECPrivateKey|"
              + "java.security.interfaces.RSAPublicKey", "PKCS#8|X.509"};
        }
        return null;
      case "KeyAgreement":
        if (algorithm.equals("ECDH")) return new String[] {CONSCRYPT + "OpenSSLKeyHolder|java.security.interfaces.ECPrivateKey", "PKCS#8"};
        return null;
      default:
        return null;
    }
  }

  /** Conscrypt's JSSE provider: the system CA store */
  private static Provider jsse() {
    Builtin p = new Builtin("HarmonyJSSE", 1.0, "Harmony JSSE Provider");
    p.add("KeyStore", "AndroidCAStore", () -> new KeyStores.CaStore());
    return p;
  }

  /** OpenJDK's PKIX path builder and validator, as Android installs them */
  private static Provider certPath() {
    Builtin p = new Builtin("CertPathProvider", 1.0, "Provider of CertPathBuilder and CertPathVerifier");
    p.add("CertPathBuilder", "PKIX", () -> new Pkix.Builder());
    p.add("CertPathValidator", "PKIX", () -> new Pkix.Validator());
    return p;
  }

  private static Provider openssl() {
    Builtin p = new Builtin("AndroidOpenSSL", 1.0, "Android's OpenSSL-backed security provider");
    p.keyConstraints = Providers::conscryptKeys;
    for (String d : new String[] {"MD5", "SHA-1", "SHA-224", "SHA-256", "SHA-384", "SHA-512"}) {
      final String name = d;
      p.add("MessageDigest", d, () -> a2w.jdk.MessageDigest.newDigest(name), aliases(d));
    }
    p.add("SecureRandom", "SHA1PRNG", () -> new RandomSpi());
    // ciphers (Conscrypt's names)
    for (String a : new String[] {"AES", "AES_128", "AES_256"}) {
      final String alg = a;
      p.add("Cipher", a + "/ECB/NoPadding", () -> new CipherImpl(alg, "ECB", "NoPadding"));
      p.add("Cipher", a + "/ECB/PKCS5Padding", () -> new CipherImpl(alg, "ECB", "PKCS5Padding"), a + "/ECB/PKCS7Padding");
      p.add("Cipher", a + "/CBC/NoPadding", () -> new CipherImpl(alg, "CBC", "NoPadding"));
      p.add("Cipher", a + "/CBC/PKCS5Padding", () -> new CipherImpl(alg, "CBC", "PKCS5Padding"), a + "/CBC/PKCS7Padding");
      p.add("Cipher", a + "/CTR/NoPadding", () -> new CipherImpl(alg, "CTR", "NoPadding"));
      p.add("Cipher", a + "/GCM/NoPadding", () -> new CipherImpl(alg, "GCM", "NoPadding"));
    }
    p.add("Cipher", "AES", () -> new CipherImpl("AES", null, null));
    p.add("Cipher", "DESEDE/CBC/NoPadding", () -> new CipherImpl("DESEDE", "CBC", "NoPadding"));
    p.add("Cipher", "DESEDE/CBC/PKCS5Padding", () -> new CipherImpl("DESEDE", "CBC", "PKCS5Padding"), "DESEDE/CBC/PKCS7Padding");
    p.add("Cipher", "ARC4", () -> new CipherImpl("ARC4", null, null), "RC4");
    p.add("Cipher", "ChaCha20", () -> new CipherImpl("CHACHA20", "NONE", "NoPadding"));
    p.add("Cipher", "ChaCha20/Poly1305/NoPadding", () -> new CipherImpl("CHACHA20", "POLY1305", "NoPadding"), "ChaCha20-Poly1305");
    p.add("Cipher", "RSA/ECB/NoPadding", () -> new CipherImpl("RSA", "ECB", "NoPadding"), "RSA/None/NoPadding");
    p.add("Cipher", "RSA/ECB/PKCS1Padding", () -> new CipherImpl("RSA", "ECB", "PKCS1Padding"), "RSA/None/PKCS1Padding");
    p.add("Cipher", "RSA/ECB/OAEPPadding", () -> new CipherImpl("RSA", "ECB", "OAEPPadding"), "RSA/None/OAEPPadding");
    for (String d : new String[] {"SHA-1", "SHA-224", "SHA-256", "SHA-384", "SHA-512"}) {
      final String pad = "OAEPWith" + d + "AndMGF1Padding";
      p.add("Cipher", "RSA/ECB/" + pad, () -> new CipherImpl("RSA", "ECB", pad), "RSA/None/" + pad,
          "RSA/ECB/OAEPWith" + d.replace("-", "") + "AndMGF1Padding");
    }
    p.add("Cipher", "RSA", () -> new CipherImpl("RSA", null, null));
    // MACs
    for (String d : new String[] {"MD5", "SHA1", "SHA224", "SHA256", "SHA384", "SHA512"}) {
      final String digest = Impls.digestName(d);
      p.add("Mac", "Hmac" + d, () -> new Impls.Mac(digest), "HMAC-" + d, "HMAC/" + d);
      p.add("KeyGenerator", "Hmac" + d, () -> new Impls.KeyGen("Hmac" + d, macKeyBits(d)));
    }
    p.add("Mac", "AESCMAC", () -> new Impls.Mac("AESCMAC"));
    p.add("KeyGenerator", "AES", () -> new Impls.KeyGen("AES", 128));
    p.add("KeyGenerator", "DESEDE", () -> new Impls.KeyGen("DESede", 168), "TripleDES", "3DES");
    p.add("KeyGenerator", "ChaCha20", () -> new Impls.KeyGen("ChaCha20", 256));
    p.add("KeyGenerator", "ARC4", () -> new Impls.KeyGen("ARC4", 128), "RC4");
    // secret key factories
    for (String d : new String[] {"SHA1", "SHA224", "SHA256", "SHA384", "SHA512"}) {
      final String digest = Impls.digestName(d), name = "PBKDF2WithHmac" + d;
      p.add("SecretKeyFactory", name, () -> new Impls.SecretFactory(name, digest, false));
    }
    p.add("SecretKeyFactory", "PBKDF2WithHmacSHA1And8bit", () -> new Impls.SecretFactory("PBKDF2WithHmacSHA1And8bit", "SHA-1", true));
    p.add("SecretKeyFactory", "DESEDE", () -> new Impls.SecretFactory("DESede", null, false), "TripleDES");
    // public keys
    p.add("KeyPairGenerator", "RSA", () -> new Impls.KeyPairGen(true), "1.2.840.113549.1.1.1");
    p.add("KeyPairGenerator", "EC", () -> new Impls.KeyPairGen(false), "1.2.840.10045.2.1");
    p.add("KeyFactory", "RSA", () -> new Impls.KeyFact(true), "1.2.840.113549.1.1.1");
    p.add("KeyFactory", "EC", () -> new Impls.KeyFact(false), "1.2.840.10045.2.1");
    p.add("KeyAgreement", "ECDH", () -> new Impls.Ecdh());
    p.add("KeyAgreement", "XDH", () -> new Impls.Xdh(), "X25519", "1.3.101.110", "OID.1.3.101.110");
    p.add("KeyPairGenerator", "XDH", () -> new Impls.XdhKeyPairGen(), "X25519", "1.3.101.110", "OID.1.3.101.110");
    p.add("KeyFactory", "XDH", () -> new Impls.XdhKeyFact(), "X25519", "1.3.101.110", "OID.1.3.101.110");
    // TLS: contexts, and the PKIX trust and key managers
    for (String proto : new String[] {"TLS", "SSL", "TLSv1", "TLSv1.1", "TLSv1.2", "TLSv1.3"}) {
      final String pr = proto;
      p.add("SSLContext", proto, () -> new SslContextImpl(pr));
    }
    p.add("SSLContext", "Default", () -> new SslContextImpl.Default());
    p.add("TrustManagerFactory", "PKIX", () -> new com.android.org.conscrypt.TrustManagerFactoryImpl(), "X509");
    p.add("KeyManagerFactory", "PKIX", () -> new com.android.org.conscrypt.KeyManagerFactoryImpl(), "X509");
    for (String aead : new String[] {"AES_128_GCM", "AES_256_GCM", "CHACHA20POLY1305"}) {
      final String a = aead;
      p.add("ConscryptHpke", "DHKEM_X25519_HKDF_SHA256/HKDF_SHA256/" + aead, () -> new HpkeImpl(a));
    }
    for (String d : new String[] {"MD5", "SHA1", "SHA224", "SHA256", "SHA384", "SHA512"}) {
      final String digest = Impls.digestName(d);
      p.add("Signature", d + "withRSA", () -> new Impls.Sig(digest, true, false), d + "WithRSAEncryption", d + "/RSA");
      if (!d.equals("MD5")) {
        p.add("Signature", d + "withRSA/PSS", () -> new Impls.Sig(digest, true, true), d + "withRSAandMGF1");
        p.add("Signature", d + "withECDSA", () -> new Impls.Sig(digest, false, false), d.equals("SHA1") ? "ECDSA" : d + "/ECDSA");
      }
    }
    p.add("Signature", "NONEwithRSA", () -> new Impls.Sig(null, true, false));
    p.add("Signature", "NONEwithECDSA", () -> new Impls.Sig(null, false, false));
    p.add("AlgorithmParameters", "AES", () -> new Impls.Params("IV"));
    p.add("AlgorithmParameters", "DESEDE", () -> new Impls.Params("IV"), "TripleDES");
    p.add("AlgorithmParameters", "ChaCha20", () -> new Impls.Params("IV"));
    p.add("AlgorithmParameters", "GCM", () -> new Impls.Params("GCM"));
    p.add("AlgorithmParameters", "OAEP", () -> new Impls.Params("OAEP"));
    p.add("AlgorithmParameters", "PSS", () -> new Impls.Params("PSS"));
    p.add("AlgorithmParameters", "EC", () -> new Impls.Params("EC"));
    p.add("CertificateFactory", "X509", () -> new X509.Factory(), "X.509");
    return p;
  }

  private static int macKeyBits(String d) {
    switch (d) {
      case "MD5": return 128;
      case "SHA1": return 160;
      default: return Integer.parseInt(d.substring(3));
    }
  }

  private static String[] aliases(String d) {
    switch (d) {
      case "MD5": return new String[] {"1.2.840.113549.2.5"};
      case "SHA-1": return new String[] {"SHA1", "SHA", "1.3.14.3.2.26"};
      case "SHA-224": return new String[] {"SHA224", "2.16.840.1.101.3.4.2.4"};
      case "SHA-256": return new String[] {"SHA256", "2.16.840.1.101.3.4.2.1"};
      case "SHA-384": return new String[] {"SHA384", "2.16.840.1.101.3.4.2.2"};
      default: return new String[] {"SHA512", "2.16.840.1.101.3.4.2.3"};
    }
  }

  /** Bouncy Castle's: AES, DES and DESede in every mode and padding, and the rest the AndroidOpenSSL list lacks */
  private static Provider bc() {
    Builtin p = new Builtin("BC", 1.68, "BouncyCastle Security Provider v1.68");
    for (String d : new String[] {"MD5", "SHA-1", "SHA-224", "SHA-256", "SHA-384", "SHA-512"}) {
      final String name = d;
      p.add("MessageDigest", d, () -> a2w.jdk.MessageDigest.newDigest(name), aliases(d));
    }
    p.add("Cipher", "AES", () -> new CipherImpl("AES", null, null), "Rijndael");
    p.add("Cipher", "DES", () -> new CipherImpl("DES", null, null));
    p.add("Cipher", "DESEDE", () -> new CipherImpl("DESEDE", null, null), "TripleDES", "3DES");
    p.add("Cipher", "ARC4", () -> new CipherImpl("ARC4", null, null), "RC4", "ARCFOUR");
    p.add("Cipher", "RSA", () -> new CipherImpl("RSA", null, null));
    p.add("Cipher", "ChaCha20", () -> new CipherImpl("CHACHA20", "NONE", "NoPadding"));
    for (String d : new String[] {"MD5", "SHA1", "SHA224", "SHA256", "SHA384", "SHA512"}) {
      final String digest = Impls.digestName(d);
      p.add("Mac", "Hmac" + d, () -> new Impls.Mac(digest));
      p.add("KeyGenerator", "Hmac" + d, () -> new Impls.KeyGen("Hmac" + d, macKeyBits(d)));
      p.add("Signature", d + "withRSA", () -> new Impls.Sig(digest, true, false));
      if (!d.equals("MD5")) p.add("Signature", d + "withECDSA", () -> new Impls.Sig(digest, false, false));
    }
    p.add("KeyGenerator", "AES", () -> new Impls.KeyGen("AES", 192));
    p.add("KeyGenerator", "DES", () -> new Impls.KeyGen("DES", 64));
    p.add("KeyGenerator", "DESEDE", () -> new Impls.KeyGen("DESede", 192), "TripleDES");
    p.add("SecretKeyFactory", "DES", () -> new Impls.SecretFactory("DES", null, false));
    p.add("SecretKeyFactory", "DESEDE", () -> new Impls.SecretFactory("DESede", null, false), "TripleDES");
    p.add("SecretKeyFactory", "PBKDF2WithHmacSHA1", () -> new Impls.SecretFactory("PBKDF2WithHmacSHA1", "SHA-1", false));
    p.add("SecretKeyFactory", "PBKDF2WithHmacSHA256", () -> new Impls.SecretFactory("PBKDF2WithHmacSHA256", "SHA-256", false));
    p.add("KeyPairGenerator", "RSA", () -> new Impls.KeyPairGen(true));
    p.add("KeyPairGenerator", "EC", () -> new Impls.KeyPairGen(false), "ECDSA", "ECDH");
    p.add("KeyFactory", "RSA", () -> new Impls.KeyFact(true));
    p.add("KeyFactory", "EC", () -> new Impls.KeyFact(false), "ECDSA", "ECDH");
    p.add("KeyAgreement", "ECDH", () -> new Impls.Ecdh());
    p.add("AlgorithmParameters", "AES", () -> new Impls.Params("IV"));
    p.add("AlgorithmParameters", "DES", () -> new Impls.Params("IV"));
    p.add("AlgorithmParameters", "DESEDE", () -> new Impls.Params("IV"));
    p.add("AlgorithmParameters", "GCM", () -> new Impls.Params("GCM"));
    p.add("AlgorithmParameters", "EC", () -> new Impls.Params("EC"));
    for (PbeImpl.Scheme sc : PbeImpl.all()) {
      final PbeImpl.Scheme scheme = sc;
      p.add("Cipher", sc.name, () -> new PbeImpl.PbeCipher(scheme), sc.aliases);
      p.add("SecretKeyFactory", sc.name, () -> new PbeImpl.KeyFactory(scheme), sc.aliases);
      if (sc.kdf == PbeImpl.PBKDF2) p.add("AlgorithmParameters", sc.name, () -> new Impls.Params(scheme), sc.aliases);
    }
    java.util.List<String> pbe = new java.util.ArrayList<>();
    for (PbeImpl.Scheme sc : PbeImpl.all()) {
      if (sc.kdf == PbeImpl.PBKDF2) continue;
      pbe.add(sc.name);
      pbe.addAll(Arrays.asList(sc.aliases));
    }
    p.add("AlgorithmParameters", "PKCS12PBE", () -> new Impls.Params("PBE"), pbe.toArray(new String[0]));
    p.add("AlgorithmParameters", "PBES2", () -> new Impls.Params("PBES2"), "1.2.840.113549.1.5.13");
    p.add("Cipher", "RC2", () -> new CipherImpl("RC2", null, null), "1.2.840.113549.3.2");
    p.add("KeyGenerator", "RC2", () -> new Impls.KeyGen("RC2", 128));
    p.add("CertificateFactory", "X.509", () -> new X509.Factory(), "X509");
    p.add("KeyStore", "BKS", () -> new KeyStores.Bks(2));
    p.add("KeyStore", "BKS-V1", () -> new KeyStores.Bks(1));
    p.add("KeyStore", "PKCS12", () -> new KeyStores.Pkcs12(), "BCPKCS12", "PKCS12-DEF");
    p.addWithParameter("CertStore", "Collection", param -> new Pkix.CollectionStore(
        param instanceof a2w.jdk.security.cert.CertStoreParameters ? (a2w.jdk.security.cert.CertStoreParameters) param : null));
    p.add("CertPathValidator", "PKIX", () -> new Pkix.Validator(), "RFC3280", "RFC3281");
    p.add("CertPathBuilder", "PKIX", () -> new Pkix.Builder(), "RFC3280", "RFC3281");
    p.add("AlgorithmParameterGenerator", "AES", () -> new Impls.IvParamGen("AES", 16));
    p.add("AlgorithmParameterGenerator", "DES", () -> new Impls.IvParamGen("DES", 8));
    p.add("AlgorithmParameterGenerator", "DESEDE", () -> new Impls.IvParamGen("DESEDE", 8), "TripleDES");
    return p;
  }
}

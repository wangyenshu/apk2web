package a2w.jdk.security;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.crypto.SecretKey;
import a2w.jdk.javax.security.auth.DestroyFailedException;
import a2w.jdk.javax.security.auth.callback.CallbackHandler;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateException;
import a2w.jdk.security.cert.X509Certificate;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;

/** java.security.KeyStore: the engine over a provider's KeyStoreSpi (BC's BKS and PKCS12, AndroidKeyStore, an app's). */
public class KeyStore {
  private final String type;
  private final Provider provider;
  private final KeyStoreSpi keyStoreSpi;
  private boolean initialized;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyStore(a2w.Hidden hidden) { this(null, null, null); }
  protected KeyStore(KeyStoreSpi keyStoreSpi, Provider provider, String type) {
    this.keyStoreSpi = keyStoreSpi;
    this.provider = provider;
    this.type = type;
  }

  private static KeyStore of(a2w.crypto.jca.Providers.Found f, String type) throws KeyStoreException {
    if (!(f.spi instanceof KeyStoreSpi)) throw new KeyStoreException(type + " not found");
    return new KeyStore((KeyStoreSpi) f.spi, f.provider, type);
  }
  public static KeyStore getInstance(String type) throws KeyStoreException {
    try {
      return of(a2w.crypto.jca.Providers.find("KeyStore", type), type);
    } catch (NoSuchAlgorithmException e) {
      throw new KeyStoreException(type + " not found", e);
    }
  }
  public static KeyStore getInstance(String type, String provider) throws KeyStoreException, NoSuchProviderException {
    try {
      return of(a2w.crypto.jca.Providers.find("KeyStore", type, provider), type);
    } catch (NoSuchAlgorithmException e) {
      throw new KeyStoreException(type + " not found", e);
    }
  }
  public static KeyStore getInstance(String type, Provider provider) throws KeyStoreException {
    try {
      return of(a2w.crypto.jca.Providers.find("KeyStore", type, provider), type);
    } catch (NoSuchAlgorithmException e) {
      throw new KeyStoreException(type + " not found", e);
    }
  }

  public static final KeyStore getInstance(File file, char[] password) throws KeyStoreException, IOException, NoSuchAlgorithmException, CertificateException {
    return getInstance(file, password, null, true);
  }
  public static final KeyStore getInstance(File file, LoadStoreParameter param) throws KeyStoreException, IOException, NoSuchAlgorithmException,
      CertificateException {
    return getInstance(file, null, param, false);
  }

  /** the first type whose Spi recognizes the file (engineProbe), loaded from it */
  private static KeyStore getInstance(File file, char[] password, LoadStoreParameter param, boolean hasPassword)
      throws KeyStoreException, IOException, NoSuchAlgorithmException, CertificateException {
    if (file == null) throw new NullPointerException();
    if (!file.isFile()) throw new IllegalArgumentException("File does not exist or it refers to a directory: " + file);
    try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
      in.mark(Integer.MAX_VALUE);
      KeyStore found = null;
      for (Provider p : Security.getProviders()) {
        for (Provider.Service s : p.getServices()) {
          if (!s.getType().equals("KeyStore")) continue;
          try {
            Object o = s.newInstance(null);
            if (o instanceof KeyStoreSpi && ((KeyStoreSpi) o).engineProbe(in)) found = new KeyStore((KeyStoreSpi) o, p, s.getAlgorithm());
          } catch (NoSuchAlgorithmException | UnsupportedOperationException e) {
            // the next type
          } finally {
            in.reset();
          }
          if (found != null) break;
        }
        if (found != null) break;
      }
      if (found == null) throw new KeyStoreException("Unrecognized keystore format. Please load it with a specified type");
      if (hasPassword) found.keyStoreSpi.engineLoad(in, password);
      else found.keyStoreSpi.engineLoad(in, param);
      found.initialized = true;
      return found;
    }
  }

  public static final String getDefaultType() {
    String t = Security.getProperty("keystore.type");
    return t == null ? "BKS" : t;
  }

  public final Provider getProvider() { return provider; }
  public final String getType() { return type; }

  private void checkInit() throws KeyStoreException { if (!initialized) throw new KeyStoreException("Uninitialized keystore"); }
  /** whether load has been called (runtime use) */
  boolean isLoaded() { return initialized; }

  public final Key getKey(String alias, char[] password) throws KeyStoreException, NoSuchAlgorithmException, UnrecoverableKeyException {
    checkInit();
    return keyStoreSpi.engineGetKey(alias, password);
  }
  public final Certificate[] getCertificateChain(String alias) throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineGetCertificateChain(alias);
  }
  public final Certificate getCertificate(String alias) throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineGetCertificate(alias);
  }
  public final Date getCreationDate(String alias) throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineGetCreationDate(alias);
  }
  public final void setKeyEntry(String alias, Key key, char[] password, Certificate[] chain) throws KeyStoreException {
    checkInit();
    if (key instanceof PrivateKey && (chain == null || chain.length == 0)) {
      throw new IllegalArgumentException("Private key must be accompanied by certificate chain");
    }
    keyStoreSpi.engineSetKeyEntry(alias, key, password, chain);
  }
  public final void setKeyEntry(String alias, byte[] key, Certificate[] chain) throws KeyStoreException {
    checkInit();
    keyStoreSpi.engineSetKeyEntry(alias, key, chain);
  }
  public final void setCertificateEntry(String alias, Certificate cert) throws KeyStoreException {
    checkInit();
    keyStoreSpi.engineSetCertificateEntry(alias, cert);
  }
  public final void deleteEntry(String alias) throws KeyStoreException {
    checkInit();
    keyStoreSpi.engineDeleteEntry(alias);
  }
  public final Enumeration<String> aliases() throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineAliases();
  }
  public final boolean containsAlias(String alias) throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineContainsAlias(alias);
  }
  public final int size() throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineSize();
  }
  public final boolean isKeyEntry(String alias) throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineIsKeyEntry(alias);
  }
  public final boolean isCertificateEntry(String alias) throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineIsCertificateEntry(alias);
  }
  public final String getCertificateAlias(Certificate cert) throws KeyStoreException {
    checkInit();
    return keyStoreSpi.engineGetCertificateAlias(cert);
  }
  public final void store(OutputStream stream, char[] password) throws KeyStoreException, IOException, NoSuchAlgorithmException, CertificateException {
    checkInit();
    keyStoreSpi.engineStore(stream, password);
  }
  public final void store(LoadStoreParameter param) throws KeyStoreException, IOException, NoSuchAlgorithmException, CertificateException {
    checkInit();
    keyStoreSpi.engineStore(param);
  }
  public final void load(InputStream stream, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException {
    keyStoreSpi.engineLoad(stream, password);
    initialized = true;
  }
  public final void load(LoadStoreParameter param) throws IOException, NoSuchAlgorithmException, CertificateException {
    keyStoreSpi.engineLoad(param);
    initialized = true;
  }
  public final Entry getEntry(String alias, ProtectionParameter protParam) throws NoSuchAlgorithmException, UnrecoverableEntryException, KeyStoreException {
    if (alias == null) throw new NullPointerException("invalid null input");
    checkInit();
    return keyStoreSpi.engineGetEntry(alias, protParam);
  }
  public final void setEntry(String alias, Entry entry, ProtectionParameter protParam) throws KeyStoreException {
    if (alias == null || entry == null) throw new NullPointerException("invalid null input");
    checkInit();
    keyStoreSpi.engineSetEntry(alias, entry, protParam);
  }
  public final boolean entryInstanceOf(String alias, Class<? extends Entry> entryClass) throws KeyStoreException {
    if (alias == null || entryClass == null) throw new NullPointerException("invalid null input");
    checkInit();
    return keyStoreSpi.engineEntryInstanceOf(alias, entryClass);
  }

  // ------------------------------------------------------------------ parameters and entries

  public static interface LoadStoreParameter {
    ProtectionParameter getProtectionParameter();
  }

  public static interface ProtectionParameter { }

  public static class PasswordProtection implements ProtectionParameter, a2w.jdk.javax.security.auth.Destroyable {
    private final char[] password;
    private final String protectionAlgorithm;
    private final AlgorithmParameterSpec protectionParameters;
    private volatile boolean destroyed;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public PasswordProtection(a2w.Hidden hidden) { this((char[]) null); }
    public PasswordProtection(char[] password) {
      this.password = password == null ? null : password.clone();
      this.protectionAlgorithm = null;
      this.protectionParameters = null;
    }
    public PasswordProtection(char[] password, String protectionAlgorithm, AlgorithmParameterSpec protectionParameters) {
      if (protectionAlgorithm == null) throw new NullPointerException("invalid null input");
      this.password = password == null ? null : password.clone();
      this.protectionAlgorithm = protectionAlgorithm;
      this.protectionParameters = protectionParameters;
    }
    public String getProtectionAlgorithm() { return protectionAlgorithm; }
    public AlgorithmParameterSpec getProtectionParameters() { return protectionParameters; }
    public synchronized char[] getPassword() {
      if (destroyed) throw new IllegalStateException("password has been cleared");
      return password;
    }
    public synchronized void destroy() throws DestroyFailedException {
      destroyed = true;
      if (password != null) Arrays.fill(password, ' ');
    }
    public synchronized boolean isDestroyed() { return destroyed; }
  }

  public static class CallbackHandlerProtection implements ProtectionParameter {
    private final CallbackHandler handler;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public CallbackHandlerProtection(a2w.Hidden hidden) { handler = null; }
    public CallbackHandlerProtection(CallbackHandler handler) {
      if (handler == null) throw new NullPointerException("handler must not be null");
      this.handler = handler;
    }
    public CallbackHandler getCallbackHandler() { return handler; }
  }

  public static interface Entry {
    default Set<Attribute> getAttributes() { return Collections.<Attribute>emptySet(); }

    public interface Attribute {
      String getName();
      String getValue();
    }
  }

  public static final class PrivateKeyEntry implements Entry {
    private final PrivateKey privKey;
    private final Certificate[] chain;
    private final Set<Attribute> attributes;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public PrivateKeyEntry(a2w.Hidden hidden) { privKey = null; chain = null; attributes = null; }
    public PrivateKeyEntry(PrivateKey privateKey, Certificate[] chain) { this(privateKey, chain, Collections.<Attribute>emptySet()); }
    public PrivateKeyEntry(PrivateKey privateKey, Certificate[] chain, Set<Attribute> attributes) {
      if (privateKey == null || chain == null || attributes == null) throw new NullPointerException("invalid null input");
      if (chain.length == 0) throw new IllegalArgumentException("invalid zero-length input chain");
      Certificate[] clonedChain = chain.clone();
      String certType = clonedChain[0].getType();
      for (int i = 1; i < clonedChain.length; i++) {
        if (!certType.equals(clonedChain[i].getType())) throw new IllegalArgumentException("chain does not contain certificates of the same type");
      }
      if (!privateKey.getAlgorithm().equals(clonedChain[0].getPublicKey().getAlgorithm())) {
        throw new IllegalArgumentException("private key algorithm does not match algorithm of public key in end entity certificate (at index 0)");
      }
      this.privKey = privateKey;
      if (clonedChain[0] instanceof X509Certificate && !(clonedChain instanceof X509Certificate[])) {
        this.chain = new X509Certificate[clonedChain.length];
        System.arraycopy(clonedChain, 0, this.chain, 0, clonedChain.length);
      } else {
        this.chain = clonedChain;
      }
      this.attributes = Collections.unmodifiableSet(new HashSet<>(attributes));
    }
    public PrivateKey getPrivateKey() { return privKey; }
    public Certificate[] getCertificateChain() { return chain.clone(); }
    public Certificate getCertificate() { return chain[0]; }
    public Set<Attribute> getAttributes() { return attributes; }
    public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("Private key entry and certificate chain with ").append(chain.length).append(" elements:\r\n");
      for (Certificate cert : chain) sb.append(cert).append("\r\n");
      return sb.toString();
    }
  }

  public static final class SecretKeyEntry implements Entry {
    private final SecretKey sKey;
    private final Set<Attribute> attributes;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SecretKeyEntry(a2w.Hidden hidden) { sKey = null; attributes = null; }
    public SecretKeyEntry(SecretKey secretKey) {
      if (secretKey == null) throw new NullPointerException("invalid null input");
      this.sKey = secretKey;
      this.attributes = Collections.emptySet();
    }
    public SecretKeyEntry(SecretKey secretKey, Set<Attribute> attributes) {
      if (secretKey == null || attributes == null) throw new NullPointerException("invalid null input");
      this.sKey = secretKey;
      this.attributes = Collections.unmodifiableSet(new HashSet<>(attributes));
    }
    public SecretKey getSecretKey() { return sKey; }
    public Set<Attribute> getAttributes() { return attributes; }
    public String toString() { return "Secret key entry with algorithm " + sKey.getAlgorithm(); }
  }

  public static final class TrustedCertificateEntry implements Entry {
    private final Certificate cert;
    private final Set<Attribute> attributes;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public TrustedCertificateEntry(a2w.Hidden hidden) { cert = null; attributes = null; }
    public TrustedCertificateEntry(Certificate trustedCert) {
      if (trustedCert == null) throw new NullPointerException("invalid null input");
      this.cert = trustedCert;
      this.attributes = Collections.emptySet();
    }
    public TrustedCertificateEntry(Certificate trustedCert, Set<Attribute> attributes) {
      if (trustedCert == null || attributes == null) throw new NullPointerException("invalid null input");
      this.cert = trustedCert;
      this.attributes = Collections.unmodifiableSet(new HashSet<>(attributes));
    }
    public Certificate getTrustedCertificate() { return cert; }
    public Set<Attribute> getAttributes() { return attributes; }
    public String toString() { return "Trusted certificate entry:\r\n" + cert.toString(); }
  }

  // ------------------------------------------------------------------ builders

  public static abstract class Builder {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    protected Builder() { }
    public abstract KeyStore getKeyStore() throws KeyStoreException;
    public abstract ProtectionParameter getProtectionParameter(String alias) throws KeyStoreException;

    public static Builder newInstance(final KeyStore keyStore, final ProtectionParameter protectionParameter) {
      if (keyStore == null || protectionParameter == null) throw new NullPointerException();
      if (!keyStore.initialized) throw new IllegalArgumentException("KeyStore not initialized");
      return new Builder() {
        private volatile boolean getCalled;
        public KeyStore getKeyStore() {
          getCalled = true;
          return keyStore;
        }
        public ProtectionParameter getProtectionParameter(String alias) {
          if (alias == null) throw new NullPointerException();
          if (!getCalled) throw new IllegalStateException("getKeyStore() must be called first");
          return protectionParameter;
        }
      };
    }

    public static Builder newInstance(String type, Provider provider, File file, ProtectionParameter protection) {
      if (type == null || file == null || protection == null) throw new NullPointerException();
      if (!(protection instanceof PasswordProtection) && !(protection instanceof CallbackHandlerProtection)) {
        throw new IllegalArgumentException("Protection must be PasswordProtection or CallbackHandlerProtection");
      }
      if (!file.isFile()) throw new IllegalArgumentException("File does not exist or it does not refer to a normal file: " + file);
      return new FileBuilder(type, provider, file, protection);
    }

    public static Builder newInstance(File file, ProtectionParameter protection) { return newInstance("", null, file, protection); }

    public static Builder newInstance(final String type, final Provider provider, final ProtectionParameter protection) {
      if (type == null || protection == null) throw new NullPointerException();
      return new Builder() {
        private volatile boolean getCalled;
        private KeyStoreException oldException;
        public synchronized KeyStore getKeyStore() throws KeyStoreException {
          if (oldException != null) throw new KeyStoreException("Previous KeyStore instantiation failed", oldException);
          try {
            KeyStore ks = provider == null ? KeyStore.getInstance(type) : KeyStore.getInstance(type, provider);
            ks.load(new SimpleLoadStoreParameter(protection));
            getCalled = true;
            return ks;
          } catch (KeyStoreException e) {
            oldException = e;
            throw e;
          } catch (IOException | NoSuchAlgorithmException | CertificateException e) {
            oldException = new KeyStoreException("KeyStore instantiation failed", e);
            throw oldException;
          }
        }
        public ProtectionParameter getProtectionParameter(String alias) {
          if (alias == null) throw new NullPointerException();
          if (!getCalled) throw new IllegalStateException("getKeyStore() must be called first");
          return protection;
        }
      };
    }

    private static final class FileBuilder extends Builder {
      private final String type;
      private final Provider provider;
      private final File file;
      private final ProtectionParameter protection;
      private ProtectionParameter keyProtection;
      private KeyStore keyStore;
      private Throwable oldException;
      FileBuilder(String type, Provider provider, File file, ProtectionParameter protection) {
        this.type = type;
        this.provider = provider;
        this.file = file;
        this.protection = protection;
      }
      public synchronized KeyStore getKeyStore() throws KeyStoreException {
        if (keyStore != null) return keyStore;
        if (oldException != null) throw new KeyStoreException("Previous KeyStore instantiation failed", oldException);
        try {
          char[] password = KeyStoreSpi.password(protection, "Password for keystore " + file.getName());
          keyProtection = protection instanceof PasswordProtection ? protection : new PasswordProtection(password);
          KeyStore ks;
          if (type.isEmpty()) {
            ks = KeyStore.getInstance(file, password);
          } else {
            ks = provider == null ? KeyStore.getInstance(type) : KeyStore.getInstance(type, provider);
            try (InputStream in = new FileInputStream(file)) {
              ks.load(in, password);
            }
          }
          keyStore = ks;
          return ks;
        } catch (KeyStoreException e) {
          oldException = e;
          throw e;
        } catch (IOException | NoSuchAlgorithmException | CertificateException e) {
          oldException = e;
          throw new KeyStoreException("KeyStore instantiation failed", e);
        }
      }
      public synchronized ProtectionParameter getProtectionParameter(String alias) {
        if (alias == null) throw new NullPointerException();
        if (keyStore == null) throw new IllegalStateException("getKeyStore() must be called first");
        return keyProtection;
      }
    }
  }

  static final class SimpleLoadStoreParameter implements LoadStoreParameter {
    private final ProtectionParameter protection;
    SimpleLoadStoreParameter(ProtectionParameter protection) { this.protection = protection; }
    public ProtectionParameter getProtectionParameter() { return protection; }
  }
}

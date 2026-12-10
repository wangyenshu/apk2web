package a2w.jdk.security;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.crypto.SecretKey;
import a2w.jdk.javax.security.auth.callback.Callback;
import a2w.jdk.javax.security.auth.callback.PasswordCallback;
import a2w.jdk.javax.security.auth.callback.UnsupportedCallbackException;
import a2w.jdk.sec.Key;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Date;
import java.util.Enumeration;

/** java.security.KeyStoreSpi, with the JDK's entry, load-parameter and probe defaults over the abstract methods. */
public abstract class KeyStoreSpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyStoreSpi(a2w.Hidden hidden) { }
  public KeyStoreSpi() { }

  public abstract Key engineGetKey(String alias, char[] password) throws NoSuchAlgorithmException, UnrecoverableKeyException;
  public abstract Certificate[] engineGetCertificateChain(String alias);
  public abstract Certificate engineGetCertificate(String alias);
  public abstract Date engineGetCreationDate(String alias);
  public abstract void engineSetKeyEntry(String alias, Key key, char[] password, Certificate[] chain) throws KeyStoreException;
  public abstract void engineSetKeyEntry(String alias, byte[] key, Certificate[] chain) throws KeyStoreException;
  public abstract void engineSetCertificateEntry(String alias, Certificate cert) throws KeyStoreException;
  public abstract void engineDeleteEntry(String alias) throws KeyStoreException;
  public abstract Enumeration<String> engineAliases();
  public abstract boolean engineContainsAlias(String alias);
  public abstract int engineSize();
  public abstract boolean engineIsKeyEntry(String alias);
  public abstract boolean engineIsCertificateEntry(String alias);
  public abstract String engineGetCertificateAlias(Certificate cert);
  public abstract void engineStore(OutputStream stream, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException;
  public abstract void engineLoad(InputStream stream, char[] password) throws IOException, NoSuchAlgorithmException, CertificateException;

  public void engineStore(KeyStore.LoadStoreParameter param) throws IOException, NoSuchAlgorithmException, CertificateException {
    throw new UnsupportedOperationException();
  }

  public void engineLoad(KeyStore.LoadStoreParameter param) throws IOException, NoSuchAlgorithmException, CertificateException {
    engineLoad(null, param);
  }

  /** loads from a stream with the password a LoadStoreParameter's protection gives (runtime use) */
  void engineLoad(InputStream stream, KeyStore.LoadStoreParameter param) throws IOException, NoSuchAlgorithmException, CertificateException {
    if (param == null) {
      engineLoad(stream, (char[]) null);
      return;
    }
    engineLoad(stream, password(param.getProtectionParameter(), "Password: "));
  }

  static char[] password(KeyStore.ProtectionParameter p, String prompt) throws NoSuchAlgorithmException, IOException {
    if (p instanceof KeyStore.PasswordProtection) return ((KeyStore.PasswordProtection) p).getPassword();
    if (p instanceof KeyStore.CallbackHandlerProtection) {
      PasswordCallback callback = new PasswordCallback(prompt, false);
      try {
        ((KeyStore.CallbackHandlerProtection) p).getCallbackHandler().handle(new Callback[] {callback});
      } catch (UnsupportedCallbackException e) {
        throw new NoSuchAlgorithmException("Could not obtain password", e);
      }
      char[] password = callback.getPassword();
      callback.clearPassword();
      if (password == null) throw new NoSuchAlgorithmException("No password provided");
      return password;
    }
    throw new NoSuchAlgorithmException("ProtectionParameter must be PasswordProtection or CallbackHandlerProtection");
  }

  public KeyStore.Entry engineGetEntry(String alias, KeyStore.ProtectionParameter protParam)
      throws KeyStoreException, NoSuchAlgorithmException, UnrecoverableEntryException {
    if (!engineContainsAlias(alias)) return null;
    if (protParam == null) {
      if (engineIsCertificateEntry(alias)) return new KeyStore.TrustedCertificateEntry(engineGetCertificate(alias));
      throw new UnrecoverableKeyException("requested entry requires a password");
    }
    if (protParam instanceof KeyStore.PasswordProtection) {
      if (engineIsCertificateEntry(alias)) throw new UnsupportedOperationException("trusted certificate entries are not password-protected");
      if (engineIsKeyEntry(alias)) {
        KeyStore.PasswordProtection pp = (KeyStore.PasswordProtection) protParam;
        if (pp.getProtectionAlgorithm() != null) throw new KeyStoreException("unsupported password protection algorithm");
        Key key = engineGetKey(alias, pp.getPassword());
        if (key instanceof PrivateKey) return new KeyStore.PrivateKeyEntry((PrivateKey) key, engineGetCertificateChain(alias));
        if (key instanceof SecretKey) return new KeyStore.SecretKeyEntry((SecretKey) key);
      }
    }
    throw new UnsupportedOperationException();
  }

  public void engineSetEntry(String alias, KeyStore.Entry entry, KeyStore.ProtectionParameter protParam) throws KeyStoreException {
    if (protParam != null && !(protParam instanceof KeyStore.PasswordProtection)) throw new KeyStoreException("unsupported protection parameter");
    KeyStore.PasswordProtection pp = (KeyStore.PasswordProtection) protParam;
    if (pp != null && pp.getProtectionAlgorithm() != null) throw new KeyStoreException("unsupported password protection algorithm");
    if (entry instanceof KeyStore.TrustedCertificateEntry) {
      if (pp != null && pp.getPassword() != null) throw new KeyStoreException("trusted certificate entries are not password-protected");
      engineSetCertificateEntry(alias, ((KeyStore.TrustedCertificateEntry) entry).getTrustedCertificate());
      return;
    }
    if (entry instanceof KeyStore.PrivateKeyEntry) {
      if (pp == null || pp.getPassword() == null) throw new KeyStoreException("non-null password required to create PrivateKeyEntry");
      KeyStore.PrivateKeyEntry e = (KeyStore.PrivateKeyEntry) entry;
      engineSetKeyEntry(alias, e.getPrivateKey(), pp.getPassword(), e.getCertificateChain());
      return;
    }
    if (entry instanceof KeyStore.SecretKeyEntry) {
      if (pp == null || pp.getPassword() == null) throw new KeyStoreException("non-null password required to create SecretKeyEntry");
      engineSetKeyEntry(alias, ((KeyStore.SecretKeyEntry) entry).getSecretKey(), pp.getPassword(), null);
      return;
    }
    throw new KeyStoreException("unsupported entry type: " + entry.getClass().getName());
  }

  public boolean engineEntryInstanceOf(String alias, Class<? extends KeyStore.Entry> entryClass) {
    if (entryClass == KeyStore.TrustedCertificateEntry.class) return engineIsCertificateEntry(alias);
    if (entryClass == KeyStore.PrivateKeyEntry.class) return engineIsKeyEntry(alias) && engineGetCertificate(alias) != null;
    if (entryClass == KeyStore.SecretKeyEntry.class) return engineIsKeyEntry(alias) && engineGetCertificate(alias) == null;
    return false;
  }

  public boolean engineProbe(InputStream stream) throws IOException {
    if (stream == null) throw new NullPointerException("input stream must not be null");
    return false;
  }
}

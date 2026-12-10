package android.crypto.hpke;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.Provider;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.Security;
import java.security.GeneralSecurityException;

/**
 * Access to implementations of HPKE (RFC 9180): a suite's "ConscryptHpke" service, from the highest priority provider
 * that has it (AndroidOpenSSL's a2w.crypto.jca.HpkeImpl) or a named one.
 */
public class Hpke {
  private static final String SERVICE = "ConscryptHpke";
  private final String mSuite;
  private final Provider mProvider;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Hpke(a2w.Hidden hidden) { this(null, null); }

  private Hpke(String suite, Provider provider) {
    mSuite = suite;
    mProvider = provider;
  }

  public static Hpke getInstance(String suiteName) throws NoSuchAlgorithmException {
    for (Provider p : Security.getProviders()) {
      if (p.getService(SERVICE, suiteName) != null) return new Hpke(suiteName, p);
    }
    throw new NoSuchAlgorithmException("No Provider found for HPKE suite " + suiteName);
  }

  public static Hpke getInstance(String suiteName, String providerName) throws NoSuchAlgorithmException, NoSuchProviderException {
    if (providerName == null || providerName.isEmpty()) throw new IllegalArgumentException("Invalid Provider Name");
    Provider p = Security.getProvider(providerName);
    if (p == null) throw new NoSuchProviderException("Unknown Provider " + providerName);
    return getInstance(suiteName, p);
  }

  public static Hpke getInstance(String suiteName, Provider provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    if (provider == null) throw new IllegalArgumentException("Null Provider");
    if (provider.getService(SERVICE, suiteName) == null) {
      throw new NoSuchAlgorithmException("Provider " + provider.getName() + " does not support HPKE suite " + suiteName);
    }
    return new Hpke(suiteName, provider);
  }

  public Provider getProvider() { return mProvider; }

  public static String getSuiteName(KemParameterSpec kem, KdfParameterSpec kdf, AeadParameterSpec aead) {
    return kem.getName() + "/" + kdf.getName() + "/" + aead.getName();
  }

  /** a new implementation of the suite (each Sender and Recipient has its own) */
  HpkeSpi newSpi() {
    try {
      return (HpkeSpi) mProvider.getService(SERVICE, mSuite).newInstance(null);
    } catch (NoSuchAlgorithmException | ClassCastException e) {
      throw new IllegalStateException("Unable to create an HpkeSpi for " + mSuite, e);
    }
  }

  public Message seal(PublicKey recipientKey, byte[] info, byte[] plaintext, byte[] aad) throws InvalidKeyException {
    Sender sender = new Sender.Builder(this, recipientKey).setApplicationInfo(info).build();
    byte[] ciphertext = sender.seal(plaintext, aad);
    return new Message(sender.getEncapsulated(), ciphertext);
  }

  public byte[] open(PrivateKey recipientKey, byte[] info, Message message, byte[] aad) throws GeneralSecurityException, InvalidKeyException {
    Recipient recipient = new Recipient.Builder(this, message.getEncapsulated(), recipientKey).setApplicationInfo(info).build();
    return recipient.open(message.getCiphertext(), aad);
  }
}

package android.crypto.hpke;

import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.Provider;
import a2w.jdk.security.PublicKey;

/** A class for sending HPKE messages: one HpkeSpi initialized as a sender. */
public class Sender {
  private final HpkeSpi mSpi;
  private final Provider mProvider;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Sender(a2w.Hidden hidden) { this(null, null); }

  private Sender(HpkeSpi spi, Provider provider) {
    mSpi = spi;
    mProvider = provider;
  }

  public byte[] getEncapsulated() { return mSpi.getEncapsulated(); }

  public byte[] seal(byte[] plaintext, byte[] aad) { return mSpi.engineSeal(plaintext, aad); }

  public byte[] export(int length, byte[] context) { return mSpi.engineExport(length, context); }

  public HpkeSpi getSpi() { return mSpi; }

  public Provider getProvider() { return mProvider; }

  /** A builder for HPKE Sender objects. */
  public static class Builder {
    private final Hpke mHpke;
    private final PublicKey mRecipientKey;
    private byte[] mApplicationInfo = new byte[0];
    private PrivateKey mSenderKey;
    private byte[] mPsk, mPskId;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { this(null, null); }

    public Builder(Hpke hpke, PublicKey recipientKey) {
      mHpke = hpke;
      mRecipientKey = recipientKey;
    }

    public Builder setApplicationInfo(byte[] applicationInfo) {
      mApplicationInfo = applicationInfo;
      return this;
    }

    public Builder setSenderKey(PrivateKey senderKey) {
      mSenderKey = senderKey;
      return this;
    }

    public Builder setPsk(byte[] psk, byte[] pskId) {
      mPsk = psk;
      mPskId = pskId;
      return this;
    }

    public Sender build() throws InvalidKeyException {
      HpkeSpi spi = mHpke.newSpi();
      spi.engineInitSender(mRecipientKey, mApplicationInfo, mSenderKey, mPsk, mPskId);
      return new Sender(spi, mHpke.getProvider());
    }
  }
}

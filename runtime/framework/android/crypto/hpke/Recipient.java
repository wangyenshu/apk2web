package android.crypto.hpke;

import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.Provider;
import a2w.jdk.security.PublicKey;
import java.security.GeneralSecurityException;

/** A class for receiving HPKE messages: one HpkeSpi initialized as a recipient. */
public class Recipient {
  private final HpkeSpi mSpi;
  private final Provider mProvider;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Recipient(a2w.Hidden hidden) { this(null, null); }

  private Recipient(HpkeSpi spi, Provider provider) {
    mSpi = spi;
    mProvider = provider;
  }

  public byte[] open(byte[] ciphertext, byte[] aad) throws GeneralSecurityException { return mSpi.engineOpen(ciphertext, aad); }

  public byte[] export(int length, byte[] context) { return mSpi.engineExport(length, context); }

  public HpkeSpi getSpi() { return mSpi; }

  public Provider getProvider() { return mProvider; }

  /** A builder for HPKE Recipient objects. */
  public static class Builder {
    private final Hpke mHpke;
    private final byte[] mEncapsulated;
    private final PrivateKey mRecipientKey;
    private byte[] mApplicationInfo = new byte[0];
    private PublicKey mSenderKey;
    private byte[] mPsk, mPskId;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { this(null, null, null); }

    public Builder(Hpke hpke, byte[] encapsulated, PrivateKey recipientKey) {
      mHpke = hpke;
      mEncapsulated = encapsulated;
      mRecipientKey = recipientKey;
    }

    public Builder setApplicationInfo(byte[] applicationInfo) {
      mApplicationInfo = applicationInfo;
      return this;
    }

    public Builder setSenderKey(PublicKey senderKey) {
      mSenderKey = senderKey;
      return this;
    }

    public Builder setPsk(byte[] psk, byte[] pskId) {
      mPsk = psk;
      mPskId = pskId;
      return this;
    }

    public Recipient build() throws InvalidKeyException {
      HpkeSpi spi = mHpke.newSpi();
      spi.engineInitRecipient(mEncapsulated, mRecipientKey, mApplicationInfo, mSenderKey, mPsk, mPskId);
      return new Recipient(spi, mHpke.getProvider());
    }
  }
}

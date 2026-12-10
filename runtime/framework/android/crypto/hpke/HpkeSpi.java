package android.crypto.hpke;

import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.PublicKey;
import java.security.GeneralSecurityException;

/**
 * Service Provider Interface for HPKE (RFC 9180) implementations, obtained from a provider's "ConscryptHpke" service
 * for a suite name (AndroidOpenSSL's is a2w.crypto.jca.HpkeImpl).
 */
public interface HpkeSpi {
  void engineInitSender(PublicKey recipientKey, byte[] info, PrivateKey senderKey, byte[] psk, byte[] pskId) throws InvalidKeyException;
  void engineInitSenderWithSeed(PublicKey recipientKey, byte[] info, PrivateKey senderKey, byte[] psk, byte[] pskId, byte[] seed)
      throws InvalidKeyException;
  void engineInitRecipient(byte[] encapsulated, PrivateKey recipientKey, byte[] info, PublicKey senderKey, byte[] psk, byte[] pskId)
      throws InvalidKeyException;
  byte[] engineSeal(byte[] plaintext, byte[] aad);
  byte[] engineOpen(byte[] ciphertext, byte[] aad) throws GeneralSecurityException;
  byte[] engineExport(int length, byte[] context);
  byte[] getEncapsulated();
}

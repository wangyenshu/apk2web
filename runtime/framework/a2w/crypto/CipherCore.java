package a2w.crypto;

import a2w.jdk.crypto.BadPaddingException;
import a2w.jdk.crypto.IllegalBlockSizeException;

/** A keyed cipher's streaming transform, as CipherSpi drives it: update yields what it can, doFinal the rest. */
public interface CipherCore {
  /** the block size in bytes (0 for stream ciphers and RSA) */
  int blockSize();
  /** an upper bound for the output of update (fin false) or update and doFinal (fin true) of len more bytes */
  int outputSize(int len, boolean fin);
  byte[] update(byte[] in, int off, int len);
  byte[] doFinal(byte[] in, int off, int len) throws IllegalBlockSizeException, BadPaddingException;
  /** additional authenticated data (AEAD modes); others throw IllegalStateException */
  default void updateAAD(byte[] in, int off, int len) {
    throw new IllegalStateException("Cipher is not an AEAD cipher");
  }
  /** the IV in use (null for none) */
  default byte[] iv() { return null; }
}

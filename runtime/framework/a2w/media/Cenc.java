package a2w.media;

import android.media.MediaCodec;

/**
 * Common Encryption's decryption (ISO/IEC 23001-7) of a sample's subsamples: AES-CTR over the encrypted ranges as one
 * stream ('cenc'), AES-CBC per range with the encrypt/skip pattern ('cbcs'), with the key a MediaCrypto session holds.
 */
public final class Cenc {
  private Cenc() {}

  /** where a MediaCrypto finds its session's keys (set up by MediaDrm) */
  public interface Keys { byte[] key(android.media.MediaCrypto crypto, byte[] keyId); }
  public static Keys keys;

  public static byte[] decrypt(android.media.MediaCrypto crypto, byte[] data, MediaCodec.CryptoInfo info) {
    byte[] key = keys == null ? null : keys.key(crypto, info.key);
    if (key == null) throw new MediaCodec.CryptoException(MediaCodec.CryptoException.ERROR_NO_KEY, "Crypto key not available");
    int encrypt = info.getPattern().getEncryptBlocks(), skip = info.getPattern().getSkipBlocks();
    return decrypt(data, key, info.iv, info.mode, info.numSubSamples, info.numBytesOfClearData, info.numBytesOfEncryptedData, encrypt, skip);
  }

  public static byte[] decrypt(byte[] data, byte[] key, byte[] iv, int mode, int subsamples, int[] clear, int[] enc, int encryptBlocks, int skipBlocks) {
    byte[] out = data.clone();
    a2w.crypto.Aes aes = new a2w.crypto.Aes();
    aes.init(true, key);
    byte[] ivc = java.util.Arrays.copyOf(iv == null ? new byte[16] : iv, 16);
    int p = 0;
    if (mode == MediaCodec.CRYPTO_MODE_AES_CTR) {
      byte[] counter = ivc.clone(), stream = new byte[16];
      int used = 16;
      for (int s = 0; s < subsamples; s++) {
        p += clear == null ? 0 : clear[s];
        int n = enc == null ? 0 : enc[s];
        for (int i = 0; i < n && p + i < out.length; i++) {
          if (used == 16) { aes.processBlock(counter, 0, stream, 0); increment(counter); used = 0; }
          out[p + i] ^= stream[used++];
        }
        p += n;
      }
      return out;
    }
    // AES-CBC: each range on its own from the IV ('cbcs'), the pattern's blocks only
    a2w.crypto.Aes dec = new a2w.crypto.Aes();
    dec.init(false, key);
    for (int s = 0; s < subsamples; s++) {
      p += clear == null ? 0 : clear[s];
      int n = enc == null ? 0 : enc[s];
      byte[] chain = ivc.clone(), block = new byte[16], plain = new byte[16];
      int blocks = n / 16, b = 0;
      while (b < blocks) {
        int crypt = encryptBlocks == 0 && skipBlocks == 0 ? blocks : encryptBlocks;
        for (int k = 0; k < crypt && b < blocks; k++, b++) {
          int at = p + b * 16;
          System.arraycopy(out, at, block, 0, 16);
          dec.processBlock(block, 0, plain, 0);
          for (int i = 0; i < 16; i++) out[at + i] = (byte) (plain[i] ^ chain[i]);
          System.arraycopy(block, 0, chain, 0, 16);
        }
        b += skipBlocks;
      }
      p += n;
    }
    return out;
  }
  static void increment(byte[] c) { for (int i = 15; i >= 8; i--) if (++c[i] != 0) break; }
}

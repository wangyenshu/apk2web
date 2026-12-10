package a2w.crypto;

import a2w.jdk.crypto.BadPaddingException;
import a2w.jdk.crypto.IllegalBlockSizeException;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;

/**
 * A block cipher in ECB, CBC, CTR, CFB (full block or 8-bit) or OFB mode, with PKCS#5/7, ISO 10126 or no padding.
 * After doFinal the cipher is back at its IV, as JCA's ciphers are.
 */
public final class BlockMode implements CipherCore {
  public static final int ECB = 0, CBC = 1, CTR = 2, CFB = 3, CFB8 = 4, OFB = 5;
  public static final int NO_PADDING = 0, PKCS5 = 1, ISO10126 = 2;

  private final BlockCipher cipher;
  private final int mode, padding, bs;
  private final boolean encrypt;
  private final byte[] iv, reg, ks;   // the chaining register (CBC/CFB/OFB/CTR counter) and keystream
  private int ksPos;
  private final byte[] buf;   // a partial block (ECB/CBC), or the held-back last block when decrypting with padding
  private int bufLen;

  /** cipher keyed for encryption except ECB and CBC decryption, which need it keyed for decryption */
  public BlockMode(BlockCipher cipher, int mode, int padding, boolean encrypt, byte[] iv) {
    this.cipher = cipher;
    this.mode = mode;
    this.padding = padding;
    this.encrypt = encrypt;
    this.bs = cipher.blockSize();
    this.iv = iv == null ? null : iv.clone();
    reg = new byte[bs];
    ks = new byte[bs];
    buf = new byte[bs];
    reset();
  }

  /** whether the mode needs the block cipher keyed to decrypt (ECB and CBC decryption) */
  public static boolean needsDecryptingCipher(int mode, boolean encrypt) { return !encrypt && (mode == ECB || mode == CBC); }

  private void reset() {
    if (iv != null) System.arraycopy(iv, 0, reg, 0, bs);
    ksPos = bs;
    bufLen = 0;
  }

  public int blockSize() { return bs; }
  public byte[] iv() { return iv == null ? null : iv.clone(); }

  private boolean streaming() { return mode == CTR || mode == CFB || mode == CFB8 || mode == OFB; }

  public int outputSize(int len, boolean fin) {
    if (streaming()) return len;
    int total = bufLen + len;
    if (!fin) return total - total % bs;
    if (encrypt && padding != NO_PADDING) return total + bs - total % bs;
    return total;
  }

  public byte[] update(byte[] in, int off, int len) {
    if (streaming()) {
      byte[] out = new byte[len];
      stream(in, off, len, out);
      return out;
    }
    ByteArrayOutputStream out = new ByteArrayOutputStream(len + bs);
    byte[] blk = new byte[bs];
    // decrypting with padding: the last full block waits for doFinal
    boolean holdBack = !encrypt && padding != NO_PADDING;
    while (len > 0) {
      int n = Math.min(len, bs - bufLen);
      if (holdBack && bufLen == bs) {
        block(buf, 0, blk);
        out.write(blk, 0, bs);
        bufLen = 0;
        continue;
      }
      System.arraycopy(in, off, buf, bufLen, n);
      bufLen += n; off += n; len -= n;
      if (bufLen == bs && !holdBack) {
        block(buf, 0, blk);
        out.write(blk, 0, bs);
        bufLen = 0;
      }
    }
    return out.toByteArray();
  }

  public byte[] doFinal(byte[] in, int off, int len) throws IllegalBlockSizeException, BadPaddingException {
    try {
      if (streaming()) {
        byte[] out = new byte[len];
        stream(in, off, len, out);
        return out;
      }
      byte[] head = update(in, off, len);
      byte[] blk = new byte[bs];
      if (encrypt) {
        if (padding == NO_PADDING) {
          if (bufLen != 0) throw new IllegalBlockSizeException("Input length not multiple of " + bs + " bytes");
          return head;
        }
        int n = bs - bufLen;
        if (padding == ISO10126) {
          byte[] r = new byte[n - 1];
          new SecureRandom().nextBytes(r);
          System.arraycopy(r, 0, buf, bufLen, n - 1);
        } else {
          for (int i = bufLen; i < bs - 1; i++) buf[i] = (byte) n;
        }
        buf[bs - 1] = (byte) n;
        block(buf, 0, blk);
        return concat(head, blk, bs);
      }
      if (padding == NO_PADDING) {
        if (bufLen != 0) throw new IllegalBlockSizeException("Input length not multiple of " + bs + " bytes");
        return head;
      }
      if (bufLen != bs) {
        throw new IllegalBlockSizeException("Input length must be multiple of " + bs + " when decrypting with padded cipher");
      }
      block(buf, 0, blk);
      int n = blk[bs - 1] & 0xff;
      boolean bad = n < 1 || n > bs;
      if (!bad && padding == PKCS5) for (int i = bs - n; i < bs; i++) bad |= (blk[i] & 0xff) != n;
      if (bad) throw new BadPaddingException("pad block corrupted");
      return concat(head, blk, bs - n);
    } finally {
      reset();
    }
  }

  private static byte[] concat(byte[] a, byte[] b, int bLen) {
    byte[] r = new byte[a.length + bLen];
    System.arraycopy(a, 0, r, 0, a.length);
    System.arraycopy(b, 0, r, a.length, bLen);
    return r;
  }

  /** one block of ECB or CBC */
  private void block(byte[] in, int off, byte[] out) {
    if (mode == ECB) { cipher.processBlock(in, off, out, 0); return; }
    if (encrypt) {
      for (int i = 0; i < bs; i++) reg[i] ^= in[off + i];
      cipher.processBlock(reg, 0, reg, 0);
      System.arraycopy(reg, 0, out, 0, bs);
    } else {
      byte[] c = new byte[bs];
      System.arraycopy(in, off, c, 0, bs);
      cipher.processBlock(c, 0, out, 0);
      for (int i = 0; i < bs; i++) out[i] ^= reg[i];
      System.arraycopy(c, 0, reg, 0, bs);
    }
  }

  /** CTR, CFB, CFB8 and OFB: the block cipher's output as a keystream */
  private void stream(byte[] in, int off, int len, byte[] out) {
    for (int i = 0; i < len; i++) {
      byte b = in[off + i];
      if (mode == CFB8) {
        cipher.processBlock(reg, 0, ks, 0);
        byte o = (byte) (b ^ ks[0]);
        System.arraycopy(reg, 1, reg, 0, bs - 1);
        reg[bs - 1] = encrypt ? o : b;
        out[i] = o;
        continue;
      }
      if (ksPos == bs) {
        cipher.processBlock(reg, 0, ks, 0);
        ksPos = 0;
        if (mode == CTR) {
          for (int j = bs - 1; j >= 0; j--) if (++reg[j] != 0) break;
        } else if (mode == OFB) {
          System.arraycopy(ks, 0, reg, 0, bs);
        }
      }
      byte o = (byte) (b ^ ks[ksPos]);
      if (mode == CFB) reg[ksPos] = encrypt ? o : b;
      ksPos++;
      out[i] = o;
    }
  }
}

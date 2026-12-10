package a2w.crypto;

/** A block cipher keyed for one direction: the transform of one block. */
public interface BlockCipher {
  int blockSize();
  /** @throws IllegalArgumentException for a key of the wrong size */
  void init(boolean encrypt, byte[] key);
  void processBlock(byte[] in, int inOff, byte[] out, int outOff);
}

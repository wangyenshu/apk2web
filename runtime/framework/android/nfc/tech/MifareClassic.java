// From the Android SDK's declaration (tools/genapi.sh), moved here for its key constants (AOSP's); the page has no
// NFC, so no tag reaches the app.
package android.nfc.tech;

public final class MifareClassic implements android.nfc.tech.TagTechnology {
  public static final int BLOCK_SIZE = 16;
  public static final byte[] KEY_DEFAULT = {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF};
  public static final byte[] KEY_MIFARE_APPLICATION_DIRECTORY = {(byte) 0xA0, (byte) 0xA1, (byte) 0xA2, (byte) 0xA3, (byte) 0xA4, (byte) 0xA5};
  public static final byte[] KEY_NFC_FORUM = {(byte) 0xD3, (byte) 0xF7, (byte) 0xD3, (byte) 0xF7, (byte) 0xD3, (byte) 0xF7};
  public static final int SIZE_1K = 1024;
  public static final int SIZE_2K = 2048;
  public static final int SIZE_4K = 4096;
  public static final int SIZE_MINI = 320;
  public static final int TYPE_CLASSIC = 0;
  public static final int TYPE_PLUS = 1;
  public static final int TYPE_PRO = 2;
  public static final int TYPE_UNKNOWN = -1;
  /** (state of the property timeout, not part of the API) */ public int a2w$timeout;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MifareClassic(a2w.Hidden hidden) { }
  @a2w.Absent public boolean authenticateSectorWithKeyA(int sectorIndex, byte[] key) throws java.io.IOException { return false; }
  @a2w.Absent public boolean authenticateSectorWithKeyB(int sectorIndex, byte[] key) throws java.io.IOException { return false; }
  @a2w.Absent public int blockToSector(int blockIndex) { return 0; }
  @a2w.Absent public void close() throws java.io.IOException {  }
  @a2w.Absent public void connect() throws java.io.IOException {  }
  @a2w.Absent public void decrement(int blockIndex, int value) throws java.io.IOException {  }
  @a2w.Absent public static android.nfc.tech.MifareClassic get(android.nfc.Tag tag) { return null; }
  @a2w.Absent public int getBlockCount() { return 0; }
  @a2w.Absent public int getBlockCountInSector(int sectorIndex) { return 0; }
  @a2w.Absent public int getMaxTransceiveLength() { return 0; }
  @a2w.Absent public int getSectorCount() { return 0; }
  @a2w.Absent public int getSize() { return 0; }
  @a2w.Absent public android.nfc.Tag getTag() { return null; }
  @a2w.Derived public int getTimeout() { return this.a2w$timeout; }
  @a2w.Absent public int getType() { return 0; }
  @a2w.Absent public void increment(int blockIndex, int value) throws java.io.IOException {  }
  @a2w.Absent public boolean isConnected() { return false; }
  @a2w.Absent public byte[] readBlock(int blockIndex) throws java.io.IOException { return new byte[0]; }
  @a2w.Absent public void restore(int blockIndex) throws java.io.IOException {  }
  @a2w.Absent public int sectorToBlock(int sectorIndex) { return 0; }
  @a2w.Derived public void setTimeout(int timeout) { this.a2w$timeout = timeout; }
  @a2w.Absent public byte[] transceive(byte[] data) throws java.io.IOException { return new byte[0]; }
  @a2w.Absent public void transfer(int blockIndex) throws java.io.IOException {  }
  @a2w.Absent public void writeBlock(int blockIndex, byte[] data) throws java.io.IOException {  }
}

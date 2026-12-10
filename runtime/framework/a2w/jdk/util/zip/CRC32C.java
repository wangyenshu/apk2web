package a2w.jdk.util.zip;

import java.nio.ByteBuffer;
import java.util.zip.Checksum;

/** java.util.zip.CRC32C (TeaVM has none): the CRC-32C (Castagnoli) checksum of RFC 3720. */
public final class CRC32C implements Checksum {
    private static final int[] TABLE = new int[256];

    static {
        for (int i = 0; i < 256; i++) {
            int c = i;
            for (int k = 0; k < 8; k++) c = (c & 1) != 0 ? (c >>> 1) ^ 0x82F63B78 : c >>> 1;
            TABLE[i] = c;
        }
    }

    private int crc = 0xFFFFFFFF;

    public CRC32C() {}

    @Override
    public void update(int b) {
        crc = (crc >>> 8) ^ TABLE[(crc ^ b) & 0xFF];
    }

    @Override
    public void update(byte[] b, int off, int len) {
        if (b == null) throw new NullPointerException();
        if (off < 0 || len < 0 || off > b.length - len) throw new ArrayIndexOutOfBoundsException();
        int c = crc;
        for (int i = off, end = off + len; i < end; i++) c = (c >>> 8) ^ TABLE[(c ^ b[i]) & 0xFF];
        crc = c;
    }

    public void update(byte[] b) {
        update(b, 0, b.length);
    }

    public void update(ByteBuffer buffer) {
        int c = crc;
        while (buffer.hasRemaining()) c = (c >>> 8) ^ TABLE[(c ^ buffer.get()) & 0xFF];
        crc = c;
    }

    @Override
    public void reset() {
        crc = 0xFFFFFFFF;
    }

    @Override
    public long getValue() {
        return (~crc) & 0xFFFFFFFFL;
    }
}

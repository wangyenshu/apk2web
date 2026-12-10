// Ported from AOSP platform/frameworks/native@9224694e64b2 opengl/libs/ETC1/etc1.cpp and platform/frameworks/base@cc8bb19595c6
// core/jni/android/opengl/util.cpp (its ETC1 methods) (Apache License 2.0): the codec in Java over the direct byte
// buffers the JNI takes.
package android.opengl;

import java.nio.Buffer;
import java.nio.ByteBuffer;

/**
 * Methods for encoding and decoding ETC1 textures.
 * <p>
 * The standard for the ETC1 texture format can be found at
 * http://www.khronos.org/registry/gles/extensions/OES/OES_compressed_ETC1_RGB8_texture.txt
 * <p>
 * The PKM file format is of a 16-byte header that describes the image bounds
 * followed by the encoded ETC1 texture data.
 * <p>
 * @see ETC1Util
 */
public class ETC1 {

    /** Size in bytes of an encoded block. */
    public static final int ENCODED_BLOCK_SIZE = 8;

    /** Size in bytes of a decoded block. */
    public static final int DECODED_BLOCK_SIZE = 48;

    /** Size of a PKM file header, in bytes. */
    public static final int ETC_PKM_HEADER_SIZE = 16;

    /** Accepted by the internalformat parameter of glCompressedTexImage2D. */
    public static final int ETC1_RGB8_OES = 0x8D64;

    public ETC1() {}

    /** a direct byte buffer's bytes from its position (the JNI's pointer and remaining bytes) */
    private static final class Mem {
        final ByteBuffer b;
        final int base, remaining;
        Mem(ByteBuffer b, int base, int remaining) { this.b = b; this.base = base; this.remaining = remaining; }
        int get(int i) { return b.get(base + i) & 0xff; }
        void put(int i, int v) { b.put(base + i, (byte) v); }
    }
    private static Mem mem(Buffer buffer, String errorMessage) {
        if (!(buffer instanceof ByteBuffer) || !buffer.isDirect()) throw new IllegalArgumentException(errorMessage);
        ByteBuffer b = (ByteBuffer) buffer;
        return new Mem(b, b.position(), b.remaining());
    }

    /**
     * Encode a block of pixels.
     *
     * @param in a native order direct buffer of size DECODED_BLOCK_SIZE that represent a
     * 4 x 4 square of 3-byte pixels in form R, G, B. Byte (3 * (x + 4 * y) is the R
     * value of pixel (x, y).
     *
     * @param validPixelMask is a 16-bit mask where bit (1 << (x + y * 4)) indicates whether
     * the corresponding (x,y) pixel is valid. Invalid pixel color values are ignored when compressing.
     *
     * @param out a native order direct buffer of size ENCODED_BLOCK_SIZE that receives the
     * ETC1 compressed version of the data.
     *
     */
    public static void encodeBlock(Buffer in, int validPixelMask, Buffer out) {
        if (validPixelMask < 0 || validPixelMask > 15) throw new IllegalArgumentException("validPixelMask");
        Mem i = mem(in, "in"), o = mem(out, "out");
        if (i.remaining < DECODED_BLOCK_SIZE) throw new IllegalArgumentException("in's remaining data < DECODED_BLOCK_SIZE");
        if (o.remaining < ENCODED_BLOCK_SIZE) throw new IllegalArgumentException("out's remaining data < ENCODED_BLOCK_SIZE");
        int[] block = new int[DECODED_BLOCK_SIZE];
        for (int k = 0; k < DECODED_BLOCK_SIZE; k++) block[k] = i.get(k);
        int[] enc = encodeBlock(block, validPixelMask);
        for (int k = 0; k < ENCODED_BLOCK_SIZE; k++) o.put(k, enc[k]);
    }

    /**
     * Decode a block of pixels.
     *
     * @param in a native order direct buffer of size ENCODED_BLOCK_SIZE that contains the
     * ETC1 compressed version of the data.
     *
     * @param out a native order direct buffer of size DECODED_BLOCK_SIZE that will receive
     * the decoded data. The data represents a
     * 4 x 4 square of 3-byte pixels in form R, G, B. Byte (3 * (x + 4 * y) is the R
     * value of pixel (x, y).
     */
    public static void decodeBlock(Buffer in, Buffer out) {
        Mem i = mem(in, "in"), o = mem(out, "out");
        if (i.remaining < ENCODED_BLOCK_SIZE) throw new IllegalArgumentException("in's remaining data < ENCODED_BLOCK_SIZE");
        if (o.remaining < DECODED_BLOCK_SIZE) throw new IllegalArgumentException("out's remaining data < DECODED_BLOCK_SIZE");
        int[] enc = new int[ENCODED_BLOCK_SIZE];
        for (int k = 0; k < ENCODED_BLOCK_SIZE; k++) enc[k] = i.get(k);
        int[] block = new int[DECODED_BLOCK_SIZE];
        decodeBlock(enc, 0, block);
        for (int k = 0; k < DECODED_BLOCK_SIZE; k++) o.put(k, block[k]);
    }

    /**
     * Return the size of the encoded image data (does not include size of PKM header).
     */
    public static int getEncodedDataSize(int width, int height) {
        return (((width + 3) & ~3) * ((height + 3) & ~3)) >>> 1;
    }

    /**
     * Encode an entire image.
     * @param in a native order direct buffer of the image data. Formatted such that
     *           pixel (x,y) is at pIn + pixelSize * x + stride * y;
     * @param out a native order direct buffer of the encoded data.
     * Must be large enough to store entire encoded image.
     * @param pixelSize must be 2 or 3. 2 is an GL_UNSIGNED_SHORT_5_6_5 image,
     * 3 is a GL_BYTE RGB image.
     */
    public static void encodeImage(Buffer in, int width, int height, int pixelSize, int stride, Buffer out) {
        if (pixelSize < 2 || pixelSize > 3) throw new IllegalArgumentException("pixelSize must be 2 or 3");
        Mem i = mem(in, "in"), o = mem(out, "out");
        int imageSize = stride * height;
        int encodedImageSize = getEncodedDataSize(width, height);
        if (i.remaining < imageSize) throw new IllegalArgumentException("in's remaining data < image size");
        if (o.remaining < encodedImageSize) throw new IllegalArgumentException("out's remaining data < encoded image size");
        final int[] kYMask = {0x0, 0xf, 0xff, 0xfff, 0xffff};
        final int[] kXMask = {0x0, 0x1111, 0x3333, 0x7777, 0xffff};
        int[] block = new int[DECODED_BLOCK_SIZE];
        int encodedWidth = (width + 3) & ~3, encodedHeight = (height + 3) & ~3;
        int outPos = 0;
        for (int y = 0; y < encodedHeight; y += 4) {
            int yEnd = Math.min(height - y, 4);
            int ymask = kYMask[yEnd];
            for (int x = 0; x < encodedWidth; x += 4) {
                int xEnd = Math.min(width - x, 4);
                int mask = ymask & kXMask[xEnd];
                for (int cy = 0; cy < yEnd; cy++) {
                    int q = (cy * 4) * 3;
                    int p = pixelSize * x + stride * (y + cy);
                    if (pixelSize == 3) {
                        for (int k = 0; k < xEnd * 3; k++) block[q + k] = i.get(p + k);
                    } else {
                        for (int cx = 0; cx < xEnd; cx++) {
                            int pixel = (i.get(p + 1) << 8) | i.get(p);
                            block[q++] = convert5To8(pixel >> 11);
                            block[q++] = convert6To8(pixel >> 5);
                            block[q++] = convert5To8(pixel);
                            p += pixelSize;
                        }
                    }
                }
                int[] enc = encodeBlock(block, mask);
                for (int k = 0; k < ENCODED_BLOCK_SIZE; k++) o.put(outPos + k, enc[k]);
                outPos += ENCODED_BLOCK_SIZE;
            }
        }
    }

    /**
     * Decode an entire image.
     * @param in native order direct buffer of the encoded data.
     * @param out native order direct buffer of the image data. Will be written such that
     * pixel (x,y) is at pIn + pixelSize * x + stride * y. Must be
     * large enough to store entire image.
     * @param pixelSize must be 2 or 3. 2 is an GL_UNSIGNED_SHORT_5_6_5 image,
     * 3 is a GL_BYTE RGB image.
     */
    public static void decodeImage(Buffer in, Buffer out, int width, int height, int pixelSize, int stride) {
        if (pixelSize < 2 || pixelSize > 3) throw new IllegalArgumentException("pixelSize must be 2 or 3");
        Mem i = mem(in, "in"), o = mem(out, "out");
        int imageSize = stride * height;
        int encodedImageSize = getEncodedDataSize(width, height);
        if (i.remaining < encodedImageSize) throw new IllegalArgumentException("in's remaining data < encoded image size");
        if (o.remaining < imageSize) throw new IllegalArgumentException("out's remaining data < image size");
        int[] block = new int[DECODED_BLOCK_SIZE];
        int[] enc = new int[ENCODED_BLOCK_SIZE];
        int encodedWidth = (width + 3) & ~3, encodedHeight = (height + 3) & ~3;
        int inPos = 0;
        for (int y = 0; y < encodedHeight; y += 4) {
            int yEnd = Math.min(height - y, 4);
            for (int x = 0; x < encodedWidth; x += 4) {
                int xEnd = Math.min(width - x, 4);
                for (int k = 0; k < ENCODED_BLOCK_SIZE; k++) enc[k] = i.get(inPos + k);
                decodeBlock(enc, 0, block);
                inPos += ENCODED_BLOCK_SIZE;
                for (int cy = 0; cy < yEnd; cy++) {
                    int q = (cy * 4) * 3;
                    int p = pixelSize * x + stride * (y + cy);
                    if (pixelSize == 3) {
                        for (int k = 0; k < xEnd * 3; k++) o.put(p + k, block[q + k]);
                    } else {
                        for (int cx = 0; cx < xEnd; cx++) {
                            int r = block[q++], g = block[q++], b = block[q++];
                            int pixel = ((r >> 3) << 11) | ((g >> 2) << 5) | (b >> 3);
                            o.put(p++, pixel);
                            o.put(p++, pixel >> 8);
                        }
                    }
                }
            }
        }
    }

    /**
     * Format a PKM header
     * @param header native order direct buffer of the header.
     * @param width the width of the image in pixels.
     * @param height the height of the image in pixels.
     */
    public static void formatHeader(Buffer header, int width, int height) {
        Mem h = header(header);
        for (int k = 0; k < MAGIC.length; k++) h.put(k, MAGIC[k]);
        int encodedWidth = (width + 3) & ~3, encodedHeight = (height + 3) & ~3;
        writeBEUint16(h, PKM_FORMAT_OFFSET, RGB_NO_MIPMAPS);
        writeBEUint16(h, PKM_ENCODED_WIDTH_OFFSET, encodedWidth);
        writeBEUint16(h, PKM_ENCODED_HEIGHT_OFFSET, encodedHeight);
        writeBEUint16(h, PKM_WIDTH_OFFSET, width);
        writeBEUint16(h, PKM_HEIGHT_OFFSET, height);
    }

    /**
     * Check if a PKM header is correctly formatted.
     * @param header native order direct buffer of the header.
     */
    public static boolean isValid(Buffer header) {
        Mem h = header(header);
        for (int k = 0; k < MAGIC.length; k++) if (h.get(k) != MAGIC[k]) return false;
        int format = readBEUint16(h, PKM_FORMAT_OFFSET);
        int encodedWidth = readBEUint16(h, PKM_ENCODED_WIDTH_OFFSET);
        int encodedHeight = readBEUint16(h, PKM_ENCODED_HEIGHT_OFFSET);
        int width = readBEUint16(h, PKM_WIDTH_OFFSET);
        int height = readBEUint16(h, PKM_HEIGHT_OFFSET);
        return format == RGB_NO_MIPMAPS && encodedWidth >= width && encodedWidth - width < 4
                && encodedHeight >= height && encodedHeight - height < 4;
    }

    /**
     * Read the image width from a PKM header
     * @param header native order direct buffer of the header.
     */
    public static int getWidth(Buffer header) { return readBEUint16(header(header), PKM_WIDTH_OFFSET); }

    /**
     * Read the image height from a PKM header
     * @param header native order direct buffer of the header.
     */
    public static int getHeight(Buffer header) { return readBEUint16(header(header), PKM_HEIGHT_OFFSET); }

    // ------------------------------------------------------------------ the codec (etc1.cpp)

    private static final int[] MAGIC = {'P', 'K', 'M', ' ', '1', '0'};
    private static final int PKM_FORMAT_OFFSET = 6, PKM_ENCODED_WIDTH_OFFSET = 8, PKM_ENCODED_HEIGHT_OFFSET = 10,
            PKM_WIDTH_OFFSET = 12, PKM_HEIGHT_OFFSET = 14, RGB_NO_MIPMAPS = 0;

    private static Mem header(Buffer header) {
        Mem h = mem(header, "header");
        if (h.remaining < ETC_PKM_HEADER_SIZE) throw new IllegalArgumentException("header's remaining data < ETC_PKM_HEADER_SIZE");
        return h;
    }
    private static void writeBEUint16(Mem m, int at, int data) {
        m.put(at, data >> 8);
        m.put(at + 1, data);
    }
    private static int readBEUint16(Mem m, int at) { return (m.get(at) << 8) | m.get(at + 1); }

    private static final int[] kModifierTable = {
        /* 0 */2, 8, -2, -8,
        /* 1 */5, 17, -5, -17,
        /* 2 */9, 29, -9, -29,
        /* 3 */13, 42, -13, -42,
        /* 4 */18, 60, -18, -60,
        /* 5 */24, 80, -24, -80,
        /* 6 */33, 106, -33, -106,
        /* 7 */47, 183, -47, -183 };

    private static final int[] kLookup = {0, 1, 2, 3, -4, -3, -2, -1};

    private static int clamp(int x) { return x >= 0 ? (x < 255 ? x : 255) : 0; }
    private static int convert4To8(int b) { int c = b & 0xf; return (c << 4) | c; }
    private static int convert5To8(int b) { int c = b & 0x1f; return (c << 3) | (c >> 2); }
    private static int convert6To8(int b) { int c = b & 0x3f; return (c << 2) | (c >> 4); }
    private static int divideBy255(int d) { return (d + 128 + (d >> 8)) >> 8; }
    private static int convert8To4(int b) { int c = b & 0xff; return divideBy255(c * 15); }
    private static int convert8To5(int b) { int c = b & 0xff; return divideBy255(c * 31); }
    private static int convertDiff(int base, int diff) { return convert5To8((0x1f & base) + kLookup[0x7 & diff]); }

    private static void decodeSubblock(int[] out, int r, int g, int b, int table, int low, boolean second, boolean flipped) {
        int baseX = 0, baseY = 0;
        if (second) {
            if (flipped) baseY = 2;
            else baseX = 2;
        }
        for (int i = 0; i < 8; i++) {
            int x, y;
            if (flipped) {
                x = baseX + (i >> 1);
                y = baseY + (i & 1);
            } else {
                x = baseX + (i >> 2);
                y = baseY + (i & 3);
            }
            int k = y + (x * 4);
            int offset = ((low >>> k) & 1) | ((low >>> (k + 15)) & 2);
            int delta = kModifierTable[table + offset];
            int q = 3 * (x + 4 * y);
            out[q] = clamp(r + delta);
            out[q + 1] = clamp(g + delta);
            out[q + 2] = clamp(b + delta);
        }
    }

    /** an encoded block (8 bytes at off) into 4 x 4 R, G, B pixels */
    private static void decodeBlock(int[] in, int off, int[] out) {
        int high = (in[off] << 24) | (in[off + 1] << 16) | (in[off + 2] << 8) | in[off + 3];
        int low = (in[off + 4] << 24) | (in[off + 5] << 16) | (in[off + 6] << 8) | in[off + 7];
        int r1, r2, g1, g2, b1, b2;
        if ((high & 2) != 0) {
            // differential
            int rBase = high >>> 27;
            int gBase = high >>> 19;
            int bBase = high >>> 11;
            r1 = convert5To8(rBase);
            r2 = convertDiff(rBase, high >>> 24);
            g1 = convert5To8(gBase);
            g2 = convertDiff(gBase, high >>> 16);
            b1 = convert5To8(bBase);
            b2 = convertDiff(bBase, high >>> 8);
        } else {
            // not differential
            r1 = convert4To8(high >>> 28);
            r2 = convert4To8(high >>> 24);
            g1 = convert4To8(high >>> 20);
            g2 = convert4To8(high >>> 16);
            b1 = convert4To8(high >>> 12);
            b2 = convert4To8(high >>> 8);
        }
        int tableIndexA = 7 & (high >>> 5);
        int tableIndexB = 7 & (high >>> 2);
        boolean flipped = (high & 1) != 0;
        decodeSubblock(out, r1, g1, b1, tableIndexA * 4, low, false, flipped);
        decodeSubblock(out, r2, g2, b2, tableIndexB * 4, low, true, flipped);
    }

    /** a candidate encoding: high and low words, and its error (unsigned; lower is more accurate) */
    private static final class Compressed {
        int high, low;
        long score;
        void set(Compressed o) { high = o.high; low = o.low; score = o.score; }
    }
    private static void takeBest(Compressed a, Compressed b) { if (a.score > b.score) a.set(b); }

    private static void averageColorsSubblock(int[] in, int inMask, int[] colors, int at, boolean flipped, boolean second) {
        int r = 0, g = 0, b = 0;
        if (flipped) {
            int by = second ? 2 : 0;
            for (int y = 0; y < 2; y++) {
                int yy = by + y;
                for (int x = 0; x < 4; x++) {
                    int i = x + 4 * yy;
                    if ((inMask & (1 << i)) != 0) {
                        int p = i * 3;
                        r += in[p];
                        g += in[p + 1];
                        b += in[p + 2];
                    }
                }
            }
        } else {
            int bx = second ? 2 : 0;
            for (int y = 0; y < 4; y++) {
                for (int x = 0; x < 2; x++) {
                    int xx = bx + x;
                    int i = xx + 4 * y;
                    if ((inMask & (1 << i)) != 0) {
                        int p = i * 3;
                        r += in[p];
                        g += in[p + 1];
                        b += in[p + 2];
                    }
                }
            }
        }
        colors[at] = ((r + 4) >> 3) & 0xff;
        colors[at + 1] = ((g + 4) >> 3) & 0xff;
        colors[at + 2] = ((b + 4) >> 3) & 0xff;
    }

    private static int square(int x) { return x * x; }

    /** the best of a table's four modifiers for a pixel: its bits are added to c.low, its error returned */
    private static long chooseModifier(int[] baseColors, int baseAt, int[] in, int pixel, Compressed c, int bitIndex, int table) {
        long bestScore = 0xffffffffL;
        int bestIndex = 0;
        int pixelR = in[pixel], pixelG = in[pixel + 1], pixelB = in[pixel + 2];
        int r = baseColors[baseAt], g = baseColors[baseAt + 1], b = baseColors[baseAt + 2];
        for (int i = 0; i < 4; i++) {
            int modifier = kModifierTable[table + i];
            int decodedG = clamp(g + modifier);
            long score = 6L * square(decodedG - pixelG);
            if (score >= bestScore) continue;
            int decodedR = clamp(r + modifier);
            score += 3L * square(decodedR - pixelR);
            if (score >= bestScore) continue;
            int decodedB = clamp(b + modifier);
            score += square(decodedB - pixelB);
            if (score < bestScore) {
                bestScore = score;
                bestIndex = i;
            }
        }
        int lowMask = (((bestIndex >> 1) << 16) | (bestIndex & 1)) << bitIndex;
        c.low |= lowMask;
        return bestScore;
    }

    private static void encodeSubblockHelper(int[] in, int inMask, Compressed c, boolean flipped, boolean second,
            int[] baseColors, int baseAt, int table) {
        long score = c.score;
        if (flipped) {
            int by = second ? 2 : 0;
            for (int y = 0; y < 2; y++) {
                int yy = by + y;
                for (int x = 0; x < 4; x++) {
                    int i = x + 4 * yy;
                    if ((inMask & (1 << i)) != 0) score += chooseModifier(baseColors, baseAt, in, i * 3, c, yy + x * 4, table);
                }
            }
        } else {
            int bx = second ? 2 : 0;
            for (int y = 0; y < 4; y++) {
                for (int x = 0; x < 2; x++) {
                    int xx = bx + x;
                    int i = xx + 4 * y;
                    if ((inMask & (1 << i)) != 0) score += chooseModifier(baseColors, baseAt, in, i * 3, c, y + xx * 4, table);
                }
            }
        }
        // (the C score is a 32-bit unsigned sum)
        c.score = score & 0xffffffffL;
    }

    private static boolean inRange4bitSigned(int color) { return color >= -4 && color <= 3; }

    private static void encodeBaseColors(int[] baseColors, int[] colors, Compressed c) {
        int r1, g1, b1, r2, g2, b2;
        int r51 = convert8To5(colors[0]);
        int g51 = convert8To5(colors[1]);
        int b51 = convert8To5(colors[2]);
        int r52 = convert8To5(colors[3]);
        int g52 = convert8To5(colors[4]);
        int b52 = convert8To5(colors[5]);
        r1 = convert5To8(r51);
        g1 = convert5To8(g51);
        b1 = convert5To8(b51);
        int dr = r52 - r51;
        int dg = g52 - g51;
        int db = b52 - b51;
        boolean differential = inRange4bitSigned(dr) && inRange4bitSigned(dg) && inRange4bitSigned(db);
        if (differential) {
            r2 = convert5To8(r51 + dr);
            g2 = convert5To8(g51 + dg);
            b2 = convert5To8(b51 + db);
            c.high |= (r51 << 27) | ((7 & dr) << 24) | (g51 << 19) | ((7 & dg) << 16) | (b51 << 11) | ((7 & db) << 8) | 2;
        } else {
            int r41 = convert8To4(colors[0]);
            int g41 = convert8To4(colors[1]);
            int b41 = convert8To4(colors[2]);
            int r42 = convert8To4(colors[3]);
            int g42 = convert8To4(colors[4]);
            int b42 = convert8To4(colors[5]);
            r1 = convert4To8(r41);
            g1 = convert4To8(g41);
            b1 = convert4To8(b41);
            r2 = convert4To8(r42);
            g2 = convert4To8(g42);
            b2 = convert4To8(b42);
            c.high |= (r41 << 28) | (r42 << 24) | (g41 << 20) | (g42 << 16) | (b41 << 12) | (b42 << 8);
        }
        baseColors[0] = r1 & 0xff;
        baseColors[1] = g1 & 0xff;
        baseColors[2] = b1 & 0xff;
        baseColors[3] = r2 & 0xff;
        baseColors[4] = g2 & 0xff;
        baseColors[5] = b2 & 0xff;
    }

    private static void encodeBlockHelper(int[] in, int inMask, int[] colors, Compressed c, boolean flipped) {
        c.score = 0xffffffffL;
        c.high = flipped ? 1 : 0;
        c.low = 0;
        int[] baseColors = new int[6];
        encodeBaseColors(baseColors, colors, c);
        int originalHigh = c.high;
        Compressed temp = new Compressed();
        for (int i = 0; i < 8; i++) {
            temp.score = 0;
            temp.high = originalHigh | (i << 5);
            temp.low = 0;
            encodeSubblockHelper(in, inMask, temp, flipped, false, baseColors, 0, i * 4);
            takeBest(c, temp);
        }
        Compressed firstHalf = new Compressed();
        firstHalf.set(c);
        for (int i = 0; i < 8; i++) {
            temp.score = firstHalf.score;
            temp.high = firstHalf.high | (i << 2);
            temp.low = firstHalf.low;
            encodeSubblockHelper(in, inMask, temp, flipped, true, baseColors, 3, i * 4);
            if (i == 0) c.set(temp);
            else takeBest(c, temp);
        }
    }

    /** 4 x 4 R, G, B pixels (those in the mask) into an encoded block's 8 bytes */
    private static int[] encodeBlock(int[] in, int inMask) {
        int[] colors = new int[6], flippedColors = new int[6];
        averageColorsSubblock(in, inMask, colors, 0, false, false);
        averageColorsSubblock(in, inMask, colors, 3, false, true);
        averageColorsSubblock(in, inMask, flippedColors, 0, true, false);
        averageColorsSubblock(in, inMask, flippedColors, 3, true, true);
        Compressed a = new Compressed(), b = new Compressed();
        encodeBlockHelper(in, inMask, colors, a, false);
        encodeBlockHelper(in, inMask, flippedColors, b, true);
        takeBest(a, b);
        return new int[] {
            (a.high >>> 24) & 0xff, (a.high >>> 16) & 0xff, (a.high >>> 8) & 0xff, a.high & 0xff,
            (a.low >>> 24) & 0xff, (a.low >>> 16) & 0xff, (a.low >>> 8) & 0xff, a.low & 0xff };
    }
}

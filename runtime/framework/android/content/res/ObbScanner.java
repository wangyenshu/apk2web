// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: the footer of an Opaque Binary Blob,
// read as androidfw's ObbFile reads it.
package android.content.res;

import java.io.File;
import java.io.IOException;

/** Class to scan Opaque Binary Blob (OBB) files. */
public class ObbScanner {
    private static final int SIGNATURE = 0x01059983, SIG_VERSION = 1, FOOTER_MIN_SIZE = 33, FOOTER_TAG_SIZE = 8;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ObbScanner(a2w.Hidden hidden) { }
    private ObbScanner() { }

    /** Scan a file for OBB information. */
    public static ObbInfo getObbInfo(String filePath) throws IOException {
        if (filePath == null) throw new IllegalArgumentException("file path cannot be null");
        final File obbFile = new File(filePath);
        if (!obbFile.exists()) throw new IllegalArgumentException("OBB file does not exist: " + filePath);
        ObbInfo obbInfo = new ObbInfo();
        obbInfo.filename = obbFile.getCanonicalPath();
        read(obbFile, obbInfo);
        return obbInfo;
    }

    private static int u32(byte[] b, int off) {
        return (b[off] & 0xff) | (b[off + 1] & 0xff) << 8 | (b[off + 2] & 0xff) << 16 | (b[off + 3] & 0xff) << 24;
    }

    private static void read(File file, ObbInfo info) throws IOException {
        try (a2w.jdk.io.RandomAccessFile f = new a2w.jdk.io.RandomAccessFile(file, "r")) {
            long len = f.length();
            if (len < FOOTER_MIN_SIZE) throw new IOException("Could not read OBB file");
            byte[] tag = new byte[FOOTER_TAG_SIZE];
            f.seek(len - FOOTER_TAG_SIZE);
            f.readFully(tag);
            int footerSize = u32(tag, 0);
            if (u32(tag, 4) != SIGNATURE || footerSize < FOOTER_MIN_SIZE - FOOTER_TAG_SIZE || footerSize > 32768 || footerSize > len - FOOTER_TAG_SIZE) {
                throw new IOException("Could not read OBB file");
            }
            byte[] footer = new byte[footerSize];
            f.seek(len - FOOTER_TAG_SIZE - footerSize);
            f.readFully(footer);
            if (u32(footer, 0) != SIG_VERSION) throw new IOException("Could not read OBB file");
            info.version = u32(footer, 4);
            info.flags = u32(footer, 8);
            info.salt = java.util.Arrays.copyOfRange(footer, 12, 20);
            int nameLen = u32(footer, 20);
            if (nameLen <= 0 || nameLen > footerSize - 24) throw new IOException("Could not read OBB file");
            info.packageName = new String(footer, 24, nameLen, java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}

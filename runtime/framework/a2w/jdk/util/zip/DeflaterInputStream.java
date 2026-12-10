package a2w.jdk.util.zip;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.Deflater;

/** java.util.zip.DeflaterInputStream (TeaVM has none): reads the "deflate" compression of an input stream. */
public class DeflaterInputStream extends FilterInputStream {
    protected final Deflater def;
    protected final byte[] buf;
    private final byte[] rbuf = new byte[1];
    private boolean usesDefaultDeflater = false;
    private boolean reachEOF = false;

    private void ensureOpen() throws IOException {
        if (in == null) throw new IOException("Stream closed");
    }

    public DeflaterInputStream(InputStream in) {
        this(in, new Deflater());
        usesDefaultDeflater = true;
    }

    public DeflaterInputStream(InputStream in, Deflater defl) {
        this(in, defl, 512);
    }

    public DeflaterInputStream(InputStream in, Deflater defl, int bufLen) {
        super(in);
        if (in == null) throw new NullPointerException("Null input");
        if (defl == null) throw new NullPointerException("Null deflater");
        if (bufLen < 1) throw new IllegalArgumentException("Buffer size < 1");
        def = defl;
        buf = new byte[bufLen];
    }

    @Override
    public void close() throws IOException {
        if (in != null) {
            try {
                if (usesDefaultDeflater) def.end();
                in.close();
            } finally {
                in = null;
            }
        }
    }

    @Override
    public int read() throws IOException {
        int len = read(rbuf, 0, 1);
        if (len <= 0) return -1;
        return (rbuf[0] & 0xFF);
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        ensureOpen();
        if (b == null) throw new NullPointerException("Null buffer for read");
        if (off < 0 || len < 0 || len > b.length - off) throw new IndexOutOfBoundsException();
        if (len == 0) return 0;
        int cnt = 0;
        while (len > 0 && !def.finished()) {
            int n;
            if (def.needsInput()) {
                n = in.read(buf, 0, buf.length);
                if (n < 0) {
                    def.finish();
                } else if (n > 0) {
                    def.setInput(buf, 0, n);
                }
            }
            n = def.deflate(b, off, len);
            cnt += n;
            off += n;
            len -= n;
        }
        if (cnt == 0 && def.finished()) {
            reachEOF = true;
            cnt = -1;
        }
        return cnt;
    }

    @Override
    public long skip(long n) throws IOException {
        if (n < 0) throw new IllegalArgumentException("negative skip length");
        ensureOpen();
        int total = (int) Math.min(n, Integer.MAX_VALUE);
        long cnt = 0;
        byte[] skip = new byte[512];
        while (total > 0) {
            int len = read(skip, 0, Math.min(total, skip.length));
            if (len < 0) break;
            cnt += len;
            total -= len;
        }
        return cnt;
    }

    @Override
    public int available() throws IOException {
        ensureOpen();
        return reachEOF ? 0 : 1;
    }

    @Override
    public boolean markSupported() {
        return false;
    }

    @Override
    public void mark(int limit) {}

    @Override
    public void reset() throws IOException {
        throw new IOException("mark/reset not supported");
    }
}

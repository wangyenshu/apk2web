package a2w.jdk.util.logging;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashSet;

/**
 * java.util.logging.FileHandler: records written to a file, or to a rotating set of files, named by a pattern
 * ("%t" the temporary directory, "%h" user.home, "%g" the generation, "%u" a number making the name unique, "%%"),
 * with a lock file "NAME.lck" held while the handler is open, as the JDK does.
 */
public class FileHandler extends StreamHandler {
    private static final int MAX_LOCKS = 100;
    private static final HashSet<String> locks = new HashSet<>();

    private MeteredStream meter;
    private boolean append;
    private long limit;
    private int count;
    private String pattern;
    private String lockFileName;
    private File[] files;

    private static final class MeteredStream extends OutputStream {
        final OutputStream out;
        long written;

        MeteredStream(OutputStream out, long written) {
            this.out = out;
            this.written = written;
        }

        @Override public void write(int b) throws IOException { out.write(b); written++; }
        @Override public void write(byte[] buff) throws IOException { out.write(buff); written += buff.length; }
        @Override public void write(byte[] buff, int off, int len) throws IOException { out.write(buff, off, len); written += len; }
        @Override public void flush() throws IOException { out.flush(); }
        @Override public void close() throws IOException { out.close(); }
    }

    public FileHandler() throws IOException, SecurityException {
        this(null, -1, -1, null);
    }

    public FileHandler(String pattern) throws IOException, SecurityException {
        this(checkPattern(pattern), 0, 1, Boolean.FALSE);
    }

    public FileHandler(String pattern, boolean append) throws IOException, SecurityException {
        this(checkPattern(pattern), 0, 1, Boolean.valueOf(append));
    }

    public FileHandler(String pattern, int limit, int count) throws IOException, SecurityException {
        this(checkPattern(pattern), (long) checkLimit(limit), checkCount(count), Boolean.FALSE);
    }

    public FileHandler(String pattern, int limit, int count, boolean append) throws IOException, SecurityException {
        this(checkPattern(pattern), (long) checkLimit(limit), checkCount(count), Boolean.valueOf(append));
    }

    public FileHandler(String pattern, long limit, int count, boolean append) throws IOException {
        this(checkPattern(pattern), checkLimit(limit), checkCount(count), Boolean.valueOf(append));
    }

    private FileHandler(String pattern, long limit, int count, Boolean append) throws IOException {
        super("java.util.logging.FileHandler", Level.ALL, new XMLFormatter(), null);
        LogManager manager = LogManager.getLogManager();
        String cname = "java.util.logging.FileHandler";
        this.pattern = pattern != null ? pattern : stringProperty(manager.getProperty(cname + ".pattern"), "%h/java%u.log");
        this.limit = limit >= 0 ? limit : Math.max(0, LogManager.longProperty(manager.getProperty(cname + ".limit"), 0));
        this.count = count >= 1 ? count : Math.max(1, LogManager.intProperty(manager.getProperty(cname + ".count"), 1));
        this.append = append != null ? append : "true".equalsIgnoreCase(String.valueOf(manager.getProperty(cname + ".append")).trim());
        openFiles();
    }

    private static String stringProperty(String v, String def) {
        return v == null ? def : v.trim();
    }

    private static String checkPattern(String pattern) {
        if (pattern.length() < 1) throw new IllegalArgumentException(); // NPE for null, as the JDK
        return pattern;
    }

    private static long checkLimit(long limit) {
        if (limit < 0) throw new IllegalArgumentException();
        return limit;
    }

    private static int checkCount(int count) {
        if (count < 1) throw new IllegalArgumentException();
        return count;
    }

    private void openFiles() throws IOException {
        if (count < 1) throw new IllegalArgumentException("file count = " + count);
        if (limit < 0) limit = 0;
        int unique = -1;
        for (;;) {
            unique++;
            if (unique > MAX_LOCKS) throw new IOException("Couldn't get lock for " + pattern);
            lockFileName = generate(pattern, 0, unique).toString() + ".lck";
            synchronized (locks) {
                if (locks.contains(lockFileName)) continue;
                File lock = new File(lockFileName);
                File dir = lock.getAbsoluteFile().getParentFile();
                if (dir != null && !dir.isDirectory()) {
                    throw new IOException("Directory " + dir + " does not exist or is not a directory");
                }
                if (lock.exists() && !lock.delete()) continue; // a stale lock of an earlier run
                try {
                    new FileOutputStream(lock).close();
                } catch (IOException e) {
                    throw new IOException("Couldn't get lock for " + pattern + ": " + e.getMessage());
                }
                locks.add(lockFileName);
                break;
            }
        }
        files = new File[count];
        for (int i = 0; i < count; i++) files[i] = generate(pattern, i, unique);
        if (append) open(files[0], true);
        else rotate();
    }

    private void open(File fname, boolean append) throws IOException {
        long len = 0;
        if (append) len = fname.length();
        OutputStream fout = new FileOutputStream(fname.toString(), append);
        meter = new MeteredStream(new BufferedOutputStream(fout), len);
        setOutputStream(meter);
    }

    private File generate(String pattern, int generation, int unique) throws IOException {
        StringBuilder word = new StringBuilder();
        File file = null;
        boolean sawg = false, sawu = false;
        int ix = 0;
        while (ix < pattern.length()) {
            char ch = pattern.charAt(ix);
            ix++;
            char ch2 = ix < pattern.length() ? Character.toLowerCase(pattern.charAt(ix)) : 0;
            if (ch == '/') {
                file = file == null ? new File(word.length() == 0 ? "/" : word.toString()) : new File(file, word.toString());
                word.setLength(0);
                continue;
            } else if (ch == '%') {
                if (ch2 == 't') {
                    String tmpDir = System.getProperty("java.io.tmpdir");
                    if (tmpDir == null) tmpDir = System.getProperty("user.home");
                    file = new File(tmpDir);
                    ix++;
                    word.setLength(0);
                    continue;
                } else if (ch2 == 'h') {
                    file = new File(System.getProperty("user.home", ""));
                    ix++;
                    word.setLength(0);
                    continue;
                } else if (ch2 == 'g') {
                    word.append(generation);
                    sawg = true;
                    ix++;
                    continue;
                } else if (ch2 == 'u') {
                    word.append(unique);
                    sawu = true;
                    ix++;
                    continue;
                } else if (ch2 == '%') {
                    word.append('%');
                    ix++;
                    continue;
                }
            }
            word.append(ch);
        }
        if (count > 1 && !sawg) word.append('.').append(generation);
        if (unique > 0 && !sawu) word.append('.').append(unique);
        if (word.length() > 0) file = file == null ? new File(word.toString()) : new File(file, word.toString());
        return file;
    }

    private synchronized void rotate() {
        Level oldLevel = getLevel();
        setLevel(Level.OFF);
        super.close();
        for (int i = count - 2; i >= 0; i--) {
            File f1 = files[i], f2 = files[i + 1];
            if (f1.exists()) {
                if (f2.exists()) f2.delete();
                f1.renameTo(f2);
            }
        }
        try {
            open(files[0], false);
        } catch (IOException ix) {
            reportError(null, ix, ErrorManager.OPEN_FAILURE);
        }
        setLevel(oldLevel);
    }

    @Override
    public synchronized void publish(LogRecord record) {
        if (!isLoggable(record)) return;
        super.publish(record);
        flush();
        if (limit > 0 && (meter.written >= limit || meter.written < 0)) rotate();
    }

    @Override
    public synchronized void close() throws SecurityException {
        super.close();
        if (lockFileName == null) return;
        new File(lockFileName).delete();
        synchronized (locks) {
            locks.remove(lockFileName);
        }
        lockFileName = null;
    }
}

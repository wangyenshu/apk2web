package a2w.jdk.util.logging;

/** java.util.logging.MemoryHandler: a ring of records, pushed to its target when one reaches the push level. */
public class MemoryHandler extends Handler {
    private static final int DEFAULT_SIZE = 1000;
    private volatile Level pushLevel;
    private int size;
    private Handler target;
    private LogRecord[] buffer;
    int start, count;

    public MemoryHandler() {
        configure("java.util.logging.MemoryHandler", Level.ALL, new SimpleFormatter());
        LogManager manager = LogManager.getLogManager();
        String cname = "java.util.logging.MemoryHandler";
        Level p = Level.findLevel(manager.getProperty(cname + ".push"));
        pushLevel = p != null ? p : Level.SEVERE;
        size = LogManager.intProperty(manager.getProperty(cname + ".size"), DEFAULT_SIZE);
        if (size <= 0) size = DEFAULT_SIZE;
        String targetName = manager.getProperty(cname + ".target");
        if (targetName == null) {
            throw new RuntimeException("The handler " + getClass().getName() + " does not specify a target");
        }
        target = LogManager.newHandler(targetName.trim());
        if (target == null) throw new RuntimeException("MemoryHandler can't load handler target \"" + targetName + "\"");
        init();
    }

    public MemoryHandler(Handler target, int size, Level pushLevel) {
        if (target == null || pushLevel == null) throw new NullPointerException();
        if (size <= 0) throw new IllegalArgumentException("size = " + size);
        configure("java.util.logging.MemoryHandler", Level.ALL, new SimpleFormatter());
        this.pushLevel = pushLevel;
        this.target = target;
        this.size = size;
        init();
    }

    private void init() {
        buffer = new LogRecord[size];
        start = 0;
        count = 0;
    }

    @Override
    public synchronized void publish(LogRecord record) {
        if (!isLoggable(record)) return;
        int ix = (start + count) % buffer.length;
        buffer[ix] = record;
        if (count < buffer.length) {
            count++;
        } else {
            start++;
            start %= buffer.length;
        }
        if (record.getLevel().intValue() >= pushLevel.intValue()) push();
    }

    public synchronized void push() {
        for (int i = 0; i < count; i++) {
            int ix = (start + i) % buffer.length;
            target.publish(buffer[ix]);
        }
        start = 0;
        count = 0;
    }

    @Override
    public void flush() {
        target.flush();
    }

    @Override
    public void close() throws SecurityException {
        target.close();
        setLevel(Level.OFF);
    }

    public synchronized void setPushLevel(Level newLevel) throws SecurityException {
        if (newLevel == null) throw new NullPointerException();
        pushLevel = newLevel;
    }

    public Level getPushLevel() {
        return pushLevel;
    }

    @Override
    public boolean isLoggable(LogRecord record) {
        return super.isLoggable(record);
    }
}

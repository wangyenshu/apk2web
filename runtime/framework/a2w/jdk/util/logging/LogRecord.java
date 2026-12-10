package a2w.jdk.util.logging;

import java.time.Instant;
import a2w.jdk.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicLong;

/** java.util.logging.LogRecord (replacing TeaVM's): one logging request; its caller is found from the stack trace when the page gives one (else null, and formatters show the logger's name). */
public class LogRecord implements java.io.Serializable {
    private static final AtomicLong globalSequenceNumber = new AtomicLong(0);
    private static final int MIN_SEQUENTIAL_THREAD_ID = Integer.MAX_VALUE / 2;

    private Level level;
    private long sequenceNumber;
    private String sourceClassName;
    private String sourceMethodName;
    private String message;
    private int threadID;
    private long longThreadID;
    private Instant instant;
    private Throwable thrown;
    private String loggerName;
    private String resourceBundleName;
    private transient boolean needToInferCaller;
    private transient Object[] parameters;
    private transient ResourceBundle resourceBundle;

    public LogRecord(Level level, String msg) {
        if (level == null) throw new NullPointerException();
        this.level = level;
        message = msg;
        sequenceNumber = globalSequenceNumber.getAndIncrement();
        long id = Thread.currentThread().getId();
        longThreadID = id;
        threadID = shortThreadID(id);
        instant = Instant.ofEpochMilli(System.currentTimeMillis());
        needToInferCaller = true;
    }

    private static int shortThreadID(long id) {
        if (id >= 0 && id <= Integer.MAX_VALUE) return (int) id;
        return MIN_SEQUENTIAL_THREAD_ID + (int) ((id ^ (id >>> 32)) & (Integer.MAX_VALUE / 2));
    }

    public String getLoggerName() { return loggerName; }
    public void setLoggerName(String name) { loggerName = name; }
    public ResourceBundle getResourceBundle() { return resourceBundle; }
    public void setResourceBundle(ResourceBundle bundle) { resourceBundle = bundle; }
    public String getResourceBundleName() { return resourceBundleName; }
    public void setResourceBundleName(String name) { resourceBundleName = name; }
    public Level getLevel() { return level; }

    public void setLevel(Level level) {
        if (level == null) throw new NullPointerException();
        this.level = level;
    }

    public long getSequenceNumber() { return sequenceNumber; }
    public void setSequenceNumber(long seq) { sequenceNumber = seq; }

    public String getSourceClassName() {
        if (needToInferCaller) inferCaller();
        return sourceClassName;
    }

    public void setSourceClassName(String sourceClassName) {
        this.sourceClassName = sourceClassName;
        needToInferCaller = false;
    }

    public String getSourceMethodName() {
        if (needToInferCaller) inferCaller();
        return sourceMethodName;
    }

    public void setSourceMethodName(String sourceMethodName) {
        this.sourceMethodName = sourceMethodName;
        needToInferCaller = false;
    }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Object[] getParameters() { return parameters; }
    public void setParameters(Object[] parameters) { this.parameters = parameters; }
    public int getThreadID() { return threadID; }

    public void setThreadID(int threadID) {
        this.threadID = threadID;
        longThreadID = threadID;
    }

    public long getLongThreadID() { return longThreadID; }

    public LogRecord setLongThreadID(long longThreadID) {
        threadID = shortThreadID(longThreadID);
        this.longThreadID = longThreadID;
        return this;
    }

    public long getMillis() { return instant.toEpochMilli(); }

    @Deprecated
    public void setMillis(long millis) { instant = Instant.ofEpochMilli(millis); }

    public Instant getInstant() { return instant; }

    public void setInstant(Instant instant) {
        instant.toEpochMilli(); // NPE or ArithmeticException as the JDK
        this.instant = instant;
    }

    public Throwable getThrown() { return thrown; }
    public void setThrown(Throwable thrown) { this.thrown = thrown; }

    /** the first frame of the stack outside the logging classes */
    private void inferCaller() {
        needToInferCaller = false;
        StackTraceElement[] stack;
        try {
            stack = new Throwable().getStackTrace();
        } catch (RuntimeException e) {
            return;
        }
        if (stack == null) return;
        boolean lookingForLogger = true;
        for (StackTraceElement frame : stack) {
            String cname = frame.getClassName();
            if (cname == null) continue;
            boolean isLoggerImpl = cname.equals("java.util.logging.Logger") || cname.equals("a2w.jdk.util.logging.Logger");
            if (lookingForLogger) {
                if (isLoggerImpl) lookingForLogger = false;
            } else if (!isLoggerImpl && !cname.startsWith("java.lang.reflect.") && !cname.startsWith("sun.reflect.")) {
                setSourceClassName(cname);
                setSourceMethodName(frame.getMethodName());
                return;
            }
        }
    }
}

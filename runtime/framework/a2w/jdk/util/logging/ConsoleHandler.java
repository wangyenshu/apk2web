package a2w.jdk.util.logging;

/** java.util.logging.ConsoleHandler: records on System.err (logcat's "System.err"), flushed after each one. */
public class ConsoleHandler extends StreamHandler {
    public ConsoleHandler() {
        super("java.util.logging.ConsoleHandler", Level.INFO, new SimpleFormatter(), System.err);
    }

    @Override
    public void publish(LogRecord record) {
        super.publish(record);
        flush();
    }

    @Override
    public void close() {
        flush();
    }
}

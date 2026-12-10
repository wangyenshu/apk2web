package a2w.jdk.util.logging;

/** java.util.logging.Filter: which records a logger or handler takes. */
@FunctionalInterface
public interface Filter {
    boolean isLoggable(LogRecord record);
}

package a2w.jdk.util.logging;

/** java.util.logging.LoggingMXBean: the logging facility's management interface. */
public interface LoggingMXBean {
    java.util.List<String> getLoggerNames();
    String getLoggerLevel(String loggerName);
    void setLoggerLevel(String loggerName, String levelName);
    String getParentLoggerName(String loggerName);
}

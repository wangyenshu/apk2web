package a2w.jdk.util.logging;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * java.util.logging.LogManager (replacing TeaVM's): the named loggers and the logging properties. At start the root
 * logger has Android's handler to logcat at level INFO and "org.apache" is at WARNING, as RuntimeInit's AndroidConfig
 * leaves it; readConfiguration() reads the JDK's logging.properties (or java.util.logging.config.file). Handlers and
 * formatters named in properties are made for the JDK's own classes and Android's AndroidHandler (there is no
 * reflection to make other classes).
 */
public class LogManager {
    public static final String LOGGING_MXBEAN_NAME = "java.util.logging:type=Logging";
    static final Object treeLock = new Object();
    private static final String DEFAULT_PROPERTIES =
        "handlers= java.util.logging.ConsoleHandler\n"
        + ".level= INFO\n"
        + "java.util.logging.FileHandler.pattern = %h/java%u.log\n"
        + "java.util.logging.FileHandler.limit = 50000\n"
        + "java.util.logging.FileHandler.count = 1\n"
        + "java.util.logging.FileHandler.formatter = java.util.logging.XMLFormatter\n"
        + "java.util.logging.ConsoleHandler.level = INFO\n"
        + "java.util.logging.ConsoleHandler.formatter = java.util.logging.SimpleFormatter\n"
        + "com.xyz.foo.level = SEVERE\n";

    private static LogManager manager;
    private static LoggingMXBean loggingMXBean;

    private volatile Properties props = new Properties();
    private final LinkedHashMap<String, Logger> loggers = new LinkedHashMap<>();
    private final ArrayList<Runnable> listeners = new ArrayList<>();
    Logger rootLogger;
    private boolean globalHandlersInitialized = true;
    private boolean initializing;

    protected LogManager() {}

    public static LogManager getLogManager() {
        synchronized (treeLock) {
            if (manager == null) {
                manager = new LogManager();
                manager.initialize();
            }
            return manager;
        }
    }

    private void initialize() {
        initializing = true;
        rootLogger = new Logger("", null);
        rootLogger.setLevel(Level.INFO);
        loggers.put("", rootLogger);
        addLogger(Logger.global);
        // RuntimeInit: LogManager.reset() and new AndroidConfig()
        rootLogger.addHandler(new com.android.internal.logging.AndroidHandler());
        demandLogger("org.apache", null).setLevel(Level.WARNING);
        initializing = false;
    }

    Logger demandLogger(String name, String resourceBundleName) {
        if (name == null) throw new NullPointerException();
        synchronized (treeLock) {
            Logger result = getLogger(name);
            if (result == null) {
                Logger newLogger = new Logger(name, resourceBundleName);
                if (addLogger(newLogger)) return newLogger;
                result = getLogger(name);
            }
            if (resourceBundleName != null) {
                String rb = result.getResourceBundleName();
                if (rb == null) {
                    // as setupResourceInfo
                    Logger probe = new Logger(null, resourceBundleName);
                    result.setResourceBundle(probe.getResourceBundle());
                } else if (!rb.equals(resourceBundleName)) {
                    throw new IllegalArgumentException(rb + " != " + resourceBundleName);
                }
            }
            return result;
        }
    }

    public boolean addLogger(Logger logger) {
        String name = logger.getName();
        if (name == null) throw new NullPointerException();
        synchronized (treeLock) {
            if (loggers.containsKey(name)) return false;
            loggers.put(name, logger);
            Level level = Level.findLevel(getProperty(name + ".level"));
            if (level != null) logger.setLevel(level);
            String useParent = getProperty(name + ".useParentHandlers");
            if (useParent != null) logger.setUseParentHandlers(booleanValue(useParent, true));
            for (Handler h : newHandlers(getProperty(name + ".handlers"))) logger.addHandler(h);
            logger.doSetParent(nearestAncestor(name));
            // the loggers below this one now inherit from it
            for (Logger l : loggers.values()) {
                String n = l.getName();
                if (l != logger && n.startsWith(name + ".")) {
                    Logger p = nearestAncestor(n);
                    if (p != l.getParent()) l.doSetParent(p);
                }
            }
            return true;
        }
    }

    private Logger nearestAncestor(String name) {
        if (name.isEmpty()) return null;
        for (int ix = name.lastIndexOf('.'); ix > 0; ix = name.lastIndexOf('.', ix - 1)) {
            Logger l = loggers.get(name.substring(0, ix));
            if (l != null) return l;
        }
        return rootLogger;
    }

    public Logger getLogger(String name) {
        synchronized (treeLock) {
            return loggers.get(name);
        }
    }

    public Enumeration<String> getLoggerNames() {
        synchronized (treeLock) {
            return Collections.enumeration(new ArrayList<>(loggers.keySet()));
        }
    }

    public void readConfiguration() throws IOException, SecurityException {
        checkPermission();
        String fname = System.getProperty("java.util.logging.config.file");
        if (fname != null) {
            try (InputStream in = new FileInputStream(fname)) {
                readConfiguration(in);
            }
            return;
        }
        readConfiguration(new ByteArrayInputStream(DEFAULT_PROPERTIES.getBytes("ISO-8859-1")));
    }

    public void reset() throws SecurityException {
        checkPermission();
        synchronized (treeLock) {
            props = new Properties();
            globalHandlersInitialized = true;
            for (Logger logger : new ArrayList<>(loggers.values())) resetLogger(logger);
        }
    }

    private void resetLogger(Logger logger) {
        for (Handler h : logger.handlersNow()) {
            logger.removeHandler(h);
            try {
                h.close();
            } catch (Exception ex) {
                // ignore
            }
        }
        if (logger == rootLogger) logger.setLevel(Level.INFO);
        else logger.setLevel(null);
    }

    public void readConfiguration(InputStream ins) throws IOException, SecurityException {
        checkPermission();
        reset();
        Properties p = new Properties();
        p.load(ins);
        synchronized (treeLock) {
            props = p;
            globalHandlersInitialized = false;
            for (Logger logger : loggers.values()) applyLoggerProperties(logger, false);
        }
        firePropertyChange();
        invokeConfigurationListeners();
    }

    /** listeners told when the configuration is read (once per time added) */
    private final List<a2w.jdk.beans.PropertyChangeListener> propertyListeners = new ArrayList<>();

    public void addPropertyChangeListener(a2w.jdk.beans.PropertyChangeListener l) throws SecurityException {
        if (l == null) throw new NullPointerException();
        checkPermission();
        synchronized (propertyListeners) { propertyListeners.add(l); }
    }

    public void removePropertyChangeListener(a2w.jdk.beans.PropertyChangeListener l) throws SecurityException {
        checkPermission();
        if (l == null) return;
        synchronized (propertyListeners) { propertyListeners.remove(l); }
    }

    private void firePropertyChange() {
        List<a2w.jdk.beans.PropertyChangeListener> ls;
        synchronized (propertyListeners) { ls = new ArrayList<>(propertyListeners); }
        if (ls.isEmpty()) return;
        a2w.jdk.beans.PropertyChangeEvent ev = new a2w.jdk.beans.PropertyChangeEvent(LogManager.class, null, null, null);
        for (a2w.jdk.beans.PropertyChangeListener l : ls) l.propertyChange(ev);
    }

    private void applyLoggerProperties(Logger logger, boolean handlersToo) {
        String name = logger.getName();
        Level level = Level.findLevel(getProperty(name.isEmpty() ? ".level" : name + ".level"));
        if (level != null) logger.setLevel(level);
        String useParent = getProperty(name + ".useParentHandlers");
        if (useParent != null) logger.setUseParentHandlers(booleanValue(useParent, true));
        if (!name.isEmpty()) for (Handler h : newHandlers(getProperty(name + ".handlers"))) logger.addHandler(h);
    }

    /** the root's handlers from the "handlers" property, made when the root is first used after a configuration */
    void initializeGlobalHandlers() {
        synchronized (treeLock) {
            if (globalHandlersInitialized || initializing) return;
            globalHandlersInitialized = true;
            for (Handler h : newHandlers(getProperty("handlers"))) rootLogger.addHandler(h);
        }
    }

    public void updateConfiguration(Function<String, BiFunction<String, String, String>> mapper) throws IOException {
        checkPermission();
        String fname = System.getProperty("java.util.logging.config.file");
        if (fname != null) {
            try (InputStream in = new FileInputStream(fname)) {
                updateConfiguration(in, mapper);
            }
            return;
        }
        updateConfiguration(new ByteArrayInputStream(DEFAULT_PROPERTIES.getBytes("ISO-8859-1")), mapper);
    }

    public void updateConfiguration(InputStream ins, Function<String, BiFunction<String, String, String>> mapper)
            throws IOException {
        checkPermission();
        Properties next = new Properties();
        next.load(ins);
        Function<String, BiFunction<String, String, String>> m =
            mapper != null ? mapper : k -> (o, n) -> n;
        Properties previous = props;
        Set<String> keys = new TreeSet<>(previous.stringPropertyNames());
        keys.addAll(next.stringPropertyNames());
        Properties result = new Properties();
        Set<String> changed = new HashSet<>();
        for (String k : keys) {
            String o = previous.getProperty(k), n = next.getProperty(k);
            String v = m.apply(k).apply(o, n);
            if (v != null) result.setProperty(k, v);
            if (v == null ? o != null : !v.equals(o)) changed.add(k);
        }
        synchronized (treeLock) {
            props = result;
            for (String k : changed) {
                if (k.equals("handlers")) {
                    for (Handler h : rootLogger.handlersNow()) {
                        rootLogger.removeHandler(h);
                        h.close();
                    }
                    globalHandlersInitialized = false;
                    continue;
                }
                String loggerName = null, what = null;
                for (String suffix : new String[] {".level", ".handlers", ".useParentHandlers"}) {
                    if (k.endsWith(suffix)) {
                        loggerName = k.substring(0, k.length() - suffix.length());
                        what = suffix;
                    }
                }
                if (loggerName == null) continue;
                Logger logger = loggers.get(loggerName);
                if (logger == null) continue;
                String v = result.getProperty(k);
                if (what.equals(".level")) {
                    logger.setLevel(v == null ? null : Level.findLevel(v));
                } else if (what.equals(".useParentHandlers")) {
                    logger.setUseParentHandlers(booleanValue(v, true));
                } else {
                    for (Handler h : logger.handlersNow()) {
                        logger.removeHandler(h);
                        h.close();
                    }
                    for (Handler h : newHandlers(v)) logger.addHandler(h);
                }
            }
        }
        invokeConfigurationListeners();
    }

    public String getProperty(String name) {
        return props.getProperty(name);
    }

    public void checkAccess() throws SecurityException {}

    private void checkPermission() {}

    public static synchronized LoggingMXBean getLoggingMXBean() {
        if (loggingMXBean == null) {
            loggingMXBean = new LoggingMXBean() {
                @Override
                public List<String> getLoggerNames() {
                    return Collections.list(getLogManager().getLoggerNames());
                }

                @Override
                public String getLoggerLevel(String loggerName) {
                    Logger l = getLogManager().getLogger(loggerName);
                    if (l == null) return null;
                    Level level = l.getLevel();
                    return level == null ? "" : level.getName();
                }

                @Override
                public void setLoggerLevel(String loggerName, String levelName) {
                    if (loggerName == null) throw new NullPointerException("loggerName is null");
                    Logger logger = getLogManager().getLogger(loggerName);
                    if (logger == null) throw new IllegalArgumentException("Logger " + loggerName + "does not exist");
                    Level level = null;
                    if (levelName != null) {
                        level = Level.findLevel(levelName);
                        if (level == null) throw new IllegalArgumentException("Unknown level \"" + levelName + "\"");
                    }
                    logger.setLevel(level);
                }

                @Override
                public String getParentLoggerName(String loggerName) {
                    Logger l = getLogManager().getLogger(loggerName);
                    if (l == null) return null;
                    Logger p = l.getParent();
                    return p == null ? "" : p.getName();
                }
            };
        }
        return loggingMXBean;
    }

    public LogManager addConfigurationListener(Runnable listener) {
        if (listener == null) throw new NullPointerException();
        synchronized (listeners) {
            listeners.add(listener);
        }
        return this;
    }

    public void removeConfigurationListener(Runnable listener) {
        if (listener == null) throw new NullPointerException();
        synchronized (listeners) {
            listeners.remove(listener);
        }
    }

    private void invokeConfigurationListeners() {
        Runnable[] ls;
        synchronized (listeners) {
            ls = listeners.toArray(new Runnable[0]);
        }
        Throwable t = null;
        for (Runnable r : ls) {
            try {
                r.run();
            } catch (Error | RuntimeException x) {
                if (t == null) t = x;
                else t.addSuppressed(x);
            }
        }
        if (t instanceof Error) throw (Error) t;
        if (t instanceof RuntimeException) throw (RuntimeException) t;
    }

    // ---- property values

    static boolean booleanValue(String v, boolean def) {
        if (v == null) return def;
        v = v.trim().toLowerCase();
        if (v.equals("true") || v.equals("1")) return true;
        if (v.equals("false") || v.equals("0")) return false;
        return def;
    }

    static int intProperty(String v, int def) {
        if (v == null) return def;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    static long longProperty(String v, long def) {
        if (v == null) return def;
        try {
            return Long.parseLong(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** the handlers named (separated by commas or spaces) in a property */
    private static List<Handler> newHandlers(String names) {
        List<Handler> result = new ArrayList<>();
        if (names == null) return result;
        for (String word : names.trim().split("[\\s,]+")) {
            if (word.isEmpty()) continue;
            Handler h = newHandler(word);
            if (h != null) result.add(h);
        }
        return result;
    }

    static Handler newHandler(String className) {
        try {
            switch (className) {
                case "java.util.logging.ConsoleHandler": return new ConsoleHandler();
                case "java.util.logging.StreamHandler": return new StreamHandler();
                case "java.util.logging.FileHandler": return new FileHandler();
                case "java.util.logging.SocketHandler": return new SocketHandler();
                case "java.util.logging.MemoryHandler": return new MemoryHandler();
                case "com.android.internal.logging.AndroidHandler": return new com.android.internal.logging.AndroidHandler();
                default:
                    System.err.println("Can't load log handler \"" + className + "\"");
                    System.err.println(new ClassNotFoundException(className));
                    return null;
            }
        } catch (Exception ex) {
            System.err.println("Can't load log handler \"" + className + "\"");
            System.err.println("" + ex);
            ex.printStackTrace();
            return null;
        }
    }

    static Formatter newFormatter(String className) {
        if (className == null) return null;
        switch (className.trim()) {
            case "java.util.logging.SimpleFormatter": return new SimpleFormatter();
            case "java.util.logging.XMLFormatter": return new XMLFormatter();
            default: return null;
        }
    }
}

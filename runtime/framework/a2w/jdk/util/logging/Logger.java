package a2w.jdk.util.logging;

import java.util.ArrayList;
import java.util.MissingResourceException;
import a2w.jdk.util.ResourceBundle;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * java.util.logging.Logger (replacing TeaVM's): named loggers in LogManager's hierarchy, levels inherited from the
 * nearest ancestor with one, records handed to the handlers of the logger and its ancestors, resource bundles for
 * localized messages. As on Android, the root logger's handler logs to logcat ({@code AndroidHandler}).
 */
public class Logger {
    public static final String GLOBAL_LOGGER_NAME = "global";
    private static final int offValue = Level.OFF.intValue();

    @Deprecated
    public static final Logger global = new Logger(GLOBAL_LOGGER_NAME, null);

    private final String name;
    private final CopyOnWriteArrayList<Handler> handlers = new CopyOnWriteArrayList<>();
    private volatile boolean useParentHandlers = true;
    private volatile Filter filter;
    private volatile Level levelObject;
    private volatile int levelValue = Level.INFO.intValue();
    private volatile Logger parent;
    private final ArrayList<Logger> kids = new ArrayList<>();
    private volatile String resourceBundleName;
    private volatile ResourceBundle catalog;
    boolean anonymous;

    public static final Logger getGlobal() {
        LogManager.getLogManager();
        return global;
    }

    protected Logger(String name, String resourceBundleName) {
        this.name = name;
        if (resourceBundleName != null) setupResourceInfo(resourceBundleName);
    }

    private void setupResourceInfo(String rbName) {
        if (rbName == null) return;
        if (resourceBundleName != null) {
            if (resourceBundleName.equals(rbName)) return;
            throw new IllegalArgumentException(resourceBundleName + " != " + rbName);
        }
        ResourceBundle rb = findResourceBundle(rbName);
        if (rb == null) throw new MissingResourceException("Can't find " + rbName + " bundle", rbName, "");
        resourceBundleName = rbName;
        catalog = rb;
    }

    private static ResourceBundle findResourceBundle(String rbName) {
        if (rbName == null) return null;
        try {
            return ResourceBundle.getBundle(rbName);
        } catch (MissingResourceException e) {
            return null;
        }
    }

    public static Logger getLogger(String name) {
        return LogManager.getLogManager().demandLogger(name, null);
    }

    public static Logger getLogger(String name, String resourceBundleName) {
        return LogManager.getLogManager().demandLogger(name, resourceBundleName);
    }

    public static Logger getAnonymousLogger() {
        return getAnonymousLogger(null);
    }

    public static Logger getAnonymousLogger(String resourceBundleName) {
        LogManager manager = LogManager.getLogManager();
        Logger result = new Logger(null, resourceBundleName);
        result.anonymous = true;
        result.doSetParent(manager.rootLogger);
        return result;
    }

    public ResourceBundle getResourceBundle() { return catalog; }
    public String getResourceBundleName() { return resourceBundleName; }

    public void setFilter(Filter newFilter) throws SecurityException { filter = newFilter; }
    public Filter getFilter() { return filter; }

    public void log(LogRecord record) {
        if (!isLoggable(record.getLevel())) return;
        Filter theFilter = filter;
        if (theFilter != null && !theFilter.isLoggable(record)) return;
        Logger logger = this;
        while (logger != null) {
            for (Handler handler : logger.getHandlers()) handler.publish(record);
            if (!logger.useParentHandlers) break;
            logger = logger.parent;
        }
    }

    private void doLog(LogRecord lr) {
        lr.setLoggerName(name);
        for (Logger target = this; target != null; target = target.parent) {
            if (target.catalog != null) {
                lr.setResourceBundleName(target.resourceBundleName);
                lr.setResourceBundle(target.catalog);
                break;
            }
        }
        log(lr);
    }

    public void log(Level level, String msg) {
        if (!isLoggable(level)) return;
        doLog(new LogRecord(level, msg));
    }

    public void log(Level level, Supplier<String> msgSupplier) {
        if (!isLoggable(level)) return;
        doLog(new LogRecord(level, msgSupplier.get()));
    }

    public void log(Level level, String msg, Object param1) {
        if (!isLoggable(level)) return;
        LogRecord lr = new LogRecord(level, msg);
        lr.setParameters(new Object[] {param1});
        doLog(lr);
    }

    public void log(Level level, String msg, Object[] params) {
        if (!isLoggable(level)) return;
        LogRecord lr = new LogRecord(level, msg);
        lr.setParameters(params);
        doLog(lr);
    }

    public void log(Level level, String msg, Throwable thrown) {
        if (!isLoggable(level)) return;
        LogRecord lr = new LogRecord(level, msg);
        lr.setThrown(thrown);
        doLog(lr);
    }

    public void log(Level level, Throwable thrown, Supplier<String> msgSupplier) {
        if (!isLoggable(level)) return;
        LogRecord lr = new LogRecord(level, msgSupplier.get());
        lr.setThrown(thrown);
        doLog(lr);
    }

    private static LogRecord sourced(Level level, String sourceClass, String sourceMethod, String msg) {
        LogRecord lr = new LogRecord(level, msg);
        lr.setSourceClassName(sourceClass);
        lr.setSourceMethodName(sourceMethod);
        return lr;
    }

    public void logp(Level level, String sourceClass, String sourceMethod, String msg) {
        if (!isLoggable(level)) return;
        doLog(sourced(level, sourceClass, sourceMethod, msg));
    }

    public void logp(Level level, String sourceClass, String sourceMethod, Supplier<String> msgSupplier) {
        if (!isLoggable(level)) return;
        doLog(sourced(level, sourceClass, sourceMethod, msgSupplier.get()));
    }

    public void logp(Level level, String sourceClass, String sourceMethod, String msg, Object param1) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msg);
        lr.setParameters(new Object[] {param1});
        doLog(lr);
    }

    public void logp(Level level, String sourceClass, String sourceMethod, String msg, Object[] params) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msg);
        lr.setParameters(params);
        doLog(lr);
    }

    public void logp(Level level, String sourceClass, String sourceMethod, String msg, Throwable thrown) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msg);
        lr.setThrown(thrown);
        doLog(lr);
    }

    public void logp(Level level, String sourceClass, String sourceMethod, Throwable thrown, Supplier<String> msgSupplier) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msgSupplier.get());
        lr.setThrown(thrown);
        doLog(lr);
    }

    /** a record with a resource bundle of its own, found by name */
    private void doLog(LogRecord lr, String rbname) {
        lr.setLoggerName(name);
        if (rbname != null) {
            lr.setResourceBundleName(rbname);
            lr.setResourceBundle(findResourceBundle(rbname));
        }
        log(lr);
    }

    private void doLog(LogRecord lr, ResourceBundle rb) {
        lr.setLoggerName(name);
        if (rb != null) {
            lr.setResourceBundleName(rb.getBaseBundleName());
            lr.setResourceBundle(rb);
        }
        log(lr);
    }

    @Deprecated
    public void logrb(Level level, String sourceClass, String sourceMethod, String bundleName, String msg) {
        if (!isLoggable(level)) return;
        doLog(sourced(level, sourceClass, sourceMethod, msg), bundleName);
    }

    @Deprecated
    public void logrb(Level level, String sourceClass, String sourceMethod, String bundleName, String msg, Object param1) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msg);
        lr.setParameters(new Object[] {param1});
        doLog(lr, bundleName);
    }

    @Deprecated
    public void logrb(Level level, String sourceClass, String sourceMethod, String bundleName, String msg, Object[] params) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msg);
        lr.setParameters(params);
        doLog(lr, bundleName);
    }

    public void logrb(Level level, String sourceClass, String sourceMethod, ResourceBundle bundle, String msg, Object... params) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msg);
        if (params != null && params.length != 0) lr.setParameters(params);
        doLog(lr, bundle);
    }

    public void logrb(Level level, ResourceBundle bundle, String msg, Object... params) {
        if (!isLoggable(level)) return;
        LogRecord lr = new LogRecord(level, msg);
        if (params != null && params.length != 0) lr.setParameters(params);
        doLog(lr, bundle);
    }

    @Deprecated
    public void logrb(Level level, String sourceClass, String sourceMethod, String bundleName, String msg, Throwable thrown) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msg);
        lr.setThrown(thrown);
        doLog(lr, bundleName);
    }

    public void logrb(Level level, String sourceClass, String sourceMethod, ResourceBundle bundle, String msg, Throwable thrown) {
        if (!isLoggable(level)) return;
        LogRecord lr = sourced(level, sourceClass, sourceMethod, msg);
        lr.setThrown(thrown);
        doLog(lr, bundle);
    }

    public void logrb(Level level, ResourceBundle bundle, String msg, Throwable thrown) {
        if (!isLoggable(level)) return;
        LogRecord lr = new LogRecord(level, msg);
        lr.setThrown(thrown);
        doLog(lr, bundle);
    }

    public void entering(String sourceClass, String sourceMethod) {
        logp(Level.FINER, sourceClass, sourceMethod, "ENTRY");
    }

    public void entering(String sourceClass, String sourceMethod, Object param1) {
        logp(Level.FINER, sourceClass, sourceMethod, "ENTRY {0}", param1);
    }

    public void entering(String sourceClass, String sourceMethod, Object[] params) {
        String msg = "ENTRY";
        if (params == null) {
            logp(Level.FINER, sourceClass, sourceMethod, msg);
            return;
        }
        if (!isLoggable(Level.FINER)) return;
        if (params.length > 0) {
            StringBuilder b = new StringBuilder(msg);
            for (int i = 0; i < params.length; i++) b.append(' ').append('{').append(i).append('}');
            msg = b.toString();
        }
        logp(Level.FINER, sourceClass, sourceMethod, msg, params);
    }

    public void exiting(String sourceClass, String sourceMethod) {
        logp(Level.FINER, sourceClass, sourceMethod, "RETURN");
    }

    public void exiting(String sourceClass, String sourceMethod, Object result) {
        logp(Level.FINER, sourceClass, sourceMethod, "RETURN {0}", result);
    }

    public void throwing(String sourceClass, String sourceMethod, Throwable thrown) {
        if (!isLoggable(Level.FINER)) return;
        LogRecord lr = sourced(Level.FINER, sourceClass, sourceMethod, "THROW");
        lr.setThrown(thrown);
        doLog(lr);
    }

    public void severe(String msg) { log(Level.SEVERE, msg); }
    public void warning(String msg) { log(Level.WARNING, msg); }
    public void info(String msg) { log(Level.INFO, msg); }
    public void config(String msg) { log(Level.CONFIG, msg); }
    public void fine(String msg) { log(Level.FINE, msg); }
    public void finer(String msg) { log(Level.FINER, msg); }
    public void finest(String msg) { log(Level.FINEST, msg); }
    public void severe(Supplier<String> msgSupplier) { log(Level.SEVERE, msgSupplier); }
    public void warning(Supplier<String> msgSupplier) { log(Level.WARNING, msgSupplier); }
    public void info(Supplier<String> msgSupplier) { log(Level.INFO, msgSupplier); }
    public void config(Supplier<String> msgSupplier) { log(Level.CONFIG, msgSupplier); }
    public void fine(Supplier<String> msgSupplier) { log(Level.FINE, msgSupplier); }
    public void finer(Supplier<String> msgSupplier) { log(Level.FINER, msgSupplier); }
    public void finest(Supplier<String> msgSupplier) { log(Level.FINEST, msgSupplier); }

    public void setLevel(Level newLevel) throws SecurityException {
        synchronized (LogManager.treeLock) {
            levelObject = newLevel;
            updateEffectiveLevel();
        }
    }

    public Level getLevel() { return levelObject; }

    public boolean isLoggable(Level level) {
        int levelValue = this.levelValue;
        return level.intValue() >= levelValue && levelValue != offValue;
    }

    public String getName() { return name; }

    public void addHandler(Handler handler) throws SecurityException {
        if (handler == null) throw new NullPointerException();
        handlers.add(handler);
    }

    public void removeHandler(Handler handler) throws SecurityException {
        if (handler == null) return;
        handlers.remove(handler);
    }

    public Handler[] getHandlers() {
        if (this == LogManager.getLogManager().rootLogger) LogManager.getLogManager().initializeGlobalHandlers();
        return handlers.toArray(new Handler[0]);
    }

    /** the handlers without initializing the root's from the configuration (for reset) */
    Handler[] handlersNow() { return handlers.toArray(new Handler[0]); }

    public void setUseParentHandlers(boolean useParentHandlers) { this.useParentHandlers = useParentHandlers; }
    public boolean getUseParentHandlers() { return useParentHandlers; }

    public void setResourceBundle(ResourceBundle bundle) {
        String baseName = bundle.getBaseBundleName(); // NPE for null, as the JDK
        if (baseName == null || baseName.isEmpty()) throw new IllegalArgumentException("resource bundle must have a name");
        synchronized (this) {
            boolean canReplace = resourceBundleName == null || resourceBundleName.equals(baseName);
            if (!canReplace) throw new IllegalArgumentException("can't replace resource bundle");
            resourceBundleName = baseName;
            catalog = bundle;
        }
    }

    public Logger getParent() { return parent; }

    public void setParent(Logger parent) {
        if (parent == null) throw new NullPointerException();
        doSetParent(parent);
    }

    void doSetParent(Logger newParent) {
        synchronized (LogManager.treeLock) {
            if (parent != null) parent.kids.remove(this);
            parent = newParent;
            if (newParent != null) newParent.kids.add(this);
            updateEffectiveLevel();
        }
    }

    void updateEffectiveLevel() {
        int newLevelValue;
        if (levelObject != null) newLevelValue = levelObject.intValue();
        else if (parent != null) newLevelValue = parent.levelValue;
        else newLevelValue = Level.INFO.intValue();
        if (levelValue == newLevelValue) return;
        levelValue = newLevelValue;
        for (Logger kid : new ArrayList<>(kids)) kid.updateEffectiveLevel();
    }
}

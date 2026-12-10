package a2w.jdk.util.logging;

import java.util.ArrayList;
import a2w.jdk.util.ResourceBundle;

/** java.util.logging.Level (replacing TeaVM's): named levels with values, parsed by name or value as the JDK does. */
public class Level implements java.io.Serializable {
    private static final String DEFAULT_BUNDLE = "sun.util.logging.resources.logging";
    private static final ArrayList<Level> KNOWN = new ArrayList<>();

    public static final Level OFF = new Level("OFF", Integer.MAX_VALUE, DEFAULT_BUNDLE);
    public static final Level SEVERE = new Level("SEVERE", 1000, DEFAULT_BUNDLE);
    public static final Level WARNING = new Level("WARNING", 900, DEFAULT_BUNDLE);
    public static final Level INFO = new Level("INFO", 800, DEFAULT_BUNDLE);
    public static final Level CONFIG = new Level("CONFIG", 700, DEFAULT_BUNDLE);
    public static final Level FINE = new Level("FINE", 500, DEFAULT_BUNDLE);
    public static final Level FINER = new Level("FINER", 400, DEFAULT_BUNDLE);
    public static final Level FINEST = new Level("FINEST", 300, DEFAULT_BUNDLE);
    public static final Level ALL = new Level("ALL", Integer.MIN_VALUE, DEFAULT_BUNDLE);

    private final String name;
    private final int value;
    private final String resourceBundleName;
    private transient String localizedLevelName;

    protected Level(String name, int value) {
        this(name, value, null);
    }

    protected Level(String name, int value, String resourceBundleName) {
        if (name == null) throw new NullPointerException();
        this.name = name;
        this.value = value;
        this.resourceBundleName = resourceBundleName;
        synchronized (Level.class) {
            KNOWN.add(this);
        }
    }

    public String getResourceBundleName() { return resourceBundleName; }
    public String getName() { return name; }

    public String getLocalizedName() {
        if (localizedLevelName != null) return localizedLevelName;
        String result = name;
        if (resourceBundleName != null && !resourceBundleName.equals(DEFAULT_BUNDLE)) {
            try {
                result = ResourceBundle.getBundle(resourceBundleName).getString(name);
            } catch (Exception e) {
                result = name;
            }
        }
        return localizedLevelName = result;
    }

    @Override
    public final String toString() { return name; }

    public final int intValue() { return value; }

    public static synchronized Level parse(String name) throws IllegalArgumentException {
        name.length(); // NPE for null, as the JDK
        for (Level l : KNOWN) if (name.equals(l.name)) return l;
        try {
            int x = Integer.parseInt(name);
            for (Level l : KNOWN) if (l.value == x) return l;
            return new Level(name, x);
        } catch (NumberFormatException e) {
            // not a number
        }
        for (Level l : KNOWN) if (name.equals(l.getLocalizedName())) return l;
        throw new IllegalArgumentException("Bad level \"" + name + "\"");
    }

    /** the level of this name or value, or null (LogManager's property values) */
    static synchronized Level findLevel(String name) {
        if (name == null) return null;
        try {
            return parse(name.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public boolean equals(Object ox) {
        return ox instanceof Level && ((Level) ox).value == value;
    }

    @Override
    public int hashCode() { return value; }
}

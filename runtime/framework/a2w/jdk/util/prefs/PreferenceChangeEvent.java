package a2w.jdk.util.prefs;

/** java.util.prefs.PreferenceChangeEvent: a preference was set (newValue) or removed (null). */
public class PreferenceChangeEvent extends java.util.EventObject {
  private final String key, newValue;
  public PreferenceChangeEvent(Preferences node, String key, String newValue) {
    super(node);
    this.key = key;
    this.newValue = newValue;
  }
  public Preferences getNode() { return (Preferences) getSource(); }
  public String getKey() { return key; }
  public String getNewValue() { return newValue; }
}

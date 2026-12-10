package a2w.jdk.util.prefs;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.TreeSet;

/**
 * java.util.prefs.AbstractPreferences: the Preferences contract over five SPI calls, with a cache of child nodes,
 * argument checks and change events (delivered in order on a dispatcher thread).
 */
public abstract class AbstractPreferences extends Preferences {
  private final String name;
  private final String absolutePath;
  final AbstractPreferences parent;
  private final AbstractPreferences root;
  protected boolean newNode = false;
  private final HashMap<String, AbstractPreferences> kidCache = new HashMap<>();
  private boolean removed = false;
  private final ArrayList<PreferenceChangeListener> prefListeners = new ArrayList<>();
  private final ArrayList<NodeChangeListener> nodeListeners = new ArrayList<>();
  protected final Object lock = new Object();

  protected AbstractPreferences(AbstractPreferences parent, String name) {
    if (parent == null) {
      if (!name.equals("")) throw new IllegalArgumentException("Root name '" + name + "' must be \"\"");
      absolutePath = "/";
      root = this;
    } else {
      if (name.indexOf('/') != -1) throw new IllegalArgumentException("Name '" + name + "' contains '/'");
      if (name.equals("")) throw new IllegalArgumentException("Illegal name: empty string");
      root = parent.root;
      absolutePath = parent == root ? "/" + name : parent.absolutePath() + "/" + name;
    }
    this.name = name;
    this.parent = parent;
  }

  public void put(String key, String value) {
    if (key == null || value == null) throw new NullPointerException();
    if (key.length() > MAX_KEY_LENGTH) throw new IllegalArgumentException("Key too long: " + key);
    if (value.length() > MAX_VALUE_LENGTH) throw new IllegalArgumentException("Value too long: " + value);
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      putSpi(key, value);
      enqueuePreferenceChangeEvent(key, value);
    }
  }
  public String get(String key, String def) {
    if (key == null) throw new NullPointerException("Null key");
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      String result = null;
      try { result = getSpi(key); } catch (Exception e) { /* the default */ }
      return result == null ? def : result;
    }
  }
  public void remove(String key) {
    java.util.Objects.requireNonNull(key, "Specified key cannot be null");
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      removeSpi(key);
      enqueuePreferenceChangeEvent(key, null);
    }
  }
  public void clear() throws BackingStoreException {
    synchronized (lock) {
      for (String k : keys()) remove(k);
    }
  }
  public void putInt(String key, int value) { put(key, Integer.toString(value)); }
  public int getInt(String key, int def) {
    try { String v = get(key, null); return v == null ? def : Integer.parseInt(v); } catch (NumberFormatException e) { return def; }
  }
  public void putLong(String key, long value) { put(key, Long.toString(value)); }
  public long getLong(String key, long def) {
    try { String v = get(key, null); return v == null ? def : Long.parseLong(v); } catch (NumberFormatException e) { return def; }
  }
  public void putBoolean(String key, boolean value) { put(key, String.valueOf(value)); }
  public boolean getBoolean(String key, boolean def) {
    String v = get(key, null);
    if (v == null) return def;
    if (v.equalsIgnoreCase("true")) return true;
    if (v.equalsIgnoreCase("false")) return false;
    return def;
  }
  public void putFloat(String key, float value) { put(key, Float.toString(value)); }
  public float getFloat(String key, float def) {
    try { String v = get(key, null); return v == null ? def : Float.parseFloat(v); } catch (NumberFormatException e) { return def; }
  }
  public void putDouble(String key, double value) { put(key, Double.toString(value)); }
  public double getDouble(String key, double def) {
    try { String v = get(key, null); return v == null ? def : Double.parseDouble(v); } catch (NumberFormatException e) { return def; }
  }
  public void putByteArray(String key, byte[] value) { put(key, a2w.jdk.util.Base64.getEncoder().encodeToString(value)); }
  public byte[] getByteArray(String key, byte[] def) {
    String v = get(key, null);
    try { return v == null ? def : a2w.jdk.util.Base64.getDecoder().decode(v); } catch (IllegalArgumentException e) { return def; }
  }
  public String[] keys() throws BackingStoreException {
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      return keysSpi();
    }
  }
  public String[] childrenNames() throws BackingStoreException {
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      TreeSet<String> s = new TreeSet<>(kidCache.keySet());
      for (String kid : childrenNamesSpi()) s.add(kid);
      return s.toArray(new String[0]);
    }
  }
  protected final AbstractPreferences[] cachedChildren() { return kidCache.values().toArray(new AbstractPreferences[0]); }
  public Preferences parent() {
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      return parent;
    }
  }
  public Preferences node(String path) {
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      if (path.equals("")) return this;
      if (path.equals("/")) return root;
      if (path.charAt(0) != '/') return node(tokens(path), 0);
    }
    return root.node(tokens(path.substring(1)), 0);
  }
  /** a relative path's names, checked */
  private static String[] tokens(String path) {
    if (path.endsWith("/")) throw new IllegalArgumentException("Path ends with slash");
    String[] t = path.split("/", -1);
    for (String n : t) {
      if (n.isEmpty()) throw new IllegalArgumentException("Consecutive slashes in path");
      if (n.length() > MAX_NAME_LENGTH) throw new IllegalArgumentException("Node name " + n + " too long");
    }
    return t;
  }
  private Preferences node(String[] path, int i) {
    if (i == path.length) return this;
    AbstractPreferences child;
    synchronized (lock) {
      child = kidCache.get(path[i]);
      if (child == null) {
        child = childSpi(path[i]);
        if (child.newNode) enqueueNodeAddedEvent(child);
        kidCache.put(path[i], child);
      }
    }
    return child.node(path, i + 1);
  }
  public boolean nodeExists(String path) throws BackingStoreException {
    synchronized (lock) {
      if (path.equals("")) return !removed;
      if (removed) throw new IllegalStateException("Node has been removed.");
      if (path.equals("/")) return true;
      if (path.charAt(0) != '/') return nodeExists(tokens(path), 0);
    }
    return root.nodeExists(tokens(path.substring(1)), 0);
  }
  private boolean nodeExists(String[] path, int i) throws BackingStoreException {
    if (i == path.length) return true;
    AbstractPreferences child;
    synchronized (lock) {
      child = kidCache.get(path[i]);
      if (child == null) child = getChild(path[i]);
    }
    return child != null && child.nodeExists(path, i + 1);
  }
  public void removeNode() throws BackingStoreException {
    if (this == root) throw new UnsupportedOperationException("Can't remove the root!");
    synchronized (parent.lock) {
      removeNode2();
      parent.kidCache.remove(name);
    }
  }
  private void removeNode2() throws BackingStoreException {
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node already removed.");
      for (String kidName : childrenNamesSpi()) {
        if (!kidCache.containsKey(kidName)) kidCache.put(kidName, childSpi(kidName));
      }
      for (java.util.Iterator<AbstractPreferences> it = kidCache.values().iterator(); it.hasNext(); ) {
        try {
          it.next().removeNode2();
          it.remove();
        } catch (BackingStoreException x) { /* the others still go */ }
      }
      removeNodeSpi();
      removed = true;
      parent.enqueueNodeRemovedEvent(this);
    }
  }
  public String name() { return name; }
  public String absolutePath() { return absolutePath; }
  public boolean isUserNode() { return root == Preferences.userRoot(); }
  @Override public String toString() { return (isUserNode() ? "User" : "System") + " Preference Node: " + absolutePath(); }
  public void sync() throws BackingStoreException { sync2(); }
  private void sync2() throws BackingStoreException {
    AbstractPreferences[] cached;
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed");
      syncSpi();
      cached = cachedChildren();
    }
    for (AbstractPreferences c : cached) c.sync2();
  }
  public void flush() throws BackingStoreException { flush2(); }
  private void flush2() throws BackingStoreException {
    AbstractPreferences[] cached;
    synchronized (lock) {
      flushSpi();
      if (removed) return;
      cached = cachedChildren();
    }
    for (AbstractPreferences c : cached) c.flush2();
  }
  protected boolean isRemoved() { synchronized (lock) { return removed; } }
  protected AbstractPreferences getChild(String nodeName) throws BackingStoreException {
    synchronized (lock) {
      for (String kid : childrenNamesSpi()) if (kid.equals(nodeName)) return childSpi(kid);
    }
    return null;
  }

  protected abstract void putSpi(String key, String value);
  protected abstract String getSpi(String key);
  protected abstract void removeSpi(String key);
  protected abstract void removeNodeSpi() throws BackingStoreException;
  protected abstract String[] keysSpi() throws BackingStoreException;
  protected abstract String[] childrenNamesSpi() throws BackingStoreException;
  protected abstract AbstractPreferences childSpi(String name);
  protected abstract void syncSpi() throws BackingStoreException;
  protected abstract void flushSpi() throws BackingStoreException;

  // ---------------------------------------------------------------- events, in order, on a dispatcher thread
  public void addPreferenceChangeListener(PreferenceChangeListener pcl) {
    if (pcl == null) throw new NullPointerException("Change listener is null.");
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      prefListeners.add(pcl);
    }
  }
  public void removePreferenceChangeListener(PreferenceChangeListener pcl) {
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      if (!prefListeners.remove(pcl)) throw new IllegalArgumentException("Listener not registered.");
    }
  }
  public void addNodeChangeListener(NodeChangeListener ncl) {
    if (ncl == null) throw new NullPointerException("Change listener is null.");
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      nodeListeners.add(ncl);
    }
  }
  public void removeNodeChangeListener(NodeChangeListener ncl) {
    synchronized (lock) {
      if (removed) throw new IllegalStateException("Node has been removed.");
      if (!nodeListeners.remove(ncl)) throw new IllegalArgumentException("Listener not registered.");
    }
  }
  private static final LinkedList<Runnable> eventQueue = new LinkedList<>();
  private static Thread dispatcher;
  private static void enqueue(Runnable r) {
    synchronized (eventQueue) {
      eventQueue.add(r);
      eventQueue.notifyAll();
      if (dispatcher == null) {
        dispatcher = new Thread(() -> {
          while (true) {
            Runnable next;
            synchronized (eventQueue) {
              while (eventQueue.isEmpty()) {
                try { eventQueue.wait(); } catch (InterruptedException e) { return; }
              }
              next = eventQueue.removeFirst();
            }
            try { next.run(); } catch (RuntimeException e) { android.util.Log.w("Preferences", "listener failed", e); }
          }
        }, "Event Dispatch Thread");
        dispatcher.setDaemon(true);
        dispatcher.start();
      }
    }
  }
  private void enqueuePreferenceChangeEvent(String key, String newValue) {
    if (prefListeners.isEmpty()) return;
    final PreferenceChangeListener[] ls = prefListeners.toArray(new PreferenceChangeListener[0]);
    final PreferenceChangeEvent e = new PreferenceChangeEvent(this, key, newValue);
    enqueue(() -> { for (PreferenceChangeListener l : ls) l.preferenceChange(e); });
  }
  private void enqueueNodeAddedEvent(Preferences child) {
    if (nodeListeners.isEmpty()) return;
    final NodeChangeListener[] ls = nodeListeners.toArray(new NodeChangeListener[0]);
    final NodeChangeEvent e = new NodeChangeEvent(this, child);
    enqueue(() -> { for (NodeChangeListener l : ls) l.childAdded(e); });
  }
  private void enqueueNodeRemovedEvent(Preferences child) {
    if (nodeListeners.isEmpty()) return;
    final NodeChangeListener[] ls = nodeListeners.toArray(new NodeChangeListener[0]);
    final NodeChangeEvent e = new NodeChangeEvent(this, child);
    enqueue(() -> { for (NodeChangeListener l : ls) l.childRemoved(e); });
  }

  public void exportNode(OutputStream os) throws IOException, BackingStoreException { XmlSupport.export(os, this, false); }
  public void exportSubtree(OutputStream os) throws IOException, BackingStoreException { XmlSupport.export(os, this, true); }
}

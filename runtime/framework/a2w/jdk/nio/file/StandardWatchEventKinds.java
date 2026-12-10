package a2w.jdk.nio.file;

/** java.nio.file.StandardWatchEventKinds: the events a watch service reports for a directory's entries. */
public final class StandardWatchEventKinds {
  private StandardWatchEventKinds() {}

  /** events were lost (the count says how many) */
  public static final WatchEvent.Kind<Object> OVERFLOW = new StdKind<>("OVERFLOW", Object.class);
  /** an entry appeared in the directory (created, or moved in) */
  public static final WatchEvent.Kind<java.nio.file.Path> ENTRY_CREATE = new StdKind<>("ENTRY_CREATE", java.nio.file.Path.class);
  /** an entry left the directory (deleted, or moved out) */
  public static final WatchEvent.Kind<java.nio.file.Path> ENTRY_DELETE = new StdKind<>("ENTRY_DELETE", java.nio.file.Path.class);
  /** an entry changed */
  public static final WatchEvent.Kind<java.nio.file.Path> ENTRY_MODIFY = new StdKind<>("ENTRY_MODIFY", java.nio.file.Path.class);

  private static final class StdKind<T> implements WatchEvent.Kind<T> {
    private final String name;
    private final Class<T> type;
    StdKind(String name, Class<T> type) { this.name = name; this.type = type; }
    @Override public String name() { return name; }
    @Override public Class<T> type() { return type; }
    @Override public String toString() { return name; }
  }
}

package a2w.jdk.util.prefs;

/** java.util.prefs.NodeChangeEvent: a child node was added or removed. */
public class NodeChangeEvent extends java.util.EventObject {
  private final Preferences child;
  public NodeChangeEvent(Preferences parent, Preferences child) {
    super(parent);
    this.child = child;
  }
  public Preferences getParent() { return (Preferences) getSource(); }
  public Preferences getChild() { return child; }
}

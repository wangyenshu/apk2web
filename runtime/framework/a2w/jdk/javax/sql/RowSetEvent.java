package a2w.jdk.javax.sql;

/** javax.sql.RowSetEvent: a change to a RowSet, for RowSetListeners */
public class RowSetEvent extends java.util.EventObject {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RowSetEvent(a2w.Hidden hidden) { super(new Object()); }
  public RowSetEvent(RowSet source) { super(source); }
}

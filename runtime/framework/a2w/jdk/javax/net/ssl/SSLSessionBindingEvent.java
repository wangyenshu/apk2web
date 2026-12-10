package a2w.jdk.javax.net.ssl;

/** javax.net.ssl.SSLSessionBindingEvent: a value bound to or unbound from a session. */
public class SSLSessionBindingEvent extends java.util.EventObject {
  private static final long serialVersionUID = 3989172637106345L;
  private final String name;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLSessionBindingEvent(a2w.Hidden hidden) { super(""); name = null; }

  public SSLSessionBindingEvent(SSLSession session, String name) {
    super(session);
    this.name = name;
  }
  public String getName() { return name; }
  public SSLSession getSession() { return (SSLSession) getSource(); }
}

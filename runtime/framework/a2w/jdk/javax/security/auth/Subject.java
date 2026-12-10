package a2w.jdk.javax.security.auth;

import a2w.jdk.security.Principal;
import a2w.jdk.security.AccessControlContext;
import a2w.jdk.security.PrivilegedActionException;
import java.security.PrivilegedAction;
import java.security.PrivilegedExceptionAction;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * javax.security.auth.Subject: principals and public and private credentials. Without a SecurityManager (as on
 * Android) doAs runs the action directly and no subject is bound to an AccessControlContext.
 */
public final class Subject implements java.io.Serializable {
  private static final long serialVersionUID = -8308522755600156056L;
  private final Guarded<Principal> principals;
  private final Guarded<Object> pubCredentials, privCredentials;
  private volatile boolean readOnly;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Subject(a2w.Hidden hidden) { this(); }
  public Subject() {
    principals = new Guarded<>(this, Principal.class);
    pubCredentials = new Guarded<>(this, null);
    privCredentials = new Guarded<>(this, null);
  }
  public Subject(boolean readOnly, Set<? extends Principal> principals, Set<?> pubCredentials, Set<?> privCredentials) {
    if (principals == null || pubCredentials == null || privCredentials == null) throw new NullPointerException("invalid null input(s)");
    this.principals = new Guarded<>(this, Principal.class);
    this.pubCredentials = new Guarded<>(this, null);
    this.privCredentials = new Guarded<>(this, null);
    for (Principal p : principals) this.principals.add(p);
    for (Object o : pubCredentials) this.pubCredentials.add(o);
    for (Object o : privCredentials) this.privCredentials.add(o);
    this.readOnly = readOnly;
  }

  public void setReadOnly() { readOnly = true; }
  public boolean isReadOnly() { return readOnly; }

  public static Subject getSubject(AccessControlContext acc) {
    if (acc == null) throw new NullPointerException("invalid null AccessControlContext provided");
    return null;
  }

  public static <T> T doAs(Subject subject, PrivilegedAction<T> action) {
    if (action == null) throw new NullPointerException("invalid null action provided");
    return action.run();
  }
  public static <T> T doAs(Subject subject, PrivilegedExceptionAction<T> action) throws PrivilegedActionException {
    if (action == null) throw new NullPointerException("invalid null action provided");
    try {
      return action.run();
    } catch (RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw new PrivilegedActionException(e);
    }
  }
  public static <T> T doAsPrivileged(Subject subject, PrivilegedAction<T> action, AccessControlContext acc) { return doAs(subject, action); }
  public static <T> T doAsPrivileged(Subject subject, PrivilegedExceptionAction<T> action, AccessControlContext acc) throws PrivilegedActionException {
    return doAs(subject, action);
  }

  public Set<Principal> getPrincipals() { return principals; }
  public <T extends Principal> Set<T> getPrincipals(Class<T> c) { return select(principals, c); }
  public Set<Object> getPublicCredentials() { return pubCredentials; }
  public Set<Object> getPrivateCredentials() { return privCredentials; }
  public <T> Set<T> getPublicCredentials(Class<T> c) { return select(pubCredentials, c); }
  public <T> Set<T> getPrivateCredentials(Class<T> c) { return select(privCredentials, c); }

  private static <T> Set<T> select(Set<?> set, Class<T> c) {
    if (c == null) throw new NullPointerException("invalid null Class provided");
    Set<T> r = new HashSet<>();
    for (Object o : set) if (c.isInstance(o)) r.add(c.cast(o));
    return r;
  }

  public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof Subject)) return false;
    Subject s = (Subject) o;
    return principals.equals(s.principals) && pubCredentials.equals(s.pubCredentials) && privCredentials.equals(s.privCredentials);
  }

  public int hashCode() {
    int h = 0;
    for (Principal p : principals) h ^= p.hashCode();
    for (Object o : pubCredentials) h ^= o.getClass().hashCode();
    return h;
  }

  public String toString() {
    StringBuilder s = new StringBuilder("Subject:\n");
    for (Principal p : principals) s.append("\tPrincipal: ").append(p).append("\n");
    for (Object o : pubCredentials) s.append("\tPublic Credential: ").append(o).append("\n");
    for (Object o : privCredentials) s.append("\tPrivate Credential: ").append(o).append("\n");
    return s.toString();
  }

  /** a set that refuses changes once the subject is read-only (and, for principals, non-Principal elements) */
  private static final class Guarded<E> extends AbstractSet<E> implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final Subject subject;
    private final Class<?> type;
    private final LinkedHashSet<E> elements = new LinkedHashSet<>();
    Guarded(Subject subject, Class<?> type) { this.subject = subject; this.type = type; }
    private void check() { if (subject.readOnly) throw new IllegalStateException("Subject is read-only"); }
    public int size() { return elements.size(); }
    public boolean contains(Object o) { return elements.contains(o); }
    public boolean add(E e) {
      check();
      if (e == null) throw new NullPointerException("invalid null input(s)");
      if (type != null && !type.isInstance(e)) throw new SecurityException("attempting to add an object which is not an instance of java.security.Principal to a Subject's Principal Set");
      return elements.add(e);
    }
    public boolean remove(Object o) {
      check();
      if (o == null) throw new NullPointerException("invalid null input(s)");
      return elements.remove(o);
    }
    public void clear() { check(); elements.clear(); }
    public boolean removeAll(Collection<?> c) { check(); return elements.removeAll(c); }
    public boolean retainAll(Collection<?> c) { check(); return elements.retainAll(c); }
    public Iterator<E> iterator() {
      Iterator<E> i = elements.iterator();
      return new Iterator<E>() {
        public boolean hasNext() { return i.hasNext(); }
        public E next() { return i.next(); }
        public void remove() { check(); i.remove(); }
      };
    }
  }
}

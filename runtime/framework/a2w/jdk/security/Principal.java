package a2w.jdk.security;

/** java.security.Principal */
public interface Principal {
  boolean equals(Object another);
  String toString();
  int hashCode();
  String getName();
  default boolean implies(a2w.jdk.javax.security.auth.Subject subject) {
    if (subject == null) return false;
    return subject.getPrincipals().contains(this);
  }
}

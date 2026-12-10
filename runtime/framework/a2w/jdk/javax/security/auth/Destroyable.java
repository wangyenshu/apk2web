package a2w.jdk.javax.security.auth;

/** javax.security.auth.Destroyable */
public interface Destroyable {
  default void destroy() throws DestroyFailedException { throw new DestroyFailedException(); }
  default boolean isDestroyed() { return false; }
}

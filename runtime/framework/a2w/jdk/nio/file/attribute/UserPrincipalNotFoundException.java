package a2w.jdk.nio.file.attribute;

/** java.nio.file.attribute.UserPrincipalNotFoundException: a lookup of a name that names no user or group. */
public class UserPrincipalNotFoundException extends java.io.IOException {
  private static final long serialVersionUID = -5369283889045833024L;
  private final String name;
  public UserPrincipalNotFoundException(String name) { this.name = name; }
  /** the name looked up */
  public String getName() { return name; }
}

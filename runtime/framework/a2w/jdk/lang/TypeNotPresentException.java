package a2w.jdk.lang;

/** java.lang.TypeNotPresentException: a type named by its string (in an annotation or signature) could not be found. */
public class TypeNotPresentException extends RuntimeException {
  private static final long serialVersionUID = -5101214195716534496L;
  private String typeName;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TypeNotPresentException(a2w.Hidden hidden) { super(); }
  public TypeNotPresentException(String typeName, Throwable cause) {
    super("Type " + typeName + " not present", cause);
    this.typeName = typeName;
  }

  public String typeName() { return typeName; }
}

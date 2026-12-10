package a2w.jdk.lang.annotation;

/** java.lang.annotation.AnnotationTypeMismatchException */
public class AnnotationTypeMismatchException extends RuntimeException {
  private static final long serialVersionUID = 8125925355765570191L;
  private final transient a2w.jdk.reflect.Method element;
  private final String foundType;

  public AnnotationTypeMismatchException(a2w.jdk.reflect.Method element, String foundType) {
    super("Incorrectly typed data found for annotation element " + element + " (Found data of type " + foundType + ")");
    this.element = element;
    this.foundType = foundType;
  }

  public a2w.jdk.reflect.Method element() { return element; }
  public String foundType() { return foundType; }
}

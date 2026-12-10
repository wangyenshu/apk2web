package a2w.jdk.lang;

/** java.lang.EnumConstantNotPresentException: an enum constant named (in an annotation, say) that the enum lacks. */
@SuppressWarnings("rawtypes")
public class EnumConstantNotPresentException extends RuntimeException {
  private static final long serialVersionUID = -6046998521960521108L;
  private Class<? extends Enum> enumType;
  private String constantName;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EnumConstantNotPresentException(a2w.Hidden hidden) { super(); }
  public EnumConstantNotPresentException(Class<? extends Enum> enumType, String constantName) {
    super(enumType.getName() + "." + constantName);
    this.enumType = enumType;
    this.constantName = constantName;
  }

  public Class<? extends Enum> enumType() { return enumType; }
  public String constantName() { return constantName; }
}

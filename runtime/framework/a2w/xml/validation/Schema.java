package a2w.xml.validation;

/** javax.xml.validation.Schema: there is no built-in schema language (as on Android), so only an app's SchemaFactory makes one */
public abstract class Schema {
  protected Schema() {}
  public abstract Validator newValidator();
  public abstract ValidatorHandler newValidatorHandler();
}

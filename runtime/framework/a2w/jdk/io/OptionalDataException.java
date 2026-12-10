package a2w.jdk.io;

/** java.io.OptionalDataException: readObject met primitive data, or the end of an object's custom data. */
public class OptionalDataException extends java.io.ObjectStreamException {
  private static final long serialVersionUID = -8011121865681257820L;
  public int length;
  public boolean eof;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public OptionalDataException(a2w.Hidden hidden) { super(); }
  OptionalDataException(int len) {
    eof = false;
    length = len;
  }
  OptionalDataException(boolean end) {
    length = 0;
    eof = end;
  }
}

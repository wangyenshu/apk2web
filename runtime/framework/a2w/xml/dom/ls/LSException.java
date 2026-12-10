package a2w.xml.dom.ls;

/** org.w3c.dom.ls.LSException */
public class LSException extends RuntimeException {
  public static final short PARSE_ERR = (short) 81;
  public static final short SERIALIZE_ERR = (short) 82;
  public short code;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LSException(a2w.Hidden hidden) { super(); }
  public LSException(short code, String message) {
    super(message);
    this.code = code;
  }
}

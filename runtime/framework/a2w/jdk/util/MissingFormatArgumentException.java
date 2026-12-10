package a2w.jdk.util;

/** java.util.MissingFormatArgumentException (a java.util.IllegalFormatException once linked: see a2w.Super) */
@a2w.Super("java/util/IllegalFormatException")
public class MissingFormatArgumentException extends IllegalArgumentException {
  private static final long serialVersionUID = 19190115L;
  private final String s;

  public MissingFormatArgumentException(String s) {
    if (s == null) throw new NullPointerException();
    this.s = s;
  }

  public String getFormatSpecifier() { return s; }

  @Override public String getMessage() { return "Format specifier '" + s + "'"; }
}

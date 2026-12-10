package a2w.jdk.util;

/** java.util.UnknownFormatFlagsException (a java.util.IllegalFormatException once linked: see a2w.Super) */
@a2w.Super("java/util/IllegalFormatException")
public class UnknownFormatFlagsException extends IllegalArgumentException {
  private static final long serialVersionUID = 19370506L;
  private final String flags;

  public UnknownFormatFlagsException(String f) {
    if (f == null) throw new NullPointerException();
    this.flags = f;
  }

  public String getFlags() { return flags; }

  @Override public String getMessage() { return "Flags = " + flags; }
}

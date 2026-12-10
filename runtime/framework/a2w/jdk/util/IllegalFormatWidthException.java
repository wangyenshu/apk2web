package a2w.jdk.util;

/** java.util.IllegalFormatWidthException (a java.util.IllegalFormatException once linked: see a2w.Super) */
@a2w.Super("java/util/IllegalFormatException")
public class IllegalFormatWidthException extends IllegalArgumentException {
  private static final long serialVersionUID = 16660902L;
  private final int w;

  public IllegalFormatWidthException(int w) { this.w = w; }

  public int getWidth() { return w; }

  @Override public String getMessage() { return Integer.toString(w); }
}

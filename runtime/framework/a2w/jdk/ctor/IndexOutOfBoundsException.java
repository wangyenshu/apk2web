package a2w.jdk.ctor;

/** new IndexOutOfBoundsException(long index) */
public class IndexOutOfBoundsException extends java.lang.IndexOutOfBoundsException {
  public IndexOutOfBoundsException() { super(); }
  public IndexOutOfBoundsException(String s) { super(s); }
  public IndexOutOfBoundsException(int index) { super("Index out of range: " + index); }
  public IndexOutOfBoundsException(long index) { super("Index out of range: " + index); }
}

package a2w.jdk.ctor;

/** new InterruptedException(message): TeaVM's has no message constructor, so the message is kept here */
public class InterruptedException extends java.lang.InterruptedException {
  private final String message;
  public InterruptedException() { message = null; }
  public InterruptedException(String s) { message = s; }
  @Override public String getMessage() { return message; }
}

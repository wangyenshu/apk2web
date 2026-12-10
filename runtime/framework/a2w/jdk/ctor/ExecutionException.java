package a2w.jdk.ctor;

/** the protected new ExecutionException() and (message), which TeaVM's class lacks */
public class ExecutionException extends java.util.concurrent.ExecutionException {
  public ExecutionException() { super((String) null, (Throwable) null); }
  public ExecutionException(String message) { super(message, (Throwable) null); }
  public ExecutionException(String message, Throwable cause) { super(message, cause); }
  public ExecutionException(Throwable cause) { super(cause); }
}

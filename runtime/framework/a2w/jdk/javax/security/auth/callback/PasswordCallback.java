package a2w.jdk.javax.security.auth.callback;

/** javax.security.auth.callback.PasswordCallback */
public class PasswordCallback implements Callback, java.io.Serializable {
  private static final long serialVersionUID = 2267422647454909926L;
  private final String prompt;
  private final boolean echoOn;
  private char[] inputPassword;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PasswordCallback(a2w.Hidden hidden) { prompt = null; echoOn = false; }
  public PasswordCallback(String prompt, boolean echoOn) {
    if (prompt == null || prompt.isEmpty()) throw new IllegalArgumentException();
    this.prompt = prompt;
    this.echoOn = echoOn;
  }
  public String getPrompt() { return prompt; }
  public boolean isEchoOn() { return echoOn; }
  public void setPassword(char[] password) { inputPassword = password == null ? null : password.clone(); }
  public char[] getPassword() { return inputPassword == null ? null : inputPassword.clone(); }
  public void clearPassword() {
    if (inputPassword != null) java.util.Arrays.fill(inputPassword, ' ');
  }
}

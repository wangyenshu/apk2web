package a2w.jdk.lang;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * java.lang.ProcessBuilder: its settings as the platform keeps them; start() fails as running any program does on
 * this page (as Runtime.exec does).
 */
public final class ProcessBuilder {
  private List<String> command;
  private File directory;
  private Map<String, String> environment;
  private boolean redirectErrorStream;
  private Redirect[] redirects;

  public ProcessBuilder(List<String> command) {
    if (command == null) throw new NullPointerException();
    this.command = command;
  }

  public ProcessBuilder(String... command) {
    this.command = new ArrayList<>(command.length);
    for (String arg : command) this.command.add(arg);
  }

  public ProcessBuilder command(List<String> command) {
    if (command == null) throw new NullPointerException();
    this.command = command;
    return this;
  }

  public ProcessBuilder command(String... command) {
    this.command = new ArrayList<>(command.length);
    for (String arg : command) this.command.add(arg);
    return this;
  }

  public List<String> command() { return command; }

  /** a copy of the page's environment, which the process would get */
  public Map<String, String> environment() {
    if (environment == null) environment = new HashMap<>(a2w.jdk.Compat.System_getenv());
    return environment;
  }

  public File directory() { return directory; }

  public ProcessBuilder directory(File directory) {
    this.directory = directory;
    return this;
  }

  private Redirect[] redirects() {
    if (redirects == null) redirects = new Redirect[] {Redirect.PIPE, Redirect.PIPE, Redirect.PIPE};
    return redirects;
  }

  public ProcessBuilder redirectInput(Redirect source) {
    if (source.type() == Redirect.Type.WRITE || source.type() == Redirect.Type.APPEND)
      throw new IllegalArgumentException("Redirect invalid for reading: " + source);
    redirects()[0] = source;
    return this;
  }

  public ProcessBuilder redirectOutput(Redirect destination) {
    if (destination.type() == Redirect.Type.READ) throw new IllegalArgumentException("Redirect invalid for writing: " + destination);
    redirects()[1] = destination;
    return this;
  }

  public ProcessBuilder redirectError(Redirect destination) {
    if (destination.type() == Redirect.Type.READ) throw new IllegalArgumentException("Redirect invalid for writing: " + destination);
    redirects()[2] = destination;
    return this;
  }

  public ProcessBuilder redirectInput(File file) { return redirectInput(Redirect.from(file)); }
  public ProcessBuilder redirectOutput(File file) { return redirectOutput(Redirect.to(file)); }
  public ProcessBuilder redirectError(File file) { return redirectError(Redirect.to(file)); }

  public Redirect redirectInput() { return redirects == null ? Redirect.PIPE : redirects[0]; }
  public Redirect redirectOutput() { return redirects == null ? Redirect.PIPE : redirects[1]; }
  public Redirect redirectError() { return redirects == null ? Redirect.PIPE : redirects[2]; }

  public ProcessBuilder inheritIO() {
    Arrays.fill(redirects(), Redirect.INHERIT);
    return this;
  }

  public boolean redirectErrorStream() { return redirectErrorStream; }

  public ProcessBuilder redirectErrorStream(boolean redirectErrorStream) {
    this.redirectErrorStream = redirectErrorStream;
    return this;
  }

  /** the page runs no other programs */
  public Process start() throws IOException {
    String[] cmd = command.toArray(new String[0]);
    for (String arg : cmd) if (arg == null) throw new NullPointerException();
    String prog = cmd[0];
    IOException cause = new IOException("error=13, Permission denied");
    throw new IOException("Cannot run program \"" + prog + "\"" + (directory == null ? "" : " (in directory \"" + directory + "\")")
        + ": " + cause.getMessage(), cause);
  }

  /** java.lang.ProcessBuilder.Redirect: where a process's stream would come from or go */
  public static abstract class Redirect {
    public enum Type { PIPE, INHERIT, READ, WRITE, APPEND }

    public static final Redirect PIPE = new Redirect() {
      public Type type() { return Type.PIPE; }
      public String toString() { return type().toString(); }
    };
    public static final Redirect INHERIT = new Redirect() {
      public Type type() { return Type.INHERIT; }
      public String toString() { return type().toString(); }
    };

    private Redirect() { }

    public abstract Type type();

    public File file() { return null; }

    public static Redirect from(final File file) {
      if (file == null) throw new NullPointerException();
      return new Redirect() {
        public Type type() { return Type.READ; }
        public File file() { return file; }
        public String toString() { return "redirect to read from file \"" + file + "\""; }
      };
    }

    public static Redirect to(final File file) {
      if (file == null) throw new NullPointerException();
      return new Redirect() {
        public Type type() { return Type.WRITE; }
        public File file() { return file; }
        public String toString() { return "redirect to write to file \"" + file + "\""; }
      };
    }

    public static Redirect appendTo(final File file) {
      if (file == null) throw new NullPointerException();
      return new Redirect() {
        public Type type() { return Type.APPEND; }
        public File file() { return file; }
        public String toString() { return "redirect to append to file \"" + file + "\""; }
      };
    }

    /** the same kind of redirect to or from the same file */
    @Override public boolean equals(Object obj) {
      if (obj == this) return true;
      if (!(obj instanceof Redirect)) return false;
      Redirect r = (Redirect) obj;
      return r.type() == type() && file() != null && file().equals(r.file());
    }

    @Override public int hashCode() {
      File f = file();
      return f == null ? super.hashCode() : f.hashCode();
    }
  }
}

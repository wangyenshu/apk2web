package a2w.jdk.lang;

import java.util.concurrent.TimeUnit;

/** java.lang.Process: what an implementation must provide, and the methods made of those. */
public abstract class Process {
  public Process() { }

  public abstract java.io.OutputStream getOutputStream();
  public abstract java.io.InputStream getInputStream();
  public abstract java.io.InputStream getErrorStream();
  public abstract int waitFor() throws InterruptedException;
  public abstract int exitValue();
  public abstract void destroy();

  /** waits up to timeout for the process to exit, polling exitValue(); whether it has */
  public boolean waitFor(long timeout, TimeUnit unit) throws InterruptedException {
    long remaining = unit.toNanos(timeout);
    long deadline = System.nanoTime() + remaining;
    do {
      try {
        exitValue();
        return true;
      } catch (IllegalThreadStateException e) {
        if (remaining > 0) Thread.sleep(Math.max(1, Math.min(TimeUnit.NANOSECONDS.toMillis(remaining) + 1, 100)));
      }
      remaining = deadline - System.nanoTime();
    } while (remaining > 0);
    return false;
  }

  public Process destroyForcibly() {
    destroy();
    return this;
  }

  public boolean isAlive() {
    try {
      exitValue();
      return false;
    } catch (IllegalThreadStateException e) {
      return true;
    }
  }
}

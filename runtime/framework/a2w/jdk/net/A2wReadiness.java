package a2w.jdk.net;

/** (not API) What the page's NIO selectors wait on: any change of a loopback socket's readiness. */
public final class A2wReadiness {
  private A2wReadiness() {}
  /** wakes the selectors waiting in await */
  public static void signal() { Loopback.signal(); }
  /** waits up to ms (0: until signalled) for a change */
  public static void await(long ms) throws InterruptedException {
    synchronized (Loopback.READY) { Loopback.READY.wait(ms); }
  }
}

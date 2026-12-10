package android.net.util;

import a2w.jdk.FileDescriptor;
import java.io.IOException;

/** (hidden) Socket helpers of Connectivity's SocketUtils that the ported module code uses (written for the runtime). */
public final class SocketUtils {
  private SocketUtils() {}
  /** closes a socket's descriptor */
  public static void closeSocket(FileDescriptor fd) throws IOException { libcore.io.IoUtils.close(fd); }
}

package a2w.jdk.nio.file.attribute;

/** java.nio.file.attribute.PosixFilePermission: the POSIX permission bits, in the JDK's order (owner, group, others; read, write, execute). */
public enum PosixFilePermission {
  OWNER_READ, OWNER_WRITE, OWNER_EXECUTE, GROUP_READ, GROUP_WRITE, GROUP_EXECUTE, OTHERS_READ, OTHERS_WRITE, OTHERS_EXECUTE
}

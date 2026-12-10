package a2w.jdk.nio.file.attribute;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/** java.nio.file.attribute.PosixFilePermissions: permission sets as "rwxr-x---" strings and as file attributes. */
public final class PosixFilePermissions {
  private PosixFilePermissions() {}

  private static final PosixFilePermission[] ORDER = {
      PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE,
      PosixFilePermission.GROUP_READ, PosixFilePermission.GROUP_WRITE, PosixFilePermission.GROUP_EXECUTE,
      PosixFilePermission.OTHERS_READ, PosixFilePermission.OTHERS_WRITE, PosixFilePermission.OTHERS_EXECUTE};
  private static final char[] LETTERS = {'r', 'w', 'x'};

  /** the nine-character form: 'r', 'w', 'x' or '-' for the owner's, the group's and the others' permissions */
  public static String toString(Set<PosixFilePermission> perms) {
    StringBuilder b = new StringBuilder(9);
    for (int i = 0; i < 9; i++) b.append(perms.contains(ORDER[i]) ? LETTERS[i % 3] : '-');
    return b.toString();
  }

  /** the set a nine-character string names; IllegalArgumentException for any other string */
  public static Set<PosixFilePermission> fromString(String perms) {
    if (perms.length() != 9) throw new IllegalArgumentException("Invalid mode");
    Set<PosixFilePermission> out = EnumSet.noneOf(PosixFilePermission.class);
    for (int i = 0; i < 9; i++) {
      char c = perms.charAt(i);
      if (c == LETTERS[i % 3]) out.add(ORDER[i]);
      else if (c != '-') throw new IllegalArgumentException("Invalid mode");
    }
    return out;
  }

  /** the set as the "posix:permissions" attribute, for creating files and directories with it */
  public static java.nio.file.attribute.FileAttribute<Set<PosixFilePermission>> asFileAttribute(Set<PosixFilePermission> perms) {
    final Set<PosixFilePermission> value = new HashSet<>();
    for (PosixFilePermission p : perms) value.add(java.util.Objects.requireNonNull(p));
    return new java.nio.file.attribute.FileAttribute<Set<PosixFilePermission>>() {
      @Override public String name() { return "posix:permissions"; }
      @Override public Set<PosixFilePermission> value() { return java.util.Collections.unmodifiableSet(value); }
    };
  }
}

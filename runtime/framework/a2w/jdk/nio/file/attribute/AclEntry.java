package a2w.jdk.nio.file.attribute;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** java.nio.file.attribute.AclEntry: an entry of an access control list (an NFSv4 ACE): who, allowed or denied what. */
public final class AclEntry {
  private final AclEntryType type;
  private final UserPrincipal who;
  private final Set<AclEntryPermission> perms;
  private final Set<AclEntryFlag> flags;

  private AclEntry(AclEntryType type, UserPrincipal who, Set<AclEntryPermission> perms, Set<AclEntryFlag> flags) {
    this.type = type;
    this.who = who;
    this.perms = perms;
    this.flags = flags;
  }

  /** builds entries: the type and principal are required */
  public static final class Builder {
    private AclEntryType type;
    private UserPrincipal who;
    private Set<AclEntryPermission> perms;
    private Set<AclEntryFlag> flags;
    private Builder(AclEntryType type, UserPrincipal who, Set<AclEntryPermission> perms, Set<AclEntryFlag> flags) {
      this.type = type;
      this.who = who;
      this.perms = perms;
      this.flags = flags;
    }
    public AclEntry build() {
      if (type == null) throw new IllegalStateException("Missing type component");
      if (who == null) throw new IllegalStateException("Missing who component");
      return new AclEntry(type, who, perms, flags);
    }
    public Builder setType(AclEntryType type) { this.type = Objects.requireNonNull(type); return this; }
    public Builder setPrincipal(UserPrincipal who) { this.who = Objects.requireNonNull(who); return this; }
    public Builder setPermissions(Set<AclEntryPermission> perms) {
      Set<AclEntryPermission> s = perms.isEmpty() ? EnumSet.noneOf(AclEntryPermission.class) : EnumSet.copyOf(perms);
      for (Object o : s) if (!(o instanceof AclEntryPermission)) throw new ClassCastException();
      this.perms = s;
      return this;
    }
    public Builder setPermissions(AclEntryPermission... perms) {
      Set<AclEntryPermission> s = EnumSet.noneOf(AclEntryPermission.class);
      for (AclEntryPermission p : perms) s.add(Objects.requireNonNull(p));
      this.perms = s;
      return this;
    }
    public Builder setFlags(Set<AclEntryFlag> flags) {
      Set<AclEntryFlag> s = flags.isEmpty() ? EnumSet.noneOf(AclEntryFlag.class) : EnumSet.copyOf(flags);
      for (Object o : s) if (!(o instanceof AclEntryFlag)) throw new ClassCastException();
      this.flags = s;
      return this;
    }
    public Builder setFlags(AclEntryFlag... flags) {
      Set<AclEntryFlag> s = EnumSet.noneOf(AclEntryFlag.class);
      for (AclEntryFlag f : flags) s.add(Objects.requireNonNull(f));
      this.flags = s;
      return this;
    }
  }

  public static Builder newBuilder() {
    return new Builder(null, null, Collections.<AclEntryPermission>emptySet(), Collections.<AclEntryFlag>emptySet());
  }
  public static Builder newBuilder(AclEntry entry) { return new Builder(entry.type, entry.who, entry.perms, entry.flags); }

  public AclEntryType type() { return type; }
  public UserPrincipal principal() { return who; }
  public Set<AclEntryPermission> permissions() { return new HashSet<>(perms); }
  public Set<AclEntryFlag> flags() { return new HashSet<>(flags); }

  @Override public boolean equals(Object o) {
    if (o == this) return true;
    if (!(o instanceof AclEntry)) return false;
    AclEntry e = (AclEntry) o;
    return type == e.type && who.equals(e.who) && perms.equals(e.perms) && flags.equals(e.flags);
  }
  @Override public int hashCode() { return Objects.hash(type, who, perms, flags); }

  /** "who:permissions:flags:type", as the JDK prints it */
  @Override public String toString() {
    StringBuilder b = new StringBuilder();
    b.append(who.getName()).append(':');
    for (AclEntryPermission p : perms) b.append(p.name()).append('/');
    if (!perms.isEmpty()) b.setLength(b.length() - 1);
    b.append(':');
    if (!flags.isEmpty()) {
      for (AclEntryFlag f : flags) b.append(f.name()).append('/');
      b.setLength(b.length() - 1);
      b.append(':');
    }
    b.append(type.name());
    return b.toString();
  }
}

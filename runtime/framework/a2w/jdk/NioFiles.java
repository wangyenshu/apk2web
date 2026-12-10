package a2w.jdk;

import a2w.jdk.nio.file.ClosedWatchServiceException;
import a2w.jdk.nio.file.FileStore;
import a2w.jdk.nio.file.PathMatcher;
import a2w.jdk.nio.file.ProviderMismatchException;
import a2w.jdk.nio.file.StandardWatchEventKinds;
import a2w.jdk.nio.file.WatchEvent;
import a2w.jdk.nio.file.WatchKey;
import a2w.jdk.nio.file.WatchService;
import a2w.jdk.nio.file.Watchable;
import a2w.jdk.nio.file.attribute.BasicFileAttributeView;
import a2w.jdk.nio.file.attribute.FileAttributeView;
import a2w.jdk.nio.file.attribute.FileOwnerAttributeView;
import a2w.jdk.nio.file.attribute.FileStoreAttributeView;
import a2w.jdk.nio.file.attribute.GroupPrincipal;
import a2w.jdk.nio.file.attribute.PosixFileAttributeView;
import a2w.jdk.nio.file.attribute.PosixFileAttributes;
import a2w.jdk.nio.file.attribute.PosixFilePermission;
import a2w.jdk.nio.file.attribute.UserPrincipal;
import a2w.jdk.nio.file.attribute.UserPrincipalLookupService;
import a2w.jdk.nio.file.attribute.UserPrincipalNotFoundException;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * (not API) java.nio.file beyond TeaVM's: attribute views ("basic", "posix", "unix", "owner") over the files' stat,
 * principals of the app's users and groups, links, the data volume as a FileStore, glob and regex path matchers,
 * and a watch service that polls the directories registered with it. a2w.jdk.Compat's shims call these for the
 * members TeaVM's classes lack. The file system keeps no symbolic or hard links (as an SD card's doesn't), so
 * creating them fails with EPERM, and the files' modes are the platform's (0660 files, 0771 directories).
 */
public final class NioFiles {
  private NioFiles() {}

  // ---------------------------------------------------------------- errors
  static IOException translate(ErrnoException e, Path file, Path other) {
    String f = file == null ? null : file.toString(), o = other == null ? null : other.toString();
    if (e.errno == OsConstants.ENOENT) return new NoSuchFileException(f, o, null);
    if (e.errno == OsConstants.EEXIST) return new FileAlreadyExistsException(f, o, null);
    if (e.errno == OsConstants.EACCES) return new AccessDeniedException(f, o, null);
    return new FileSystemException(f, o, Os.strerror(e.errno));
  }

  static File file(Path p) { return p.toAbsolutePath().toFile(); }

  static StructStat stat(Path p) throws IOException {
    try {
      return Os.stat(file(p).getPath());
    } catch (ErrnoException e) {
      throw translate(e, p, null);
    }
  }

  // ---------------------------------------------------------------- links
  public static Path createLink(Path link, Path existing) throws IOException {
    try {
      Os.link(file(existing).getPath(), file(link).getPath());
    } catch (ErrnoException e) {
      if (e.errno == OsConstants.ENOENT) throw new NoSuchFileException(existing.toString());
      throw translate(e, link, existing);
    }
    return link;
  }

  public static Path createSymbolicLink(Path link, Path target, FileAttribute<?>... attrs) throws IOException {
    for (FileAttribute<?> a : attrs) {
      throw new UnsupportedOperationException("'" + a.name() + "' not supported as initial attribute");
    }
    if (file(link).exists()) throw new FileAlreadyExistsException(link.toString());
    try {
      Os.symlink(target.toString(), file(link).getPath());
    } catch (ErrnoException e) {
      throw translate(e, link, null);
    }
    return link;
  }

  // ---------------------------------------------------------------- principals
  /** a user, or a group, by id: named by the platform's user names (u0_a52, system, root...) */
  static class User implements UserPrincipal {
    final int id;
    final String name;
    User(int id, String name) { this.id = id; this.name = name; }
    @Override public String getName() { return name; }
    @Override public boolean equals(Object o) {
      return o instanceof User && ((User) o).id == id && (o instanceof Group) == (this instanceof Group);
    }
    @Override public int hashCode() { return id ^ (this instanceof Group ? 0x55555555 : 0); }
    @Override public String toString() { return name; }
  }
  static final class Group extends User implements GroupPrincipal {
    Group(int id, String name) { super(id, name); }
  }

  /** the platform's name of a user id: AID names for the system's, u<user>_a<n> for apps */
  static String userName(int uid) {
    int appId = uid % 100000, user = uid / 100000;
    if (appId == 0) return "root";
    if (appId == 1000) return "system";
    if (appId == 2000) return "shell";
    if (appId >= 10000 && appId < 20000) return "u" + user + "_a" + (appId - 10000);
    return Integer.toString(uid);
  }
  static int userId(String name) throws UserPrincipalNotFoundException {
    switch (name) {
      case "root": return 0;
      case "system": return 1000;
      case "shell": return 2000;
    }
    java.util.regex.Matcher m = Pattern.compile("u(\\d+)_a(\\d+)").matcher(name);
    if (m.matches()) return Integer.parseInt(m.group(1)) * 100000 + 10000 + Integer.parseInt(m.group(2));
    if (name.matches("\\d+")) return Integer.parseInt(name);   // a numeric id names itself, as on Linux
    throw new UserPrincipalNotFoundException(name);
  }
  static User user(int uid) { return new User(uid, userName(uid)); }
  static Group group(int gid) { return new Group(gid, userName(gid)); }

  static final UserPrincipalLookupService LOOKUP = new UserPrincipalLookupService() {
    @Override public UserPrincipal lookupPrincipalByName(String name) throws IOException { return user(userId(name)); }
    @Override public GroupPrincipal lookupPrincipalByGroupName(String group) throws IOException { return group(userId(group)); }
  };
  public static UserPrincipalLookupService lookupService() { return LOOKUP; }

  // ---------------------------------------------------------------- attributes
  static Set<PosixFilePermission> permissions(int mode) {
    Set<PosixFilePermission> s = EnumSet.noneOf(PosixFilePermission.class);
    if ((mode & 0400) != 0) s.add(PosixFilePermission.OWNER_READ);
    if ((mode & 0200) != 0) s.add(PosixFilePermission.OWNER_WRITE);
    if ((mode & 0100) != 0) s.add(PosixFilePermission.OWNER_EXECUTE);
    if ((mode & 040) != 0) s.add(PosixFilePermission.GROUP_READ);
    if ((mode & 020) != 0) s.add(PosixFilePermission.GROUP_WRITE);
    if ((mode & 010) != 0) s.add(PosixFilePermission.GROUP_EXECUTE);
    if ((mode & 04) != 0) s.add(PosixFilePermission.OTHERS_READ);
    if ((mode & 02) != 0) s.add(PosixFilePermission.OTHERS_WRITE);
    if ((mode & 01) != 0) s.add(PosixFilePermission.OTHERS_EXECUTE);
    return s;
  }
  static int mode(Set<PosixFilePermission> perms) {
    int m = 0;
    for (PosixFilePermission p : perms) {
      switch (p) {
        case OWNER_READ: m |= 0400; break;
        case OWNER_WRITE: m |= 0200; break;
        case OWNER_EXECUTE: m |= 0100; break;
        case GROUP_READ: m |= 040; break;
        case GROUP_WRITE: m |= 020; break;
        case GROUP_EXECUTE: m |= 010; break;
        case OTHERS_READ: m |= 04; break;
        case OTHERS_WRITE: m |= 02; break;
        case OTHERS_EXECUTE: m |= 01; break;
      }
    }
    return m;
  }

  /** a file's key: its device and inode, as the JDK's UnixFileKey */
  static final class FileKey {
    final long dev, ino;
    FileKey(long dev, long ino) { this.dev = dev; this.ino = ino; }
    @Override public boolean equals(Object o) { return o instanceof FileKey && ((FileKey) o).dev == dev && ((FileKey) o).ino == ino; }
    @Override public int hashCode() { return (int) (dev ^ (dev >>> 32)) + (int) (ino ^ (ino >>> 32)); }
    @Override public String toString() { return "(dev=" + Long.toHexString(dev) + ",ino=" + ino + ")"; }
  }

  /** the attributes of a file at one moment */
  static final class Attrs implements PosixFileAttributes {
    final StructStat st;
    final long mtimeMs;
    Attrs(StructStat st, long mtimeMs) { this.st = st; this.mtimeMs = mtimeMs; }
    @Override public FileTime lastModifiedTime() { return FileTime.fromMillis(mtimeMs); }
    @Override public FileTime lastAccessTime() { return FileTime.fromMillis(mtimeMs); }
    /** (no birth time: the last modification, as the JDK on Linux answers) */
    @Override public FileTime creationTime() { return FileTime.fromMillis(mtimeMs); }
    @Override public boolean isRegularFile() { return OsConstants.S_ISREG(st.st_mode); }
    @Override public boolean isDirectory() { return OsConstants.S_ISDIR(st.st_mode); }
    @Override public boolean isSymbolicLink() { return OsConstants.S_ISLNK(st.st_mode); }
    @Override public boolean isOther() { return !isRegularFile() && !isDirectory() && !isSymbolicLink(); }
    @Override public long size() { return st.st_size; }
    @Override public Object fileKey() { return new FileKey(st.st_dev, st.st_ino); }
    @Override public UserPrincipal owner() { return user(st.st_uid); }
    @Override public GroupPrincipal group() { return NioFiles.group(st.st_gid); }
    @Override public Set<PosixFilePermission> permissions() { return NioFiles.permissions(st.st_mode); }
  }
  static Attrs attrs(Path p) throws IOException {
    StructStat st = stat(p);
    return new Attrs(st, file(p).lastModified());
  }

  /** the "basic", "posix" and "owner" views of a file */
  static class View implements PosixFileAttributeView {
    final Path path;
    final String name;
    View(Path path, String name) { this.path = path; this.name = name; }
    @Override public String name() { return name; }
    @Override public PosixFileAttributes readAttributes() throws IOException { return attrs(path); }
    @Override public void setTimes(FileTime lastModifiedTime, FileTime lastAccessTime, FileTime createTime) throws IOException {
      File f = file(path);
      if (!f.exists()) throw new NoSuchFileException(path.toString());
      if (lastModifiedTime != null && !f.setLastModified(lastModifiedTime.toMillis())) throw new FileSystemException(path.toString());
    }
    @Override public UserPrincipal getOwner() throws IOException { return attrs(path).owner(); }
    @Override public void setOwner(UserPrincipal owner) throws IOException {
      if (!(owner instanceof User) || owner instanceof Group) throw new ProviderMismatchException();
      try { Os.chown(file(path).getPath(), ((User) owner).id, -1); } catch (ErrnoException e) { throw translate(e, path, null); }
    }
    @Override public void setGroup(GroupPrincipal group) throws IOException {
      if (!(group instanceof Group)) throw new ProviderMismatchException();
      try { Os.chown(file(path).getPath(), -1, ((Group) group).id); } catch (ErrnoException e) { throw translate(e, path, null); }
    }
    @Override public void setPermissions(Set<PosixFilePermission> perms) throws IOException {
      try { Os.chmod(file(path).getPath(), mode(perms)); } catch (ErrnoException e) { throw translate(e, path, null); }
    }
  }

  @SuppressWarnings("unchecked")
  public static <V extends FileAttributeView> V getFileAttributeView(Path path, Class<V> type, LinkOption... options) {
    if (type == null) throw new NullPointerException();
    if (type == BasicFileAttributeView.class) return (V) new View(path, "basic");
    if (type == PosixFileAttributeView.class) return (V) new View(path, "posix");
    if (type == FileOwnerAttributeView.class) return (V) new View(path, "owner");
    return null;
  }

  public static <A extends BasicFileAttributes> A readAttributes(Path path, Class<A> type, LinkOption... options) throws IOException {
    if (type == BasicFileAttributes.class || type == PosixFileAttributes.class) return type.cast(attrs(path));
    throw new UnsupportedOperationException();
  }

  static final String[] BASIC = {"lastModifiedTime", "lastAccessTime", "creationTime", "size", "isRegularFile", "isDirectory",
      "isSymbolicLink", "isOther", "fileKey"};
  static final String[] POSIX = {"permissions", "owner", "group"};
  static final String[] UNIX = {"mode", "ino", "dev", "rdev", "nlink", "uid", "gid", "ctime"};

  static Object value(Attrs a, String view, String name) {
    switch (name) {
      case "lastModifiedTime": return a.lastModifiedTime();
      case "lastAccessTime": return a.lastAccessTime();
      case "creationTime": return a.creationTime();
      case "size": return a.size();
      case "isRegularFile": return a.isRegularFile();
      case "isDirectory": return a.isDirectory();
      case "isSymbolicLink": return a.isSymbolicLink();
      case "isOther": return a.isOther();
      case "fileKey": return a.fileKey();
    }
    if (view.equals("basic")) return null;
    if (name.equals("owner")) return a.owner();
    if (view.equals("owner")) return null;
    switch (name) {
      case "permissions": return a.permissions();
      case "group": return a.group();
    }
    if (view.equals("posix")) return null;
    switch (name) {
      case "mode": return a.st.st_mode;
      case "ino": return a.st.st_ino;
      case "dev": return a.st.st_dev;
      case "rdev": return a.st.st_rdev;
      case "nlink": return (int) a.st.st_nlink;
      case "uid": return a.st.st_uid;
      case "gid": return a.st.st_gid;
      case "ctime": return FileTime.fromMillis(a.mtimeMs);
    }
    return null;
  }

  /** the attributes "[view:]name,name..." or "[view:]*" names: basic, posix, owner and unix views */
  public static Map<String, Object> readAttributes(Path path, String attributes, LinkOption... options) throws IOException {
    String view = "basic", names = attributes;
    int colon = attributes.indexOf(':');
    if (colon >= 0) { view = attributes.substring(0, colon); names = attributes.substring(colon + 1); }
    List<String> all = new ArrayList<>();
    switch (view) {
      case "unix": Collections.addAll(all, UNIX); // fall through
      case "posix": Collections.addAll(all, POSIX); Collections.addAll(all, BASIC); break;
      case "basic": Collections.addAll(all, BASIC); break;
      case "owner": all.add("owner"); break;
      default: throw new UnsupportedOperationException("View '" + view + "' not available");
    }
    Attrs a = attrs(path);
    Map<String, Object> out = new LinkedHashMap<>();
    for (String n : names.split(",")) {
      if (n.equals("*")) {
        for (String m : all) out.put(m, value(a, view, m));
        continue;
      }
      if (!all.contains(n)) throw new IllegalArgumentException("'" + n + "' not recognized");
      out.put(n, value(a, view, n));
    }
    return out;
  }

  public static Object getAttribute(Path path, String attribute, LinkOption... options) throws IOException {
    if (attribute.indexOf('*') >= 0 || attribute.indexOf(',') >= 0) throw new IllegalArgumentException(attribute);
    Map<String, Object> m = readAttributes(path, attribute, options);
    String name = attribute.substring(attribute.indexOf(':') + 1);
    return m.get(name);
  }

  @SuppressWarnings("unchecked")
  public static void setAttribute(Path path, String attribute, Object value, LinkOption... options) throws IOException {
    String view = "basic", name = attribute;
    int colon = attribute.indexOf(':');
    if (colon >= 0) { view = attribute.substring(0, colon); name = attribute.substring(colon + 1); }
    if (!view.equals("basic") && !view.equals("posix") && !view.equals("unix") && !view.equals("owner")) {
      throw new UnsupportedOperationException("View '" + view + "' not available");
    }
    View v = new View(path, view);
    switch (name) {
      case "lastModifiedTime": if (!view.equals("owner")) { v.setTimes((FileTime) value, null, null); return; } break;
      case "lastAccessTime": case "creationTime": if (!view.equals("owner")) { v.setTimes(null, (FileTime) value, null); return; } break;
      case "owner": if (!view.equals("basic")) { v.setOwner((UserPrincipal) value); return; } break;
      case "permissions": if (view.equals("posix") || view.equals("unix")) { v.setPermissions((Set<PosixFilePermission>) value); return; } break;
      case "group": if (view.equals("posix") || view.equals("unix")) { v.setGroup((GroupPrincipal) value); return; } break;
      case "mode": if (view.equals("unix")) { v.setPermissions(permissions((Integer) value)); return; } break;
    }
    throw new IllegalArgumentException("'" + attribute + "' not recognized");
  }

  public static UserPrincipal getOwner(Path path, LinkOption... options) throws IOException { return attrs(path).owner(); }
  public static Path setOwner(Path path, UserPrincipal owner) throws IOException { new View(path, "owner").setOwner(owner); return path; }
  public static Set<PosixFilePermission> getPosixFilePermissions(Path path, LinkOption... options) throws IOException { return attrs(path).permissions(); }
  public static Path setPosixFilePermissions(Path path, Set<PosixFilePermission> perms) throws IOException {
    new View(path, "posix").setPermissions(perms);
    return path;
  }
  public static Path setLastModifiedTime(Path path, FileTime time) throws IOException {
    new View(path, "basic").setTimes(java.util.Objects.requireNonNull(time), null, null);
    return path;
  }

  /** the type from the file name's extension (the platform's MIME map), or null */
  public static String probeContentType(Path path) {
    Path name = path.getFileName();
    if (name == null) return null;
    String n = name.toString();
    int dot = n.lastIndexOf('.');
    if (dot < 0 || dot == n.length() - 1) return null;
    return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.substring(dot + 1).toLowerCase(java.util.Locale.ROOT));
  }

  // ---------------------------------------------------------------- channels
  /** a channel on the file; a "posix:permissions" attribute sets the new file's mode, others aren't supported */
  public static java.nio.channels.SeekableByteChannel newByteChannel(Path path, Set<? extends java.nio.file.OpenOption> options,
      FileAttribute<?>... attrs) throws IOException {
    Set<PosixFilePermission> perms = null;
    for (FileAttribute<?> a : attrs) {
      if (a.name().equals("posix:permissions") || a.name().equals("unix:permissions")) {
        @SuppressWarnings("unchecked") Set<PosixFilePermission> p = (Set<PosixFilePermission>) a.value();
        perms = p;
      } else {
        throw new UnsupportedOperationException("'" + a.name() + "' not supported as initial attribute");
      }
    }
    boolean existed = file(path).exists();
    a2w.jdk.nio.channels.FileChannel c = a2w.jdk.nio.channels.FileChannel.open(path, options);
    if (!existed && perms != null) {
      try { Os.chmod(file(path).getPath(), mode(perms)); } catch (ErrnoException e) { /* the platform's mode stays */ }
    }
    return c;
  }

  // ---------------------------------------------------------------- the volume
  /** the volume a file is on: the app's data partition, or the shared storage's */
  static final class Store extends FileStore {
    final String mount, device, type;
    Store(String mount, String device, String type) { this.mount = mount; this.device = device; this.type = type; }
    private android.os.StatFs fs() { return new android.os.StatFs(mount); }
    @Override public String name() { return device; }
    @Override public String type() { return type; }
    @Override public boolean isReadOnly() { return false; }
    @Override public long getTotalSpace() { return fs().getTotalBytes(); }
    @Override public long getUsableSpace() { return fs().getAvailableBytes(); }
    @Override public long getUnallocatedSpace() { return fs().getFreeBytes(); }
    @Override public long getBlockSize() { return fs().getBlockSizeLong(); }
    @Override public boolean supportsFileAttributeView(Class<? extends FileAttributeView> t) {
      return t == BasicFileAttributeView.class || t == PosixFileAttributeView.class || t == FileOwnerAttributeView.class;
    }
    @Override public boolean supportsFileAttributeView(String name) {
      return name.equals("basic") || name.equals("posix") || name.equals("unix") || name.equals("owner");
    }
    @Override public <V extends FileStoreAttributeView> V getFileStoreAttributeView(Class<V> t) { return null; }
    @Override public Object getAttribute(String attribute) throws IOException {
      switch (attribute) {
        case "totalSpace": return getTotalSpace();
        case "usableSpace": return getUsableSpace();
        case "unallocatedSpace": return getUnallocatedSpace();
      }
      throw new UnsupportedOperationException("'" + attribute + "' not recognized");
    }
    @Override public String toString() { return mount + " (" + device + ")"; }
  }
  static final Store DATA = new Store("/data", "/dev/block/dm-0", "f2fs");
  static final Store SHARED = new Store("/storage/emulated", "/dev/fuse", "fuse");

  public static FileStore getFileStore(Path path) throws IOException {
    stat(path);
    String p = file(path).getPath();
    return p.startsWith("/storage/") || p.startsWith("/sdcard") ? SHARED : DATA;
  }
  public static Iterable<FileStore> getFileStores(FileSystem fs) { return java.util.Arrays.<FileStore>asList(DATA, SHARED); }

  // ---------------------------------------------------------------- matching
  /** a "glob:" or "regex:" matcher of whole paths */
  public static PathMatcher getPathMatcher(String syntaxAndPattern) {
    int colon = syntaxAndPattern.indexOf(':');
    if (colon <= 0 || colon == syntaxAndPattern.length()) throw new IllegalArgumentException();
    String syntax = syntaxAndPattern.substring(0, colon), input = syntaxAndPattern.substring(colon + 1);
    String regex;
    if (syntax.equalsIgnoreCase("glob")) regex = globToRegex(input);
    else if (syntax.equalsIgnoreCase("regex")) regex = input;
    else throw new UnsupportedOperationException("Syntax '" + syntax + "' not recognized");
    final Pattern pattern = Pattern.compile(regex);
    return path -> pattern.matcher(path.toString()).matches();
  }

  private static boolean isRegexMeta(char c) { return ".^$+{[]|()".indexOf(c) >= 0; }
  private static boolean isGlobMeta(char c) { return "\\*?[{".indexOf(c) >= 0; }

  /** the regular expression of a glob: * within a name, ** across names, ? one character, [...] a set, {a,b} a choice */
  public static String globToRegex(String glob) {
    StringBuilder r = new StringBuilder("^");
    boolean inGroup = false;
    int i = 0;
    while (i < glob.length()) {
      char c = glob.charAt(i++);
      switch (c) {
        case '\\':
          if (i == glob.length()) throw new java.util.regex.PatternSyntaxException("No character to escape", glob, i - 1);
          char next = glob.charAt(i++);
          if (isGlobMeta(next) || isRegexMeta(next)) r.append('\\');
          r.append(next);
          break;
        case '/': r.append(c); break;
        case '[': {
          r.append("[[^/]&&[");
          if (i < glob.length() && glob.charAt(i) == '^') { r.append("\\^"); i++; }
          else {
            if (i < glob.length() && glob.charAt(i) == '!') { r.append('^'); i++; }
            if (i < glob.length() && glob.charAt(i) == '-') { r.append('-'); i++; }
          }
          boolean hasRangeStart = false;
          char last = 0;
          while (i < glob.length()) {
            c = glob.charAt(i++);
            if (c == ']') break;
            if (c == '/') throw new java.util.regex.PatternSyntaxException("Explicit 'name separator' in class", glob, i - 1);
            if (c == '\\' || c == '[' || c == '&' && i < glob.length() && glob.charAt(i) == '&') r.append('\\');
            r.append(c);
            if (c == '-') {
              if (!hasRangeStart) throw new java.util.regex.PatternSyntaxException("Invalid range", glob, i - 1);
              if (i < glob.length()) {
                c = glob.charAt(i++);
                if (c < last) throw new java.util.regex.PatternSyntaxException("Invalid range", glob, i - 3);
                r.append(c);
              }
              hasRangeStart = false;
            } else {
              hasRangeStart = true;
              last = c;
            }
          }
          if (c != ']') throw new java.util.regex.PatternSyntaxException("Missing ']", glob, i - 1);
          r.append("]]");
          break;
        }
        case '{':
          if (inGroup) throw new java.util.regex.PatternSyntaxException("Cannot nest groups", glob, i - 1);
          r.append("(?:(?:");
          inGroup = true;
          break;
        case '}':
          if (inGroup) { r.append("))"); inGroup = false; } else r.append('}');
          break;
        case ',':
          if (inGroup) r.append(")|(?:"); else r.append(',');
          break;
        case '*':
          if (i < glob.length() && glob.charAt(i) == '*') { r.append(".*"); i++; }
          else r.append("[^/]*");
          break;
        case '?': r.append("[^/]"); break;
        default:
          if (isRegexMeta(c)) r.append('\\');
          r.append(c);
      }
    }
    if (inGroup) throw new java.util.regex.PatternSyntaxException("Missing '}", glob, i - 1);
    return r.append('$').toString();
  }

  /** the directory's entries whose names match the glob */
  public static DirectoryStream<Path> newDirectoryStream(Path dir, String glob) throws IOException {
    if (glob.equals("*")) return Files.newDirectoryStream(dir);
    final PathMatcher m = getPathMatcher("glob:" + glob);
    return Files.newDirectoryStream(dir, entry -> m.matches(entry.getFileName()));
  }

  // ---------------------------------------------------------------- watching
  /**
   * A polling watch service (as the JDK's PollingWatchService): each registered directory's entries are compared with
   * what they were when last looked at; differences are queued as events on the directory's key, which is signalled.
   * The directories are looked at by the threads that poll the service (every 250 ms while one waits), not by a
   * thread of the service's own.
   */
  public static final class Poller implements WatchService {
    static final long INTERVAL_MS = 250;
    private final ArrayList<Key> keys = new ArrayList<>();
    private final java.util.ArrayDeque<Key> signalled = new java.util.ArrayDeque<>();
    private volatile boolean closed;

    Key register(Path dir, WatchEvent.Kind<?>[] kinds) throws IOException {
      if (closed) throw new ClosedWatchServiceException();
      File d = file(dir);
      if (!d.isDirectory()) {
        if (!d.exists()) throw new NoSuchFileException(dir.toString());
        throw new NotDirectoryException(dir.toString());
      }
      java.util.HashSet<WatchEvent.Kind<?>> set = new java.util.HashSet<>();
      for (WatchEvent.Kind<?> k : kinds) {
        if (k == StandardWatchEventKinds.ENTRY_CREATE || k == StandardWatchEventKinds.ENTRY_DELETE || k == StandardWatchEventKinds.ENTRY_MODIFY) set.add(k);
        else if (k != StandardWatchEventKinds.OVERFLOW) {
          if (k == null) throw new NullPointerException("An element in event set is 'null'");
          throw new UnsupportedOperationException(k.name());
        }
      }
      if (set.isEmpty()) throw new IllegalArgumentException("No events to register");
      synchronized (this) {
        for (Key k : keys) {
          if (k.dir.equals(dir) && k.valid) { k.kinds = set; return k; }
        }
        Key k = new Key(this, dir, set);
        keys.add(k);
        return k;
      }
    }

    /** looks at the registered directories */
    private void scan() {
      List<Key> now;
      synchronized (this) { now = new ArrayList<>(keys); }
      for (Key k : now) k.poll();
    }

    synchronized void signal(Key k) {
      if (!signalled.contains(k)) signalled.add(k);
      notifyAll();
    }
    synchronized void cancelled(Key k) { keys.remove(k); }

    private void check() { if (closed) throw new ClosedWatchServiceException(); }
    @Override public WatchKey poll() {
      check();
      scan();
      synchronized (this) { return signalled.poll(); }
    }
    @Override public WatchKey poll(long timeout, TimeUnit unit) throws InterruptedException {
      long end = System.currentTimeMillis() + unit.toMillis(timeout);
      while (true) {
        check();
        scan();
        synchronized (this) {
          if (!signalled.isEmpty()) return signalled.poll();
          long left = end - System.currentTimeMillis();
          if (left <= 0) return null;
          wait(Math.min(left, INTERVAL_MS));
        }
      }
    }
    @Override public WatchKey take() throws InterruptedException {
      while (true) {
        check();
        scan();
        synchronized (this) {
          if (!signalled.isEmpty()) return signalled.poll();
          wait(INTERVAL_MS);
        }
      }
    }
    @Override public void close() {
      List<Key> now;
      synchronized (this) {
        if (closed) return;
        closed = true;
        now = new ArrayList<>(keys);
        keys.clear();
        signalled.clear();
        notifyAll();
      }
      for (Key k : now) k.valid = false;
    }
  }

  /** an event: its kind, the entry's name, how many times it happened since the key was taken */
  static final class Event<T> implements WatchEvent<T> {
    final WatchEvent.Kind<T> kind;
    final T context;
    int count = 1;
    Event(WatchEvent.Kind<T> kind, T context) { this.kind = kind; this.context = context; }
    @Override public WatchEvent.Kind<T> kind() { return kind; }
    @Override public T context() { return context; }
    @Override public int count() { return count; }
  }

  /** a directory's registration: its last listing and its pending events */
  static final class Key implements WatchKey {
    final Poller poller;
    final Path dir;
    volatile Set<WatchEvent.Kind<?>> kinds;
    volatile boolean valid = true;
    private boolean ready = true;   // not signalled since the last reset
    private Map<String, long[]> last;
    private final ArrayList<WatchEvent<?>> events = new ArrayList<>();
    Key(Poller poller, Path dir, Set<WatchEvent.Kind<?>> kinds) {
      this.poller = poller;
      this.dir = dir;
      this.kinds = kinds;
      this.last = listing();
    }
    private Map<String, long[]> listing() {
      Map<String, long[]> m = new HashMap<>();
      String[] names = file(dir).list();
      if (names == null) return null;
      for (String n : names) {
        File f = new File(file(dir), n);
        m.put(n, new long[] {f.lastModified(), f.length()});
      }
      return m;
    }
    void poll() {
      if (!valid) return;
      Map<String, long[]> now = listing();
      if (now == null) {   // the directory is gone: the key is cancelled, signalled for its last events
        cancelled();
        return;
      }
      boolean any = false;
      synchronized (this) {
        for (Map.Entry<String, long[]> e : now.entrySet()) {
          long[] was = last.get(e.getKey());
          if (was == null) any |= add(StandardWatchEventKinds.ENTRY_CREATE, e.getKey());
          else if (was[0] != e.getValue()[0] || was[1] != e.getValue()[1]) any |= add(StandardWatchEventKinds.ENTRY_MODIFY, e.getKey());
        }
        for (String n : last.keySet()) if (!now.containsKey(n)) any |= add(StandardWatchEventKinds.ENTRY_DELETE, n);
        last = now;
        if (any && ready) { ready = false; poller.signal(this); }
      }
    }
    private boolean add(WatchEvent.Kind<Path> kind, String name) {
      if (!kinds.contains(kind)) return false;
      Path context = dir.getFileSystem().getPath(name);
      // a repeated event of the same entry is counted, as the JDK's
      if (!events.isEmpty()) {
        WatchEvent<?> prev = events.get(events.size() - 1);
        if (prev.kind() == kind && prev.context().equals(context)) { ((Event<?>) prev).count++; return true; }
      }
      events.add(new Event<>(kind, context));
      return true;
    }
    private void cancelled() {
      synchronized (this) {
        if (!valid) return;
        valid = false;
        if (ready) { ready = false; poller.signal(this); }
      }
      poller.cancelled(this);
    }
    @Override public boolean isValid() { return valid; }
    @Override public synchronized List<WatchEvent<?>> pollEvents() {
      List<WatchEvent<?>> out = new ArrayList<>(events);
      events.clear();
      return out;
    }
    @Override public synchronized boolean reset() {
      if (!valid) return false;
      if (!events.isEmpty()) poller.signal(this);
      else ready = true;
      return true;
    }
    @Override public void cancel() {
      synchronized (this) { valid = false; }
      poller.cancelled(this);
    }
    @Override public Watchable watchable() { return new WatchedPath(dir); }
  }

  public static WatchService newWatchService(FileSystem fs) { return new Poller(); }

  public static WatchKey register(Path dir, WatchService watcher, WatchEvent.Kind<?>[] events, WatchEvent.Modifier... modifiers) throws IOException {
    if (watcher == null || events == null) throw new NullPointerException();
    if (!(watcher instanceof Poller)) throw new ProviderMismatchException();
    for (WatchEvent.Modifier m : modifiers) {
      if (m == null) throw new NullPointerException();
      throw new UnsupportedOperationException("Modifier not supported");
    }
    return ((Poller) watcher).register(dir.toAbsolutePath(), events);
  }

  /**
   * The base of the key's watchable: a Path, whose abstract register (of the JDK's watch types, which the linker
   * renames to the runtime's) WatchedPath's register overrides once renamed.
   */
  abstract static class PathBase implements Path {
    @Override public java.nio.file.WatchKey register(java.nio.file.WatchService watcher, java.nio.file.WatchEvent.Kind<?>[] events,
        java.nio.file.WatchEvent.Modifier... modifiers) throws IOException {
      return (java.nio.file.WatchKey) (Object) NioFiles.register(this, (WatchService) (Object) watcher, (WatchEvent.Kind<?>[]) (Object) events,
          (WatchEvent.Modifier[]) (Object) modifiers);
    }
  }

  /** the watched directory as the key's Watchable: a Path too (the JDK's key gives the Path itself) */
  static final class WatchedPath extends PathBase implements Watchable {
    final Path path;
    WatchedPath(Path path) { this.path = path; }
    @Override public FileSystem getFileSystem() { return path.getFileSystem(); }
    @Override public boolean isAbsolute() { return path.isAbsolute(); }
    @Override public Path getRoot() { return path.getRoot(); }
    @Override public Path getFileName() { return path.getFileName(); }
    @Override public Path getParent() { return path.getParent(); }
    @Override public int getNameCount() { return path.getNameCount(); }
    @Override public Path getName(int index) { return path.getName(index); }
    @Override public Path subpath(int beginIndex, int endIndex) { return path.subpath(beginIndex, endIndex); }
    @Override public boolean startsWith(Path other) { return path.startsWith(unwrap(other)); }
    @Override public boolean startsWith(String other) { return path.startsWith(other); }
    @Override public boolean endsWith(Path other) { return path.endsWith(unwrap(other)); }
    @Override public boolean endsWith(String other) { return path.endsWith(other); }
    @Override public Path normalize() { return path.normalize(); }
    @Override public Path resolve(Path other) { return path.resolve(unwrap(other)); }
    @Override public Path resolve(String other) { return path.resolve(other); }
    @Override public Path resolveSibling(Path other) { return path.resolveSibling(unwrap(other)); }
    @Override public Path resolveSibling(String other) { return path.resolveSibling(other); }
    @Override public Path relativize(Path other) { return path.relativize(unwrap(other)); }
    @Override public URI toUri() { return path.toUri(); }
    @Override public Path toAbsolutePath() { return path.toAbsolutePath(); }
    @Override public Path toRealPath(LinkOption... options) throws IOException { return path.toRealPath(options); }
    @Override public File toFile() { return path.toFile(); }
    @Override public Iterator<Path> iterator() { return path.iterator(); }
    @Override public int compareTo(Path other) { return path.compareTo(unwrap(other)); }
    @Override public boolean equals(Object o) { return path.equals(o instanceof WatchedPath ? ((WatchedPath) o).path : o); }
    @Override public int hashCode() { return path.hashCode(); }
    @Override public String toString() { return path.toString(); }
    @Override public WatchKey register(WatchService watcher, WatchEvent.Kind<?>[] events, WatchEvent.Modifier... modifiers) throws IOException {
      return NioFiles.register(path, watcher, events, modifiers);
    }
    @Override public WatchKey register(WatchService watcher, WatchEvent.Kind<?>... events) throws IOException {
      return NioFiles.register(path, watcher, events);
    }
    static Path unwrap(Path p) { return p instanceof WatchedPath ? ((WatchedPath) p).path : p; }
  }
}

package com.a2w.jnitest;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileStore;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.nio.file.attribute.UserPrincipalNotFoundException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** java.nio.file beyond the basics: POSIX attributes and views, owners, links, the file store, matchers, watching, ACLs. */
final class NioFileChecks {
  private NioFileChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "nio files", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("java.nio.file: POSIX attributes, owners, links, file store, matchers, watch service, ACLs", ok, b.toString()));
    }).start();
  }

  static void delete(Path p) throws IOException {
    if (Files.isDirectory(p)) {
      try (DirectoryStream<Path> s = Files.newDirectoryStream(p)) { for (Path c : s) delete(c); }
    }
    Files.deleteIfExists(p);
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    Path dir = t.getFilesDir().toPath().resolve("nio");
    delete(dir);
    Files.createDirectories(dir);
    Path f = dir.resolve("a.txt");
    Files.write(f, "hello".getBytes(StandardCharsets.UTF_8));
    Files.write(dir.resolve("b.png"), new byte[] {1, 2});

    // ---- attributes
    PosixFileAttributes pa = Files.readAttributes(f, PosixFileAttributes.class);
    int uid = android.os.Process.myUid();
    String me = "u" + (uid / 100000) + "_a" + (uid % 100000 - 10000);
    boolean posix = pa.isRegularFile() && pa.size() == 5 && me.equals(pa.owner().getName()) && pa.permissions().contains(PosixFilePermission.OWNER_READ)
        && pa.permissions().equals(Files.getPosixFilePermissions(f)) && pa.fileKey() != null
        && "rw-rw----".equals(PosixFilePermissions.toString(Files.getPosixFilePermissions(f)));
    Map<String, Object> m = Files.readAttributes(f, "posix:size,permissions,owner");
    boolean byName = m.size() == 3 && Long.valueOf(5).equals(m.get("size")) && m.get("permissions") instanceof Set
        && Long.valueOf(5).equals(Files.getAttribute(f, "size")) && Integer.valueOf(uid).equals(Files.getAttribute(f, "unix:uid"))
        && Files.readAttributes(f, "*").containsKey("lastModifiedTime") && Files.readAttributes(f, "unix:*").containsKey("ino");
    boolean badView = false, badName = false;
    try { Files.readAttributes(f, "dos:hidden"); } catch (UnsupportedOperationException e) { badView = true; }
    try { Files.getAttribute(f, "basic:nonsense"); } catch (IllegalArgumentException e) { badName = true; }
    b.append(" attrs:").append(posix).append(byName).append(badView).append(badName);

    // ---- views, times, owners
    BasicFileAttributeView bv = Files.getFileAttributeView(f, BasicFileAttributeView.class);
    bv.setTimes(FileTime.fromMillis(1_000_000_000_000L), null, null);
    long t1 = Files.getLastModifiedTime(f).toMillis();
    boolean times = t1 == 1_000_000_000_000L;
    if (!times) b.append("[mtime ").append(t1).append(']');
    Files.setLastModifiedTime(f, FileTime.fromMillis(1_100_000_000_000L));
    times &= Files.getLastModifiedTime(f).toMillis() == 1_100_000_000_000L && "basic".equals(bv.name());
    Files.setAttribute(f, "lastModifiedTime", FileTime.fromMillis(1_200_000_000_000L));
    times &= ((FileTime) Files.getAttribute(f, "basic:lastModifiedTime")).toMillis() == 1_200_000_000_000L;
    PosixFileAttributeView pv = Files.getFileAttributeView(f, PosixFileAttributeView.class);
    UserPrincipal owner = Files.getOwner(f);
    UserPrincipal looked = FileSystems.getDefault().getUserPrincipalLookupService().lookupPrincipalByName(me);
    boolean owners = "posix".equals(pv.name()) && owner.equals(looked) && owner.equals(pv.getOwner()) && Files.setOwner(f, owner) == f;
    boolean noUser = false;
    try { FileSystems.getDefault().getUserPrincipalLookupService().lookupPrincipalByName("nobody-at-all"); }
    catch (UserPrincipalNotFoundException e) { noUser = "nobody-at-all".equals(e.getName()); }
    Set<PosixFilePermission> rwx = PosixFilePermissions.fromString("rwxr-x---");
    boolean perms = "rwxr-x---".equals(PosixFilePermissions.toString(rwx)) && rwx.size() == 5
        && "posix:permissions".equals(PosixFilePermissions.asFileAttribute(rwx).name());
    boolean badPerms = false;
    try { PosixFilePermissions.fromString("rwz------"); } catch (IllegalArgumentException e) { badPerms = true; }
    Files.setPosixFilePermissions(f, rwx);   // (kept by the volume as the platform's mode)
    b.append(" views:").append(times).append(owners).append(noUser).append(perms).append(badPerms);

    // ---- links: none on this volume
    boolean symlink = false, hardlink = false;
    try { Files.createSymbolicLink(dir.resolve("s"), f); } catch (FileSystemException e) { symlink = !Files.exists(dir.resolve("s")); }
    try { Files.createLink(dir.resolve("h"), f); } catch (FileSystemException e) { hardlink = !Files.exists(dir.resolve("h")); }
    b.append(" links:").append(symlink).append(hardlink);

    // ---- the file store
    FileStore store = Files.getFileStore(f);
    boolean fileStore = store.getTotalSpace() > 0 && store.getUsableSpace() <= store.getTotalSpace() && store.supportsFileAttributeView("posix")
        && store.supportsFileAttributeView(PosixFileAttributeView.class) && !store.supportsFileAttributeView("dos")
        && Long.valueOf(store.getTotalSpace()).equals(store.getAttribute("totalSpace")) && store.name() != null && store.type() != null;
    int stores = 0;
    for (FileStore s : FileSystems.getDefault().getFileStores()) if (s != null) stores++;
    b.append(" store:").append(fileStore).append(stores > 0);

    // ---- matchers, globbed directory streams, content types
    FileSystem fs = FileSystems.getDefault();
    PathMatcher g = fs.getPathMatcher("glob:*.{txt,md}"), deep = fs.getPathMatcher("glob:**/*.txt"), re = fs.getPathMatcher("regex:.*\\.png");
    boolean matchers = g.matches(Paths.get("a.txt")) && g.matches(Paths.get("n.md")) && !g.matches(Paths.get("b.png")) && !g.matches(Paths.get("x/a.txt"))
        && deep.matches(Paths.get("x/y/a.txt")) && !deep.matches(Paths.get("a.txt")) && re.matches(Paths.get("b.png"))
        && fs.getPathMatcher("glob:[a-c]?.txt").matches(Paths.get("ab.txt")) && !fs.getPathMatcher("glob:[!a]*").matches(Paths.get("abc"));
    boolean badSyntax = false;
    try { fs.getPathMatcher("wild:*"); } catch (UnsupportedOperationException e) { badSyntax = true; }
    List<String> txt = new ArrayList<>();
    try (DirectoryStream<Path> s = Files.newDirectoryStream(dir, "*.txt")) { for (Path p : s) txt.add(p.getFileName().toString()); }
    boolean globbed = txt.size() == 1 && "a.txt".equals(txt.get(0));
    boolean types = "text/plain".equals(Files.probeContentType(f)) && "image/png".equals(Files.probeContentType(dir.resolve("b.png")))
        && Files.probeContentType(dir.resolve("noext")) == null;
    b.append(" match:").append(matchers).append(badSyntax).append(globbed).append(types);

    // ---- byte channels
    Path c = dir.resolve("c.bin");
    try (SeekableByteChannel w = Files.newByteChannel(c, EnumSet.of(StandardOpenOption.CREATE, StandardOpenOption.WRITE))) {
      w.write(ByteBuffer.wrap(new byte[] {9, 8, 7, 6}));
    }
    ByteBuffer buf = ByteBuffer.allocate(8);
    boolean channels;
    try (SeekableByteChannel r = Files.newByteChannel(c, StandardOpenOption.READ)) {
      r.position(1);
      int n = r.read(buf);
      channels = n == 3 && buf.get(0) == 8 && r.size() == 4;
    }
    b.append(" channels:").append(channels);

    // ---- a watch service
    WatchService ws = fs.newWatchService();
    WatchKey key = dir.register(ws, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY);
    Files.write(dir.resolve("new.txt"), new byte[] {1});
    WatchKey got = ws.poll(5, TimeUnit.SECONDS);
    boolean created = false;
    if (got != null) for (WatchEvent<?> e : got.pollEvents()) if (e.kind() == StandardWatchEventKinds.ENTRY_CREATE && "new.txt".equals(e.context().toString())) created = true;
    if (!created) b.append("[key ").append(key == null ? null : key.getClass().getName()).append(' ').append(got).append(']');
    boolean reset = key.reset();
    // (the watchable is the directory: equal to it, though the platform's path doesn't know it as one of its own)
    boolean same = reset && got == key && key.isValid() && ((Path) key.watchable()).equals(dir) && key.watchable().toString().equals(dir.toString());
    Files.delete(dir.resolve("new.txt"));
    WatchKey got2 = ws.poll(5, TimeUnit.SECONDS);
    boolean deleted = false;
    if (got2 != null) for (WatchEvent<?> e : got2.pollEvents()) if (e.kind() == StandardWatchEventKinds.ENTRY_DELETE && e.count() >= 1) deleted = true;
    if (got2 != null) got2.reset();
    ws.close();
    boolean closed = false;
    try { ws.poll(); } catch (ClosedWatchServiceException e) { closed = !key.isValid(); }
    b.append(" watch:").append(created).append(same).append(deleted).append(closed);

    // ---- ACL entries
    AclEntry acl = AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(owner)
        .setPermissions(AclEntryPermission.READ_DATA, AclEntryPermission.WRITE_DATA).setFlags(AclEntryFlag.FILE_INHERIT).build();
    boolean acls = acl.type() == AclEntryType.ALLOW && acl.principal().equals(owner) && acl.permissions().contains(AclEntryPermission.LIST_DIRECTORY)
        && acl.flags().contains(AclEntryFlag.FILE_INHERIT) && AclEntryPermission.ADD_FILE == AclEntryPermission.WRITE_DATA
        && acl.equals(AclEntry.newBuilder(acl).build()) && acl.toString().startsWith(me + ":") && acl.toString().endsWith(":ALLOW");
    boolean noType = false;
    try { AclEntry.newBuilder().setPrincipal(owner).build(); } catch (IllegalStateException e) { noType = true; }
    b.append(" acl:").append(acls).append(noType);
    delete(dir);
    return posix && byName && badView && badName && times && owners && noUser && perms && badPerms && symlink && hardlink && fileStore && stores > 0
        && matchers && badSyntax && globbed && types && channels && created && same && deleted && closed && acls && noType;
  }
}

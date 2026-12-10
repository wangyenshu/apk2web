import org.objectweb.asm.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
/**
 * Lists framework methods whose return type differs from android.jar's for the same name and parameters: app code
 * calls them with android.jar's descriptor, so such a method is missing for the app (the linker stubs it).
 * With the TeaVM class library and the framework's sources, also lists hand-written framework classes that refer to a
 * JDK class the linker renames in app code (a2w.jdk replacements, Link's PREFERRED_REMAP and PREFERRED_PREFIX) or that
 * TeaVM lacks: the linker does not rename framework code, so such a signature does not match the app's calls or
 * overrides, and such a class becomes a stub.
 * usage: ApiCheck android.jar compiled-framework-dir [teavm-classlib.jar framework-source-dir Link.java]
 *   (tools/apicheck.sh does both steps)
 */
public class ApiCheck {
  static Map<String, Set<String>> methods(InputStream in) throws IOException {
    Map<String, Set<String>> m = new HashMap<>();
    new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
      @Override public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
        if ((acc & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) != 0 && (acc & Opcodes.ACC_SYNTHETIC) == 0) {
          String key = name + desc.substring(0, desc.indexOf(')') + 1);
          m.computeIfAbsent(key, k -> new HashSet<>()).add(desc.substring(desc.indexOf(')') + 1));
        }
        return null;
      }
    }, ClassReader.SKIP_CODE);
    return m;
  }
  static final Map<String, String> remap = new HashMap<>();
  static final List<String[]> prefixes = new ArrayList<>();
  static final Set<String> own = new HashSet<>(), teavm = new HashSet<>();
  /** the class app code refers to for an android.jar name, after the linker's renames (null: the same) */
  static String renamed(String name) {
    if (remap.containsKey(name) && own.contains(remap.get(name))) return remap.get(name);
    if (name.startsWith("java/") && own.contains("a2w/jdk/" + name.substring(5))) return "a2w/jdk/" + name.substring(5);
    if (!teavm.contains(name) && !own.contains(name)) {
      for (String[] p : prefixes) if (name.startsWith(p[0]) && own.contains(p[1] + name.substring(p[0].length()))) return p[1] + name.substring(p[0].length());
    }
    return null;
  }
  static String renamedDesc(String desc) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("L([^;]+);").matcher(desc);
    StringBuffer b = new StringBuffer();
    while (m.find()) { String r = renamed(m.group(1)); m.appendReplacement(b, java.util.regex.Matcher.quoteReplacement("L" + (r != null ? r : m.group(1)) + ";")); }
    m.appendTail(b);
    return b.toString();
  }
  public static void main(String[] a) throws Exception {
    Path fw = Paths.get(a[1]);
    if (a.length >= 5) loadRules(fw, a[2], Paths.get(a[4]));
    int n = 0;
    try (ZipFile z = new ZipFile(a[0])) {
      for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
        ZipEntry ze = e.nextElement();
        if (!ze.getName().endsWith(".class") || !ze.getName().startsWith("android/")) continue;
        Path f = fw.resolve(ze.getName());
        if (!Files.exists(f)) continue;
        Map<String, Set<String>> want = methods(z.getInputStream(ze)), have;
        try (InputStream in = Files.newInputStream(f)) { have = methods(in); }
        // all framework methods incl. bridges
        Map<String, Set<String>> haveAll = new HashMap<>();
        try (InputStream in = Files.newInputStream(f)) {
          new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
              haveAll.computeIfAbsent(name + desc.substring(0, desc.indexOf(')') + 1), k -> new HashSet<>()).add(desc.substring(desc.indexOf(')') + 1));
              return null;
            }
          }, ClassReader.SKIP_CODE);
        }
        for (Map.Entry<String, Set<String>> w : want.entrySet()) {
          Set<String> h = haveAll.get(w.getKey());
          if (h == null) continue;
          for (String r : w.getValue()) if (!h.contains(r) && !h.contains(renamedDesc(r))) { System.out.println(ze.getName().replace(".class", "") + "." + w.getKey() + r + "   (framework: " + h + ")"); n++; }
        }
      }
    }
    System.err.println(n + " mismatches");
    if (a.length >= 5) jdkReferences(fw, Paths.get(a[3]));
  }

  static void loadRules(Path fw, String classlib, Path linkJava) throws IOException {
    try (ZipFile z = new ZipFile(classlib)) {
      for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
        String n = e.nextElement().getName();
        if (!n.startsWith("org/teavm/classlib/") || !n.endsWith(".class")) continue;
        String p = n.substring("org/teavm/classlib/".length(), n.length() - 6);
        int slash = p.lastIndexOf('/');
        StringBuilder b = new StringBuilder(p.substring(0, slash + 1));
        String[] parts = p.substring(slash + 1).split("\\$", -1);
        for (int i = 0; i < parts.length; i++) b.append(i > 0 ? "$" : "").append(parts[i].startsWith("T") ? parts[i].substring(1) : parts[i]);
        teavm.add(b.toString());
      }
    }
    try (java.util.stream.Stream<Path> w = Files.walk(fw)) {
      w.filter(f -> f.toString().endsWith(".class")).forEach(f -> { String r = fw.relativize(f).toString(); own.add(r.substring(0, r.length() - 6)); });
    }
    // the linker's rules, read from its source
    String link = new String(Files.readAllBytes(linkJava), "UTF-8");
    java.util.regex.Matcher pm = java.util.regex.Pattern.compile("\\{\"([\\w/$]+)\",\\s*\"([\\w/$]+)\"\\}").matcher(link);
    while (pm.find()) {
      if (pm.group(1).endsWith("/")) prefixes.add(new String[] {pm.group(1), pm.group(2)});
      else remap.put(pm.group(1), pm.group(2));
    }
    java.util.regex.Matcher sm = java.util.regex.Pattern.compile("String\\[\\] SEC = \\{([^}]*)\\}").matcher(link);
    if (sm.find()) for (String s : sm.group(1).split(",")) { s = s.trim().replace("\"", ""); remap.put("java/security/" + s, "a2w/jdk/sec/" + s); }
  }

  static void jdkReferences(Path fw, Path src) throws IOException {
    Set<String> handwritten = new HashSet<>();
    try (java.util.stream.Stream<Path> w = Files.walk(src)) {
      w.filter(f -> f.toString().endsWith(".java")).forEach(f -> { String r = src.relativize(f).toString(); handwritten.add(r.substring(0, r.length() - 5)); });
    }
    int n = 0;
    Map<String, Set<String>> found = new TreeMap<>();
    for (String c : own) {
      if (!handwritten.contains(c.split("\\$")[0])) continue;
      Set<String> names = new HashSet<>();
      try (InputStream in = Files.newInputStream(fw.resolve(c + ".class"))) {
        ClassReader cr = new ClassReader(in);
        cr.accept(new org.objectweb.asm.commons.ClassRemapper(new ClassVisitor(Opcodes.ASM9) {}, new org.objectweb.asm.commons.Remapper() {
          @Override public String map(String internalName) { names.add(internalName); return internalName; }
        }), 0);
      }
      for (String name : names) {
        // (lambdas and string concatenation compile to invokedynamic, whose bootstrap types are TeaVM's
        // java.lang.invoke; app code's is a2w.jdk.lang.invoke)
        if (name.startsWith("java/lang/invoke/")) continue;
        String to = renamed(name);
        if (to == null && !teavm.contains(name) && !own.contains(name) && !name.startsWith("java/time/") && !name.startsWith("java/lang/invoke/")
            && (name.startsWith("java/") || name.startsWith("javax/") || name.startsWith("org/xml/") || name.startsWith("org/w3c/"))) to = "(nothing: a stub)";
        if (to != null) found.computeIfAbsent(name + " -> " + to, k -> new TreeSet<>()).add(c);
      }
    }
    for (Map.Entry<String, Set<String>> e : found.entrySet()) { System.out.println(e.getKey() + "   in " + e.getValue()); n++; }
    System.err.println(n + " framework references to renamed or missing JDK classes");
  }
}

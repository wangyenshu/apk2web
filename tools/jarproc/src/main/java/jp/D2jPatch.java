package jp;

import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

/**
 * Patches dex2jar's IR2JConverter (see tools/d2jfix/D2jFix.java): reBuildJumpInstructions first calls
 * a2wfix.D2jFix.normalize(IfStmt). And Dex2Asm: a local class (named, with a dalvik EnclosingMethod annotation) gets
 * its EnclosingMethod attribute too, not only an anonymous one (Class.getEnclosingMethod).
 * usage: D2jPatch dex-translator.jar outDir
 */
public class D2jPatch {
  static final String CLS = "com/googlecode/d2j/converter/IR2JConverter";
  static final String DEX2ASM = "com/googlecode/d2j/dex/Dex2Asm", CLZ = DEX2ASM + "$Clz";
  static byte[] read(String jar, String cls) throws IOException {
    try (ZipFile z = new ZipFile(jar)) {
      ZipEntry e = z.getEntry(cls + ".class");
      if (e == null) throw new IOException(cls + " is not in " + jar);
      try (InputStream in = z.getInputStream(e)) { return in.readAllBytes(); }
    }
  }
  public static void main(String[] a) throws IOException {
    patchEnclosing(a);
    byte[] b = read(a[0], CLS);
    ClassNode cn = new ClassNode();
    new ClassReader(b).accept(cn, 0);
    boolean done = false;
    for (MethodNode m : cn.methods) {
      if (!m.name.equals("reBuildJumpInstructions") || !m.desc.startsWith("(Lcom/googlecode/dex2jar/ir/stmt/IfStmt;")) continue;
      InsnList il = new InsnList();
      il.add(new VarInsnNode(Opcodes.ALOAD, 1));
      il.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "a2wfix/D2jFix", "normalize", "(Lcom/googlecode/dex2jar/ir/stmt/IfStmt;)V", false));
      m.instructions.insert(il);
      done = true;
    }
    if (!done) throw new IOException("reBuildJumpInstructions not found in " + CLS);
    ClassWriter cw = new ClassWriter(0);
    cn.accept(cw);
    Path out = Paths.get(a[1], CLS + ".class");
    Files.createDirectories(out.getParent());
    Files.write(out, cw.toByteArray());
    System.out.println("patched " + out);
  }

  /** if (clz.innerName != null) skip  ->  if (clz.innerName != null && clz.enclosingMethod == null) skip */
  static void patchEnclosing(String[] a) throws IOException {
    ClassNode cn = new ClassNode();
    new ClassReader(read(a[0], DEX2ASM)).accept(cn, 0);
    int done = 0;
    for (MethodNode m : cn.methods) {
      for (AbstractInsnNode n = m.instructions.getFirst(); n != null; n = n.getNext()) {
        if (!(n instanceof FieldInsnNode f) || f.getOpcode() != Opcodes.GETFIELD || !f.owner.equals(CLZ) || !f.name.equals("innerName")) continue;
        if (!(n.getNext() instanceof JumpInsnNode j) || j.getOpcode() != Opcodes.IFNONNULL || !(n.getPrevious() instanceof VarInsnNode v)) continue;
        // only the test before visitOuterClass
        boolean outer = false;
        for (AbstractInsnNode k = j; k != null && k != j.label; k = k.getNext())
          if (k instanceof MethodInsnNode mi && mi.name.equals("visitOuterClass")) { outer = true; break; }
        if (!outer) continue;
        // clz; dup; getfield innerName; swap; getfield enclosingMethod; D2jFix.skipOuter; ifne (no new branch targets,
        // so the class's stack map frames stay valid)
        InsnList il = new InsnList();
        il.add(new InsnNode(Opcodes.DUP));
        il.add(new FieldInsnNode(Opcodes.GETFIELD, CLZ, "innerName", "Ljava/lang/String;"));
        il.add(new InsnNode(Opcodes.SWAP));
        il.add(new FieldInsnNode(Opcodes.GETFIELD, CLZ, "enclosingMethod", "Lcom/googlecode/d2j/Method;"));
        il.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "a2wfix/D2jFix", "skipOuter", "(Ljava/lang/String;Ljava/lang/Object;)Z", false));
        il.add(new JumpInsnNode(Opcodes.IFNE, j.label));
        m.instructions.insertBefore(f, il);
        m.instructions.remove(f);
        m.instructions.remove(j);
        done++;
        break;
      }
    }
    if (done != 1) throw new IOException("the anonymous-class test before visitOuterClass not found in " + DEX2ASM);
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cn.accept(cw);
    Path out = Paths.get(a[1], DEX2ASM + ".class");
    Files.createDirectories(out.getParent());
    Files.write(out, cw.toByteArray());
  }
}

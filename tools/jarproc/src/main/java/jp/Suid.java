package jp;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

/**
 * A class's default serialVersionUID, as java.io.ObjectStreamClass computes it (the Java Object Serialization
 * Specification, 4.6): SHA-1 over the class's name, modifiers, interfaces, fields, static initializer, constructors and
 * methods, from its class file as the app shipped it.
 */
final class Suid {
  private Suid() {}

  static final int PUBLIC = 0x0001, PRIVATE = 0x0002, PROTECTED = 0x0004, STATIC = 0x0008, FINAL = 0x0010, SYNCHRONIZED = 0x0020,
      VOLATILE = 0x0040, TRANSIENT = 0x0080, NATIVE = 0x0100, INTERFACE = 0x0200, ABSTRACT = 0x0400, STRICT = 0x0800;

  /** the class's modifiers as Class.getModifiers() gives them (a nested class's from its InnerClasses entry) */
  static int classModifiers(ClassNode cn) {
    if (cn.innerClasses != null)
      for (InnerClassNode ic : cn.innerClasses) if (ic.name.equals(cn.name)) return ic.access & 0xFFFF & ~Opcodes.ACC_SUPER;
    return cn.access & 0xFFFF & ~Opcodes.ACC_SUPER;
  }

  static long compute(ClassNode cn) {
    try {
      ByteArrayOutputStream bout = new ByteArrayOutputStream();
      DataOutputStream dout = new DataOutputStream(bout);
      dout.writeUTF(cn.name.replace('/', '.'));
      List<MethodNode> methods = new ArrayList<>(), cons = new ArrayList<>();
      boolean clinit = false;
      for (MethodNode m : cn.methods) {
        if (m.name.equals("<clinit>")) clinit = true;
        else if (m.name.equals("<init>")) cons.add(m);
        else methods.add(m);
      }
      int classMods = classModifiers(cn) & (PUBLIC | FINAL | INTERFACE | ABSTRACT);
      if ((classMods & INTERFACE) != 0) classMods = methods.size() > 0 ? classMods | ABSTRACT : classMods & ~ABSTRACT;
      dout.writeInt(classMods);
      List<String> itfs = new ArrayList<>();
      for (String i : cn.interfaces) itfs.add(i.replace('/', '.'));
      Collections.sort(itfs);
      for (String i : itfs) dout.writeUTF(i);
      List<FieldNode> fields = new ArrayList<>(cn.fields);
      fields.sort(Comparator.comparing(f -> f.name));
      for (FieldNode f : fields) {
        int mods = f.access & (PUBLIC | PRIVATE | PROTECTED | STATIC | FINAL | VOLATILE | TRANSIENT);
        if ((mods & PRIVATE) == 0 || (mods & (STATIC | TRANSIENT)) == 0) {
          dout.writeUTF(f.name);
          dout.writeInt(mods);
          dout.writeUTF(f.desc);
        }
      }
      if (clinit) {
        dout.writeUTF("<clinit>");
        dout.writeInt(STATIC);
        dout.writeUTF("()V");
      }
      int mask = PUBLIC | PRIVATE | PROTECTED | STATIC | FINAL | SYNCHRONIZED | NATIVE | ABSTRACT | STRICT;
      cons.sort(Comparator.comparing(m -> m.desc));
      for (MethodNode m : cons) {
        int mods = m.access & mask;
        if ((mods & PRIVATE) == 0) {
          dout.writeUTF("<init>");
          dout.writeInt(mods);
          dout.writeUTF(m.desc.replace('/', '.'));
        }
      }
      methods.sort(Comparator.comparing((MethodNode m) -> m.name).thenComparing(m -> m.desc));
      for (MethodNode m : methods) {
        int mods = m.access & mask;
        if ((mods & PRIVATE) == 0) {
          dout.writeUTF(m.name);
          dout.writeInt(mods);
          dout.writeUTF(m.desc.replace('/', '.'));
        }
      }
      dout.flush();
      byte[] hash = MessageDigest.getInstance("SHA").digest(bout.toByteArray());
      long h = 0;
      for (int i = Math.min(hash.length, 8) - 1; i >= 0; i--) h = (h << 8) | (hash[i] & 0xFF);
      return h;
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /** the class's serialVersionUID: its own static final long, else the default */
  static long of(ClassNode cn) {
    for (FieldNode f : cn.fields)
      if (f.name.equals("serialVersionUID") && f.desc.equals("J") && (f.access & (STATIC | FINAL)) == (STATIC | FINAL) && f.value instanceof Long) return (Long) f.value;
    return compute(cn);
  }
}

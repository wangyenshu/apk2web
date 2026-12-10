package com.a2w.jnitest;

import java.io.Externalizable;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectInputStream;
import java.io.ObjectOutput;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Serializable classes for the serialization check, and the object graph it writes. Plain Java: the expected bytes
 * in SerialChecks are what the JDK's ObjectOutputStream writes for sample().
 */
final class SerialModel {
  private SerialModel() {}

  enum Color { RED, GREEN { @Override public String toString() { return "green"; } }, BLUE }

  static class Person implements Serializable {
    private static final long serialVersionUID = 1L;
    String name;
    int age;
    double score;
    boolean active;
    char initial;
    long[] stamps = {1L, 2L};
    List<String> tags = new ArrayList<>();
    Map<String, Integer> counts = new LinkedHashMap<>();
    Person friend;
    Color favorite = Color.GREEN;
    transient int cache = 99;
    Person(String name, int age) {
      this.name = name;
      this.age = age;
      score = age / 4.0;
      active = age % 2 == 0;
      initial = name.charAt(0);
    }
  }

  /** no serialVersionUID of its own: the default one, from the class */
  static class Point implements Serializable {
    int x, y;
    Point(int x, int y) {
      this.x = x;
      this.y = y;
    }
    int sum() { return x + y; }
  }

  static class Custom implements Serializable {
    private static final long serialVersionUID = 2L;
    String a = "alpha";
    transient String secret = "s3";
    private void writeObject(ObjectOutputStream out) throws IOException {
      out.defaultWriteObject();
      out.writeInt(7);
      out.writeUTF(secret);
      out.writeObject(new Date(1000L));
    }
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
      in.defaultReadObject();
      int n = in.readInt();
      secret = in.readUTF() + n;
      Object d = in.readObject();
      if (!(d instanceof Date) || ((Date) d).getTime() != 1000L) throw new IOException("date");
    }
  }

  public static class Ext implements Externalizable {
    String v = "ext";
    int n = 4;
    public Ext() { }
    public void writeExternal(ObjectOutput out) throws IOException {
      out.writeUTF(v);
      out.writeInt(n);
    }
    public void readExternal(ObjectInput in) throws IOException {
      v = in.readUTF();
      n = in.readInt();
    }
  }

  static class Single implements Serializable {
    private static final long serialVersionUID = 3L;
    static final Single INSTANCE = new Single();
    private Object readResolve() { return INSTANCE; }
  }

  static class Tags extends ArrayList<String> {
    private static final long serialVersionUID = 4L;
    int extra = 5;
  }

  static class Base {
    int base;
    Base() { base = 42; }
  }
  static class Derived extends Base implements Serializable {
    private static final long serialVersionUID = 5L;
    String label = "d";
  }

  static class Failure extends IOException {
    private static final long serialVersionUID = 6L;
    int code;
    Failure(String message, int code) {
      super(message);
      this.code = code;
    }
  }

  static List<Object> sample() {
    Person ann = new Person("Ann", 30), bob = new Person("Bob", 31);
    ann.tags.add("t1");
    ann.tags.add("t2");
    ann.counts.put("a", 1);
    ann.counts.put("b", 2);
    ann.friend = bob;
    bob.friend = ann;
    Tags tags = new Tags();
    tags.add("x");
    TreeMap<String, Integer> tree = new TreeMap<>();
    tree.put("k", 1);
    return new ArrayList<>(Arrays.asList(ann, new Point(3, 4), new Custom(), new Ext(), Color.GREEN, Color.RED, Single.INSTANCE, tags, new Derived(),
        new Date(1234567890123L), new BigInteger("-123456789012345678901234567890"), new BigDecimal("2.50"), 7, 8L, "str", new int[] {1, 2, 3},
        new String[] {"a", "b"}, tree, Locale.US, new File("/x/y"), new LinkedList<>(Arrays.asList(1, 2)), ann));
  }

  /** what a graph holds, as text (identity of the cycle and of the shared person included) */
  static String describe(List<?> l) {
    StringBuilder b = new StringBuilder();
    Person ann = (Person) l.get(0);
    b.append(ann.name).append(ann.age).append(ann.score).append(ann.active).append(ann.initial).append(Arrays.toString(ann.stamps)).append(ann.tags).append(ann.counts)
        .append(ann.friend.name).append(ann.friend.friend == ann).append(ann.favorite).append(ann.cache).append('|');
    Point p = (Point) l.get(1);
    b.append(p.sum()).append('|');
    Custom c = (Custom) l.get(2);
    b.append(c.a).append(c.secret).append('|');
    Ext e = (Ext) l.get(3);
    b.append(e.v).append(e.n).append('|');
    b.append(l.get(4) == Color.GREEN).append(l.get(5) == Color.RED).append(l.get(6) == Single.INSTANCE).append('|');
    Tags t = (Tags) l.get(7);
    b.append(t).append(t.extra).append('|');
    Derived d = (Derived) l.get(8);
    b.append(d.label).append(d.base).append('|');
    b.append(((Date) l.get(9)).getTime()).append(',');
    for (int i = 10; i < 15; i++) b.append(l.get(i)).append(',');
    b.append(Arrays.toString((int[]) l.get(15))).append(Arrays.toString((String[]) l.get(16))).append(l.get(17)).append(l.get(18)).append(l.get(19)).append(l.get(20));
    b.append(l.get(21) == ann);
    return b.toString();
  }
}

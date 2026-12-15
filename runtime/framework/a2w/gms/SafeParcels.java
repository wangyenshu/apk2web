package a2w.gms;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.List;
import java.util.function.Consumer;

/**
 * SafeParcelable objects written field by field (the app's own classes read them: their CREATORs parse the fields by
 * id and skip the ones they do not know), and the objects' fields read back. The layout is SafeParcelWriter's: an
 * object header (field id 0x4F45, its size patched at the end), then each field's header (size << 16 | id, or
 * 0xFFFF0000 | id and the size) and value.
 */
final class SafeParcels {
  private SafeParcels() {}

  /** an object: its header, the fields the body writes, the size */
  static void object(Parcel p, Consumer<Parcel> body) {
    int start = SafeParcelWriter.writeObjectHeader(p);
    body.accept(p);
    SafeParcelWriter.finishObjectHeader(p, start);
  }
  /** an object as an AIDL "in" argument or result: 1 and the object (0 for none) */
  static void arg(Parcel p, Consumer<Parcel> body) {
    if (body == null) { p.writeInt(0); return; }
    p.writeInt(1);
    object(p, body);
  }
  /** an object as a field of another (writeParcelable) */
  static void field(Parcel p, int id, Consumer<Parcel> body) {
    int start = open(p, id);
    object(p, body);
    close(p, start);
  }
  /** a list of objects as a field (writeTypedList): the count, then each one's size and the object */
  static void list(Parcel p, int id, List<Consumer<Parcel>> bodies) {
    int start = open(p, id);
    p.writeInt(bodies.size());
    for (Consumer<Parcel> b : bodies) {
      int at = p.dataPosition();
      p.writeInt(1);
      int from = p.dataPosition();
      object(p, b);
      int end = p.dataPosition();
      p.setDataPosition(at);
      p.writeInt(end - from);
      p.setDataPosition(end);
    }
    close(p, start);
  }
  /** a list of the platform's parcelables (e.g. Location) as a field */
  static <T extends Parcelable> void parcelables(Parcel p, int id, List<T> items) {
    SafeParcelWriter.write(p, id, items, 0, false);
  }
  static int open(Parcel p, int id) {
    p.writeInt(0xFFFF0000 | id);
    p.writeInt(0);
    return p.dataPosition();
  }
  static void close(Parcel p, int start) {
    int end = p.dataPosition();
    p.setDataPosition(start - 4);
    p.writeInt(end - start);
    p.setDataPosition(end);
  }

  /** com.google.android.gms.common.api.Status (1000: version, 1: code, 2: message) */
  static Consumer<Parcel> status(int code, String message) {
    return p -> {
      SafeParcelWriter.write(p, 1000, 1);
      SafeParcelWriter.write(p, 1, code);
      if (message != null) SafeParcelWriter.write(p, 2, message, false);
    };
  }
  static final Consumer<Parcel> SUCCESS = status(0, null);
  /** com.google.android.gms.common.Feature (1: name, 2: old version, 3: version) */
  static Consumer<Parcel> feature(String name, long version) {
    return p -> {
      SafeParcelWriter.write(p, 1, name, false);
      SafeParcelWriter.write(p, 2, (int) version);
      SafeParcelWriter.write(p, 3, version);
    };
  }

  /** the fields of an object read from an AIDL "in" argument (null when the argument is null) */
  static Fields read(Parcel p) {
    if (p.readInt() == 0) return null;
    return readObject(p);
  }
  static Fields readObject(Parcel p) {
    Fields f = new Fields();
    int end = SafeParcelReader.readObjectHeader(p);
    while (p.dataPosition() < end) {
      int h = SafeParcelReader.readHeader(p);
      int id = SafeParcelReader.getFieldId(h);
      int size = (h & 0xFFFF0000) != 0xFFFF0000 ? h >>> 16 : p.readInt();
      f.put(id, p.dataPosition(), size);
      p.setDataPosition(p.dataPosition() + size);
    }
    f.parcel = p;
    p.setDataPosition(end);
    return f;
  }

  /**
   * the fields of an object: where each one's value is in the parcel. Read them before the transaction ends (the
   * caller recycles its parcel); reading one leaves the parcel's position where it was.
   */
  static final class Fields {
    Parcel parcel;
    private final java.util.HashMap<Integer, int[]> at = new java.util.HashMap<>();
    void put(int id, int pos, int size) { at.put(id, new int[] {pos, size}); }
    boolean has(int id) { return at.containsKey(id); }
    /** the value of a field, read where it is; dflt when it is absent or empty */
    private <T> T get(int id, T dflt, java.util.function.Function<Parcel, T> read) {
      int[] a = at.get(id);
      if (a == null || a[1] == 0) return dflt;
      int save = parcel.dataPosition();
      try { parcel.setDataPosition(a[0]); return read.apply(parcel); } finally { parcel.setDataPosition(save); }
    }
    int getInt(int id, int dflt) { return get(id, dflt, Parcel::readInt); }
    long getLong(int id, long dflt) { return get(id, dflt, Parcel::readLong); }
    float getFloat(int id, float dflt) { return get(id, dflt, Parcel::readFloat); }
    boolean getBoolean(int id, boolean dflt) { return get(id, dflt, q -> q.readInt() != 0); }
    String getString(int id) { return get(id, null, Parcel::readString); }
    android.os.IBinder getBinder(int id) { return get(id, null, Parcel::readStrongBinder); }
    android.os.Bundle getBundle(int id) { return get(id, null, Parcel::readBundle); }
    <T> T getParcelable(int id, Parcelable.Creator<T> c) { return get(id, null, c::createFromParcel); }
    /** an object field (a nested SafeParcelable) */
    Fields getObject(int id) { return get(id, null, SafeParcels::readObject); }
    /** a list or array of objects (null elements dropped) */
    java.util.List<Fields> getObjects(int id) {
      return get(id, new java.util.ArrayList<>(), q -> {
        java.util.ArrayList<Fields> l = new java.util.ArrayList<>();
        int n = q.readInt();
        for (int i = 0; i < n; i++) {
          int size = q.readInt();
          if (size == 0) continue;
          int from = q.dataPosition();
          l.add(readObject(q));
          q.setDataPosition(from + size);
        }
        return l;
      });
    }
  }
}

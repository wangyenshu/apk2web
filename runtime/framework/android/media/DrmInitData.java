// Ported from AOSP frameworks/base media/java/android/media/DrmInitData.java (android15-release, Apache License 2.0).
package android.media;

import java.util.Arrays;
import java.util.Objects;

/** Encapsulates initialization data required by a {@link MediaDrm} instance. */
public abstract class DrmInitData {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DrmInitData(a2w.Hidden hidden) { }

  /** @deprecated Use {@link #getSchemeInitDataCount} and {@link #getSchemeInitDataAt} instead. */
  @Deprecated
  public abstract android.media.DrmInitData.SchemeInitData get(a2w.jdk.util.UUID schemeUuid);

  public int getSchemeInitDataCount() { return 0; }

  public android.media.DrmInitData.SchemeInitData getSchemeInitDataAt(int index) { throw new IndexOutOfBoundsException(); }

  /** (the runtime: MediaExtractor's init data for a file's pssh boxes) */
  static DrmInitData a2w$of(java.util.List<SchemeInitData> list) {
    final SchemeInitData[] all = list.toArray(new SchemeInitData[0]);
    final java.util.HashMap<a2w.jdk.util.UUID, SchemeInitData> map = new java.util.HashMap<>();
    for (SchemeInitData s : all) map.put(s.uuid, s);
    return new DrmInitData((a2w.Hidden) null) {
      @Override public SchemeInitData get(a2w.jdk.util.UUID schemeUuid) { return map.get(schemeUuid); }
      @Override public int getSchemeInitDataCount() { return all.length; }
      @Override public SchemeInitData getSchemeInitDataAt(int index) { return all[index]; }
    };
  }
  /** (the runtime: MediaExtractor's init data for a WebM key id, which is not per scheme) */
  static DrmInitData a2w$single(final SchemeInitData s) {
    return new DrmInitData((a2w.Hidden) null) {
      @Override public SchemeInitData get(a2w.jdk.util.UUID schemeUuid) { return s; }
      @Override public int getSchemeInitDataCount() { return 1; }
      @Override public SchemeInitData getSchemeInitDataAt(int index) { return s; }
    };
  }

  /** Scheme initialization data. */
  public static final class SchemeInitData {
    /** The Nil UUID, as defined in RFC 4122, section 4.1.7. */
    public static final a2w.jdk.util.UUID UUID_NIL = new a2w.jdk.util.UUID(0, 0);
    /** The UUID associated with this scheme initialization data. May be {@link #UUID_NIL} if unknown or not applicable. */
    public final a2w.jdk.util.UUID uuid;
    /** The mimetype for the data. */
    public final java.lang.String mimeType;
    /** The initialization data. */
    public final byte[] data;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SchemeInitData(a2w.Hidden hidden) { this(UUID_NIL, "", new byte[0]); }
    public SchemeInitData(a2w.jdk.util.UUID uuid, java.lang.String mimeType, byte[] data) {
      this.uuid = Objects.requireNonNull(uuid);
      this.mimeType = Objects.requireNonNull(mimeType);
      this.data = Objects.requireNonNull(data);
    }

    @Override public boolean equals(java.lang.Object obj) {
      if (!(obj instanceof SchemeInitData)) return false;
      if (obj == this) return true;
      SchemeInitData other = (SchemeInitData) obj;
      return uuid.equals(other.uuid) && mimeType.equals(other.mimeType) && Arrays.equals(data, other.data);
    }

    @Override public int hashCode() { return uuid.hashCode() + 31 * (mimeType.hashCode() + 31 * Arrays.hashCode(data)); }
  }
}

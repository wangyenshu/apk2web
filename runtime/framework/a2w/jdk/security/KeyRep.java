package a2w.jdk.security;

import java.io.ObjectStreamException;
import java.util.Locale;

/** java.security.KeyRep: a key's serialized form, resolved back into a key through the providers. */
public class KeyRep implements java.io.Serializable {
  private static final long serialVersionUID = -4757683898830641853L;
  public static enum Type { SECRET, PUBLIC, PRIVATE }
  private static final String PKCS8 = "PKCS#8", X509 = "X.509", RAW = "RAW";
  private final Type type;
  private final String algorithm, format;
  private final byte[] encoded;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyRep(a2w.Hidden hidden) { type = null; algorithm = format = null; encoded = null; }
  public KeyRep(Type type, String algorithm, String format, byte[] encoded) {
    if (type == null || algorithm == null || format == null || encoded == null) throw new NullPointerException("invalid null input(s)");
    this.type = type;
    this.algorithm = algorithm;
    this.format = format.toUpperCase(Locale.ENGLISH);
    this.encoded = encoded.clone();
  }

  protected Object readResolve() throws ObjectStreamException {
    try {
      if (type == Type.SECRET && RAW.equals(format)) return new a2w.jdk.crypto.spec.SecretKeySpec(encoded, algorithm);
      if (type == Type.PUBLIC && X509.equals(format)) {
        return KeyFactory.getInstance(algorithm).generatePublic(new a2w.jdk.security.spec.X509EncodedKeySpec(encoded));
      }
      if (type == Type.PRIVATE && PKCS8.equals(format)) {
        return KeyFactory.getInstance(algorithm).generatePrivate(new a2w.jdk.security.spec.PKCS8EncodedKeySpec(encoded));
      }
      throw new a2w.jdk.io.NotSerializableException("unrecognized type/format combination: " + type + "/" + format);
    } catch (a2w.jdk.io.NotSerializableException e) {
      throw e;
    } catch (Exception e) {
      a2w.jdk.io.NotSerializableException n = new a2w.jdk.io.NotSerializableException("java.security.Key: [" + type + "] [" + algorithm + "] [" + format + "]");
      n.initCause(e);
      throw n;
    }
  }
}

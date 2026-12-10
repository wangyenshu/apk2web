// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in as Connectivity's IpSecAlgorithm:
// the kernel's algorithm names, their key and truncation lengths. Every algorithm is supported (the page has no kernel
// whose crypto could lack one).
package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** This class represents a single algorithm that can be used by an IpSecTransform. */
public final class IpSecAlgorithm implements Parcelable {
  /** @hide Null cipher. */
  public static final String CRYPT_NULL = "ecb(cipher_null)";
  public static final String CRYPT_AES_CBC = "cbc(aes)";
  public static final String CRYPT_AES_CTR = "rfc3686(ctr(aes))";
  public static final String AUTH_HMAC_MD5 = "hmac(md5)";
  public static final String AUTH_HMAC_SHA1 = "hmac(sha1)";
  public static final String AUTH_HMAC_SHA256 = "hmac(sha256)";
  public static final String AUTH_HMAC_SHA384 = "hmac(sha384)";
  public static final String AUTH_HMAC_SHA512 = "hmac(sha512)";
  public static final String AUTH_AES_XCBC = "xcbc(aes)";
  public static final String AUTH_AES_CMAC = "cmac(aes)";
  public static final String AUTH_CRYPT_AES_GCM = "rfc4106(gcm(aes))";
  public static final String AUTH_CRYPT_CHACHA20_POLY1305 = "rfc7539esp(chacha20,poly1305)";

  private static final Set<String> ENABLED_ALGOS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
      CRYPT_AES_CBC, CRYPT_AES_CTR, AUTH_HMAC_MD5, AUTH_HMAC_SHA1, AUTH_HMAC_SHA256, AUTH_HMAC_SHA384, AUTH_HMAC_SHA512,
      AUTH_AES_XCBC, AUTH_AES_CMAC, AUTH_CRYPT_AES_GCM, AUTH_CRYPT_CHACHA20_POLY1305)));

  private final String mName;
  private final byte[] mKey;
  private final int mTruncLenBits;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public IpSecAlgorithm(a2w.Hidden hidden) { mName = null; mKey = new byte[0]; mTruncLenBits = 0; }
  /** Creates an IpSecAlgorithm of one of the supported types. */
  public IpSecAlgorithm(String algorithm, byte[] key) { this(algorithm, key, 0); }
  /** Creates an IpSecAlgorithm of one of the supported types, with a truncation length for authentication. */
  public IpSecAlgorithm(String algorithm, byte[] key, int truncLenBits) {
    mName = algorithm;
    mKey = key.clone();
    mTruncLenBits = truncLenBits;
    checkValidOrThrow(mName, mKey.length * 8, mTruncLenBits);
  }

  public String getName() { return mName; }
  public byte[] getKey() { return mKey.clone(); }
  public int getTruncationLengthBits() { return mTruncLenBits; }
  /** The set of supported algorithms. */
  public static Set<String> getSupportedAlgorithms() { return ENABLED_ALGOS; }

  private static void checkValidOrThrow(String name, int keyLen, int truncLen) {
    final boolean isValidLen;
    final boolean isValidTruncLen;
    if (!getSupportedAlgorithms().contains(name)) throw new IllegalArgumentException("Unsupported algorithm: " + name);
    switch (name) {
      case CRYPT_AES_CBC:
        isValidLen = keyLen == 128 || keyLen == 192 || keyLen == 256;
        isValidTruncLen = true;
        break;
      case CRYPT_AES_CTR:
        // the keying material for AES-CTR is a key plus a 32-bit salt
        isValidLen = keyLen == 128 + 32 || keyLen == 192 + 32 || keyLen == 256 + 32;
        isValidTruncLen = true;
        break;
      case AUTH_HMAC_MD5:
        isValidLen = keyLen == 128;
        isValidTruncLen = truncLen >= 96 && truncLen <= 128;
        break;
      case AUTH_HMAC_SHA1:
        isValidLen = keyLen == 160;
        isValidTruncLen = truncLen >= 96 && truncLen <= 160;
        break;
      case AUTH_HMAC_SHA256:
        isValidLen = keyLen == 256;
        isValidTruncLen = truncLen >= 96 && truncLen <= 256;
        break;
      case AUTH_HMAC_SHA384:
        isValidLen = keyLen == 384;
        isValidTruncLen = truncLen >= 192 && truncLen <= 384;
        break;
      case AUTH_HMAC_SHA512:
        isValidLen = keyLen == 512;
        isValidTruncLen = truncLen >= 256 && truncLen <= 512;
        break;
      case AUTH_AES_XCBC:
      case AUTH_AES_CMAC:
        isValidLen = keyLen == 128;
        isValidTruncLen = truncLen == 96;
        break;
      case AUTH_CRYPT_AES_GCM:
        // the keying material for GCM is a key plus a 32-bit salt
        isValidLen = keyLen == 128 + 32 || keyLen == 192 + 32 || keyLen == 256 + 32;
        isValidTruncLen = truncLen == 64 || truncLen == 96 || truncLen == 128;
        break;
      case AUTH_CRYPT_CHACHA20_POLY1305:
        // the keying material for ChaCha20Poly1305 is a key plus a 32-bit salt
        isValidLen = keyLen == 256 + 32;
        isValidTruncLen = truncLen == 128;
        break;
      default:
        throw new IllegalArgumentException("Couldn't find an algorithm: " + name);
    }
    if (!isValidLen) throw new IllegalArgumentException("Invalid key material keyLength: " + keyLen);
    if (!isValidTruncLen) throw new IllegalArgumentException("Invalid truncation keyLength: " + truncLen);
  }

  /** @hide */
  public boolean isAuthentication() {
    switch (getName()) {
      case AUTH_HMAC_MD5: case AUTH_HMAC_SHA1: case AUTH_HMAC_SHA256: case AUTH_HMAC_SHA384: case AUTH_HMAC_SHA512:
      case AUTH_AES_XCBC: case AUTH_AES_CMAC:
        return true;
      default:
        return false;
    }
  }
  /** @hide */
  public boolean isEncryption() { return getName().equals(CRYPT_AES_CBC) || getName().equals(CRYPT_AES_CTR); }
  /** @hide */
  public boolean isAead() { return getName().equals(AUTH_CRYPT_AES_GCM) || getName().equals(AUTH_CRYPT_CHACHA20_POLY1305); }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel out, int flags) {
    out.writeString(mName);
    out.writeByteArray(mKey);
    out.writeInt(mTruncLenBits);
  }
  public static final Parcelable.Creator<IpSecAlgorithm> CREATOR = new Parcelable.Creator<IpSecAlgorithm>() {
    public IpSecAlgorithm createFromParcel(Parcel in) { return new IpSecAlgorithm(in.readString(), in.createByteArray(), in.readInt()); }
    public IpSecAlgorithm[] newArray(int size) { return new IpSecAlgorithm[size]; }
  };

  @Override public String toString() { return "{mName=" + mName + ", mTruncLenBits=" + mTruncLenBits + "}"; }

  /** @hide */
  public static boolean equals(IpSecAlgorithm lhs, IpSecAlgorithm rhs) {
    if (lhs == null || rhs == null) return lhs == rhs;
    return lhs.mName.equals(rhs.mName) && Arrays.equals(lhs.mKey, rhs.mKey) && lhs.mTruncLenBits == rhs.mTruncLenBits;
  }
}

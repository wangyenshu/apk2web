// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in (as AOSP's MediaCrypto.java, its
// natives the ClearKey plugin's crypto side: the session's keys decrypt MediaCodec's secure buffers).
package android.media;

/** MediaCrypto class can be used in conjunction with {@link android.media.MediaCodec} to decode encrypted media data. */
public final class MediaCrypto {
  private byte[] mSessionId;
  private boolean mReleased;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaCrypto(a2w.Hidden hidden) { }

  public MediaCrypto(a2w.jdk.util.UUID uuid, byte[] sessionId) throws android.media.MediaCryptoException {
    this((a2w.Hidden) null);
    if (!a2w.media.ClearKey.isClearKey(bytes(uuid))) throw new MediaCryptoException("Failed to instantiate crypto object.");
    if (sessionId == null || !a2w.media.ClearKey.sessionOpen(sessionId)) throw new MediaCryptoException("Failed to instantiate crypto object.");
    mSessionId = sessionId.clone();
    install();
  }

  public static boolean isCryptoSchemeSupported(a2w.jdk.util.UUID uuid) { return a2w.media.ClearKey.isClearKey(bytes(uuid)); }

  static byte[] bytes(a2w.jdk.util.UUID uuid) {
    long msb = uuid.getMostSignificantBits(), lsb = uuid.getLeastSignificantBits();
    byte[] b = new byte[16];
    for (int i = 0; i < 8; ++i) { b[i] = (byte) (msb >>> (8 * (7 - i))); b[8 + i] = (byte) (lsb >>> (8 * (7 - i))); }
    return b;
  }

  /** (ClearKey decrypts in software: no secure decoder) */
  public boolean requiresSecureDecoderComponent(java.lang.String mime) {
    if (mReleased) throw new IllegalStateException();
    if (mime == null) throw new IllegalArgumentException("mime is null");
    return false;
  }

  public void setMediaDrmSession(byte[] sessionId) throws android.media.MediaCryptoException {
    if (mReleased) throw new IllegalStateException();
    if (sessionId == null || !a2w.media.ClearKey.sessionOpen(sessionId)) throw new MediaCryptoException("Failed to set session");
    mSessionId = sessionId.clone();
  }

  public void release() { mReleased = true; }
  @Override protected void finalize() { release(); }

  /** the codec's decryption asks the session for its keys */
  static void install() {
    if (a2w.media.Cenc.keys == null) {
      a2w.media.Cenc.keys = (crypto, keyId) -> crypto == null || crypto.mReleased ? null : a2w.media.ClearKey.keyFor(crypto.mSessionId, keyId);
    }
  }
}

// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

public final class MediaDescrambler implements java.lang.AutoCloseable {
  public static final byte SCRAMBLE_CONTROL_EVEN_KEY = (byte) 2;
  public static final byte SCRAMBLE_CONTROL_ODD_KEY = (byte) 3;
  public static final byte SCRAMBLE_CONTROL_RESERVED = (byte) 1;
  public static final byte SCRAMBLE_CONTROL_UNSCRAMBLED = (byte) 0;
  public static final byte SCRAMBLE_FLAG_PES_HEADER = (byte) 1;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaDescrambler(a2w.Hidden hidden) { }
  /** (no conditional access system: no descrambler for any system id) */
  public MediaDescrambler(int CA_system_id) throws android.media.MediaCasException.UnsupportedCasException { this((a2w.Hidden) null); throw new MediaCasException.UnsupportedCasException("Unsupported CA_system_id " + CA_system_id); }
  public void close() {  }
  public int descramble(java.nio.ByteBuffer srcBuf, java.nio.ByteBuffer dstBuf, android.media.MediaCodec.CryptoInfo cryptoInfo) { throw new IllegalStateException("Descrambler has been released"); }
  protected void finalize() {  }
  public boolean requiresSecureDecoderComponent(java.lang.String mime) { throw new IllegalStateException("Descrambler has been released"); }
  public void setMediaCasSession(android.media.MediaCas.Session session) { throw new IllegalStateException("Descrambler has been released"); }
}

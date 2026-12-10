// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

public class MediaCasStateException extends java.lang.IllegalStateException {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  private final int mErrorCode;
  private final String mDiagnosticInfo;
  public MediaCasStateException(a2w.Hidden hidden) { this(0, null); }
  MediaCasStateException(int err, String msg) {
    super(msg);
    mErrorCode = err;
    mDiagnosticInfo = "android.media.MediaCas.Status.error_" + (err < 0 ? "neg_" : "") + Math.abs(err);
  }
  /** a string that may be used for logging or diagnostics */
  public java.lang.String getDiagnosticInfo() { return mDiagnosticInfo; }
}

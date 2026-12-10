// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

public class MediaCasException extends java.lang.Exception {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MediaCasException(a2w.Hidden hidden) { super(); }
  MediaCasException(String detailMessage) { super(detailMessage); }

    public static final class DeniedByServerException extends android.media.MediaCasException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public DeniedByServerException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
    DeniedByServerException(String detailMessage) { super(detailMessage); }
  }

    public static final class InsufficientResourceException extends android.media.MediaCasException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public InsufficientResourceException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
    InsufficientResourceException(String detailMessage) { super(detailMessage); }
  }

    public static final class NotProvisionedException extends android.media.MediaCasException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public NotProvisionedException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
    NotProvisionedException(String detailMessage) { super(detailMessage); }
  }

    public static final class ResourceBusyException extends android.media.MediaCasException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ResourceBusyException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
    ResourceBusyException(String detailMessage) { super(detailMessage); }
  }

    public static final class UnsupportedCasException extends android.media.MediaCasException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public UnsupportedCasException(a2w.Hidden hidden) { super((a2w.Hidden) null); }
    UnsupportedCasException(String detailMessage) { super(detailMessage); }
  }
}

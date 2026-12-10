package android.webkit;

/** Maps file extensions to MIME types and back (the device's MIME table, a2w.MimeTypes). */
public class MimeTypeMap {
  private static final MimeTypeMap sMimeTypeMap = new MimeTypeMap();
  private MimeTypeMap() {}
  public static MimeTypeMap getSingleton() { return sMimeTypeMap; }
  /** the extension of the file name at the end of a URL path ("" when there is none or the name has unusual characters) */
  public static String getFileExtensionFromUrl(String url) {
    if (url != null && !url.isEmpty()) {
      int fragment = url.lastIndexOf('#');
      if (fragment > 0) url = url.substring(0, fragment);
      int query = url.lastIndexOf('?');
      if (query > 0) url = url.substring(0, query);
      int filenamePos = url.lastIndexOf('/');
      String filename = 0 <= filenamePos ? url.substring(filenamePos + 1) : url;
      if (!filename.isEmpty() && filename.matches("[a-zA-Z_0-9\\.\\-\\(\\)\\%]+")) {
        int dotPos = filename.lastIndexOf('.');
        if (0 <= dotPos) return filename.substring(dotPos + 1);
      }
    }
    return "";
  }
  public boolean hasMimeType(String mimeType) { return a2w.MimeTypes.hasType(mimeType); }
  public String getMimeTypeFromExtension(String extension) { return a2w.MimeTypes.typeOf(extension); }
  public boolean hasExtension(String extension) { return a2w.MimeTypes.typeOf(extension) != null; }
  public String getExtensionFromMimeType(String mimeType) { return a2w.MimeTypes.extensionOf(mimeType); }
}

package android.graphics;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * android.graphics.BitmapRegionDecoder: the encoded image is kept and decoded whole on the first region asked for;
 * a region is that image's rectangle, subsampled by inSampleSize, with the parts outside the image left transparent.
 */
public final class BitmapRegionDecoder {
  private final byte[] data;
  private final int width, height;
  private Bitmap full;
  private boolean recycled;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public BitmapRegionDecoder(a2w.Hidden hidden) { data = null; width = height = 0; }

  private BitmapRegionDecoder(byte[] data) throws IOException {
    this.data = data;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(data, 0, data.length, o);
    if (o.outWidth <= 0 || o.outHeight <= 0) throw new IOException("Image format not supported");
    width = o.outWidth;
    height = o.outHeight;
  }

  public static BitmapRegionDecoder newInstance(byte[] data, int offset, int length) throws IOException {
    if ((offset | length) < 0 || data.length < offset + length) throw new ArrayIndexOutOfBoundsException();
    return new BitmapRegionDecoder(java.util.Arrays.copyOfRange(data, offset, offset + length));
  }

  public static BitmapRegionDecoder newInstance(byte[] data, int offset, int length, boolean isShareable) throws IOException {
    return newInstance(data, offset, length);
  }

  public static BitmapRegionDecoder newInstance(InputStream is) throws IOException {
    if (is == null) return null;
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[16384];
    for (int n; (n = is.read(buf)) > 0; ) out.write(buf, 0, n);
    return new BitmapRegionDecoder(out.toByteArray());
  }

  public static BitmapRegionDecoder newInstance(InputStream is, boolean isShareable) throws IOException { return newInstance(is); }

  public static BitmapRegionDecoder newInstance(String pathName) throws IOException {
    try (InputStream in = new FileInputStream(pathName)) {
      return newInstance(in);
    }
  }

  public static BitmapRegionDecoder newInstance(String pathName, boolean isShareable) throws IOException { return newInstance(pathName); }

  public static BitmapRegionDecoder newInstance(a2w.jdk.FileDescriptor fd, boolean isShareable) throws IOException {
    try (InputStream in = new a2w.jdk.FileInputStream(fd)) {
      return newInstance(in);
    }
  }

  public static BitmapRegionDecoder newInstance(android.os.ParcelFileDescriptor pfd) throws IOException {
    return newInstance(pfd.getFileDescriptor(), false);
  }

  private void checkRecycled(String m) {
    if (recycled) throw new IllegalStateException(m);
  }

  public Bitmap decodeRegion(Rect rect, BitmapFactory.Options options) {
    checkRecycled("decodeRegion called on recycled region decoder");
    if (rect == null) throw new NullPointerException();
    if (rect.right <= 0 || rect.bottom <= 0 || rect.left >= width || rect.top >= height)
      throw new IllegalArgumentException("rectangle is outside the image");
    synchronized (this) {
      if (full == null) full = BitmapFactory.decodeByteArray(data, 0, data.length);
    }
    if (full == null) return null;
    int sample = options == null || options.inSampleSize < 1 ? 1 : Integer.highestOneBit(options.inSampleSize);
    int w = (rect.width() + sample - 1) / sample, h = (rect.height() + sample - 1) / sample;
    Bitmap.Config config = options != null && options.inPreferredConfig != null && options.inPreferredConfig != Bitmap.Config.HARDWARE
        ? options.inPreferredConfig : Bitmap.Config.ARGB_8888;
    Bitmap out = options != null && options.inBitmap != null && options.inBitmap.isMutable() && options.inBitmap.getWidth() >= w
        && options.inBitmap.getHeight() >= h ? options.inBitmap : Bitmap.createBitmap(w, h, config);
    if (out == (options == null ? null : options.inBitmap)) out.eraseColor(Color.TRANSPARENT);
    Rect src = new Rect(Math.max(rect.left, 0), Math.max(rect.top, 0), Math.min(rect.right, width), Math.min(rect.bottom, height));
    RectF dst = new RectF((src.left - rect.left) / (float) sample, (src.top - rect.top) / (float) sample,
        (src.right - rect.left) / (float) sample, (src.bottom - rect.top) / (float) sample);
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
    new Canvas(out).drawBitmap(full, src, dst, p);
    if (options != null) {
      options.outWidth = w;
      options.outHeight = h;
      options.outMimeType = null;
    }
    return out;
  }

  public int getWidth() {
    checkRecycled("getWidth called on recycled region decoder");
    return width;
  }

  public int getHeight() {
    checkRecycled("getHeight called on recycled region decoder");
    return height;
  }

  public boolean isRecycled() { return recycled; }

  public void recycle() {
    if (recycled) return;
    recycled = true;
    if (full != null) full.recycle();
    full = null;
  }

  @Override protected void finalize() throws Throwable {
    try {
      recycle();
    } finally {
      super.finalize();
    }
  }
}

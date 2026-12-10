package android.graphics.pdf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * android.graphics.pdf.PdfDocument: each page's canvas draws on a bitmap at twice the page's resolution (144 dpi:
 * the page is in PostScript points), which becomes the page's image, compressed, when the page is finished; writeTo
 * writes a PDF 1.4 file of those pages. The canvas reports the page's size and its origin is the content rectangle's
 * corner, clipped to it, as on Android. Text is pixels, not text.
 */
public class PdfDocument {
  static final int SCALE = 2;

  private final ArrayList<PageInfo> pages = new ArrayList<>();
  private final ArrayList<byte[]> images = new ArrayList<>();
  private final ArrayList<int[]> sizes = new ArrayList<>();
  private Page current;
  private boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PdfDocument(a2w.Hidden hidden) { }

  public PdfDocument() { }

  public Page startPage(PageInfo pageInfo) {
    throwIfClosed();
    throwIfCurrentPageNotFinished();
    if (pageInfo == null) throw new IllegalArgumentException("page cannot be null");
    final int w = pageInfo.mPageWidth, h = pageInfo.mPageHeight;
    Bitmap bitmap = Bitmap.createBitmap(w * SCALE, h * SCALE, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bitmap) {
      @Override public int getWidth() { return w; }
      @Override public int getHeight() { return h; }
    };
    canvas.scale(SCALE, SCALE);
    Rect r = pageInfo.mContentRect;
    canvas.clipRect(r);
    canvas.translate(r.left, r.top);
    current = new Page(canvas, bitmap, pageInfo);
    return current;
  }

  public void finishPage(Page page) {
    throwIfClosed();
    if (page == null) throw new IllegalArgumentException("page cannot be null");
    if (page != current) throw new IllegalStateException("invalid page");
    if (page.isFinished()) throw new IllegalStateException("page already finished");
    pages.add(page.getInfo());
    images.add(encode(page.bitmap));
    sizes.add(new int[] {page.bitmap.getWidth(), page.bitmap.getHeight()});
    current = null;
    page.finish();
  }

  /** the page's pixels over white as 8-bit RGB, deflated */
  private static byte[] encode(Bitmap b) {
    int w = b.getWidth(), h = b.getHeight();
    int[] row = new int[w];
    byte[] rgb = new byte[w * 3];
    java.util.zip.Deflater d = new java.util.zip.Deflater(6);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    java.util.zip.DeflaterOutputStream z = new java.util.zip.DeflaterOutputStream(out, d);
    try {
      for (int y = 0; y < h; y++) {
        b.getPixels(row, 0, w, 0, y, w, 1);
        for (int x = 0, k = 0; x < w; x++) {
          int p = row[x], a = p >>> 24;
          int r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, bl = p & 0xff;
          if (a != 255) {   // over white
            r = (r * a + 255 * (255 - a)) / 255;
            g = (g * a + 255 * (255 - a)) / 255;
            bl = (bl * a + 255 * (255 - a)) / 255;
          }
          rgb[k++] = (byte) r;
          rgb[k++] = (byte) g;
          rgb[k++] = (byte) bl;
        }
        z.write(rgb);
      }
      z.close();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    } finally {
      d.end();
    }
    return out.toByteArray();
  }

  public void writeTo(OutputStream out) throws IOException {
    throwIfClosed();
    throwIfCurrentPageNotFinished();
    if (out == null) throw new IllegalArgumentException("out cannot be null!");
    Writer w = new Writer(out);
    int n = pages.size();
    // objects: 1 catalog, 2 pages, then per page: page, contents, image
    w.text("%PDF-1.4\n%âãÏÓ\n");
    w.object(1, "<< /Type /Catalog /Pages 2 0 R >>");
    StringBuilder kids = new StringBuilder();
    for (int i = 0; i < n; i++) kids.append(3 + 3 * i).append(" 0 R ");
    w.object(2, "<< /Type /Pages /Kids [" + kids.toString().trim() + "] /Count " + n + " >>");
    for (int i = 0; i < n; i++) {
      PageInfo p = pages.get(i);
      int page = 3 + 3 * i, contents = page + 1, image = page + 2;
      w.object(page, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + p.mPageWidth + " " + p.mPageHeight + "] /Resources << /XObject << /Im"
          + i + " " + image + " 0 R >> >> /Contents " + contents + " 0 R >>");
      byte[] ops = ("q " + p.mPageWidth + " 0 0 " + p.mPageHeight + " 0 0 cm /Im" + i + " Do Q\n").getBytes(StandardCharsets.ISO_8859_1);
      w.stream(contents, "<< /Length " + ops.length + " >>", ops);
      byte[] px = images.get(i);
      int[] sz = sizes.get(i);
      w.stream(image, "<< /Type /XObject /Subtype /Image /Width " + sz[0] + " /Height " + sz[1]
          + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode /Length " + px.length + " >>", px);
    }
    w.trailer(3 + 3 * n);
    out.flush();
  }

  /** a PDF file's bytes, with the offsets of its objects for the cross-reference table */
  private static final class Writer {
    final OutputStream out;
    long pos;
    final ArrayList<Long> offsets = new ArrayList<>();
    Writer(OutputStream out) { this.out = out; }
    void bytes(byte[] b) throws IOException { out.write(b); pos += b.length; }
    void text(String s) throws IOException { bytes(s.getBytes(StandardCharsets.ISO_8859_1)); }
    void mark(int id) {
      while (offsets.size() < id) offsets.add(0L);
      offsets.set(id - 1, pos);
    }
    void object(int id, String body) throws IOException {
      mark(id);
      text(id + " 0 obj\n" + body + "\nendobj\n");
    }
    void stream(int id, String dict, byte[] data) throws IOException {
      mark(id);
      text(id + " 0 obj\n" + dict + "\nstream\n");
      bytes(data);
      text("\nendstream\nendobj\n");
    }
    void trailer(int size) throws IOException {
      long xref = pos;
      StringBuilder sb = new StringBuilder("xref\n0 ").append(size).append("\n0000000000 65535 f \n");
      for (int i = 1; i < size; i++) {
        String o = Long.toString(offsets.get(i - 1));
        for (int k = o.length(); k < 10; k++) sb.append('0');
        sb.append(o).append(" 00000 n \n");
      }
      sb.append("trailer\n<< /Size ").append(size).append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
      text(sb.toString());
    }
  }

  public List<PageInfo> getPages() { return Collections.unmodifiableList(pages); }

  public void close() {
    throwIfCurrentPageNotFinished();
    closed = true;
    images.clear();
  }

  @Override protected void finalize() throws Throwable {
    super.finalize();
  }

  private void throwIfCurrentPageNotFinished() {
    if (current != null) throw new IllegalStateException("Current page not finished!");
  }

  private void throwIfClosed() {
    if (closed) throw new IllegalStateException("document is closed!");
  }

  /** a page being drawn: its canvas until it is finished */
  public static final class Page {
    private final PageInfo info;
    final Bitmap bitmap;
    private Canvas canvas;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Page(a2w.Hidden hidden) { info = null; bitmap = null; }

    Page(Canvas canvas, Bitmap bitmap, PageInfo info) {
      this.canvas = canvas;
      this.bitmap = bitmap;
      this.info = info;
    }

    public Canvas getCanvas() { return canvas; }

    public PageInfo getInfo() { return info; }

    boolean isFinished() { return canvas == null; }

    void finish() {
      canvas = null;
      bitmap.recycle();
    }
  }

  /** a page's size in points, its number and the rectangle its content is drawn in */
  public static final class PageInfo {
    int mPageWidth, mPageHeight, mPageNumber;
    Rect mContentRect;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public PageInfo(a2w.Hidden hidden) { }

    private PageInfo() { }

    public int getPageWidth() { return mPageWidth; }

    public int getPageHeight() { return mPageHeight; }

    public Rect getContentRect() { return mContentRect; }

    public int getPageNumber() { return mPageNumber; }

    public static final class Builder {
      private final PageInfo info = new PageInfo();

      /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
      public Builder(a2w.Hidden hidden) { }

      public Builder(int pageWidth, int pageHeight, int pageNumber) {
        if (pageWidth <= 0) throw new IllegalArgumentException("page width must be positive");
        if (pageHeight <= 0) throw new IllegalArgumentException("page width must be positive");
        if (pageNumber < 0) throw new IllegalArgumentException("pageNumber must be non negative");
        info.mPageWidth = pageWidth;
        info.mPageHeight = pageHeight;
        info.mPageNumber = pageNumber;
      }

      public Builder setContentRect(Rect contentRect) {
        if (contentRect != null && (contentRect.left < 0 || contentRect.top < 0 || contentRect.right > info.mPageWidth
            || contentRect.bottom > info.mPageHeight)) throw new IllegalArgumentException("contentRect does not fit the page");
        info.mContentRect = contentRect;
        return this;
      }

      public PageInfo create() {
        if (info.mContentRect == null) info.mContentRect = new Rect(0, 0, info.mPageWidth, info.mPageHeight);
        return info;
      }
    }
  }
}

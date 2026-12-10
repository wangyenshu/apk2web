package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.pdf.LoadParams;
import android.graphics.pdf.PdfRenderer;
import android.graphics.pdf.PdfRendererPreV;
import android.graphics.pdf.content.PdfPageGotoLinkContent;
import android.graphics.pdf.content.PdfPageLinkContent;
import android.graphics.pdf.content.PdfPageTextContent;
import android.graphics.pdf.models.FormEditRecord;
import android.graphics.pdf.models.FormWidgetInfo;
import android.graphics.pdf.models.PageMatchBounds;
import android.graphics.pdf.models.selection.PageSelection;
import android.graphics.pdf.models.selection.SelectionBoundary;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

/** PdfRenderer on the test's PDFs (assets/forms.pdf; see mkpdf.py): pages, rendering, text, search, selection, links, alt text, forms, saving, passwords. */
final class PdfRendererChecks {
  private PdfRendererChecks() {}

  static File asset(MainActivity t, String name) throws Exception {
    File f = new File(t.getCacheDir(), name);
    try (InputStream in = t.getAssets().open(name); FileOutputStream out = new FileOutputStream(f)) {
      byte[] buf = new byte[4096];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    }
    return f;
  }
  static boolean near(int c, int r, int g, int b) {
    return Math.abs(Color.red(c) - r) < 60 && Math.abs(Color.green(c) - g) < 60 && Math.abs(Color.blue(c) - b) < 60;
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      ok = checks(t, b);
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "pdf", e);
      b.append(' ').append(e);
      ok = false;
    }
    t.check("PdfRenderer: pages, rendering, text, search, selection, links, alt text, forms and saving, passwords", ok, b.toString());
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    File file = asset(t, "forms.pdf");
    PdfRenderer r = new PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY));
    PdfRenderer.Page p0 = r.openPage(0);
    boolean doc = r.getPageCount() == 2 && p0.getWidth() == 612 && p0.getHeight() == 792 && r.getPdfFormType() == PdfRenderer.PDF_FORM_TYPE_ACRO_FORM
        && r.getDocumentLinearizationType() == PdfRenderer.DOCUMENT_LINEARIZED_TYPE_NON_LINEARIZED && r.shouldScaleForPrinting();
    b.append(doc ? " doc" : " doc?" + r.getPageCount() + p0.getWidth() + "x" + p0.getHeight() + r.getPdfFormType());

    // ---- rendering at half size: the red rectangle, the image's pixels, the title's ink
    Bitmap bm = Bitmap.createBitmap(306, 396, Bitmap.Config.ARGB_8888);
    bm.eraseColor(Color.WHITE);
    p0.render(bm, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
    int dark = 0;
    for (int y = 36; y < 48; y++) for (int x = 36; x < 120; x++) if (Color.red(bm.getPixel(x, y)) < 128) dark++;
    boolean render = near(bm.getPixel(60, 104), 255, 0, 0) && near(bm.getPixel(155, 100), 255, 0, 0) && near(bm.getPixel(165, 100), 0, 255, 0)
        && near(bm.getPixel(155, 112), 0, 0, 255) && near(bm.getPixel(250, 300), 255, 255, 255) && dark > 40;
    b.append(render ? " render" : " render?" + Integer.toHexString(bm.getPixel(60, 104)) + "/" + Integer.toHexString(bm.getPixel(155, 100)) + "/"
        + Integer.toHexString(bm.getPixel(165, 100)) + "/" + Integer.toHexString(bm.getPixel(155, 112)) + "/" + dark);

    // ---- text, search, selection
    List<PdfPageTextContent> text = p0.getTextContents();
    String all = text.isEmpty() ? "" : text.get(0).getText();
    List<PageMatchBounds> found = p0.searchText("line");
    PageSelection sel = p0.selectContent(new SelectionBoundary(0), new SelectionBoundary(5));
    boolean texts = all.contains("Hello PDF World") && all.contains("Second line here") && all.contains("Times text") && found.size() == 1
        && !found.get(0).getBounds().isEmpty() && sel != null && sel.getSelectedTextContents().get(0).getText().equals("Hello");
    b.append(texts ? " text" : " text?[" + all + "]" + found.size() + (sel == null ? null : sel.getSelectedTextContents().get(0).getText()));

    // ---- links (the annotation's and the address in the text), the go-to link, the image's alt text
    List<PdfPageLinkContent> links = p0.getLinkContents();
    List<PdfPageGotoLinkContent> gotos = p0.getGotoLinks();
    StringBuilder urls = new StringBuilder();
    for (PdfPageLinkContent l : links) urls.append(l.getUri()).append(' ');
    boolean linked = links.size() == 2 && urls.toString().contains("http://example.org/") && urls.toString().contains("https://example.com")
        && gotos.size() == 1 && gotos.get(0).getDestination().getPageNumber() == 1 && p0.getImageContents().size() == 1
        && "A tiny picture".equals(p0.getImageContents().get(0).getAltText());
    b.append(linked ? " links" : " links?" + urls + gotos.size() + p0.getImageContents().size());

    // ---- forms: the widgets, a click, text and a choice set, written and read back
    List<FormWidgetInfo> ws = p0.getFormWidgetInfos();
    FormWidgetInfo name = p0.getFormWidgetInfoAtIndex(2), box = p0.getFormWidgetInfoAtIndex(3), combo = p0.getFormWidgetInfoAtIndex(4);
    boolean info = ws.size() == 3 && name.getWidgetType() == FormWidgetInfo.WIDGET_TYPE_TEXTFIELD && "Ann".equals(name.getTextValue())
        && "Your name".equals(name.getAccessibilityLabel()) && name.getMaxLength() == 20 && box.getWidgetType() == FormWidgetInfo.WIDGET_TYPE_CHECKBOX
        && "false".equals(box.getTextValue()) && combo.getWidgetType() == FormWidgetInfo.WIDGET_TYPE_COMBOBOX && combo.getListItems().size() == 3
        && combo.getListItems().get(1).isSelected() && p0.getFormWidgetInfos(new int[] {FormWidgetInfo.WIDGET_TYPE_CHECKBOX}).size() == 1
        && p0.getFormWidgetInfoAtPosition(box.getWidgetRect().centerX(), box.getWidgetRect().centerY()).getWidgetIndex() == 3;
    List<Rect> clicked = p0.applyEdit(new FormEditRecord.Builder(FormEditRecord.EDIT_TYPE_CLICK, 0, 3)
        .setClickPoint(new Point(box.getWidgetRect().centerX(), box.getWidgetRect().centerY())).build());
    List<Rect> typed = p0.applyEdit(new FormEditRecord.Builder(FormEditRecord.EDIT_TYPE_SET_TEXT, 0, 2).setText("Bob").build());
    List<Rect> chosen = p0.applyEdit(new FormEditRecord.Builder(FormEditRecord.EDIT_TYPE_SET_INDICES, 0, 4).setSelectedIndices(new int[] {2}).build());
    boolean edits = !clicked.isEmpty() && !typed.isEmpty() && !chosen.isEmpty() && "true".equals(p0.getFormWidgetInfoAtIndex(3).getTextValue())
        && "Bob".equals(p0.getFormWidgetInfoAtIndex(2).getTextValue());
    p0.close();
    File saved = new File(t.getCacheDir(), "saved.pdf");
    try (ParcelFileDescriptor out = ParcelFileDescriptor.open(saved, ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE)) {
      r.write(out, false);
    }
    r.close();
    PdfRenderer back = new PdfRenderer(ParcelFileDescriptor.open(saved, ParcelFileDescriptor.MODE_READ_ONLY));
    PdfRenderer.Page bp = back.openPage(0);
    boolean persisted = "Bob".equals(bp.getFormWidgetInfoAtIndex(2).getTextValue()) && "true".equals(bp.getFormWidgetInfoAtIndex(3).getTextValue())
        && bp.getFormWidgetInfoAtIndex(4).getListItems().get(2).isSelected();
    bp.close();
    back.close();
    b.append(info && edits && persisted ? " forms" : " forms?" + info + edits + persisted + ws.size());

    // ---- a password: refused without it, opened with it
    File secret = asset(t, "secret.pdf");
    boolean refused = false;
    try {
      new PdfRenderer(ParcelFileDescriptor.open(secret, ParcelFileDescriptor.MODE_READ_ONLY)).close();
    } catch (SecurityException e) {
      refused = true;
    }
    PdfRenderer sr = new PdfRenderer(ParcelFileDescriptor.open(secret, ParcelFileDescriptor.MODE_READ_ONLY), new LoadParams.Builder().setPassword("secret").build());
    PdfRenderer.Page sp = sr.openPage(0);
    boolean pw = refused && sp.getTextContents().get(0).getText().contains("Hello PDF World");
    sp.close();
    sr.close();
    b.append(pw ? " password" : " password?" + refused);

    // ---- PdfRendererPreV: the rotated page's size
    PdfRendererPreV pv = new PdfRendererPreV(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY));
    PdfRendererPreV.Page vp = pv.openPage(1);
    boolean prev = pv.getPageCount() == 2 && vp.getWidth() == 792 && vp.getHeight() == 612 && vp.getTextContents().get(0).getText().contains("Second page");
    vp.close();
    pv.close();
    b.append(prev ? " preV" : " preV?");
    return doc && render && texts && linked && info && edits && persisted && pw && prev;
  }
}

package com.a2w.jnitest;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintJob;
import android.print.PrintManager;
import android.print.pdf.PrintedPdfDocument;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;

/** android.print and PdfDocument: media sizes, a PDF made from canvas pages, PrintManager running an adapter */
final class PrintChecks {
  private PrintChecks() {}

  static void run(final MainActivity t) {
    final StringBuilder b = new StringBuilder();
    try {
      PrintAttributes.MediaSize a4 = PrintAttributes.MediaSize.ISO_A4;
      boolean sizes = a4.getWidthMils() == 8270 && a4.getHeightMils() == 11690 && a4.isPortrait() && !a4.asLandscape().isPortrait()
          && "ISO A4".equals(a4.getLabel(t.getPackageManager())) && "NA_LETTER".equals(PrintAttributes.MediaSize.NA_LETTER.getId())
          && new PrintDocumentInfo.Builder("doc.pdf").setPageCount(2).build().getPageCount() == 2
          && PageRange.ALL_PAGES.getStart() == 0 && PageRange.ALL_PAGES.getEnd() == Integer.MAX_VALUE;
      b.append("sizes=").append(sizes);

      // a two-page PDF
      PdfDocument doc = new PdfDocument();
      Paint p = new Paint();
      p.setColor(Color.BLUE);
      for (int i = 0; i < 2; i++) {
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(200, 100, i).create());
        Canvas c = page.getCanvas();
        c.drawRect(10, 10, 60 + 40 * i, 50, p);
        String twice;
        try {
          doc.startPage(new PdfDocument.PageInfo.Builder(200, 100, 9).create());
          twice = "started";
        } catch (IllegalStateException e) {
          twice = e.getMessage();
        }
        if (!"Current page not finished!".equals(twice)) b.append(" twice=").append(twice);
        boolean canvas = c.getWidth() == 200 && c.getHeight() == 100;
        if (!canvas) b.append(" canvas=").append(c.getWidth()).append('x').append(c.getHeight());
        doc.finishPage(page);
      }
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      doc.writeTo(out);
      doc.close();
      String text = new String(out.toByteArray(), "ISO-8859-1");
      boolean pdf = text.startsWith("%PDF-1.4") && text.contains("/Count 2") && text.contains("/MediaBox [0 0 200 100]") && text.trim().endsWith("%%EOF")
          && doc.getPages().size() == 2 && doc.getPages().get(1).getPageNumber() == 1;
      b.append(" pdf=").append(pdf).append(pdf ? "" : "(" + out.size() + ")");

      PrintAttributes attrs = new PrintAttributes.Builder().setMediaSize(a4)
          .setResolution(new PrintAttributes.Resolution("r", "r", 300, 300)).setMinMargins(new PrintAttributes.Margins(1000, 500, 1000, 500)).build();
      PrintedPdfDocument printed = new PrintedPdfDocument(t, attrs);
      boolean pdfPrinted = printed.getPageWidth() == 595 && printed.getPageHeight() == 841 && printed.getPageContentRect().left == 72
          && printed.getPageContentRect().top == 36;
      b.append(" printed=").append(pdfPrinted).append(pdfPrinted ? "" : "(" + printed.getPageWidth() + "," + printed.getPageContentRect() + ")");

      // PrintManager runs the adapter: start, layout, write every page, finish (the test's print service turned off,
      // as the user can: the browser's print dialog is the only destination; PrintServiceChecks turns it back on)
      final StringBuilder calls = new StringBuilder();
      DisplayChecks.shell(new android.app.Instrumentation().getUiAutomation(),
          "settings put secure disabled_print_services " + t.getPackageName() + "/.TestPrintService");
      PrintManager pm = (PrintManager) t.getSystemService(android.content.Context.PRINT_SERVICE);
      final PrintJob job = pm.print("checks", new PrintDocumentAdapter() {
        PrintAttributes laidOut;
        @Override public void onStart() { calls.append("start "); }
        @Override public void onLayout(PrintAttributes old, PrintAttributes now, CancellationSignal cancel, LayoutResultCallback cb, Bundle extras) {
          laidOut = now;
          calls.append("layout ");
          cb.onLayoutFinished(new PrintDocumentInfo.Builder("checks.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), true);
        }
        @Override public void onWrite(PageRange[] pages, ParcelFileDescriptor fd, CancellationSignal cancel, WriteResultCallback cb) {
          calls.append("write ");
          try {
            PrintedPdfDocument d = new PrintedPdfDocument(t, laidOut);
            PdfDocument.Page page = d.startPage(0);
            page.getCanvas().drawText("printed", 20, 40, new Paint());
            d.finishPage(page);
            FileOutputStream os = new FileOutputStream(fd.getFileDescriptor());
            d.writeTo(os);
            os.flush();
            d.close();
            cb.onWriteFinished(new PageRange[] {PageRange.ALL_PAGES});
          } catch (Exception e) {
            cb.onWriteFailed(String.valueOf(e));
          }
        }
        @Override public void onFinish() { calls.append("finish"); }
      }, attrs);
      final boolean queuedFirst = !job.isCompleted() && job.getInfo().getLabel().equals("checks");
      final boolean fsizes = sizes, fpdf = pdf, fprinted = pdfPrinted;
      new android.os.Handler().postDelayed(() -> {
        boolean printing = queuedFirst && job.isCompleted() && "start layout write finish".equals(calls.toString())
            && job.getInfo().getState() == android.print.PrintJobInfo.STATE_COMPLETED && job.getInfo().getPages().length == 1
            && t.getSystemService(PrintManager.class).getPrintJobs().size() >= 1;
        b.append(" print=").append(printing).append(printing ? "" : "(" + calls + "," + job.getInfo().getState() + ")");
        t.check("android.print: media sizes, PdfDocument, PrintedPdfDocument, PrintManager running an adapter",
            fsizes && fpdf && fprinted && printing && !b.toString().contains("twice=") && !b.toString().contains("canvas="), b.toString());
      }, 1500);
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "print", e);
      t.check("android.print: media sizes, PdfDocument, PrintedPdfDocument, PrintManager running an adapter", false, b + " " + e);
    }
  }
}

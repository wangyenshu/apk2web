package com.a2w.jnitest;

import android.content.ComponentName;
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
import android.print.PrintJobInfo;
import android.print.PrintManager;
import android.print.pdf.PrintedPdfDocument;
import java.io.FileOutputStream;

/** Print services: the print dialog lists the service's printers, a job printed to one is spooled to the service, which reads it and moves it through its states. */
final class PrintServiceChecks {
  private PrintServiceChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        PreferenceChecks.DONE.await(250, java.util.concurrent.TimeUnit.SECONDS);   // after the other checks' dialogs
        InlineChecks.DONE.await(300, java.util.concurrent.TimeUnit.SECONDS);
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "print service", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> { t.check("Print services: the print dialog's printers, spooling to the service, job states, cancelling", ok, b.toString()); DONE.countDown(); });
    }).start();
  }
  /** the check is over (the SurfaceControl check waits for it) */
  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  static final class Adapter extends PrintDocumentAdapter {
    final MainActivity t;
    final StringBuilder calls = new StringBuilder();
    volatile PrintAttributes laidOut;
    Adapter(MainActivity t) { this.t = t; }
    @Override public void onStart() { calls.append("start "); }
    @Override public void onLayout(PrintAttributes old, PrintAttributes now, CancellationSignal cancel, LayoutResultCallback cb, Bundle extras) {
      laidOut = now;
      calls.append("layout ");
      cb.onLayoutFinished(new PrintDocumentInfo.Builder("svc.pdf").setPageCount(1).build(), true);
    }
    @Override public void onWrite(PageRange[] pages, ParcelFileDescriptor fd, CancellationSignal cancel, WriteResultCallback cb) {
      calls.append("write ");
      try {
        PrintedPdfDocument d = new PrintedPdfDocument(t, laidOut);
        PdfDocument.Page page = d.startPage(0);
        page.getCanvas().drawText("to the service", 20, 40, new Paint());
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
  }

  static PrintJob print(MainActivity t, PrintManager pm, String name, Adapter a) throws Exception {
    PrintJob[] job = new PrintJob[1];
    AccessibilityServiceChecks.onMain(() -> job[0] = pm.print(name, a, null));
    return job[0];
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    android.app.UiAutomation ui = new android.app.Instrumentation().getUiAutomation();
    DisplayChecks.shell(ui, "settings delete secure disabled_print_services");
    PrintManager pm = t.getSystemService(PrintManager.class);
    ComponentName svc = new ComponentName(t, TestPrintService.class);
    boolean enabled = pm.isPrintServiceEnabled(svc) && !pm.isPrintServiceEnabled(new ComponentName(t, MainActivity.class));
    b.append(enabled ? " enabled" : " enabled?");

    // ---- the print dialog: Save as PDF and the service's printers; picking one tracks it
    Adapter a = new Adapter(t);
    PrintJob job = print(t, pm, "svc job", a);
    boolean listed = PreferenceChecks.clickRow("Test Printer");
    boolean unavailable = false;
    {
      android.view.accessibility.AccessibilityNodeInfo root = ui.getRootInActiveWindow();
      if (root != null) unavailable = !root.findAccessibilityNodeInfosByText("Offline Printer (unavailable)").isEmpty()
          && !root.findAccessibilityNodeInfosByText("Save as PDF").isEmpty();
    }
    boolean tracked = RoutingChecks.waitFor(() -> TestPrintService.log.toString().contains("track:p1"), 3000);
    Thread.sleep(300);   // the capabilities come back
    boolean printed = AppWidgetChecks.clickExact("Print");
    boolean dialog = listed && unavailable && tracked && printed;
    b.append(dialog ? " dialog" : " dialog?" + listed + unavailable + tracked + printed + "[" + TestPrintService.log + "]" + PreferenceChecks.lastMiss);

    // ---- the job: laid out for the printer (its A5 default), spooled, read and completed by the service
    boolean done = RoutingChecks.waitFor(() -> job.isCompleted() || job.isFailed(), 8000);
    PrintJobInfo info = job.getInfo();
    byte[] doc = TestPrintService.lastDocument;
    boolean spooled = done && job.isCompleted() && "start layout write finish".equals(a.calls.toString())
        && "p1".equals(TestPrintService.lastPrinter) && "ISO_A5".equals(TestPrintService.lastMedia)
        && a.laidOut != null && "ISO_A5".equals(a.laidOut.getMediaSize().getId()) && info.getPrinterId() != null && "p1".equals(info.getPrinterId().getLocalId())
        && doc != null && doc.length > 100 && doc[0] == '%' && "tagged".equals(TestPrintService.lastTag) && TestPrintService.active == 1;
    b.append(spooled ? " spooled" : " spooled?" + done + info.getState() + "/" + a.calls + "/" + TestPrintService.lastPrinter + "/"
        + TestPrintService.lastMedia + "/" + (doc == null ? -1 : doc.length) + "/" + TestPrintService.lastTag + "/" + TestPrintService.active);
    boolean ended = RoutingChecks.waitFor(() -> {
      String l = TestPrintService.log.toString();
      return l.contains("untrack:p1") && l.contains("stop") && l.contains("destroy");
    }, 3000);
    b.append(ended ? " ended" : " ended?[" + TestPrintService.log + "]");

    // ---- a job the service blocks, then cancelled: the service decides
    Adapter a2 = new Adapter(t);
    PrintJob held = print(t, pm, "hold job", a2);
    boolean listed2 = PreferenceChecks.clickRow("Test Printer");
    Thread.sleep(300);
    boolean printed2 = AppWidgetChecks.clickExact("Print");
    boolean blocked = listed2 && printed2 && RoutingChecks.waitFor(held::isBlocked, 8000);
    AccessibilityServiceChecks.onMain(held::cancel);
    boolean cancelled = blocked && RoutingChecks.waitFor(held::isCancelled, 3000) && TestPrintService.log.toString().contains("cancel:hold job");
    b.append(cancelled ? " cancel" : " cancel?" + listed2 + printed2 + blocked + held.getInfo().getState() + "[" + TestPrintService.log + "]");

    // ---- Save as PDF still goes to the browser
    Adapter a3 = new Adapter(t);
    PrintJob pdf = print(t, pm, "pdf job", a3);
    boolean picked = PreferenceChecks.clickRow("Save as PDF") && AppWidgetChecks.clickExact("Print");
    boolean saved = picked && RoutingChecks.waitFor(pdf::isCompleted, 8000) && pdf.getInfo().getPrinterId() == null;
    b.append(saved ? " pdf" : " pdf?" + picked + pdf.getInfo().getState());
    return enabled && dialog && spooled && ended && cancelled && saved;
  }
}

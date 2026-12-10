package com.a2w.jnitest;

import android.os.ParcelFileDescriptor;
import android.print.PrintAttributes;
import android.print.PrinterCapabilitiesInfo;
import android.print.PrinterId;
import android.print.PrinterInfo;
import android.printservice.PrintJob;
import android.printservice.PrintService;
import android.printservice.PrinterDiscoverySession;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** The test's print service: one printer (A5 and A4, 300 dpi); it reads each job's document and completes it ("hold" jobs wait). */
public class TestPrintService extends PrintService {
  /** what the service saw (the test reads them) */
  static final StringBuilder log = new StringBuilder();
  static volatile byte[] lastDocument;
  static volatile String lastPrinter, lastMedia, lastTag;
  static volatile int active = -1;
  static void log(String s) { synchronized (log) { log.append(s).append(' '); } }

  @Override protected void onConnected() { log("connected"); }

  @Override protected PrinterDiscoverySession onCreatePrinterDiscoverySession() {
    log("session");
    return new PrinterDiscoverySession() {
      @Override public void onStartPrinterDiscovery(List<PrinterId> priorityList) {
        log("discover");
        ArrayList<PrinterInfo> l = new ArrayList<>();
        l.add(new PrinterInfo.Builder(generatePrinterId("p1"), "Test Printer", PrinterInfo.STATUS_IDLE).setDescription("in the test").build());
        l.add(new PrinterInfo.Builder(generatePrinterId("p2"), "Offline Printer", PrinterInfo.STATUS_UNAVAILABLE).build());
        addPrinters(l);
      }
      @Override public void onStopPrinterDiscovery() { log("stop"); }
      @Override public void onValidatePrinters(List<PrinterId> printerIds) {}
      @Override public void onStartPrinterStateTracking(PrinterId printerId) {
        log("track:" + printerId.getLocalId());
        PrinterCapabilitiesInfo caps = new PrinterCapabilitiesInfo.Builder(printerId)
            .addMediaSize(PrintAttributes.MediaSize.ISO_A5, true)
            .addMediaSize(PrintAttributes.MediaSize.ISO_A4, false)
            .addResolution(new PrintAttributes.Resolution("r300", "300 dpi", 300, 300), true)
            .setColorModes(PrintAttributes.COLOR_MODE_COLOR | PrintAttributes.COLOR_MODE_MONOCHROME, PrintAttributes.COLOR_MODE_MONOCHROME)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build();
        ArrayList<PrinterInfo> l = new ArrayList<>();
        l.add(new PrinterInfo.Builder(printerId, "Test Printer", PrinterInfo.STATUS_IDLE).setCapabilities(caps).build());
        addPrinters(l);
      }
      @Override public void onStopPrinterStateTracking(PrinterId printerId) { log("untrack:" + printerId.getLocalId()); }
      @Override public void onDestroy() { log("destroy"); }
    };
  }

  @Override protected void onPrintJobQueued(PrintJob job) {
    log("queued:" + job.getInfo().getLabel());
    lastPrinter = job.getInfo().getPrinterId().getLocalId();
    lastMedia = job.getInfo().getAttributes().getMediaSize().getId();
    if (!job.start()) { log("nostart"); return; }
    active = getActivePrintJobs().size();
    try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(job.getDocument().getData())) {
      java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[4096];
      for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
      lastDocument = o.toByteArray();
    } catch (Exception e) {
      log("read:" + e);
    }
    job.setTag("tagged");
    lastTag = job.getTag();
    job.setProgress(0.5f);
    job.setStatus("Printing");
    if (job.getInfo().getLabel().startsWith("hold")) { job.block("paper jam"); return; }
    byte[] d = lastDocument;
    if (d != null && d.length > 4 && d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F') job.complete();
    else job.fail("not a PDF");
  }
  @Override protected void onRequestCancelPrintJob(PrintJob job) {
    log("cancel:" + job.getInfo().getLabel());
    job.cancel();
  }
}

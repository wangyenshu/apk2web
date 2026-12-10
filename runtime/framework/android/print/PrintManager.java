package android.print;

import android.content.ComponentName;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.text.TextUtils;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * android.print.PrintManager: the page is the printer. print() runs the app's PrintDocumentAdapter as the print
 * spooler would (onStart, onLayout with the attributes, or a default page for the locale; onWrite of every page into
 * a file; onFinish) on the main thread, then gives the PDF to the browser's print dialog. With the app's print services
 * (a2w.PrintSpooler) the print dialog comes first: "Save as PDF" goes to the browser, a service's printer gets the
 * document spooled and the job queued with its service, which then moves the job through its states.
 */
public final class PrintManager {
  private static final String LOG_TAG = "PrintManager";
  private final LinkedHashMap<PrintJobId, Job> jobs = new LinkedHashMap<>();
  private final Handler main = new Handler(Looper.getMainLooper());

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PrintManager(a2w.Hidden hidden) { }

  private final class Job {
    final PrintJobInfo info;
    final PrintDocumentAdapter adapter;
    final PrintAttributes requested;
    /** the service's printer picked in the print dialog (null: Save as PDF) */
    PrinterInfo printer;
    CancellationSignal cancel = new CancellationSignal();
    Job(PrintJobInfo info, PrintDocumentAdapter adapter, PrintAttributes requested) {
      this.info = info;
      this.adapter = adapter;
      this.requested = requested;
    }
  }

  public PrintJob print(String printJobName, PrintDocumentAdapter documentAdapter, PrintAttributes attributes) {
    if (TextUtils.isEmpty(printJobName)) throw new IllegalArgumentException("printJobName cannot be empty");
    if (documentAdapter == null) throw new IllegalArgumentException("documentAdapter cannot be null");
    PrintJobInfo info = new PrintJobInfo();
    info.setId(new PrintJobId());
    info.setLabel(printJobName);
    info.setState(PrintJobInfo.STATE_CREATED);
    info.setCreationTime(System.currentTimeMillis());
    info.setCopies(1);
    info.setPrinterName("Save as PDF");
    PrintAttributes attrs = attributes != null && attributes.getMediaSize() != null ? attributes : defaultAttributes(attributes);
    info.setAttributes(attrs);
    Job job = new Job(info, documentAdapter, attrs);
    synchronized (jobs) { jobs.put(info.getId(), job); }
    if (a2w.PrintSpooler.get().enabledServices().isEmpty()) main.post(() -> run(job));
    else main.post(() -> choose(job));
    return new PrintJob(new PrintJobInfo(info), this);
  }

  /** the print dialog: Save as PDF, or one of the services' printers (its capabilities' attributes) */
  private void choose(final Job job) {
    a2w.PrintSpooler.get().showDialog(job.info.getLabel(), new a2w.PrintSpooler.Choice() {
      @Override public void print(PrinterInfo p) {
        if (p != null) {
          job.printer = p;
          synchronized (jobs) {
            job.info.setPrinterId(p.getId());
            job.info.setPrinterName(p.getName());
            job.info.setAttributes(printerAttributes(p, job.requested));
          }
        }
        run(job);
      }
      @Override public void cancel() {
        try { job.adapter.onStart(); } catch (RuntimeException e) { android.util.Log.e(LOG_TAG, "onStart failed", e); }
        finish(job, PrintJobInfo.STATE_CANCELED);
      }
    });
  }
  /** the printer's defaults, keeping what was asked for where the printer has it */
  private PrintAttributes printerAttributes(PrinterInfo p, PrintAttributes asked) {
    PrinterCapabilitiesInfo caps = p.getCapabilities();
    if (caps == null) return defaultAttributes(asked);
    PrintAttributes d = caps.getDefaults();
    PrintAttributes.Builder b = new PrintAttributes.Builder();
    PrintAttributes.MediaSize media = d.getMediaSize();
    if (asked != null && asked.getMediaSize() != null) {
      for (PrintAttributes.MediaSize m : caps.getMediaSizes()) {
        if (m.getId().equals(asked.getMediaSize().asPortrait().getId())) media = asked.getMediaSize().isPortrait() ? m : m.asLandscape();
      }
    }
    if (media != null) b.setMediaSize(media);
    PrintAttributes.Resolution res = d.getResolution();
    if (asked != null && asked.getResolution() != null && caps.getResolutions().contains(asked.getResolution())) res = asked.getResolution();
    if (res != null) b.setResolution(res);
    b.setMinMargins(caps.getMinMargins() != null ? caps.getMinMargins() : PrintAttributes.Margins.NO_MARGINS);
    int color = d.getColorMode();
    if (asked != null && (asked.getColorMode() & caps.getColorModes()) != 0) color = asked.getColorMode();
    if (color != 0) b.setColorMode(color);
    int duplex = d.getDuplexMode();
    if (asked != null && (asked.getDuplexMode() & caps.getDuplexModes()) != 0) duplex = asked.getDuplexMode();
    if (duplex != 0) b.setDuplexMode(duplex);
    return b.build();
  }

  /** what the spooler starts with: the locale's paper (Letter in North America), 300 dpi, color, no margins */
  private static PrintAttributes defaultAttributes(PrintAttributes given) {
    String country = java.util.Locale.getDefault().getCountry();
    boolean letter = "US".equals(country) || "CA".equals(country) || "MX".equals(country) || "PH".equals(country)
        || "CL".equals(country) || "CO".equals(country) || "VE".equals(country);
    PrintAttributes.Builder b = new PrintAttributes.Builder()
        .setMediaSize(letter ? PrintAttributes.MediaSize.NA_LETTER : PrintAttributes.MediaSize.ISO_A4)
        .setResolution(new PrintAttributes.Resolution("PDF resolution", "PDF resolution", 300, 300))
        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .setColorMode(PrintAttributes.COLOR_MODE_COLOR);
    if (given != null && given.getDuplexMode() != 0) b.setDuplexMode(given.getDuplexMode());
    if (given != null && given.getColorMode() != 0) b.setColorMode(given.getColorMode());
    if (given != null && given.getResolution() != null) b.setResolution(given.getResolution());
    if (given != null && given.getMinMargins() != null) b.setMinMargins(given.getMinMargins());
    return b.build();
  }

  private void state(Job job, int state) {
    synchronized (jobs) { job.info.setState(state); }
  }

  private void run(final Job job) {
    if (job.info.getState() == PrintJobInfo.STATE_CANCELED) return;
    final PrintDocumentAdapter adapter = job.adapter;
    try {
      adapter.onStart();
      adapter.onLayout(null, job.info.getAttributes(), job.cancel, new PrintDocumentAdapter.LayoutResultCallback() {
        @Override public void onLayoutFinished(PrintDocumentInfo info, boolean changed) {
          if (info == null) throw new NullPointerException("document info cannot be null");
          synchronized (jobs) { job.info.setDocumentInfo(info); }
          state(job, PrintJobInfo.STATE_QUEUED);
          main.post(() -> write(job));
        }
        @Override public void onLayoutFailed(CharSequence error) {
          synchronized (jobs) { job.info.setStatus(error); }
          finish(job, PrintJobInfo.STATE_FAILED);
        }
        @Override public void onLayoutCancelled() { finish(job, PrintJobInfo.STATE_CANCELED); }
      }, new Bundle());
    } catch (RuntimeException e) {
      android.util.Log.e(LOG_TAG, "print layout failed", e);
      finish(job, PrintJobInfo.STATE_FAILED);
    }
  }

  private void write(final Job job) {
    if (job.info.getState() == PrintJobInfo.STATE_CANCELED) return;
    final File file;
    final ParcelFileDescriptor fd;
    try {
      file = File.createTempFile("print", ".pdf");
      fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE
          | ParcelFileDescriptor.MODE_TRUNCATE);
    } catch (IOException e) {
      android.util.Log.e(LOG_TAG, "no file for the document", e);
      finish(job, PrintJobInfo.STATE_FAILED);
      return;
    }
    try {
      job.adapter.onWrite(new PageRange[] {PageRange.ALL_PAGES}, fd, job.cancel, new PrintDocumentAdapter.WriteResultCallback() {
        @Override public void onWriteFinished(PageRange[] pages) {
          close(fd);
          synchronized (jobs) { job.info.setPages(pages); }
          if (job.printer != null) {   // spooled for the printer's service
            a2w.PrintSpooler.get().queue(job.info, jobs, file);
            try {
              job.adapter.onFinish();
            } catch (RuntimeException e) {
              android.util.Log.e(LOG_TAG, "onFinish failed", e);
            }
            return;
          }
          state(job, PrintJobInfo.STATE_STARTED);
          byte[] pdf;
          try {
            pdf = readAll(file);
          } catch (IOException e) {
            android.util.Log.e(LOG_TAG, "the document could not be read", e);
            finish(job, PrintJobInfo.STATE_FAILED);
            return;
          } finally {
            file.delete();
          }
          a2w.Printing.printPdf(job.info.getLabel(), pdf);
          finish(job, PrintJobInfo.STATE_COMPLETED);
        }
        @Override public void onWriteFailed(CharSequence error) {
          close(fd);
          file.delete();
          synchronized (jobs) { job.info.setStatus(error); }
          finish(job, PrintJobInfo.STATE_FAILED);
        }
        @Override public void onWriteCancelled() {
          close(fd);
          file.delete();
          finish(job, PrintJobInfo.STATE_CANCELED);
        }
      });
    } catch (RuntimeException e) {
      android.util.Log.e(LOG_TAG, "print write failed", e);
      close(fd);
      file.delete();
      finish(job, PrintJobInfo.STATE_FAILED);
    }
  }

  private void finish(Job job, int state) {
    state(job, state);
    try {
      job.adapter.onFinish();
    } catch (RuntimeException e) {
      android.util.Log.e(LOG_TAG, "onFinish failed", e);
    }
  }

  private static void close(ParcelFileDescriptor fd) {
    try {
      fd.close();
    } catch (IOException e) {
      // already closed
    }
  }

  private static byte[] readAll(File f) throws IOException {
    try (FileInputStream in = new FileInputStream(f)) {
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      return out.toByteArray();
    }
  }

  public List<PrintJob> getPrintJobs() {
    ArrayList<PrintJob> l = new ArrayList<>();
    synchronized (jobs) { for (Job j : jobs.values()) l.add(new PrintJob(new PrintJobInfo(j.info), this)); }
    return l;
  }

  /** whether the app's print service is there and not turned off */
  public boolean isPrintServiceEnabled(ComponentName service) { return a2w.PrintSpooler.get().isEnabled(service); }

  /** (hidden API) the job's current info, a copy */
  public PrintJobInfo getPrintJobInfo(PrintJobId printJobId) {
    synchronized (jobs) {
      Job j = jobs.get(printJobId);
      return j == null ? null : new PrintJobInfo(j.info);
    }
  }

  /** (hidden API) cancels a job not yet completed */
  public void cancelPrintJob(PrintJobId printJobId) {
    if (a2w.PrintSpooler.get().requestCancel(printJobId)) return;   // its service decides
    Job j;
    synchronized (jobs) {
      j = jobs.get(printJobId);
      if (j == null) return;
      int s = j.info.getState();
      if (s == PrintJobInfo.STATE_COMPLETED || s == PrintJobInfo.STATE_CANCELED) return;
      j.info.setState(PrintJobInfo.STATE_CANCELED);
    }
    j.cancel.cancel();
  }

  /** (hidden API) prints a failed job again */
  public void restartPrintJob(PrintJobId printJobId) {
    if (a2w.PrintSpooler.get().restart(printJobId)) return;
    final Job j;
    synchronized (jobs) {
      j = jobs.get(printJobId);
      if (j == null || j.info.getState() != PrintJobInfo.STATE_FAILED) return;
      j.info.setState(PrintJobInfo.STATE_CREATED);
      j.cancel = new CancellationSignal();
    }
    main.post(() -> run(j));
  }

  /** (hidden API) a printer's custom icon its service loaded (asked for when not yet there) */
  public Icon getCustomPrinterIcon(PrinterId printerId) { return a2w.PrintSpooler.get().customIcon(printerId); }
}

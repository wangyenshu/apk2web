package a2w;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ParceledListSlice;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Icon;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.print.PrintJobId;
import android.print.PrintJobInfo;
import android.print.PrinterId;
import android.print.PrinterInfo;
import android.printservice.IPrintService;
import android.printservice.IPrintServiceClient;
import android.printservice.PrintService;
import android.provider.Settings;
import android.util.Log;
import android.widget.ArrayAdapter;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * (not API) The print spooler's side of print services (PrintSpoolerService, RemotePrintService and the print
 * dialog's printer list): the app's print services (android.printservice.PrintService, protected by
 * BIND_PRINT_SERVICE, not in disabled_print_services) are bound and given a client; while the print dialog is up
 * their printer discovery sessions run and the printers they add are listed beside "Save as PDF", the picked printer's
 * state is tracked (its capabilities), and a job printed to it is spooled (the document written to a file) and
 * queued with its service, which reads the document (writePrintJobData) and moves the job through its states.
 */
public final class PrintSpooler {
  static final String TAG = "PrintSpooler";
  public static final String SAVE_AS_PDF = "Save as PDF";
  private static PrintSpooler sInstance;
  public static synchronized PrintSpooler get() {
    if (sInstance == null) sInstance = new PrintSpooler();
    return sInstance;
  }
  private final Handler mMain = new Handler(Looper.getMainLooper());
  private final LinkedHashMap<ComponentName, Svc> mServices = new LinkedHashMap<>();
  private final LinkedHashMap<PrinterId, PrinterInfo> mPrinters = new LinkedHashMap<>();
  private final HashMap<PrinterId, Icon> mIcons = new HashMap<>();
  private final ArrayList<Runnable> mPrinterListeners = new ArrayList<>();
  private final LinkedHashMap<PrintJobId, Spooled> mJobs = new LinkedHashMap<>();

  private static Context ctx() { return ActivityThread.baseContext(); }

  // ---------------------------------------------------------------- services
  /** the app's print services the user has not turned off */
  public List<ComponentName> enabledServices() {
    ArrayList<ComponentName> l = new ArrayList<>();
    List<ResolveInfo> ris = ctx().getPackageManager().queryIntentServices(new Intent(PrintService.SERVICE_INTERFACE),
        PackageManager.GET_META_DATA);
    String disabled = Settings.Secure.getString(ctx().getContentResolver(), "disabled_print_services");
    ArrayList<ComponentName> off = new ArrayList<>();
    if (disabled != null) {
      for (String s : disabled.split(":")) {
        ComponentName c = ComponentName.unflattenFromString(s.trim());
        if (c != null) off.add(c);
      }
    }
    for (ResolveInfo ri : ris) {
      if (ri.serviceInfo == null) continue;
      ComponentName c = new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name);
      if (!android.Manifest.permission.BIND_PRINT_SERVICE.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Skipping print service " + c.flattenToShortString() + " since it does not require permission "
            + android.Manifest.permission.BIND_PRINT_SERVICE);
        continue;
      }
      if (!off.contains(c)) l.add(c);
    }
    return l;
  }
  public boolean isEnabled(ComponentName service) { return service != null && enabledServices().contains(service); }

  /** a bound print service: its binder once connected, the calls waiting for it */
  final class Svc implements ServiceConnection {
    final ComponentName name;
    final Client client = new Client(this);
    IPrintService service;
    boolean sessionCreated, discovering;
    final ArrayList<Runnable> pending = new ArrayList<>();
    Svc(ComponentName name) { this.name = name; }
    void call(Runnable r) {
      if (service != null) r.run();
      else pending.add(r);
    }
    @Override public void onServiceConnected(ComponentName n, IBinder b) {
      service = IPrintService.Stub.asInterface(b);
      try { service.setClient(client); } catch (RemoteException e) { Log.e(TAG, "Error setting client for: " + name, e); }
      ArrayList<Runnable> l = new ArrayList<>(pending);
      pending.clear();
      for (Runnable r : l) r.run();
    }
    @Override public void onServiceDisconnected(ComponentName n) { service = null; }
  }
  private Svc bind(ComponentName c) {
    Svc s = mServices.get(c);
    if (s != null) return s;
    s = new Svc(c);
    mServices.put(c, s);
    if (!ctx().bindService(new Intent(PrintService.SERVICE_INTERFACE).setComponent(c), s, Context.BIND_AUTO_CREATE)) {
      Log.e(TAG, "Could not bind to " + c);
    }
    return s;
  }
  private interface Call { void run(IPrintService s) throws RemoteException; }
  private void call(Svc s, Call c) {
    s.call(() -> {
      try { c.run(s.service); } catch (RemoteException | RuntimeException e) { Log.e(TAG, "Error calling " + s.name, e); }
    });
  }

  // ---------------------------------------------------------------- printers
  /** starts the services' discovery (the print dialog is up); the listener hears of printer changes */
  public void startDiscovery(Runnable listener) {
    mPrinterListeners.add(listener);
    if (mPrinterListeners.size() > 1) return;
    for (ComponentName c : enabledServices()) {
      Svc s = bind(c);
      call(s, svc -> {
        if (!s.sessionCreated) { s.sessionCreated = true; svc.createPrinterDiscoverySession(); }
        if (!s.discovering) { s.discovering = true; svc.startPrinterDiscovery(new ArrayList<PrinterId>()); }
      });
    }
  }
  /** stops it when no one listens: the sessions end, the printers go */
  public void stopDiscovery(Runnable listener) {
    mPrinterListeners.remove(listener);
    if (!mPrinterListeners.isEmpty()) return;
    for (Svc s : mServices.values()) {
      call(s, svc -> {
        if (s.discovering) { s.discovering = false; svc.stopPrinterDiscovery(); }
        if (s.sessionCreated) { s.sessionCreated = false; svc.destroyPrinterDiscoverySession(); }
      });
    }
    mPrinters.clear();
  }
  public void startTracking(PrinterId id) {
    Svc s = mServices.get(id.getServiceName());
    if (s != null) call(s, svc -> svc.startPrinterStateTracking(id));
  }
  public void stopTracking(PrinterId id) {
    Svc s = mServices.get(id.getServiceName());
    if (s != null) call(s, svc -> svc.stopPrinterStateTracking(id));
  }
  public List<PrinterInfo> printers() { return new ArrayList<>(mPrinters.values()); }
  public PrinterInfo printer(PrinterId id) { return mPrinters.get(id); }
  public Icon customIcon(PrinterId id) {
    Icon i = mIcons.get(id);
    if (i == null) {
      Svc s = mServices.get(id.getServiceName());
      if (s != null) call(s, svc -> svc.requestCustomPrinterIcon(id));
    }
    return i;
  }
  private void printersChanged() {
    mMain.post(() -> { for (Runnable r : new ArrayList<>(mPrinterListeners)) r.run(); });
  }

  // ---------------------------------------------------------------- jobs
  /** a job given to a service: its info (shared with PrintManager, changed under its lock) and its spooled document */
  static final class Spooled {
    final PrintJobInfo info;
    final Object lock;
    final File document;
    final Svc svc;
    Spooled(PrintJobInfo info, Object lock, File document, Svc svc) { this.info = info; this.lock = lock; this.document = document; this.svc = svc; }
  }
  /** queues the job (its printer chosen, its document written) with the printer's service */
  public void queue(PrintJobInfo info, Object lock, File document) {
    Svc s = bind(info.getPrinterId().getServiceName());
    Spooled j = new Spooled(info, lock, document, s);
    synchronized (mJobs) { mJobs.put(info.getId(), j); }
    synchronized (lock) { info.setState(PrintJobInfo.STATE_QUEUED); }
    final PrintJobInfo copy = copy(j);
    call(s, svc -> svc.onPrintJobQueued(copy));
  }
  public boolean isSpooled(PrintJobId id) { synchronized (mJobs) { return mJobs.containsKey(id); } }
  /** asks the service to cancel an active job (it decides); false when the job is not one of its */
  public boolean requestCancel(PrintJobId id) {
    Spooled j;
    synchronized (mJobs) { j = mJobs.get(id); }
    if (j == null) return false;
    synchronized (j.lock) {
      int st = j.info.getState();
      if (st == PrintJobInfo.STATE_COMPLETED || st == PrintJobInfo.STATE_CANCELED || st == PrintJobInfo.STATE_FAILED) return true;
      j.info.setCancelling(true);
    }
    final PrintJobInfo copy = copy(j);
    call(j.svc, svc -> svc.requestCancelPrintJob(copy));
    return true;
  }
  /** a failed job queued again */
  public boolean restart(PrintJobId id) {
    Spooled j;
    synchronized (mJobs) { j = mJobs.get(id); }
    if (j == null) return false;
    synchronized (j.lock) {
      if (j.info.getState() != PrintJobInfo.STATE_FAILED) return true;
      j.info.setState(PrintJobInfo.STATE_QUEUED);
      j.info.setStatus(null);
    }
    final PrintJobInfo copy = copy(j);
    call(j.svc, svc -> svc.onPrintJobQueued(copy));
    return true;
  }
  private static PrintJobInfo copy(Spooled j) { synchronized (j.lock) { return new PrintJobInfo(j.info); } }
  private static boolean active(int state) {
    return state == PrintJobInfo.STATE_QUEUED || state == PrintJobInfo.STATE_STARTED || state == PrintJobInfo.STATE_BLOCKED;
  }

  /** what a service asks of the spooler (IPrintServiceClient) */
  final class Client extends IPrintServiceClient.Stub {
    final Svc svc;
    Client(Svc svc) { this.svc = svc; }
    private Spooled job(PrintJobId id) {
      synchronized (mJobs) {
        Spooled j = mJobs.get(id);
        return j != null && j.svc == svc ? j : null;
      }
    }
    @Override public List<PrintJobInfo> getPrintJobInfos() {
      ArrayList<PrintJobInfo> l = new ArrayList<>();
      ArrayList<Spooled> all;
      synchronized (mJobs) { all = new ArrayList<>(mJobs.values()); }
      for (Spooled j : all) {
        if (j.svc != svc) continue;
        synchronized (j.lock) { if (active(j.info.getState())) l.add(new PrintJobInfo(j.info)); }
      }
      return l;
    }
    @Override public PrintJobInfo getPrintJobInfo(PrintJobId id) {
      Spooled j = job(id);
      return j == null ? null : copy(j);
    }
    /** PrintSpoolerService.setPrintJobState: an end state leaves the document behind */
    @Override public boolean setPrintJobState(PrintJobId id, int state, String error) {
      Spooled j = job(id);
      if (j == null) return false;
      synchronized (j.lock) {
        int old = j.info.getState();
        if (old == state) return false;
        if (old == PrintJobInfo.STATE_COMPLETED || old == PrintJobInfo.STATE_CANCELED) return false;
        j.info.setState(state);
        if (error != null) j.info.setStatus(error);
        if (state == PrintJobInfo.STATE_CANCELED || state == PrintJobInfo.STATE_COMPLETED) j.info.setCancelling(false);
      }
      if (state == PrintJobInfo.STATE_COMPLETED || state == PrintJobInfo.STATE_CANCELED) j.document.delete();
      return true;
    }
    @Override public boolean setPrintJobTag(PrintJobId id, String tag) {
      Spooled j = job(id);
      if (j == null) return false;
      synchronized (j.lock) { j.info.setTag(tag); }
      return true;
    }
    /** the document, written to the service's end of the pipe (all of it, then the end) */
    @Override public void writePrintJobData(ParcelFileDescriptor fd, PrintJobId id) {
      Spooled j = job(id);
      try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(fd)) {
        if (j == null || !j.document.isFile()) return;
        byte[] data = new a2w.jdk.FileInputStream(j.document).buffer();
        out.write(data);
      } catch (IOException e) {
        Log.e(TAG, "Error writing print job data!", e);
      }
    }
    @Override public void setProgress(PrintJobId id, float progress) {
      Spooled j = job(id);
      if (j != null) synchronized (j.lock) { j.info.setProgress(progress); }
    }
    @Override public void setStatus(PrintJobId id, CharSequence status) {
      Spooled j = job(id);
      if (j != null) synchronized (j.lock) { j.info.setStatus(status); }
    }
    @Override public void setStatusRes(PrintJobId id, int status, CharSequence appPackageName) {
      Spooled j = job(id);
      if (j != null) synchronized (j.lock) { j.info.setStatus(status, appPackageName); }
    }
    /** printers of this service only (RemotePrintService's check) */
    @Override public void onPrintersAdded(ParceledListSlice printers) {
      boolean changed = false;
      for (Object o : printers.getList()) {
        PrinterInfo p = (PrinterInfo) o;
        if (!svc.name.equals(p.getId().getServiceName())) {
          throw new IllegalArgumentException("Invalid printer id: " + p.getId());
        }
        mPrinters.put(p.getId(), p);
        changed = true;
      }
      if (changed) printersChanged();
    }
    @Override public void onPrintersRemoved(ParceledListSlice printerIds) {
      boolean changed = false;
      for (Object o : printerIds.getList()) changed |= mPrinters.remove((PrinterId) o) != null;
      if (changed) printersChanged();
    }
    @Override public void onCustomPrinterIconLoaded(PrinterId printerId, Icon icon) {
      mIcons.put(printerId, icon);
      printersChanged();
    }
  }

  // ---------------------------------------------------------------- the print dialog
  /** what the dialog asks of its caller */
  public interface Choice {
    /** "Save as PDF" (null) or a printer */
    void print(PrinterInfo printer);
    void cancel();
  }
  /**
   * The print dialog (PrintActivity's destination picker): "Save as PDF" and the services' printers (an unavailable
   * one cannot be picked); the picked printer's state is tracked while it is picked. Print gives the choice.
   */
  public void showDialog(CharSequence jobName, final Choice choice) {
    final ArrayList<PrinterInfo> shown = new ArrayList<>();
    final ArrayList<String> labels = new ArrayList<>();
    Context dc = new android.view.ContextThemeWrapper(ctx().getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    final ArrayAdapter<String> adapter = new ArrayAdapter<String>(dc, android.R.layout.select_dialog_singlechoice, labels) {
      @Override public boolean isEnabled(int position) {
        return position == 0 || shown.get(position - 1).getStatus() != PrinterInfo.STATUS_UNAVAILABLE;
      }
    };
    final int[] pick = {0};
    final PrinterId[] tracked = {null};
    final boolean[] answered = {false};
    final Runnable refresh = () -> {
      shown.clear();
      shown.addAll(mPrinters.values());
      labels.clear();
      labels.add(SAVE_AS_PDF);
      for (PrinterInfo p : shown) {
        labels.add(p.getStatus() == PrinterInfo.STATUS_UNAVAILABLE ? p.getName() + " (unavailable)" : p.getName());
      }
      if (tracked[0] != null) {   // the picked printer keeps its row
        int at = -1;
        for (int i = 0; i < shown.size(); i++) if (shown.get(i).getId().equals(tracked[0])) at = i;
        pick[0] = at < 0 ? 0 : at + 1;
      }
      adapter.notifyDataSetChanged();
    };
    refresh.run();
    final Runnable end = () -> {
      if (tracked[0] != null) stopTracking(tracked[0]);
      tracked[0] = null;
      stopDiscovery(refresh);
    };
    AlertDialog d = new AlertDialog.Builder(dc)
        .setTitle(jobName)
        .setSingleChoiceItems(adapter, 0, (dialog, which) -> {
          pick[0] = which;
          PrinterId id = which == 0 ? null : shown.get(which - 1).getId();
          if (tracked[0] != null && !tracked[0].equals(id)) stopTracking(tracked[0]);
          if (id != null && !id.equals(tracked[0])) startTracking(id);
          tracked[0] = id;
        })
        .setPositiveButton("Print", (dialog, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          PrinterInfo p = pick[0] == 0 || pick[0] - 1 >= shown.size() ? null : mPrinters.get(shown.get(pick[0] - 1).getId());
          end.run();
          choice.print(p);
        })
        .setNegativeButton(android.R.string.cancel, (dialog, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          end.run();
          choice.cancel();
        })
        .setOnCancelListener(dialog -> {
          if (answered[0]) return;
          answered[0] = true;
          end.run();
          choice.cancel();
        })
        .create();
    startDiscovery(refresh);
    d.show();
  }
}

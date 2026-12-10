// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/printservice/IPrintService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.printservice;

import android.os.IBinder;
import android.os.RemoteException;
import android.print.PrintJobInfo;
import android.print.PrinterId;
import android.printservice.IPrintServiceClient;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IPrintService extends android.os.IInterface {
  void setClient(IPrintServiceClient client) throws RemoteException;
  void requestCancelPrintJob(PrintJobInfo printJobInfo) throws RemoteException;
  void onPrintJobQueued(PrintJobInfo printJobInfo) throws RemoteException;
  void createPrinterDiscoverySession() throws RemoteException;
  void startPrinterDiscovery(List<PrinterId> priorityList) throws RemoteException;
  void stopPrinterDiscovery() throws RemoteException;
  void validatePrinters(List<PrinterId> printerIds) throws RemoteException;
  void startPrinterStateTracking(PrinterId printerId) throws RemoteException;
  void requestCustomPrinterIcon(PrinterId printerId) throws RemoteException;
  void stopPrinterStateTracking(PrinterId printerId) throws RemoteException;
  void destroyPrinterDiscoverySession() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IPrintService {
    public static final String DESCRIPTOR = "android.printservice.IPrintService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IPrintService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IPrintService ? (IPrintService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}

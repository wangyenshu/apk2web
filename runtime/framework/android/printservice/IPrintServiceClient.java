// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/printservice/IPrintServiceClient.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.printservice;

import android.content.pm.ParceledListSlice;
import android.graphics.drawable.Icon;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.print.PrintJobId;
import android.print.PrintJobInfo;
import android.print.PrinterId;
import android.print.PrinterInfo;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IPrintServiceClient extends android.os.IInterface {
  List<PrintJobInfo> getPrintJobInfos() throws RemoteException;
  PrintJobInfo getPrintJobInfo(PrintJobId printJobId) throws RemoteException;
  boolean setPrintJobState(PrintJobId printJobId, int state, String error) throws RemoteException;
  boolean setPrintJobTag(PrintJobId printJobId, String tag) throws RemoteException;
  void writePrintJobData(ParcelFileDescriptor fd, PrintJobId printJobId) throws RemoteException;
  void setProgress(PrintJobId printJobId, float progress) throws RemoteException;
  void setStatus(PrintJobId printJobId, CharSequence status) throws RemoteException;
  void setStatusRes(PrintJobId printJobId, int status, CharSequence appPackageName) throws RemoteException;
  void onPrintersAdded(ParceledListSlice printers) throws RemoteException;
  void onPrintersRemoved(ParceledListSlice printerIds) throws RemoteException;
  void onCustomPrinterIconLoaded(PrinterId printerId, Icon icon) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IPrintServiceClient {
    public static final String DESCRIPTOR = "android.printservice.IPrintServiceClient";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IPrintServiceClient asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IPrintServiceClient ? (IPrintServiceClient) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}

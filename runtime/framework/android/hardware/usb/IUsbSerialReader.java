// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IUsbSerialReader.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.hardware.usb;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IUsbSerialReader extends android.os.IInterface {
  String getSerial(String packageName) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IUsbSerialReader {
    public static final String DESCRIPTOR = "android.hardware.usb.IUsbSerialReader";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IUsbSerialReader asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IUsbSerialReader ? (IUsbSerialReader) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}

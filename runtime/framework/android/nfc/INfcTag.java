// Ported from AOSP platform/frameworks/base@cc8bb19595c6 nfc/java/android/nfc/INfcTag.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.nfc;

import android.nfc.NdefMessage;
import android.nfc.Tag;
import android.nfc.TransceiveResult;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface INfcTag extends android.os.IInterface {
  int connect(int nativeHandle, int technology) throws RemoteException;
  int reconnect(int nativeHandle) throws RemoteException;
  int[] getTechList(int nativeHandle) throws RemoteException;
  boolean isNdef(int nativeHandle) throws RemoteException;
  boolean isPresent(int nativeHandle) throws RemoteException;
  TransceiveResult transceive(int nativeHandle, byte[] data, boolean raw) throws RemoteException;
  NdefMessage ndefRead(int nativeHandle) throws RemoteException;
  int ndefWrite(int nativeHandle, NdefMessage msg) throws RemoteException;
  int ndefMakeReadOnly(int nativeHandle) throws RemoteException;
  boolean ndefIsWritable(int nativeHandle) throws RemoteException;
  int formatNdef(int nativeHandle, byte[] key) throws RemoteException;
  Tag rediscover(int nativehandle) throws RemoteException;
  int setTimeout(int technology, int timeout) throws RemoteException;
  int getTimeout(int technology) throws RemoteException;
  void resetTimeouts() throws RemoteException;
  boolean canMakeReadOnly(int ndefType) throws RemoteException;
  int getMaxTransceiveLength(int technology) throws RemoteException;
  boolean getExtendedLengthApdusSupported() throws RemoteException;
  boolean isTagUpToDate(long cookie) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements INfcTag {
    public static final String DESCRIPTOR = "android.nfc.INfcTag";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static INfcTag asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof INfcTag ? (INfcTag) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}

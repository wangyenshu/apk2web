// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/app/slice/ISliceManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.slice;

import android.app.slice.SliceSpec;
import android.net.Uri;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISliceManager extends android.os.IInterface {
  void pinSlice(String pkg, Uri uri, SliceSpec[] specs, IBinder token) throws RemoteException;
  void unpinSlice(String pkg, Uri uri, IBinder token) throws RemoteException;
  boolean hasSliceAccess(String pkg) throws RemoteException;
  SliceSpec[] getPinnedSpecs(Uri uri, String pkg) throws RemoteException;
  Uri[] getPinnedSlices(String pkg) throws RemoteException;
  byte[] getBackupPayload(int user) throws RemoteException;
  void applyRestore(byte[] payload, int user) throws RemoteException;
  void grantSlicePermission(String callingPkg, String toPkg, Uri uri) throws RemoteException;
  void revokeSlicePermission(String callingPkg, String toPkg, Uri uri) throws RemoteException;
  int checkSlicePermission(Uri uri, String callingPkg, int pid, int uid, String[] autoGrantPermissions) throws RemoteException;
  void grantPermissionFromUser(Uri uri, String pkg, String callingPkg, boolean allSlices) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISliceManager {
    public static final String DESCRIPTOR = "android.app.slice.ISliceManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISliceManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISliceManager ? (ISliceManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}

// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBackupTransport.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.backup;

import android.app.backup.IBackupManagerMonitor;
import android.app.backup.RestoreDescription;
import android.app.backup.RestoreSet;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import com.android.internal.backup.ITransportStatusCallback;
import com.android.internal.infra.AndroidFuture;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBackupTransport extends android.os.IInterface {
  void name(AndroidFuture<String> result) throws RemoteException;
  void configurationIntent(AndroidFuture<Intent> resultFuture) throws RemoteException;
  void currentDestinationString(AndroidFuture<String> resultFuture) throws RemoteException;
  void dataManagementIntent(AndroidFuture<Intent> resultFuture) throws RemoteException;
  void dataManagementIntentLabel(AndroidFuture<CharSequence> resultFuture) throws RemoteException;
  void transportDirName(AndroidFuture<String> resultFuture) throws RemoteException;
  void requestBackupTime(AndroidFuture<Long> resultFuture) throws RemoteException;
  void initializeDevice(ITransportStatusCallback callback) throws RemoteException;
  void performBackup(PackageInfo packageInfo, ParcelFileDescriptor inFd, int flags, ITransportStatusCallback callback) throws RemoteException;
  void clearBackupData(PackageInfo packageInfo, ITransportStatusCallback callback) throws RemoteException;
  void finishBackup(ITransportStatusCallback callback) throws RemoteException;
  void getAvailableRestoreSets(AndroidFuture<List<RestoreSet>> resultFuture) throws RemoteException;
  void getCurrentRestoreSet(AndroidFuture<Long> resultFuture) throws RemoteException;
  void startRestore(long token, PackageInfo[] packages, ITransportStatusCallback callback) throws RemoteException;
  void nextRestorePackage(AndroidFuture<RestoreDescription> resultFuture) throws RemoteException;
  void getRestoreData(ParcelFileDescriptor outFd, ITransportStatusCallback callback) throws RemoteException;
  void finishRestore(ITransportStatusCallback callback) throws RemoteException;
  void requestFullBackupTime(AndroidFuture<Long> resultFuture) throws RemoteException;
  void performFullBackup(PackageInfo targetPackage, ParcelFileDescriptor socket, int flags, ITransportStatusCallback callback) throws RemoteException;
  void checkFullBackupSize(long size, ITransportStatusCallback callback) throws RemoteException;
  void sendBackupData(int numBytes, ITransportStatusCallback callback) throws RemoteException;
  void cancelFullBackup(ITransportStatusCallback callback) throws RemoteException;
  void isAppEligibleForBackup(PackageInfo targetPackage, boolean isFullBackup, AndroidFuture<Boolean> resultFuture) throws RemoteException;
  void getBackupQuota(String packageName, boolean isFullBackup, AndroidFuture<Long> resultFuture) throws RemoteException;
  void getNextFullRestoreDataChunk(ParcelFileDescriptor socket, ITransportStatusCallback callback) throws RemoteException;
  void abortFullRestore(ITransportStatusCallback callback) throws RemoteException;
  void getTransportFlags(AndroidFuture<Integer> resultFuture) throws RemoteException;
  void getBackupManagerMonitor(AndroidFuture<IBackupManagerMonitor> resultFuture) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBackupTransport {
    public static final String DESCRIPTOR = "com.android.internal.backup.IBackupTransport";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBackupTransport asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBackupTransport ? (IBackupTransport) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}

// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBackupManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.backup;

import android.app.backup.BackupRestoreEventLogger.DataTypeResult;
import android.app.backup.IBackupManagerMonitor;
import android.app.backup.IBackupObserver;
import android.app.backup.IFullBackupRestoreObserver;
import android.app.backup.IRestoreSession;
import android.app.backup.ISelectBackupTransportCallback;
import android.content.ComponentName;
import android.content.Intent;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.os.UserHandle;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBackupManager extends android.os.IInterface {
  void dataChangedForUser(int userId, String packageName) throws RemoteException;
  void dataChanged(String packageName) throws RemoteException;
  void clearBackupDataForUser(int userId, String transportName, String packageName) throws RemoteException;
  void clearBackupData(String transportName, String packageName) throws RemoteException;
  void initializeTransportsForUser(int userId, String[] transportNames, IBackupObserver observer) throws RemoteException;
  void agentConnectedForUser(int userId, String packageName, IBinder agent) throws RemoteException;
  void agentConnected(String packageName, IBinder agent) throws RemoteException;
  void agentDisconnectedForUser(int userId, String packageName) throws RemoteException;
  void agentDisconnected(String packageName) throws RemoteException;
  void restoreAtInstallForUser(int userId, String packageName, int token) throws RemoteException;
  void restoreAtInstall(String packageName, int token) throws RemoteException;
  void setBackupEnabledForUser(int userId, boolean isEnabled) throws RemoteException;
  void setFrameworkSchedulingEnabledForUser(int userId, boolean isEnabled) throws RemoteException;
  void setBackupEnabled(boolean isEnabled) throws RemoteException;
  void setAutoRestoreForUser(int userId, boolean doAutoRestore) throws RemoteException;
  void setAutoRestore(boolean doAutoRestore) throws RemoteException;
  boolean isBackupEnabledForUser(int userId) throws RemoteException;
  boolean isBackupEnabled() throws RemoteException;
  boolean setBackupPassword(String currentPw, String newPw) throws RemoteException;
  boolean hasBackupPassword() throws RemoteException;
  void backupNowForUser(int userId) throws RemoteException;
  void backupNow() throws RemoteException;
  void adbBackup(int userId, ParcelFileDescriptor fd, boolean includeApks, boolean includeObbs, boolean includeShared, boolean doWidgets, boolean allApps, boolean allIncludesSystem, boolean doCompress, boolean doKeyValue, String[] packageNames) throws RemoteException;
  void fullTransportBackupForUser(int userId, String[] packageNames) throws RemoteException;
  void adbRestore(int userId, ParcelFileDescriptor fd) throws RemoteException;
  void acknowledgeFullBackupOrRestoreForUser(int userId, int token, boolean allow, String curPassword, String encryptionPassword, IFullBackupRestoreObserver observer) throws RemoteException;
  void acknowledgeFullBackupOrRestore(int token, boolean allow, String curPassword, String encryptionPassword, IFullBackupRestoreObserver observer) throws RemoteException;
  void updateTransportAttributesForUser(int userId, ComponentName transportComponent, String name, Intent configurationIntent, String currentDestinationString, Intent dataManagementIntent, CharSequence dataManagementLabel) throws RemoteException;
  String getCurrentTransportForUser(int userId) throws RemoteException;
  String getCurrentTransport() throws RemoteException;
  ComponentName getCurrentTransportComponentForUser(int userId) throws RemoteException;
  String[] listAllTransportsForUser(int userId) throws RemoteException;
  String[] listAllTransports() throws RemoteException;
  ComponentName[] listAllTransportComponentsForUser(int userId) throws RemoteException;
  String[] getTransportWhitelist() throws RemoteException;
  String selectBackupTransportForUser(int userId, String transport) throws RemoteException;
  String selectBackupTransport(String transport) throws RemoteException;
  void selectBackupTransportAsyncForUser(int userId, ComponentName transport, ISelectBackupTransportCallback listener) throws RemoteException;
  Intent getConfigurationIntentForUser(int userId, String transport) throws RemoteException;
  Intent getConfigurationIntent(String transport) throws RemoteException;
  String getDestinationStringForUser(int userId, String transport) throws RemoteException;
  String getDestinationString(String transport) throws RemoteException;
  Intent getDataManagementIntentForUser(int userId, String transport) throws RemoteException;
  Intent getDataManagementIntent(String transport) throws RemoteException;
  CharSequence getDataManagementLabelForUser(int userId, String transport) throws RemoteException;
  IRestoreSession beginRestoreSessionForUser(int userId, String packageName, String transportID) throws RemoteException;
  void opCompleteForUser(int userId, int token, long result) throws RemoteException;
  void opComplete(int token, long result) throws RemoteException;
  void setBackupServiceActive(int whichUser, boolean makeActive) throws RemoteException;
  boolean isBackupServiceActive(int whichUser) throws RemoteException;
  boolean isUserReadyForBackup(int userId) throws RemoteException;
  long getAvailableRestoreTokenForUser(int userId, String packageName) throws RemoteException;
  boolean isAppEligibleForBackupForUser(int userId, String packageName) throws RemoteException;
  String[] filterAppsEligibleForBackupForUser(int userId, String[] packages) throws RemoteException;
  int requestBackupForUser(int userId, String[] packages, IBackupObserver observer, IBackupManagerMonitor monitor, int flags) throws RemoteException;
  int requestBackup(String[] packages, IBackupObserver observer, IBackupManagerMonitor monitor, int flags) throws RemoteException;
  void cancelBackupsForUser(int userId) throws RemoteException;
  void cancelBackups() throws RemoteException;
  UserHandle getUserForAncestralSerialNumber(long ancestralSerialNumber) throws RemoteException;
  void setAncestralSerialNumber(long ancestralSerialNumber) throws RemoteException;
  void excludeKeysFromRestore(String packageName, List<String> keys) throws RemoteException;
  void reportDelayedRestoreResult(String packageName, List<DataTypeResult> results) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBackupManager {
    public static final String DESCRIPTOR = "android.app.backup.IBackupManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBackupManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBackupManager ? (IBackupManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}

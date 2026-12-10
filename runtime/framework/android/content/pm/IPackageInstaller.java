package android.content.pm;

/** (hidden) The package installer service as PackageInstaller calls it (a2w.PackageInstallerService in the page). */
public interface IPackageInstaller extends android.os.IInterface {
    int createSession(PackageInstaller.SessionParams params, String installerPackageName, String installerAttributionTag, int userId) throws android.os.RemoteException;
    void updateSessionAppIcon(int sessionId, android.graphics.Bitmap appIcon) throws android.os.RemoteException;
    void updateSessionAppLabel(int sessionId, String appLabel) throws android.os.RemoteException;
    void abandonSession(int sessionId) throws android.os.RemoteException;
    IPackageInstallerSession openSession(int sessionId) throws android.os.RemoteException;
    PackageInstaller.SessionInfo getSessionInfo(int sessionId) throws android.os.RemoteException;
    ParceledListSlice<PackageInstaller.SessionInfo> getAllSessions(int userId) throws android.os.RemoteException;
    ParceledListSlice<PackageInstaller.SessionInfo> getMySessions(String installerPackageName, int userId) throws android.os.RemoteException;
    ParceledListSlice<PackageInstaller.SessionInfo> getStagedSessions() throws android.os.RemoteException;
    void registerCallback(IPackageInstallerCallback callback, int userId) throws android.os.RemoteException;
    void unregisterCallback(IPackageInstallerCallback callback) throws android.os.RemoteException;
    void uninstall(VersionedPackage versionedPackage, String callerPackageName, int flags, android.content.IntentSender statusReceiver, int userId) throws android.os.RemoteException;
    void uninstallExistingPackage(VersionedPackage versionedPackage, String callerPackageName, android.content.IntentSender statusReceiver, int userId) throws android.os.RemoteException;
    void installExistingPackage(String packageName, int installFlags, int installReason, android.content.IntentSender statusReceiver, int userId, java.util.List<String> whiteListedPermissions) throws android.os.RemoteException;
    void setPermissionsResult(int sessionId, boolean accepted) throws android.os.RemoteException;
    void checkInstallConstraints(String installerPackageName, java.util.List<String> packageNames, PackageInstaller.InstallConstraints constraints, android.os.RemoteCallback callback) throws android.os.RemoteException;
    void waitForInstallConstraints(String installerPackageName, java.util.List<String> packageNames, PackageInstaller.InstallConstraints constraints, android.content.IntentSender callback, long timeout) throws android.os.RemoteException;
    void requestArchive(String packageName, String callerPackageName, int flags, android.content.IntentSender statusReceiver, android.os.UserHandle userHandle) throws android.os.RemoteException;
    void requestUnarchive(String packageName, String callerPackageName, android.content.IntentSender statusReceiver, android.os.UserHandle userHandle) throws android.os.RemoteException;
    void installPackageArchived(ArchivedPackageInfo archivedPackage, PackageInstaller.SessionParams params, android.content.IntentSender statusReceiver, String installerPackageName, android.os.UserHandle userHandle) throws android.os.RemoteException;
    void reportUnarchivalStatus(int unarchiveId, int status, long requiredStorageBytes, android.app.PendingIntent userActionIntent, android.os.UserHandle userHandle) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IPackageInstaller {
        static final String DESCRIPTOR = "android.content.pm.IPackageInstaller";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IPackageInstaller asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            return iin instanceof IPackageInstaller ? (IPackageInstaller) iin : null;
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

package android.content.pm;

/** (hidden) An install session of the package installer service. */
public interface IPackageInstallerSession extends android.os.IInterface {
    void setClientProgress(float progress) throws android.os.RemoteException;
    void addClientProgress(float progress) throws android.os.RemoteException;
    String[] getNames() throws android.os.RemoteException;
    android.os.ParcelFileDescriptor openWrite(String name, long offsetBytes, long lengthBytes) throws android.os.RemoteException;
    android.os.ParcelFileDescriptor openRead(String name) throws android.os.RemoteException;
    void write(String name, long offsetBytes, long lengthBytes, android.os.ParcelFileDescriptor fd) throws android.os.RemoteException;
    void stageViaHardLink(String target) throws android.os.RemoteException;
    void setChecksums(String name, Checksum[] checksums, byte[] signature) throws android.os.RemoteException;
    void requestChecksums(String name, int optional, int required, java.util.List trustedInstallers, IOnChecksumsReadyListener onChecksumsReadyListener) throws android.os.RemoteException;
    void removeSplit(String splitName) throws android.os.RemoteException;
    void close() throws android.os.RemoteException;
    void commit(android.content.IntentSender statusReceiver, boolean forTransferred) throws android.os.RemoteException;
    void transfer(String packageName) throws android.os.RemoteException;
    void abandon() throws android.os.RemoteException;
    void seal() throws android.os.RemoteException;
    java.util.List<String> fetchPackageNames() throws android.os.RemoteException;
    void addFile(int location, String name, long lengthBytes, byte[] metadata, byte[] signature) throws android.os.RemoteException;
    void removeFile(int location, String name) throws android.os.RemoteException;
    boolean isMultiPackage() throws android.os.RemoteException;
    int[] getChildSessionIds() throws android.os.RemoteException;
    void addChildSessionId(int sessionId) throws android.os.RemoteException;
    void removeChildSessionId(int sessionId) throws android.os.RemoteException;
    int getParentSessionId() throws android.os.RemoteException;
    boolean isStaged() throws android.os.RemoteException;
    int getInstallFlags() throws android.os.RemoteException;
    void requestUserPreapproval(PackageInstaller.PreapprovalDetails details, android.content.IntentSender statusReceiver) throws android.os.RemoteException;
    boolean isApplicationEnabledSettingPersistent() throws android.os.RemoteException;
    boolean isRequestUpdateOwnership() throws android.os.RemoteException;
    android.os.ParcelFileDescriptor getAppMetadataFd() throws android.os.RemoteException;
    android.os.ParcelFileDescriptor openWriteAppMetadata() throws android.os.RemoteException;
    void removeAppMetadata() throws android.os.RemoteException;
    void setPreVerifiedDomains(java.util.Set<String> preVerifiedDomains) throws android.os.RemoteException;
    java.util.Set<String> getPreVerifiedDomains() throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IPackageInstallerSession {
        static final String DESCRIPTOR = "android.content.pm.IPackageInstallerSession";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IPackageInstallerSession asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            return iin instanceof IPackageInstallerSession ? (IPackageInstallerSession) iin : null;
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

package android.content.pm;

/** (hidden) What the package installer service tells a SessionCallback. */
public interface IPackageInstallerCallback extends android.os.IInterface {
    void onSessionCreated(int sessionId) throws android.os.RemoteException;
    void onSessionBadgingChanged(int sessionId) throws android.os.RemoteException;
    void onSessionActiveChanged(int sessionId, boolean active) throws android.os.RemoteException;
    void onSessionProgressChanged(int sessionId, float progress) throws android.os.RemoteException;
    void onSessionFinished(int sessionId, boolean success) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IPackageInstallerCallback {
        static final String DESCRIPTOR = "android.content.pm.IPackageInstallerCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IPackageInstallerCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            return iin instanceof IPackageInstallerCallback ? (IPackageInstallerCallback) iin : null;
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

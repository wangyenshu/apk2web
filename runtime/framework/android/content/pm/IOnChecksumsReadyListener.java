package android.content.pm;

/** (hidden) Receives the checksums a session or the package manager computed. */
public interface IOnChecksumsReadyListener extends android.os.IInterface {
    void onChecksumsReady(java.util.List<ApkChecksum> checksums) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IOnChecksumsReadyListener {
        static final String DESCRIPTOR = "android.content.pm.IOnChecksumsReadyListener";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IOnChecksumsReadyListener asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            return iin instanceof IOnChecksumsReadyListener ? (IOnChecksumsReadyListener) iin : null;
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

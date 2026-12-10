package android.os;

// ICancellationSignal.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).

/** @hide */
public interface ICancellationSignal extends android.os.IInterface {
    void cancel() throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements ICancellationSignal {
        private static final String DESCRIPTOR = "android.os.ICancellationSignal";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static ICancellationSignal asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (ICancellationSignal) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

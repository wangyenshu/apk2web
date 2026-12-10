package android.media.projection;

/** (hidden) What the media projection service tells a projection's client: it stopped, its content resized or hid. */
public interface IMediaProjectionCallback extends android.os.IInterface {
    void onStop() throws android.os.RemoteException;
    void onCapturedContentResize(int width, int height) throws android.os.RemoteException;
    void onCapturedContentVisibilityChanged(boolean isVisible) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IMediaProjectionCallback {
        static final String DESCRIPTOR = "android.media.projection.IMediaProjectionCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IMediaProjectionCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            return iin instanceof IMediaProjectionCallback ? (IMediaProjectionCallback) iin : null;
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

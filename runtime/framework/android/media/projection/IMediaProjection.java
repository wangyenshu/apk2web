package android.media.projection;

/**
 * (hidden) A media projection token (the media projection service's MediaProjection binder): in the process, as the
 * runtime's service (a2w.MediaProjectionService) answers it.
 */
public interface IMediaProjection extends android.os.IInterface {
    void start(IMediaProjectionCallback callback) throws android.os.RemoteException;
    void stop() throws android.os.RemoteException;
    boolean canProjectAudio() throws android.os.RemoteException;
    boolean canProjectVideo() throws android.os.RemoteException;
    boolean canProjectSecureVideo() throws android.os.RemoteException;
    boolean isValid() throws android.os.RemoteException;
    int applyVirtualDisplayFlags(int flags) throws android.os.RemoteException;
    void notifyVirtualDisplayCreated(int displayId) throws android.os.RemoteException;
    int getTaskId() throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IMediaProjection {
        static final String DESCRIPTOR = "android.media.projection.IMediaProjection";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IMediaProjection asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            return iin instanceof IMediaProjection ? (IMediaProjection) iin : null;
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

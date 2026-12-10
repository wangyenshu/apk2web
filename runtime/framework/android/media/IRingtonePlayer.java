package android.media;

// IRingtonePlayer.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.net.Uri;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.UserHandle;

/** @hide */
public interface IRingtonePlayer extends android.os.IInterface {
    void play(IBinder token, Uri uri, AudioAttributes aa, float volume, boolean looping) throws android.os.RemoteException;
    void playWithVolumeShaping(IBinder token, Uri uri, AudioAttributes aa, float volume, boolean looping, VolumeShaper.Configuration volumeShaperConfig) throws android.os.RemoteException;
    void stop(IBinder token) throws android.os.RemoteException;
    boolean isPlaying(IBinder token) throws android.os.RemoteException;
    void setPlaybackProperties(IBinder token, float volume, boolean looping, boolean hapticGeneratorEnabled) throws android.os.RemoteException;
    void playAsync(Uri uri, UserHandle user, boolean looping, AudioAttributes aa, float volume) throws android.os.RemoteException;
    void stopAsync() throws android.os.RemoteException;
    String getTitle(Uri uri) throws android.os.RemoteException;
    ParcelFileDescriptor openRingtone(Uri uri) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IRingtonePlayer {
        private static final String DESCRIPTOR = "android.media.IRingtonePlayer";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IRingtonePlayer asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IRingtonePlayer) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

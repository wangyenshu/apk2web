package android.service.voice;

// IVoiceInteractionSessionService.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.os.Bundle;
import android.os.IBinder;

/** @hide */
public interface IVoiceInteractionSessionService extends android.os.IInterface {
    void newSession(IBinder token, Bundle args, int startFlags) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVoiceInteractionSessionService {
        private static final String DESCRIPTOR = "android.service.voice.IVoiceInteractionSessionService";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVoiceInteractionSessionService asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IVoiceInteractionSessionService) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

package android.service.voice;

// IVoiceInteractionService.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.os.Bundle;
import android.os.IBinder;
import java.util.List;
import com.android.internal.app.IVoiceActionCheckCallback;

/** @hide */
public interface IVoiceInteractionService extends android.os.IInterface {
    void ready() throws android.os.RemoteException;
    void soundModelsChanged() throws android.os.RemoteException;
    void shutdown() throws android.os.RemoteException;
    void launchVoiceAssistFromKeyguard() throws android.os.RemoteException;
    void getActiveServiceSupportedActions(List<String> voiceActions, IVoiceActionCheckCallback callback) throws android.os.RemoteException;
    void prepareToShowSession(Bundle args, int flags) throws android.os.RemoteException;
    void showSessionFailed(Bundle args) throws android.os.RemoteException;
    void detectorRemoteExceptionOccurred(IBinder token, int detectorType) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVoiceInteractionService {
        private static final String DESCRIPTOR = "android.service.voice.IVoiceInteractionService";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVoiceInteractionService asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IVoiceInteractionService) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

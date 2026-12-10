package android.service.voice;

// IVoiceInteractionSession.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.app.assist.AssistContent;
import android.app.assist.AssistStructure;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.IBinder;
import com.android.internal.app.IVoiceInteractionSessionShowCallback;

/** @hide */
public interface IVoiceInteractionSession extends android.os.IInterface {
    void show(Bundle sessionArgs, int flags, IVoiceInteractionSessionShowCallback showCallback) throws android.os.RemoteException;
    void hide() throws android.os.RemoteException;
    void handleAssist(int taskId, IBinder activityId, Bundle assistData, AssistStructure structure, AssistContent content, int index, int count) throws android.os.RemoteException;
    void handleScreenshot(Bitmap screenshot) throws android.os.RemoteException;
    void taskStarted(Intent intent, int taskId) throws android.os.RemoteException;
    void taskFinished(Intent intent, int taskId) throws android.os.RemoteException;
    void closeSystemDialogs() throws android.os.RemoteException;
    void onLockscreenShown() throws android.os.RemoteException;
    void destroy() throws android.os.RemoteException;
    void notifyVisibleActivityInfoChanged(VisibleActivityInfo visibleActivityInfo, int type) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVoiceInteractionSession {
        private static final String DESCRIPTOR = "android.service.voice.IVoiceInteractionSession";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVoiceInteractionSession asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IVoiceInteractionSession) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

package com.android.internal.app;

// IVoiceInteractor.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.app.VoiceInteractor;
import android.os.Bundle;
import android.os.IBinder;
import android.os.ICancellationSignal;

/** @hide */
public interface IVoiceInteractor extends android.os.IInterface {
    IVoiceInteractorRequest startConfirmation(String callingPackage, IVoiceInteractorCallback callback, VoiceInteractor.Prompt prompt, Bundle extras) throws android.os.RemoteException;
    IVoiceInteractorRequest startPickOption(String callingPackage, IVoiceInteractorCallback callback, VoiceInteractor.Prompt prompt, VoiceInteractor.PickOptionRequest.Option[] options, Bundle extras) throws android.os.RemoteException;
    IVoiceInteractorRequest startCompleteVoice(String callingPackage, IVoiceInteractorCallback callback, VoiceInteractor.Prompt prompt, Bundle extras) throws android.os.RemoteException;
    IVoiceInteractorRequest startAbortVoice(String callingPackage, IVoiceInteractorCallback callback, VoiceInteractor.Prompt prompt, Bundle extras) throws android.os.RemoteException;
    IVoiceInteractorRequest startCommand(String callingPackage, IVoiceInteractorCallback callback, String command, Bundle extras) throws android.os.RemoteException;
    boolean[] supportsCommands(String callingPackage, String[] commands) throws android.os.RemoteException;
    void notifyDirectActionsChanged(int taskId, IBinder assistToken) throws android.os.RemoteException;
    void setKillCallback(ICancellationSignal callback) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVoiceInteractor {
        private static final String DESCRIPTOR = "com.android.internal.app.IVoiceInteractor";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVoiceInteractor asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IVoiceInteractor) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

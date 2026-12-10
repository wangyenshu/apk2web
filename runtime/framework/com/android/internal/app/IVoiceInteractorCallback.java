package com.android.internal.app;

// IVoiceInteractorCallback.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.app.VoiceInteractor;
import android.os.Bundle;

/** @hide */
public interface IVoiceInteractorCallback extends android.os.IInterface {
    void deliverConfirmationResult(IVoiceInteractorRequest request, boolean confirmed, Bundle result) throws android.os.RemoteException;
    void deliverPickOptionResult(IVoiceInteractorRequest request, boolean finished, VoiceInteractor.PickOptionRequest.Option[] selections, Bundle result) throws android.os.RemoteException;
    void deliverCompleteVoiceResult(IVoiceInteractorRequest request, Bundle result) throws android.os.RemoteException;
    void deliverAbortVoiceResult(IVoiceInteractorRequest request, Bundle result) throws android.os.RemoteException;
    void deliverCommandResult(IVoiceInteractorRequest request, boolean finished, Bundle result) throws android.os.RemoteException;
    void deliverCancel(IVoiceInteractorRequest request) throws android.os.RemoteException;
    void destroy() throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVoiceInteractorCallback {
        private static final String DESCRIPTOR = "com.android.internal.app.IVoiceInteractorCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVoiceInteractorCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IVoiceInteractorCallback) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

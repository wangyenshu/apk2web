package com.android.internal.app;

// IVoiceInteractionManagerService.aidl (AOSP frameworks/base, Apache License 2.0), the methods the voice interaction
// service, its session service and sessions call, as an in-process interface (a2w.Voice implements it).
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteCallback;
import android.service.voice.IVoiceInteractionSession;

/** @hide */
public interface IVoiceInteractionManagerService extends android.os.IInterface {
    void showSession(Bundle sessionArgs, int flags, String attributionTag) throws android.os.RemoteException;
    boolean deliverNewSession(IBinder token, IVoiceInteractionSession session, IVoiceInteractor interactor) throws android.os.RemoteException;
    boolean showSessionFromSession(IBinder token, Bundle sessionArgs, int flags, String attributionTag) throws android.os.RemoteException;
    boolean hideSessionFromSession(IBinder token) throws android.os.RemoteException;
    int startVoiceActivity(IBinder token, Intent intent, String resolvedType, String attributionTag) throws android.os.RemoteException;
    int startAssistantActivity(IBinder token, Intent intent, String resolvedType, String attributionTag, Bundle bundle) throws android.os.RemoteException;
    void setKeepAwake(IBinder token, boolean keepAwake) throws android.os.RemoteException;
    void closeSystemDialogs(IBinder token) throws android.os.RemoteException;
    void finish(IBinder token) throws android.os.RemoteException;
    void setDisabledShowContext(int flags) throws android.os.RemoteException;
    int getDisabledShowContext() throws android.os.RemoteException;
    int getUserDisabledShowContext() throws android.os.RemoteException;
    void setUiHints(Bundle hints) throws android.os.RemoteException;
    void setSessionWindowVisible(IBinder token, boolean visible) throws android.os.RemoteException;
    void requestDirectActions(IBinder token, int taskId, IBinder assistToken, RemoteCallback cancellationCallback, RemoteCallback callback) throws android.os.RemoteException;
    void performDirectAction(IBinder token, String actionId, Bundle arguments, int taskId, IBinder assistToken, RemoteCallback cancellationCallback, RemoteCallback resultCallback) throws android.os.RemoteException;
    void startListeningVisibleActivityChanged(IBinder token) throws android.os.RemoteException;
    void stopListeningVisibleActivityChanged(IBinder token) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVoiceInteractionManagerService {
        private static final String DESCRIPTOR = "com.android.internal.app.IVoiceInteractionManagerService";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVoiceInteractionManagerService asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IVoiceInteractionManagerService) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

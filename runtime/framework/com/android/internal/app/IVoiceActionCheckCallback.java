package com.android.internal.app;

// IVoiceActionCheckCallback.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import java.util.List;

/** @hide */
public interface IVoiceActionCheckCallback extends android.os.IInterface {
    void onComplete(List<String> voiceActions) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVoiceActionCheckCallback {
        private static final String DESCRIPTOR = "com.android.internal.app.IVoiceActionCheckCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVoiceActionCheckCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IVoiceActionCheckCallback) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

package com.android.internal.app;

// IVoiceInteractionSessionShowCallback.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).

/** @hide */
public interface IVoiceInteractionSessionShowCallback extends android.os.IInterface {
    void onFailed() throws android.os.RemoteException;
    void onShown() throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IVoiceInteractionSessionShowCallback {
        private static final String DESCRIPTOR = "com.android.internal.app.IVoiceInteractionSessionShowCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IVoiceInteractionSessionShowCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IVoiceInteractionSessionShowCallback) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

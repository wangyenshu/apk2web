package android.content;

// ISyncContext.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.accounts.Account;
import android.os.Bundle;

/** @hide */
public interface ISyncContext extends android.os.IInterface {
    void sendHeartbeat() throws android.os.RemoteException;
    void onFinished(SyncResult result) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements ISyncContext {
        private static final String DESCRIPTOR = "android.content.ISyncContext";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static ISyncContext asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (ISyncContext) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

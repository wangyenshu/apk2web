package android.content;

// ISyncAdapterUnsyncableAccountCallback.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.accounts.Account;
import android.os.Bundle;

/** @hide */
public interface ISyncAdapterUnsyncableAccountCallback extends android.os.IInterface {
    void onUnsyncableAccountDone(boolean isReady) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements ISyncAdapterUnsyncableAccountCallback {
        private static final String DESCRIPTOR = "android.content.ISyncAdapterUnsyncableAccountCallback";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static ISyncAdapterUnsyncableAccountCallback asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (ISyncAdapterUnsyncableAccountCallback) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

package android.content;

// ISyncAdapter.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.accounts.Account;
import android.os.Bundle;

/** @hide */
public interface ISyncAdapter extends android.os.IInterface {
    void onUnsyncableAccount(ISyncAdapterUnsyncableAccountCallback cb) throws android.os.RemoteException;
    void startSync(ISyncContext syncContext, String authority, Account account, Bundle extras) throws android.os.RemoteException;
    void cancelSync(ISyncContext syncContext) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements ISyncAdapter {
        private static final String DESCRIPTOR = "android.content.ISyncAdapter";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static ISyncAdapter asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (ISyncAdapter) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

package android.accounts;

// IAccountManagerResponse.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.content.IntentSender;
import android.os.Bundle;
import android.os.UserHandle;
import java.util.Map;

/** @hide */
public interface IAccountManagerResponse extends android.os.IInterface {
    void onResult(Bundle value) throws android.os.RemoteException;
    void onError(int errorCode, String errorMessage) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IAccountManagerResponse {
        private static final String DESCRIPTOR = "android.accounts.IAccountManagerResponse";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IAccountManagerResponse asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IAccountManagerResponse) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

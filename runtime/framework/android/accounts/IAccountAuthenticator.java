package android.accounts;

// IAccountAuthenticator.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.content.IntentSender;
import android.os.Bundle;
import android.os.UserHandle;
import java.util.Map;

/** @hide */
public interface IAccountAuthenticator extends android.os.IInterface {
    void addAccount(IAccountAuthenticatorResponse response, String accountType, String authTokenType, String[] requiredFeatures, Bundle options) throws android.os.RemoteException;
    void confirmCredentials(IAccountAuthenticatorResponse response, Account account, Bundle options) throws android.os.RemoteException;
    void getAuthToken(IAccountAuthenticatorResponse response, Account account, String authTokenType, Bundle options) throws android.os.RemoteException;
    void getAuthTokenLabel(IAccountAuthenticatorResponse response, String authTokenType) throws android.os.RemoteException;
    void updateCredentials(IAccountAuthenticatorResponse response, Account account, String authTokenType, Bundle options) throws android.os.RemoteException;
    void editProperties(IAccountAuthenticatorResponse response, String accountType) throws android.os.RemoteException;
    void hasFeatures(IAccountAuthenticatorResponse response, Account account, String[] features) throws android.os.RemoteException;
    void getAccountRemovalAllowed(IAccountAuthenticatorResponse response, Account account) throws android.os.RemoteException;
    void getAccountCredentialsForCloning(IAccountAuthenticatorResponse response, Account account) throws android.os.RemoteException;
    void addAccountFromCredentials(IAccountAuthenticatorResponse response, Account account, Bundle accountCredentials) throws android.os.RemoteException;
    void startAddAccountSession(IAccountAuthenticatorResponse response, String accountType, String authTokenType, String[] requiredFeatures, Bundle options) throws android.os.RemoteException;
    void startUpdateCredentialsSession(IAccountAuthenticatorResponse response, Account account, String authTokenType, Bundle options) throws android.os.RemoteException;
    void finishSession(IAccountAuthenticatorResponse response, String accountType, Bundle sessionBundle) throws android.os.RemoteException;
    void isCredentialsUpdateSuggested(IAccountAuthenticatorResponse response, Account account, String statusToken) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IAccountAuthenticator {
        private static final String DESCRIPTOR = "android.accounts.IAccountAuthenticator";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IAccountAuthenticator asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IAccountAuthenticator) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

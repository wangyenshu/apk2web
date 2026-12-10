package android.accounts;

// IAccountManager.aidl (AOSP frameworks/base, Apache License 2.0) as an in-process interface: the Stub is a local Binder that
// asInterface finds with queryLocalInterface (there is no other process, so no proxy).
import android.content.IntentSender;
import android.os.Bundle;
import android.os.UserHandle;
import java.util.Map;

/** @hide */
public interface IAccountManager extends android.os.IInterface {
    String getPassword(Account account) throws android.os.RemoteException;
    String getUserData(Account account, String key) throws android.os.RemoteException;
    AuthenticatorDescription[] getAuthenticatorTypes(int userId) throws android.os.RemoteException;
    Account[] getAccountsForPackage(String packageName, int uid, String opPackageName) throws android.os.RemoteException;
    Account[] getAccountsByTypeForPackage(String type, String packageName, String opPackageName) throws android.os.RemoteException;
    Account[] getAccountsAsUser(String accountType, int userId, String opPackageName) throws android.os.RemoteException;
    void hasFeatures(IAccountManagerResponse response, Account account, String[] features, int userId, String opPackageName) throws android.os.RemoteException;
    void getAccountByTypeAndFeatures(IAccountManagerResponse response, String accountType, String[] features, String opPackageName) throws android.os.RemoteException;
    void getAccountsByFeatures(IAccountManagerResponse response, String accountType, String[] features, String opPackageName) throws android.os.RemoteException;
    boolean addAccountExplicitly(Account account, String password, Bundle extras, String opPackageName) throws android.os.RemoteException;
    void removeAccountAsUser(IAccountManagerResponse response, Account account, boolean expectActivityLaunch, int userId) throws android.os.RemoteException;
    boolean removeAccountExplicitly(Account account) throws android.os.RemoteException;
    void copyAccountToUser(IAccountManagerResponse response, Account account, int userFrom, int userTo) throws android.os.RemoteException;
    void invalidateAuthToken(String accountType, String authToken) throws android.os.RemoteException;
    String peekAuthToken(Account account, String authTokenType) throws android.os.RemoteException;
    void setAuthToken(Account account, String authTokenType, String authToken) throws android.os.RemoteException;
    void setPassword(Account account, String password) throws android.os.RemoteException;
    void clearPassword(Account account) throws android.os.RemoteException;
    void setUserData(Account account, String key, String value) throws android.os.RemoteException;
    void updateAppPermission(Account account, String authTokenType, int uid, boolean value) throws android.os.RemoteException;
    void getAuthToken(IAccountManagerResponse response, Account account, String authTokenType, boolean notifyOnAuthFailure, boolean expectActivityLaunch, Bundle options) throws android.os.RemoteException;
    void addAccount(IAccountManagerResponse response, String accountType, String authTokenType, String[] requiredFeatures, boolean expectActivityLaunch, Bundle options) throws android.os.RemoteException;
    void addAccountAsUser(IAccountManagerResponse response, String accountType, String authTokenType, String[] requiredFeatures, boolean expectActivityLaunch, Bundle options, int userId) throws android.os.RemoteException;
    void updateCredentials(IAccountManagerResponse response, Account account, String authTokenType, boolean expectActivityLaunch, Bundle options) throws android.os.RemoteException;
    void editProperties(IAccountManagerResponse response, String accountType, boolean expectActivityLaunch) throws android.os.RemoteException;
    void confirmCredentialsAsUser(IAccountManagerResponse response, Account account, Bundle options, boolean expectActivityLaunch, int userId) throws android.os.RemoteException;
    boolean accountAuthenticated(Account account) throws android.os.RemoteException;
    void getAuthTokenLabel(IAccountManagerResponse response, String accountType, String authTokenType) throws android.os.RemoteException;
    void addSharedAccountsFromParentUser(int parentUserId, int userId, String opPackageName) throws android.os.RemoteException;
    void renameAccount(IAccountManagerResponse response, Account accountToRename, String newName) throws android.os.RemoteException;
    String getPreviousName(Account account) throws android.os.RemoteException;
    void startAddAccountSession(IAccountManagerResponse response, String accountType, String authTokenType, String[] requiredFeatures, boolean expectActivityLaunch, Bundle options) throws android.os.RemoteException;
    void startUpdateCredentialsSession(IAccountManagerResponse response, Account account, String authTokenType, boolean expectActivityLaunch, Bundle options) throws android.os.RemoteException;
    void finishSessionAsUser(IAccountManagerResponse response, Bundle sessionBundle, boolean expectActivityLaunch, Bundle appInfo, int userId) throws android.os.RemoteException;
    boolean someUserHasAccount(Account account) throws android.os.RemoteException;
    void isCredentialsUpdateSuggested(IAccountManagerResponse response, Account account, String statusToken) throws android.os.RemoteException;
    Map getPackagesAndVisibilityForAccount(Account account) throws android.os.RemoteException;
    boolean addAccountExplicitlyWithVisibility(Account account, String password, Bundle extras, Map visibility, String opPackageName) throws android.os.RemoteException;
    boolean setAccountVisibility(Account a, String packageName, int newVisibility) throws android.os.RemoteException;
    int getAccountVisibility(Account a, String packageName) throws android.os.RemoteException;
    Map getAccountsAndVisibilityForPackage(String packageName, String accountType) throws android.os.RemoteException;
    void registerAccountListener(String[] accountTypes, String opPackageName) throws android.os.RemoteException;
    void unregisterAccountListener(String[] accountTypes, String opPackageName) throws android.os.RemoteException;
    boolean hasAccountAccess(Account account, String packageName, UserHandle userHandle) throws android.os.RemoteException;
    IntentSender createRequestAccountAccessIntentSenderAsUser(Account account, String packageName, UserHandle userHandle) throws android.os.RemoteException;
    void onAccountAccessed(String token) throws android.os.RemoteException;

    abstract class Stub extends android.os.Binder implements IAccountManager {
        private static final String DESCRIPTOR = "android.accounts.IAccountManager";
        public Stub() { attachInterface(this, DESCRIPTOR); }
        public static IAccountManager asInterface(android.os.IBinder obj) {
            if (obj == null) return null;
            return (IAccountManager) obj.queryLocalInterface(DESCRIPTOR);
        }
        @Override public android.os.IBinder asBinder() { return this; }
    }
}

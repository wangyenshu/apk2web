package a2w;

import android.accounts.AbstractAccountAuthenticator;
import android.accounts.Account;
import android.accounts.AccountManager;
import android.accounts.AuthenticatorDescription;
import android.accounts.IAccountAuthenticator;
import android.accounts.IAccountAuthenticatorResponse;
import android.accounts.IAccountManager;
import android.accounts.IAccountManagerResponse;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Process;
import android.os.RemoteException;
import android.os.UserHandle;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.Log;
import android.util.Xml;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * AccountManagerService in the app's process: the accounts of the app's own authenticators (the services its manifest
 * declares for android.accounts.AccountAuthenticator, described by their account-authenticator meta-data), kept in the
 * page's storage with their passwords, user data, auth tokens, visibility and previous names. The checks are the
 * service's for an app that is the authenticator of these accounts (only an account type's authenticator adds, removes
 * or reads the secrets of its accounts; other types have no authenticator here). Requests that need the authenticator
 * bind its service and talk to its IAccountAuthenticator as the service's sessions do; results that carry an intent wait
 * for the authenticator's activity to answer through the AccountAuthenticatorResponse. Account changes are broadcast
 * (LOGIN_ACCOUNTS_CHANGED, VISIBLE_ACCOUNTS_CHANGED to a package with listeners, ACCOUNT_REMOVED).
 */
public final class Accounts extends IAccountManager.Stub {
  private static final String TAG = "AccountManagerService";
  private static final String STORE = "a2w.accounts";
  private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
  private static Accounts sInstance;

  public static synchronized IAccountManager service() {
    if (sInstance == null) sInstance = new Accounts();
    return sInstance;
  }

  /** an account's row: password, user data, auth tokens, visibility for packages, previous name */
  private static final class Rec {
    Account account;
    String password, previousName, accessId;
    long lastAuthenticated;
    final LinkedHashMap<String, String> userData = new LinkedHashMap<>();
    final LinkedHashMap<String, String> tokens = new LinkedHashMap<>();
    final LinkedHashMap<String, Integer> visibility = new LinkedHashMap<>();
  }

  private final Object mLock = new Object();
  private LinkedHashMap<Account, Rec> mAccounts;
  private final HashMap<String, Integer> mListenerTypes = new HashMap<>();   // registered account listeners by type ("" = all)
  private final HashMap<String, Bundle> mSessionBundles = new HashMap<>();   // the "encrypted" session bundles
  private final HashMap<String, Object[]> mCustomTokens = new HashMap<>();   // account/type -> {token, expiry}
  private List<Object[]> mAuthenticators;   // {AuthenticatorDescription, ComponentName}

  private Accounts() {}

  private static Context context() {
    Context c = ActivityThread.application();
    if (c == null) throw new IllegalStateException("no application");
    return c;
  }

  private static String myPackage() { return Res.pkg(); }

  // ---------------------------------------------------------------- authenticators

  private List<Object[]> authenticators() {
    synchronized (mLock) {
      if (mAuthenticators != null) return mAuthenticators;
      mAuthenticators = new ArrayList<>();
      try {
        Context c = context();
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> l = pm.queryIntentServices(new Intent(AccountManager.ACTION_AUTHENTICATOR_INTENT), PackageManager.GET_META_DATA);
        for (ResolveInfo ri : l) {
          ServiceInfo si = ri.serviceInfo;
          if (si == null) continue;
          AuthenticatorDescription d = parse(c, pm, si);
          if (d == null) continue;
          boolean dup = false;
          for (Object[] a : mAuthenticators) if (((AuthenticatorDescription) a[0]).type.equals(d.type)) dup = true;
          if (!dup) mAuthenticators.add(new Object[] {d, new ComponentName(si.packageName, si.name)});
        }
      } catch (Exception e) {
        Log.w(TAG, "authenticators", e);
      }
      return mAuthenticators;
    }
  }

  /** AccountAuthenticatorCache.parseServiceAttributes over the service's account-authenticator meta-data */
  private static AuthenticatorDescription parse(Context c, PackageManager pm, ServiceInfo si) throws Exception {
    XmlResourceParser parser = si.loadXmlMetaData(pm, AccountManager.AUTHENTICATOR_META_DATA_NAME);
    if (parser == null) return null;
    try {
      int type;
      while ((type = parser.next()) != XmlResourceParser.END_DOCUMENT && type != XmlResourceParser.START_TAG) { }
      if (type != XmlResourceParser.START_TAG || !AccountManager.AUTHENTICATOR_ATTRIBUTES_NAME.equals(parser.getName())) {
        Log.w(TAG, "Meta-data does not start with " + AccountManager.AUTHENTICATOR_ATTRIBUTES_NAME + " tag");
        return null;
      }
      AttributeSet attrs = Xml.asAttributeSet(parser);
      Resources res = c.getResources();
      String accountType = string(res, attrs, "accountType");
      if (TextUtils.isEmpty(accountType)) return null;
      return new AuthenticatorDescription(accountType, si.packageName, attrs.getAttributeResourceValue(ANDROID_NS, "label", 0),
          attrs.getAttributeResourceValue(ANDROID_NS, "icon", 0), attrs.getAttributeResourceValue(ANDROID_NS, "smallIcon", 0),
          attrs.getAttributeResourceValue(ANDROID_NS, "accountPreferences", 0), bool(res, attrs, "customTokens"));
    } finally {
      parser.close();
    }
  }

  private static String string(Resources res, AttributeSet attrs, String name) {
    int id = attrs.getAttributeResourceValue(ANDROID_NS, name, 0);
    if (id != 0) {
      try { return res.getString(id); } catch (Resources.NotFoundException e) { return null; }
    }
    return attrs.getAttributeValue(ANDROID_NS, name);
  }

  private static boolean bool(Resources res, AttributeSet attrs, String name) {
    int id = attrs.getAttributeResourceValue(ANDROID_NS, name, 0);
    if (id != 0) {
      try { return res.getBoolean(id); } catch (Resources.NotFoundException e) { return false; }
    }
    return attrs.getAttributeBooleanValue(ANDROID_NS, name, false);
  }

  private Object[] authenticator(String type) {
    if (type == null) return null;
    for (Object[] a : authenticators()) if (((AuthenticatorDescription) a[0]).type.equals(type)) return a;
    return null;
  }

  /** isAccountManagedByCaller: the app is the type's authenticator */
  private boolean managed(String type) { return authenticator(type) != null; }

  private void requireManaged(String type, String what) {
    if (!managed(type)) throw new SecurityException(String.format("uid %s cannot %s accounts of type: %s", Process.myUid(), what, type));
  }

  @Override
  public AuthenticatorDescription[] getAuthenticatorTypes(int userId) {
    List<Object[]> l = authenticators();
    AuthenticatorDescription[] out = new AuthenticatorDescription[l.size()];
    for (int i = 0; i < out.length; i++) out[i] = (AuthenticatorDescription) l.get(i)[0];
    return out;
  }

  // ---------------------------------------------------------------- the store

  private LinkedHashMap<Account, Rec> accounts() {
    synchronized (mLock) {
      if (mAccounts != null) return mAccounts;
      mAccounts = new LinkedHashMap<>();
      String json = Host.prefsLoad(STORE);
      if (json != null && !json.isEmpty()) {
        try {
          JSONArray a = new JSONObject(json).getJSONArray("accounts");
          for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            Rec r = new Rec();
            r.accessId = o.optString("accessId", null);
            r.account = new Account(o.getString("name"), o.getString("type"), r.accessId);
            r.password = o.isNull("password") ? null : o.optString("password", null);
            r.previousName = o.isNull("previousName") ? null : o.optString("previousName", null);
            r.lastAuthenticated = o.optLong("lastAuthenticated", 0);
            map(o.optJSONObject("userData"), r.userData);
            map(o.optJSONObject("tokens"), r.tokens);
            JSONObject v = o.optJSONObject("visibility");
            if (v != null) for (java.util.Iterator<String> it = v.keys(); it.hasNext(); ) { String k = it.next(); r.visibility.put(k, v.getInt(k)); }
            mAccounts.put(r.account, r);
          }
        } catch (Exception e) {
          Log.w(TAG, "accounts not read", e);
        }
      }
      return mAccounts;
    }
  }

  private static void map(JSONObject o, Map<String, String> into) throws Exception {
    if (o == null) return;
    for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
      String k = it.next();
      into.put(k, o.isNull(k) ? null : o.getString(k));
    }
  }

  private void save() {
    synchronized (mLock) {
      try {
        JSONArray a = new JSONArray();
        for (Rec r : accounts().values()) {
          JSONObject o = new JSONObject();
          o.put("name", r.account.name).put("type", r.account.type).put("accessId", r.accessId);
          o.put("password", r.password == null ? JSONObject.NULL : r.password);
          o.put("previousName", r.previousName == null ? JSONObject.NULL : r.previousName);
          o.put("lastAuthenticated", r.lastAuthenticated);
          JSONObject u = new JSONObject();
          for (Map.Entry<String, String> e : r.userData.entrySet()) u.put(e.getKey(), e.getValue() == null ? JSONObject.NULL : e.getValue());
          o.put("userData", u);
          JSONObject t = new JSONObject();
          for (Map.Entry<String, String> e : r.tokens.entrySet()) t.put(e.getKey(), e.getValue());
          o.put("tokens", t);
          JSONObject v = new JSONObject();
          for (Map.Entry<String, Integer> e : r.visibility.entrySet()) v.put(e.getKey(), e.getValue());
          o.put("visibility", v);
          a.put(o);
        }
        Host.prefsSave(STORE, new JSONObject().put("accounts", a).toString());
      } catch (Exception e) {
        Log.w(TAG, "accounts not saved", e);
      }
    }
    AccountManager.invalidateLocalAccountsDataCaches();
    AccountManager.invalidateLocalAccountUserDataCaches();
  }

  private Rec rec(Account account) {
    if (account == null) return null;
    synchronized (mLock) { return accounts().get(new Account(account.name, account.type)); }
  }

  // ---------------------------------------------------------------- broadcasts

  /** sendAccountsChangedBroadcast and notifyPackage: the type's listeners hear of it */
  private void changed(String type) {
    Context c = context();
    c.sendBroadcast(new Intent(AccountManager.LOGIN_ACCOUNTS_CHANGED_ACTION).setPackage(myPackage()));
    boolean listening;
    synchronized (mLock) { listening = mListenerTypes.containsKey("") || mListenerTypes.containsKey(type); }
    if (listening) {
      Intent i = new Intent(AccountManager.ACTION_VISIBLE_ACCOUNTS_CHANGED).setPackage(myPackage());
      i.addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY);
      c.sendBroadcast(i);
    }
  }

  @Override
  public void registerAccountListener(String[] accountTypes, String opPackageName) {
    synchronized (mLock) {
      if (accountTypes == null) accountTypes = new String[] {""};
      for (String t : accountTypes) mListenerTypes.put(t, mListenerTypes.getOrDefault(t, 0) + 1);
    }
  }

  @Override
  public void unregisterAccountListener(String[] accountTypes, String opPackageName) {
    synchronized (mLock) {
      if (accountTypes == null) accountTypes = new String[] {""};
      for (String t : accountTypes) {
        Integer n = mListenerTypes.get(t);
        if (n == null) throw new IllegalArgumentException("attempt to unregister wrong receiver");
        if (n <= 1) mListenerTypes.remove(t); else mListenerTypes.put(t, n - 1);
      }
    }
  }

  // ---------------------------------------------------------------- listing

  /** resolveAccountVisibility for the app (the authenticator: always visible) or another package (not installed here) */
  private int visibility(Rec r, String packageName) {
    if (AccountManager.PACKAGE_NAME_KEY_LEGACY_VISIBLE.equals(packageName)) {
      Integer v = r.visibility.get(packageName);
      return v != null ? v : AccountManager.VISIBILITY_USER_MANAGED_VISIBLE;
    }
    if (AccountManager.PACKAGE_NAME_KEY_LEGACY_NOT_VISIBLE.equals(packageName)) {
      Integer v = r.visibility.get(packageName);
      return v != null ? v : AccountManager.VISIBILITY_USER_MANAGED_NOT_VISIBLE;
    }
    if (myPackage().equals(packageName) && managed(r.account.type)) return AccountManager.VISIBILITY_VISIBLE;
    if (!myPackage().equals(packageName)) return AccountManager.VISIBILITY_NOT_VISIBLE;   // no such package
    Integer v = r.visibility.get(packageName);
    return v != null ? v : AccountManager.VISIBILITY_USER_MANAGED_NOT_VISIBLE;
  }

  private static boolean visible(int v) {
    return v == AccountManager.VISIBILITY_VISIBLE || v == AccountManager.VISIBILITY_USER_MANAGED_VISIBLE;
  }

  private Account[] list(String type, String packageName, boolean includeUserManagedNotVisible) {
    ArrayList<Account> out = new ArrayList<>();
    synchronized (mLock) {
      for (Rec r : accounts().values()) {
        if (type != null && !type.equals(r.account.type)) continue;
        int v = visibility(r, packageName);
        if (visible(v) || (includeUserManagedNotVisible && v == AccountManager.VISIBILITY_USER_MANAGED_NOT_VISIBLE)) {
          out.add(new Account(r.account, r.accessId));
        }
      }
    }
    return out.toArray(new Account[0]);
  }

  @Override
  public Account[] getAccountsAsUser(String accountType, int userId, String opPackageName) {
    return list(accountType, opPackageName == null ? myPackage() : opPackageName, false);
  }

  @Override
  public Account[] getAccountsForPackage(String packageName, int uid, String opPackageName) {
    throw new SecurityException("getAccountsForPackage() called from unauthorized uid " + Process.myUid() + " with uid=" + uid);
  }

  @Override
  public Account[] getAccountsByTypeForPackage(String type, String packageName, String opPackageName) {
    if (!myPackage().equals(packageName)) return new Account[0];   // a package that is not here
    if (type != null && !managed(type)) return new Account[0];
    return list(type, packageName, type != null);
  }

  // ---------------------------------------------------------------- secrets and data (the authenticator only)

  @Override
  public String getPassword(Account account) {
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "get secrets for");
    Rec r = rec(account);
    return r == null ? null : r.password;
  }

  @Override
  public void setPassword(Account account, String password) {
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "set secrets for");
    Rec r = rec(account);
    if (r == null) return;
    synchronized (mLock) {
      r.password = password;
      r.tokens.clear();   // a new password drops the account's auth tokens
    }
    save();
    changed(account.type);
  }

  @Override
  public void clearPassword(Account account) {
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "clear passwords for");
    setPassword(account, null);
  }

  @Override
  public String getUserData(Account account, String key) {
    if (account == null) throw new IllegalArgumentException("account is null");
    if (key == null) throw new IllegalArgumentException("key is null");
    requireManaged(account.type, "get user data for");
    Rec r = rec(account);
    if (r == null) return null;
    synchronized (mLock) { return r.userData.get(key); }
  }

  @Override
  public void setUserData(Account account, String key, String value) {
    if (key == null) throw new IllegalArgumentException("key is null");
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "set user data for");
    Rec r = rec(account);
    if (r == null) return;
    synchronized (mLock) {
      if (value == null) r.userData.remove(key); else r.userData.put(key, value);
    }
    save();
  }

  @Override
  public String peekAuthToken(Account account, String authTokenType) {
    if (account == null) throw new IllegalArgumentException("account is null");
    if (authTokenType == null) throw new IllegalArgumentException("authTokenType is null");
    requireManaged(account.type, "peek the authtokens associated with");
    Rec r = rec(account);
    if (r == null) return null;
    synchronized (mLock) { return r.tokens.get(authTokenType); }
  }

  @Override
  public void setAuthToken(Account account, String authTokenType, String authToken) {
    if (account == null) throw new IllegalArgumentException("account is null");
    if (authTokenType == null) throw new IllegalArgumentException("authTokenType is null");
    requireManaged(account.type, "set auth tokens associated with");
    saveToken(account, authTokenType, authToken);
  }

  private void saveToken(Account account, String authTokenType, String authToken) {
    Rec r = rec(account);
    if (r == null) return;
    synchronized (mLock) {
      if (authToken == null) r.tokens.remove(authTokenType); else r.tokens.put(authTokenType, authToken);
    }
    save();
  }

  @Override
  public void invalidateAuthToken(String accountType, String authToken) {
    if (accountType == null) throw new IllegalArgumentException("accountType is null");
    if (authToken == null) throw new IllegalArgumentException("authToken is null");
    boolean any = false;
    synchronized (mLock) {
      for (Rec r : accounts().values()) {
        if (!accountType.equals(r.account.type)) continue;
        any |= r.tokens.values().removeIf(authToken::equals);
      }
      mCustomTokens.values().removeIf(v -> authToken.equals(v[0]));
    }
    if (any) save();
  }

  @Override
  public void updateAppPermission(Account account, String authTokenType, int uid, boolean value) {
    throw new SecurityException("updateAppPermission: caller uid " + Process.myUid() + " is not the system");
  }

  // ---------------------------------------------------------------- adding and removing

  @Override
  public boolean addAccountExplicitly(Account account, String password, Bundle extras, String opPackageName) {
    return addAccountExplicitlyWithVisibility(account, password, extras, null, opPackageName);
  }

  @Override
  @SuppressWarnings("unchecked")
  public boolean addAccountExplicitlyWithVisibility(Account account, String password, Bundle extras, Map visibility, String opPackageName) {
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "explicitly add");
    synchronized (mLock) {
      Account key = new Account(account.name, account.type);
      if (accounts().containsKey(key)) {
        Log.w(TAG, "insertAccountIntoDatabase: " + account + ", skipping since the account already exists");
        return false;
      }
      Rec r = new Rec();
      r.accessId = java.util.UUID.randomUUID().toString();
      r.account = new Account(account.name, account.type, r.accessId);
      r.password = password;
      if (extras != null) {
        for (String k : extras.keySet()) {
          Object v = extras.get(k);
          if (v instanceof String) r.userData.put(k, (String) v);
        }
      }
      if (visibility != null) {
        for (Map.Entry<String, Integer> e : ((Map<String, Integer>) visibility).entrySet()) r.visibility.put(e.getKey(), e.getValue());
      }
      accounts().put(key, r);
    }
    save();
    changed(account.type);
    return true;
  }

  private boolean remove(Account account) {
    Rec r;
    synchronized (mLock) {
      r = accounts().remove(new Account(account.name, account.type));
      mCustomTokens.keySet().removeIf(k -> k.startsWith(account.type + "/" + account.name + "/"));
    }
    if (r == null) return false;
    save();
    changed(account.type);
    Intent i = new Intent(AccountManager.ACTION_ACCOUNT_REMOVED).setPackage(myPackage());
    i.putExtra(AccountManager.KEY_ACCOUNT_NAME, account.name);
    i.putExtra(AccountManager.KEY_ACCOUNT_TYPE, account.type);
    context().sendBroadcast(i);
    return true;
  }

  @Override
  public boolean removeAccountExplicitly(Account account) {
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "explicitly remove");
    return remove(account);
  }

  @Override
  public void removeAccountAsUser(IAccountManagerResponse response, final Account account, boolean expectActivityLaunch, int userId) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "remove");
    new Session(response, account.type, expectActivityLaunch, true, account.name, false, false) {
      @Override void run() throws RemoteException { mAuthenticator.getAccountRemovalAllowed(this, account); }
      @Override public void onResult(Bundle result) {
        if (result != null && result.containsKey(AccountManager.KEY_BOOLEAN_RESULT) && !result.containsKey(AccountManager.KEY_INTENT)) {
          boolean allowed = result.getBoolean(AccountManager.KEY_BOOLEAN_RESULT);
          if (allowed) remove(account);
          IAccountManagerResponse r = getResponseAndClose();
          if (r != null) {
            Bundle b = new Bundle();
            b.putBoolean(AccountManager.KEY_BOOLEAN_RESULT, allowed);
            try { r.onResult(b); } catch (RemoteException e) { /* in process */ }
          }
        }
        super.onResult(result);
      }
    }.bind();
  }

  @Override
  public void copyAccountToUser(IAccountManagerResponse response, Account account, int userFrom, int userTo) {
    throw new SecurityException("Calling copyAccountToUser requires android.permission.INTERACT_ACROSS_USERS_FULL");
  }

  @Override
  public void addSharedAccountsFromParentUser(int parentUserId, int userId, String opPackageName) {
    throw new SecurityException("addSharedAccountsFromParentUser: the caller is not the system");
  }

  @Override
  public boolean someUserHasAccount(Account account) {
    throw new SecurityException("someUserHasAccount: the caller is not the system");
  }

  @Override
  public void renameAccount(IAccountManagerResponse response, Account accountToRename, String newName) {
    if (accountToRename == null) throw new IllegalArgumentException("account is null");
    requireManaged(accountToRename.type, "rename");
    Account result = null;
    synchronized (mLock) {
      Account oldKey = new Account(accountToRename.name, accountToRename.type);
      Account newKey = new Account(newName, accountToRename.type);
      Rec r = accounts().get(oldKey);
      if (r != null && !accounts().containsKey(newKey)) {
        LinkedHashMap<Account, Rec> copy = new LinkedHashMap<>();
        for (Map.Entry<Account, Rec> e : accounts().entrySet()) {
          if (e.getKey().equals(oldKey)) {
            r.previousName = accountToRename.name;
            r.account = new Account(newName, accountToRename.type, r.accessId);
            copy.put(newKey, r);
          } else {
            copy.put(e.getKey(), e.getValue());
          }
        }
        accounts().clear();
        accounts().putAll(copy);
        result = new Account(r.account, r.accessId);
      }
    }
    try {
      if (result == null) {
        response.onError(AccountManager.ERROR_CODE_BAD_ARGUMENTS, "renameAccount failed");
        return;
      }
      save();
      changed(accountToRename.type);
      Bundle b = new Bundle();
      b.putString(AccountManager.KEY_ACCOUNT_NAME, result.name);
      b.putString(AccountManager.KEY_ACCOUNT_TYPE, result.type);
      b.putString(AccountManager.KEY_ACCOUNT_ACCESS_ID, result.getAccessId());
      response.onResult(b);
    } catch (RemoteException e) { /* in process */ }
  }

  @Override
  public String getPreviousName(Account account) {
    if (account == null) throw new IllegalArgumentException("account is null");
    Rec r = rec(account);
    return r == null ? null : r.previousName;
  }

  @Override
  public boolean accountAuthenticated(Account account) {
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "notify authentication for");
    Rec r = rec(account);
    if (r == null) return false;
    synchronized (mLock) { r.lastAuthenticated = System.currentTimeMillis(); }
    save();
    return true;
  }

  // ---------------------------------------------------------------- visibility

  @Override
  public boolean setAccountVisibility(Account a, String packageName, int newVisibility) {
    if (a == null) throw new IllegalArgumentException("account is null");
    if (packageName == null) throw new IllegalArgumentException("packageName is null");
    requireManaged(a.type, "get secrets for");
    Rec r = rec(a);
    if (r == null) return false;
    boolean special = AccountManager.PACKAGE_NAME_KEY_LEGACY_VISIBLE.equals(packageName)
        || AccountManager.PACKAGE_NAME_KEY_LEGACY_NOT_VISIBLE.equals(packageName);
    if (!special && !myPackage().equals(packageName)) return false;   // the package is not installed
    synchronized (mLock) { r.visibility.put(packageName, newVisibility); }
    save();
    changed(a.type);
    return true;
  }

  @Override
  public int getAccountVisibility(Account a, String packageName) {
    if (a == null) throw new IllegalArgumentException("account is null");
    if (packageName == null) throw new IllegalArgumentException("packageName is null");
    requireManaged(a.type, "get secrets for");
    Rec r = rec(a);
    if (r == null) return AccountManager.VISIBILITY_NOT_VISIBLE;
    return visibility(r, packageName);
  }

  @Override
  public Map getPackagesAndVisibilityForAccount(Account account) {
    if (account == null) throw new IllegalArgumentException("account is null");
    requireManaged(account.type, "get secrets for");
    Rec r = rec(account);
    HashMap<String, Integer> out = new HashMap<>();
    if (r != null) synchronized (mLock) { out.putAll(r.visibility); }
    return out;
  }

  @Override
  public Map getAccountsAndVisibilityForPackage(String packageName, String accountType) {
    HashMap<Account, Integer> out = new HashMap<>();
    if (accountType != null && !managed(accountType)) {
      throw new SecurityException("getAccountsAndVisibilityForPackage() called from unauthorized uid " + Process.myUid());
    }
    synchronized (mLock) {
      for (Rec r : accounts().values()) {
        if (accountType != null && !accountType.equals(r.account.type)) continue;
        out.put(new Account(r.account, r.accessId), visibility(r, packageName));
      }
    }
    return out;
  }

  @Override
  public boolean hasAccountAccess(Account account, String packageName, UserHandle userHandle) {
    throw new SecurityException("Can be called only by system UID");
  }

  @Override
  public IntentSender createRequestAccountAccessIntentSenderAsUser(Account account, String packageName, UserHandle userHandle) {
    throw new SecurityException("Can be called only by system UID");
  }

  @Override
  public void onAccountAccessed(String token) { }

  // ---------------------------------------------------------------- requests through the authenticator

  /** AccountManagerService.Session: a bound authenticator and the request's response */
  abstract class Session extends IAccountAuthenticatorResponse.Stub implements ServiceConnection {
    IAccountManagerResponse mResponse;
    final String mAccountType, mAccountName;
    final boolean mExpectActivityLaunch, mStripAuthTokenFromResult, mAuthDetailsRequired, mUpdateLastAuthenticatedTime;
    IAccountAuthenticator mAuthenticator;
    private boolean mBound;

    Session(IAccountManagerResponse response, String accountType, boolean expectActivityLaunch, boolean stripAuthTokenFromResult,
        String accountName, boolean authDetailsRequired, boolean updateLastAuthenticatedTime) {
      if (accountType == null) throw new IllegalArgumentException("accountType is null");
      mResponse = response;
      mAccountType = accountType;
      mExpectActivityLaunch = expectActivityLaunch;
      mStripAuthTokenFromResult = stripAuthTokenFromResult;
      mAccountName = accountName;
      mAuthDetailsRequired = authDetailsRequired;
      mUpdateLastAuthenticatedTime = updateLastAuthenticatedTime;
    }

    abstract void run() throws RemoteException;

    void bind() {
      Object[] a = authenticator(mAccountType);
      boolean bound = false;
      if (a != null) {
        Intent i = new Intent(AccountManager.ACTION_AUTHENTICATOR_INTENT).setComponent((ComponentName) a[1]);
        try { bound = context().bindService(i, this, Context.BIND_AUTO_CREATE); } catch (RuntimeException e) { Log.w(TAG, "bind", e); }
      }
      mBound = bound;
      if (!bound) onError(AccountManager.ERROR_CODE_REMOTE_EXCEPTION, "bind failure");
    }

    IAccountManagerResponse getResponseAndClose() {
      IAccountManagerResponse r = mResponse;
      mResponse = null;
      close();
      return r;
    }

    private void close() {
      if (mBound) {
        mBound = false;
        try { context().unbindService(this); } catch (RuntimeException e) { /* gone */ }
      }
      mAuthenticator = null;
    }

    @Override public void onServiceConnected(ComponentName name, IBinder service) {
      mAuthenticator = IAccountAuthenticator.Stub.asInterface(service);
      if (mAuthenticator == null) {
        onError(AccountManager.ERROR_CODE_REMOTE_EXCEPTION, "not an authenticator");
        return;
      }
      try {
        run();
      } catch (RemoteException e) {
        onError(AccountManager.ERROR_CODE_REMOTE_EXCEPTION, "remote exception");
      }
    }

    @Override public void onServiceDisconnected(ComponentName name) {
      mAuthenticator = null;
      IAccountManagerResponse r = getResponseAndClose();
      if (r != null) {
        try { r.onError(AccountManager.ERROR_CODE_REMOTE_EXCEPTION, "disconnected"); } catch (RemoteException e) { /* in process */ }
      }
    }

    @Override public void onResult(Bundle result) {
      if (result != null) {
        boolean confirmed = result.getBoolean(AccountManager.KEY_BOOLEAN_RESULT, false);
        boolean named = result.containsKey(AccountManager.KEY_ACCOUNT_NAME) && result.containsKey(AccountManager.KEY_ACCOUNT_TYPE);
        boolean needUpdate = mUpdateLastAuthenticatedTime && (confirmed || named);
        if (needUpdate || mAuthDetailsRequired) {
          Rec r = mAccountName == null ? null : rec(new Account(mAccountName, mAccountType));
          if (needUpdate && r != null) {
            synchronized (mLock) { r.lastAuthenticated = System.currentTimeMillis(); }
            save();
          }
          if (mAuthDetailsRequired) result.putLong(AccountManager.KEY_LAST_AUTHENTICATED_TIME, r != null ? r.lastAuthenticated : -1);
        }
      }
      IAccountManagerResponse response = mExpectActivityLaunch && result != null && result.containsKey(AccountManager.KEY_INTENT)
          ? mResponse : getResponseAndClose();
      if (response == null) return;
      try {
        if (result == null) {
          response.onError(AccountManager.ERROR_CODE_INVALID_RESPONSE, "null bundle returned");
        } else {
          if (mStripAuthTokenFromResult) result.remove(AccountManager.KEY_AUTHTOKEN);
          response.onResult(result);
        }
      } catch (RemoteException e) { /* in process */ }
    }

    @Override public void onRequestContinued() { }

    @Override public void onError(int errorCode, String errorMessage) {
      IAccountManagerResponse response = getResponseAndClose();
      if (response == null) return;
      try { response.onError(errorCode, errorMessage); } catch (RemoteException e) { /* in process */ }
    }
  }

  private static void callerExtras(Bundle options) {
    options.putInt(AccountManager.KEY_CALLER_UID, Process.myUid());
    options.putInt(AccountManager.KEY_CALLER_PID, Process.myPid());
  }

  private static void respond(IAccountManagerResponse response, Bundle result) {
    try { response.onResult(result); } catch (RemoteException e) { /* in process */ }
  }

  private static void fail(IAccountManagerResponse response, int code, String message) {
    try { response.onError(code, message); } catch (RemoteException e) { /* in process */ }
  }

  @Override
  public void getAuthToken(IAccountManagerResponse response, final Account account, final String authTokenType,
      final boolean notifyOnAuthFailure, boolean expectActivityLaunch, Bundle options) {
    if (response == null) throw new IllegalArgumentException("response cannot be null");
    if (account == null) { fail(response, AccountManager.ERROR_CODE_BAD_ARGUMENTS, "account is null"); return; }
    if (authTokenType == null) { fail(response, AccountManager.ERROR_CODE_BAD_ARGUMENTS, "authTokenType is null"); return; }
    Object[] a = authenticator(account.type);
    final boolean customTokens = a != null && ((AuthenticatorDescription) a[0]).customTokens;
    final boolean permissionGranted = customTokens || a != null;   // the caller is the authenticator
    final Bundle loginOptions = options == null ? new Bundle() : options;
    String callerPkg = loginOptions.getString(AccountManager.KEY_ANDROID_PACKAGE_NAME);
    if (callerPkg != null && !callerPkg.equals(myPackage())) {
      throw new SecurityException(String.format("Uid %s is attempting to illegally masquerade as package %s!", Process.myUid(), callerPkg));
    }
    callerExtras(loginOptions);
    if (notifyOnAuthFailure) loginOptions.putBoolean(AccountManager.KEY_NOTIFY_ON_FAILURE, true);
    final String cacheKey = account.type + "/" + account.name + "/" + authTokenType;
    if (!customTokens && permissionGranted) {
      Rec r = rec(account);
      String token;
      synchronized (mLock) { token = r == null ? null : r.tokens.get(authTokenType); }
      if (token != null) {
        Bundle result = new Bundle();
        result.putString(AccountManager.KEY_AUTHTOKEN, token);
        result.putString(AccountManager.KEY_ACCOUNT_NAME, account.name);
        result.putString(AccountManager.KEY_ACCOUNT_TYPE, account.type);
        respond(response, result);
        return;
      }
    }
    if (customTokens) {
      Object[] cached;
      synchronized (mLock) { cached = mCustomTokens.get(cacheKey); }
      if (cached != null && (Long) cached[1] > System.currentTimeMillis()) {
        Bundle result = new Bundle();
        result.putString(AccountManager.KEY_AUTHTOKEN, (String) cached[0]);
        result.putString(AccountManager.KEY_ACCOUNT_NAME, account.name);
        result.putString(AccountManager.KEY_ACCOUNT_TYPE, account.type);
        respond(response, result);
        return;
      }
    }
    new Session(response, account.type, expectActivityLaunch, false, account.name, false, false) {
      @Override void run() throws RemoteException {
        if (!permissionGranted) mAuthenticator.getAuthTokenLabel(this, authTokenType);
        else mAuthenticator.getAuthToken(this, account, authTokenType, loginOptions);
      }
      @Override public void onResult(Bundle result) {
        if (result != null) {
          String authToken = result.getString(AccountManager.KEY_AUTHTOKEN);
          if (authToken != null) {
            String name = result.getString(AccountManager.KEY_ACCOUNT_NAME);
            String type = result.getString(AccountManager.KEY_ACCOUNT_TYPE);
            if (TextUtils.isEmpty(type) || TextUtils.isEmpty(name)) {
              onError(AccountManager.ERROR_CODE_INVALID_RESPONSE, "the type and name should not be empty");
              return;
            }
            if (!customTokens) saveToken(new Account(name, type), authTokenType, authToken);
            long expiry = result.getLong(AbstractAccountAuthenticator.KEY_CUSTOM_TOKEN_EXPIRY, 0L);
            if (customTokens && expiry > System.currentTimeMillis()) {
              synchronized (mLock) { mCustomTokens.put(cacheKey, new Object[] {authToken, expiry}); }
            }
          }
        }
        super.onResult(result);
      }
    }.bind();
  }

  @Override
  public void getAuthTokenLabel(IAccountManagerResponse response, String accountType, String authTokenType) {
    throw new SecurityException("can only call from system");
  }

  @Override
  public void addAccount(IAccountManagerResponse response, String accountType, final String authTokenType,
      final String[] requiredFeatures, boolean expectActivityLaunch, Bundle optionsIn) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (accountType == null) throw new IllegalArgumentException("accountType is null");
    final Bundle options = optionsIn == null ? new Bundle() : optionsIn;
    callerExtras(options);
    new Session(response, accountType, expectActivityLaunch, true, null, false, true) {
      @Override void run() throws RemoteException { mAuthenticator.addAccount(this, mAccountType, authTokenType, requiredFeatures, options); }
    }.bind();
  }

  @Override
  public void addAccountAsUser(IAccountManagerResponse response, String accountType, String authTokenType, String[] requiredFeatures,
      boolean expectActivityLaunch, Bundle options, int userId) {
    if (userId != UserHandle.myUserId()) {
      throw new SecurityException("User " + UserHandle.myUserId() + " trying to add account for " + userId);
    }
    addAccount(response, accountType, authTokenType, requiredFeatures, expectActivityLaunch, options);
  }

  @Override
  public void confirmCredentialsAsUser(IAccountManagerResponse response, final Account account, Bundle optionsIn,
      boolean expectActivityLaunch, int userId) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (account == null) throw new IllegalArgumentException("account is null");
    final Bundle options = optionsIn == null ? new Bundle() : optionsIn;
    new Session(response, account.type, expectActivityLaunch, true, account.name, true, true) {
      @Override void run() throws RemoteException { mAuthenticator.confirmCredentials(this, account, options); }
    }.bind();
  }

  @Override
  public void updateCredentials(IAccountManagerResponse response, final Account account, final String authTokenType,
      boolean expectActivityLaunch, final Bundle loginOptions) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (account == null) throw new IllegalArgumentException("account is null");
    new Session(response, account.type, expectActivityLaunch, true, account.name, false, true) {
      @Override void run() throws RemoteException { mAuthenticator.updateCredentials(this, account, authTokenType, loginOptions); }
    }.bind();
  }

  @Override
  public void editProperties(IAccountManagerResponse response, final String accountType, boolean expectActivityLaunch) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (accountType == null) throw new IllegalArgumentException("accountType is null");
    if (!managed(accountType)) {
      throw new SecurityException(String.format("uid %s cannot edit authenticator properites for account type: %s", Process.myUid(), accountType));
    }
    new Session(response, accountType, expectActivityLaunch, true, null, false, false) {
      @Override void run() throws RemoteException { mAuthenticator.editProperties(this, mAccountType); }
    }.bind();
  }

  @Override
  public void hasFeatures(IAccountManagerResponse response, final Account account, final String[] features, int userId,
      String opPackageName) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (account == null) throw new IllegalArgumentException("account is null");
    if (features == null) throw new IllegalArgumentException("features is null");
    if (!managed(account.type)) {   // checkReadAccountsPermitted
      throw new SecurityException(String.format("caller uid %s cannot access %s accounts", Process.myUid(), account.type));
    }
    new Session(response, account.type, false, true, account.name, false, false) {
      @Override void run() throws RemoteException { mAuthenticator.hasFeatures(this, account, features); }
      @Override public void onResult(Bundle result) {
        IAccountManagerResponse r = getResponseAndClose();
        if (r == null) return;
        if (result == null) { fail(r, AccountManager.ERROR_CODE_INVALID_RESPONSE, "null bundle"); return; }
        Bundle b = new Bundle();
        b.putBoolean(AccountManager.KEY_BOOLEAN_RESULT, result.getBoolean(AccountManager.KEY_BOOLEAN_RESULT, false));
        respond(r, b);
      }
    }.bind();
  }

  /** GetAccountsByTypeAndFeatureSession: the type's accounts that have the features, asked one by one */
  private void accountsWithFeatures(final IAccountManagerResponse response, String type, final String[] features,
      final java.util.function.Consumer<Account[]> done) {
    final Account[] candidates = list(type, myPackage(), false);
    if (features == null || features.length == 0) { done.accept(candidates); return; }
    new Session(response, type, false, true, null, false, false) {
      final ArrayList<Account> mAccepted = new ArrayList<>();
      int mNext;
      @Override void run() throws RemoteException { next(); }
      void next() throws RemoteException {
        if (mNext >= candidates.length) {
          getResponseAndClose();
          done.accept(mAccepted.toArray(new Account[0]));
          return;
        }
        if (mAuthenticator == null) return;
        mAuthenticator.hasFeatures(this, candidates[mNext], features);
      }
      @Override public void onResult(Bundle result) {
        if (result == null) { onError(AccountManager.ERROR_CODE_INVALID_RESPONSE, "null bundle"); return; }
        if (result.getBoolean(AccountManager.KEY_BOOLEAN_RESULT, false)) mAccepted.add(candidates[mNext]);
        mNext++;
        try { next(); } catch (RemoteException e) { onError(AccountManager.ERROR_CODE_REMOTE_EXCEPTION, "remote exception"); }
      }
    }.bind();
  }

  @Override
  public void getAccountsByFeatures(final IAccountManagerResponse response, String accountType, String[] features, String opPackageName) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (accountType == null) throw new IllegalArgumentException("accountType is null");
    accountsWithFeatures(response, accountType, features, accounts -> {
      Bundle b = new Bundle();
      b.putParcelableArray(AccountManager.KEY_ACCOUNTS, accounts);
      respond(response, b);
    });
  }

  @Override
  public void getAccountByTypeAndFeatures(final IAccountManagerResponse response, String accountType, String[] features, String opPackageName) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (accountType == null) throw new IllegalArgumentException("accountType is null");
    accountsWithFeatures(response, accountType, features, accounts -> {
      Bundle b = new Bundle();
      if (accounts.length == 1) {
        b.putString(AccountManager.KEY_ACCOUNT_NAME, accounts[0].name);
        b.putString(AccountManager.KEY_ACCOUNT_TYPE, accounts[0].type);
        b.putString(AccountManager.KEY_ACCOUNT_ACCESS_ID, accounts[0].getAccessId());
      } else if (accounts.length > 1) {
        // ChooseAccountActivity, which the service starts itself: a dialog over the app's front activity
        String[] labels = new String[accounts.length];
        for (int i = 0; i < labels.length; i++) labels[i] = accounts[i].name;
        pick(ActivityThread.front(), CHOOSE_ACCOUNT, null, labels, which -> {
          if (which < 0) { fail(response, AccountManager.ERROR_CODE_CANCELED, "canceled"); return; }
          Bundle chosen = new Bundle();
          chosen.putString(AccountManager.KEY_ACCOUNT_NAME, accounts[which].name);
          chosen.putString(AccountManager.KEY_ACCOUNT_TYPE, accounts[which].type);
          respond(response, chosen);
        });
        return;
      }
      respond(response, b);
    });
  }

  @Override
  public void startAddAccountSession(IAccountManagerResponse response, String accountType, final String authTokenType,
      final String[] requiredFeatures, boolean expectActivityLaunch, Bundle optionsIn) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (accountType == null) throw new IllegalArgumentException("accountType is null");
    final Bundle options = optionsIn == null ? new Bundle() : optionsIn;
    callerExtras(options);
    new StartSession(response, accountType, expectActivityLaunch, null) {
      @Override void run() throws RemoteException { mAuthenticator.startAddAccountSession(this, mAccountType, authTokenType, requiredFeatures, options); }
    }.bind();
  }

  @Override
  public void startUpdateCredentialsSession(IAccountManagerResponse response, final Account account, final String authTokenType,
      boolean expectActivityLaunch, final Bundle loginOptions) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (account == null) throw new IllegalArgumentException("account is null");
    if (loginOptions != null) callerExtras(loginOptions);
    new StartSession(response, account.type, expectActivityLaunch, account.name) {
      @Override void run() throws RemoteException { mAuthenticator.startUpdateCredentialsSession(this, account, authTokenType, loginOptions); }
    }.bind();
  }

  /** StartAccountSession: the session bundle is kept here and the caller gets a handle to it (AOSP encrypts it) */
  abstract class StartSession extends Session {
    StartSession(IAccountManagerResponse response, String accountType, boolean expectActivityLaunch, String accountName) {
      super(response, accountType, expectActivityLaunch, true, accountName, false, true);
    }

    @Override public void onResult(Bundle result) {
      Intent intent = result == null ? null : result.getParcelable(AccountManager.KEY_INTENT);
      IAccountManagerResponse response = mExpectActivityLaunch && intent != null ? mResponse : getResponseAndClose();
      if (response == null) return;
      if (result == null) { fail(response, AccountManager.ERROR_CODE_INVALID_RESPONSE, "null bundle returned"); return; }
      if (result.getInt(AccountManager.KEY_ERROR_CODE, 0) > 0 && intent == null) {
        fail(response, result.getInt(AccountManager.KEY_ERROR_CODE), result.getString(AccountManager.KEY_ERROR_MESSAGE));
        return;
      }
      result.remove(AccountManager.KEY_PASSWORD);   // GET_PASSWORD is the system's
      result.remove(AccountManager.KEY_AUTHTOKEN);
      Bundle sessionBundle = result.getBundle(AccountManager.KEY_ACCOUNT_SESSION_BUNDLE);
      if (sessionBundle != null) {
        sessionBundle.putString(AccountManager.KEY_ACCOUNT_TYPE, mAccountType);
        String handle = java.util.UUID.randomUUID().toString();
        synchronized (mLock) { mSessionBundles.put(handle, sessionBundle); }
        Bundle sealed = new Bundle();
        sealed.putString("a2w.accountSession", handle);
        result.putBundle(AccountManager.KEY_ACCOUNT_SESSION_BUNDLE, sealed);
      }
      respond(response, result);
    }
  }

  @Override
  public void finishSessionAsUser(IAccountManagerResponse response, Bundle sessionBundle, boolean expectActivityLaunch, Bundle appInfo, int userId) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (sessionBundle == null || sessionBundle.size() == 0) {
      fail(response, AccountManager.ERROR_CODE_BAD_ARGUMENTS, "sessionBundle is empty");
      return;
    }
    final Bundle decrypted;
    synchronized (mLock) {
      String handle = sessionBundle.getString("a2w.accountSession");
      decrypted = handle == null ? null : mSessionBundles.remove(handle);
    }
    if (decrypted == null) { fail(response, AccountManager.ERROR_CODE_BAD_REQUEST, "failed to decrypt session bundle"); return; }
    final String accountType = decrypted.getString(AccountManager.KEY_ACCOUNT_TYPE);
    if (TextUtils.isEmpty(accountType)) { fail(response, AccountManager.ERROR_CODE_BAD_ARGUMENTS, "accountType is empty"); return; }
    if (appInfo != null) decrypted.putAll(appInfo);
    callerExtras(decrypted);
    new Session(response, accountType, expectActivityLaunch, true, null, false, true) {
      @Override void run() throws RemoteException { mAuthenticator.finishSession(this, mAccountType, decrypted); }
    }.bind();
  }

  @Override
  public void isCredentialsUpdateSuggested(IAccountManagerResponse response, final Account account, final String statusToken) {
    if (response == null) throw new IllegalArgumentException("response is null");
    if (account == null) throw new IllegalArgumentException("account is null");
    if (TextUtils.isEmpty(statusToken)) throw new IllegalArgumentException("status token is empty");
    new Session(response, account.type, false, false, account.name, false, false) {
      @Override void run() throws RemoteException { mAuthenticator.isCredentialsUpdateSuggested(this, account, statusToken); }
      @Override public void onResult(Bundle result) {
        IAccountManagerResponse r = getResponseAndClose();
        if (r == null) return;
        if (result == null) { fail(r, AccountManager.ERROR_CODE_INVALID_RESPONSE, "null bundle"); return; }
        if (!result.containsKey(AccountManager.KEY_BOOLEAN_RESULT)) { fail(r, AccountManager.ERROR_CODE_INVALID_RESPONSE, "no result in response"); return; }
        Bundle b = new Bundle();
        b.putBoolean(AccountManager.KEY_BOOLEAN_RESULT, result.getBoolean(AccountManager.KEY_BOOLEAN_RESULT, false));
        respond(r, b);
      }
    }.bind();
  }

  // ---------------------------------------------------------------- the platform's account choosers

  private static final String CHOOSE_ACCOUNT = "Choose an account", ADD_ACCOUNT = "Add account", CHOOSE_TYPE = "Add an account";

  /** a list dialog over an activity: the chosen index, or -1 when canceled (or when there is no activity to show it on) */
  private static void pick(android.app.Activity on, String title, String message, String[] items, java.util.function.IntConsumer done) {
    if (on == null || on.isFinishing()) { done.accept(-1); return; }
    final boolean[] answered = {false};
    new android.app.AlertDialog.Builder(on)
        .setTitle(message != null ? message : title)
        .setItems(items, (d, which) -> { if (!answered[0]) { answered[0] = true; done.accept(which); } })
        .setNegativeButton(android.R.string.cancel, (d, w) -> { if (!answered[0]) { answered[0] = true; done.accept(-1); } })
        .setOnCancelListener(d -> { if (!answered[0]) { answered[0] = true; done.accept(-1); } })
        .show();
  }

  /** the intent's component is one of the platform's account choosers (the runtime shows them as dialogs) */
  public static boolean isChooser(Intent intent) {
    ComponentName c = intent.getComponent();
    return c != null && "android".equals(c.getPackageName())
        && ("android.accounts.ChooseTypeAndAccountActivity".equals(c.getClassName()) || "android.accounts.ChooseAccountActivity".equals(c.getClassName()));
  }

  /**
   * ChooseTypeAndAccountActivity (AccountManager.newChooseAccountIntent) started for a result: the allowed accounts, the
   * only one directly unless asked to prompt, an authenticator's add-account flow when there is none, else a list with an
   * "Add account" row. The caller gets RESULT_OK with the account's name and type, or RESULT_CANCELED.
   */
  public static void chooseTypeAndAccount(final android.app.Activity from, Intent intent, final int requestCode) {
    final Accounts svc = (Accounts) service();
    java.util.ArrayList<Account> allowable = intent.getParcelableArrayListExtra("allowableAccounts");
    String[] allowedTypes = intent.getStringArrayExtra("allowableAccountTypes");
    final Bundle addOptions = intent.getBundleExtra("addAccountOptions");
    final String[] features = intent.getStringArrayExtra("addAccountRequiredFeatures");
    final String authTokenType = intent.getStringExtra("authTokenType");
    boolean alwaysPrompt = intent.getBooleanExtra("alwaysPromptForAccount", false);
    String description = intent.getStringExtra("descriptionTextOverride");
    final ArrayList<AuthenticatorDescription> types = new ArrayList<>();
    for (AuthenticatorDescription d : svc.getAuthenticatorTypes(0)) {
      if (allowedTypes == null || Arrays.asList(allowedTypes).contains(d.type)) types.add(d);
    }
    final ArrayList<Account> accounts = new ArrayList<>();
    for (Account a : svc.list(null, myPackage(), false)) {
      boolean typeOk = false;
      for (AuthenticatorDescription d : types) if (d.type.equals(a.type)) typeOk = true;
      if (typeOk && (allowable == null || allowable.contains(a))) accounts.add(a);
    }
    final java.util.function.BiConsumer<Integer, Account> finish = (code, account) -> {
      if (requestCode < 0) return;
      Intent data = null;
      if (account != null) {
        Bundle b = new Bundle();
        b.putString(AccountManager.KEY_ACCOUNT_NAME, account.name);
        b.putString(AccountManager.KEY_ACCOUNT_TYPE, account.type);
        data = new Intent().putExtras(b);
      }
      final Intent result = data;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> android.app.ActivityHooks.result(from, requestCode, code, result));
    };
    final java.util.function.Consumer<String> add = type -> AccountManager.get(from).addAccount(type, authTokenType, features, addOptions,
        from, future -> {
          try {
            Bundle r = future.getResult();
            String name = r.getString(AccountManager.KEY_ACCOUNT_NAME), t = r.getString(AccountManager.KEY_ACCOUNT_TYPE);
            finish.accept(name != null && t != null ? android.app.Activity.RESULT_OK : android.app.Activity.RESULT_CANCELED,
                name != null && t != null ? new Account(name, t) : null);
          } catch (Exception e) {
            finish.accept(android.app.Activity.RESULT_CANCELED, null);
          }
        }, null);
    final Runnable chooseType = () -> {
      if (types.isEmpty()) { finish.accept(android.app.Activity.RESULT_CANCELED, null); return; }
      if (types.size() == 1) { add.accept(types.get(0).type); return; }
      String[] labels = new String[types.size()];
      for (int i = 0; i < labels.length; i++) labels[i] = label(from, types.get(i));
      pick(from, CHOOSE_TYPE, null, labels, which -> {
        if (which < 0) finish.accept(android.app.Activity.RESULT_CANCELED, null);
        else add.accept(types.get(which).type);
      });
    };
    if (accounts.isEmpty()) { chooseType.run(); return; }
    if (!alwaysPrompt && accounts.size() == 1) { finish.accept(android.app.Activity.RESULT_OK, accounts.get(0)); return; }
    String[] labels = new String[accounts.size() + (types.isEmpty() ? 0 : 1)];
    for (int i = 0; i < accounts.size(); i++) labels[i] = accounts.get(i).name;
    if (!types.isEmpty()) labels[accounts.size()] = ADD_ACCOUNT;
    pick(from, CHOOSE_ACCOUNT, description, labels, which -> {
      if (which < 0) finish.accept(android.app.Activity.RESULT_CANCELED, null);
      else if (which < accounts.size()) finish.accept(android.app.Activity.RESULT_OK, accounts.get(which));
      else chooseType.run();
    });
  }

  private static String label(Context c, AuthenticatorDescription d) {
    try {
      if (d.labelId != 0) return c.getString(d.labelId);
    } catch (RuntimeException e) { /* no such string */ }
    return d.type;
  }

  /** @hide for tests of the runtime: forget the authenticators (the manifest does not change while the app runs) */
  static void reset() {
    synchronized (Accounts.class) { sInstance = null; }
  }

  @Override public String toString() { return "Accounts" + Arrays.toString(getAuthenticatorTypes(0)); }
}

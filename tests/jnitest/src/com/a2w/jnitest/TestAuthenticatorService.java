package com.a2w.jnitest;

import android.accounts.AbstractAccountAuthenticator;
import android.accounts.Account;
import android.accounts.AccountAuthenticatorResponse;
import android.accounts.AccountManager;
import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;

/** An account authenticator for AccountChecks: adds accounts directly, issues tokens, answers features. */
public class TestAuthenticatorService extends Service {
  static final String TYPE = "com.a2w.jnitest.account";
  private Authenticator mAuthenticator;

  @Override public void onCreate() { mAuthenticator = new Authenticator(this); }
  @Override public IBinder onBind(Intent intent) { return mAuthenticator.getIBinder(); }

  static final class Authenticator extends AbstractAccountAuthenticator {
    private final Service mService;
    Authenticator(Service s) { super(s); mService = s; }

    @Override public Bundle editProperties(AccountAuthenticatorResponse r, String accountType) { throw new UnsupportedOperationException(); }

    @Override public Bundle addAccount(AccountAuthenticatorResponse r, String accountType, String authTokenType, String[] requiredFeatures, Bundle options) {
      String name = options != null && options.getString("name") != null ? options.getString("name") : "added";
      AccountManager.get(mService).addAccountExplicitly(new Account(name, accountType), "secret", null);
      Bundle b = new Bundle();
      b.putString(AccountManager.KEY_ACCOUNT_NAME, name);
      b.putString(AccountManager.KEY_ACCOUNT_TYPE, accountType);
      return b;
    }

    @Override public Bundle confirmCredentials(AccountAuthenticatorResponse r, Account account, Bundle options) {
      Bundle b = new Bundle();
      b.putBoolean(AccountManager.KEY_BOOLEAN_RESULT, true);
      return b;
    }

    @Override public Bundle getAuthToken(AccountAuthenticatorResponse r, Account account, String authTokenType, Bundle options) {
      Bundle b = new Bundle();
      b.putString(AccountManager.KEY_ACCOUNT_NAME, account.name);
      b.putString(AccountManager.KEY_ACCOUNT_TYPE, account.type);
      b.putString(AccountManager.KEY_AUTHTOKEN, "token-" + account.name + "-" + authTokenType + "-" + options.getInt(AccountManager.KEY_CALLER_UID));
      return b;
    }

    @Override public String getAuthTokenLabel(String authTokenType) { return "label " + authTokenType; }

    @Override public Bundle updateCredentials(AccountAuthenticatorResponse r, Account account, String authTokenType, Bundle options) {
      Bundle b = new Bundle();
      b.putString(AccountManager.KEY_ACCOUNT_NAME, account.name);
      b.putString(AccountManager.KEY_ACCOUNT_TYPE, account.type);
      return b;
    }

    @Override public Bundle hasFeatures(AccountAuthenticatorResponse r, Account account, String[] features) {
      Bundle b = new Bundle();
      b.putBoolean(AccountManager.KEY_BOOLEAN_RESULT, account.name.startsWith("a"));
      return b;
    }
  }
}

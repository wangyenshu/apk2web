package com.a2w.jnitest;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.accounts.AuthenticatorDescription;
import android.accounts.AuthenticatorException;
import android.accounts.OnAccountsUpdateListener;
import android.os.Bundle;

/** AccountManager with the app's own authenticator (TestAuthenticatorService). */
final class AccountChecks {
  private AccountChecks() {}

  static void run(final MainActivity t) {
    final AccountManager am = AccountManager.get(t);
    final String TYPE = TestAuthenticatorService.TYPE;
    final int[] updates = {0};
    final OnAccountsUpdateListener listener = accounts -> updates[0]++;
    for (Account a : am.getAccountsByType(TYPE)) am.removeAccountExplicitly(a);   // left from an earlier run
    am.addOnAccountsUpdatedListener(listener, null, false);
    new Thread(() -> {
      final StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        boolean types = false;
        for (AuthenticatorDescription d : am.getAuthenticatorTypes()) {
          if (d.type.equals(TYPE) && d.packageName.equals(t.getPackageName()) && d.labelId != 0) types = true;
        }
        // the authenticator's own calls
        Account alice = new Account("alice", TYPE);
        Bundle extras = new Bundle();
        extras.putString("k", "v");
        boolean added = am.addAccountExplicitly(alice, "pw", extras) && !am.addAccountExplicitly(alice, "pw", null);
        boolean secrets = "pw".equals(am.getPassword(alice)) && "v".equals(am.getUserData(alice, "k"));
        am.setAuthToken(alice, "t1", "tok");
        boolean peek = "tok".equals(am.peekAuthToken(alice, "t1"));
        am.setPassword(alice, "pw2");
        peek &= am.peekAuthToken(alice, "t1") == null && "pw2".equals(am.getPassword(alice));
        boolean denied = false;
        try { am.addAccountExplicitly(new Account("x", "other.type"), null, null); } catch (SecurityException e) { denied = true; }
        b.append(types && added && secrets && peek && denied ? "direct " : "direct? " + types + added + secrets + peek + denied + ' ');

        // requests through the authenticator
        String token = am.getAuthToken(alice, "full", null, false, null, null).getResult().getString(AccountManager.KEY_AUTHTOKEN);
        boolean tokens = token != null && token.startsWith("token-alice-full-") && token.equals(am.peekAuthToken(alice, "full"));
        boolean features = am.hasFeatures(alice, new String[] {"f1"}, null, null).getResult();
        Bundle opts = new Bundle();
        opts.putString("name", "added");
        Bundle addResult = am.addAccount(TYPE, null, null, opts, null, null, null).getResult();
        Account[] withFeatures = am.getAccountsByTypeAndFeatures(TYPE, new String[] {"f1"}, null, null).getResult();
        boolean auth = tokens && features && "added".equals(addResult.getString(AccountManager.KEY_ACCOUNT_NAME)) && withFeatures.length == 2;
        b.append(auth ? "auth " : "auth? " + token + features + addResult + withFeatures.length + ' ');

        // sessions, confirm, rename, remove, unsupported requests
        Bundle sOpts = new Bundle();
        sOpts.putString("name", "session");
        Bundle started = am.startAddAccountSession(TYPE, null, null, sOpts, null, null, null).getResult();
        Bundle finished = am.finishSession(started.getBundle(AccountManager.KEY_ACCOUNT_SESSION_BUNDLE), null, null, null).getResult();
        Bundle confirmed = am.confirmCredentials(alice, null, null, null, null).getResult();
        Account renamed = am.renameAccount(alice, "alice2", null, null).getResult();
        String previous = am.getPreviousName(renamed);
        boolean removed = am.removeAccount(renamed, null, null, null).getResult().getBoolean(AccountManager.KEY_BOOLEAN_RESULT);
        boolean unsupported = false;
        try { am.editProperties(TYPE, null, null, null).getResult(); } catch (AuthenticatorException e) { unsupported = e.getCause() instanceof UnsupportedOperationException; }
        StringBuilder left = new StringBuilder();
        for (Account a : am.getAccountsByType(TYPE)) left.append(a.name).append(',');
        boolean more = "session".equals(finished.getString(AccountManager.KEY_ACCOUNT_NAME))
            && confirmed.getBoolean(AccountManager.KEY_BOOLEAN_RESULT) && confirmed.containsKey(AccountManager.KEY_LAST_AUTHENTICATED_TIME)
            && "alice2".equals(renamed.name) && "alice".equals(previous) && removed && unsupported && left.toString().equals("added,session,");
        b.append(more ? "sessions" : "sessions? " + finished + confirmed + renamed + previous + removed + unsupported + left);
        ok = types && added && secrets && peek && denied && auth && more;
      } catch (Throwable e) {
        ok = false;
        b.append(e);
        android.util.Log.e("JNITEST", "accounts", e);
      }
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
        am.removeOnAccountsUpdatedListener(listener);
        for (Account a : am.getAccountsByType(TYPE)) am.removeAccountExplicitly(a);
        t.check("AccountManager: the app's authenticator (types, explicit accounts and secrets, auth tokens, features, add, "
            + "sessions, confirm, rename, remove), update listeners", result && updates[0] > 0, b + " updates " + updates[0]);
      }, 300);
    }).start();
  }
}

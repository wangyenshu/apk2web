package com.a2w.jnitest;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.content.ContentResolver;
import android.content.PeriodicSync;
import android.content.SyncAdapterType;
import android.os.Bundle;
import android.os.Handler;
import java.util.List;

/** The sync framework with the app's sync adapter (TestSyncService) and authenticator. */
final class SyncChecks {
  private SyncChecks() {}

  static void run(final MainActivity t) {
    final String AUTH = "com.a2w.jnitest.documents";
    final StringBuilder b = new StringBuilder();
    try {
      final AccountManager am = AccountManager.get(t);
      final Account acc = new Account("sync", TestAuthenticatorService.TYPE);
      am.addAccountExplicitly(acc, null, null);
      boolean typeOk = false;
      for (SyncAdapterType st : ContentResolver.getSyncAdapterTypes()) {
        if (st.authority.equals(AUTH) && st.accountType.equals(TestAuthenticatorService.TYPE) && !st.isUserVisible() && st.supportsUploading()) typeOk = true;
      }
      ContentResolver.setIsSyncable(acc, AUTH, -1);
      final int before = ContentResolver.getIsSyncable(acc, AUTH);
      final int[] status = {0};
      final Object handle = ContentResolver.addStatusChangeListener(ContentResolver.SYNC_OBSERVER_TYPE_ACTIVE
          | ContentResolver.SYNC_OBSERVER_TYPE_PENDING | ContentResolver.SYNC_OBSERVER_TYPE_SETTINGS, which -> status[0]++);
      final Bundle manual = new Bundle();
      manual.putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true);
      synchronized (TestSyncService.sSyncs) { TestSyncService.sSyncs.clear(); }
      ContentResolver.requestSync(acc, AUTH, manual);   // syncable unknown: an initialization sync first
      final boolean pending = ContentResolver.isSyncPending(acc, AUTH);
      boolean badExtras = false, badPeriodic = false;
      try {
        Bundle bad = new Bundle();
        bad.putParcelable("uri", android.net.Uri.parse("content://x"));
        ContentResolver.requestSync(acc, AUTH, bad);
      } catch (IllegalArgumentException e) { badExtras = true; }
      try { ContentResolver.addPeriodicSync(acc, AUTH, manual, 3600); } catch (IllegalArgumentException e) { badPeriodic = true; }
      ContentResolver.addPeriodicSync(acc, AUTH, Bundle.EMPTY, 10);
      List<PeriodicSync> periodic = ContentResolver.getPeriodicSyncs(acc, AUTH);
      boolean per = periodic.size() == 1 && periodic.get(0).period == 900;
      ContentResolver.removePeriodicSync(acc, AUTH, Bundle.EMPTY);
      per &= ContentResolver.getPeriodicSyncs(acc, AUTH).isEmpty();
      b.append(typeOk && before == -1 && pending && badExtras && badPeriodic && per ? "settings " : "settings? " + typeOk + before + pending
          + badExtras + badPeriodic + per + ' ');
      final boolean first = typeOk && before == -1 && pending && badExtras && badPeriodic && per;
      new Handler().postDelayed(() -> {
        final int initialized = ContentResolver.getIsSyncable(acc, AUTH);
        final int afterInit;
        synchronized (TestSyncService.sSyncs) { afterInit = TestSyncService.sSyncs.size(); }
        ContentResolver.requestSync(acc, AUTH, manual);   // now it runs
        new Handler().postDelayed(() -> {
          ContentResolver.setSyncAutomatically(acc, AUTH, true);   // automatic sync on: a sync of its own
          new Handler().postDelayed(() -> {
            String syncs;
            synchronized (TestSyncService.sSyncs) { syncs = TestSyncService.sSyncs.toString(); }
            boolean ran = initialized == 1 && afterInit == 0 && syncs.equals("[sync/" + AUTH + "/true/true/false, sync/" + AUTH + "/false/true/false]")
                && !ContentResolver.isSyncActive(acc, AUTH) && ContentResolver.getSyncAutomatically(acc, AUTH) && status[0] > 0
                && ContentResolver.getMasterSyncAutomatically();
            b.append(ran ? "syncs" : "syncs? " + initialized + ' ' + afterInit + ' ' + syncs + ' ' + status[0]);
            ContentResolver.setSyncAutomatically(acc, AUTH, false);
            ContentResolver.removeStatusChangeListener(handle);
            am.removeAccountExplicitly(acc);
            t.check("sync framework: the app's sync adapter, initialization sync, manual and automatic syncs, periodic syncs, "
                + "extras checks, status observers", first && ran, b.toString());
          }, 800);
        }, 800);
      }, 800);
    } catch (Throwable e) { t.check("sync framework", false, String.valueOf(e)); android.util.Log.e("JNITEST", "sync", e); }
  }
}

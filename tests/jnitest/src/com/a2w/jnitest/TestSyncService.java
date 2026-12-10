package com.a2w.jnitest;

import android.accounts.Account;
import android.app.Service;
import android.content.AbstractThreadedSyncAdapter;
import android.content.ContentProviderClient;
import android.content.Intent;
import android.content.SyncResult;
import android.os.Bundle;
import android.os.IBinder;
import java.util.ArrayList;
import java.util.List;

/** A sync adapter for SyncChecks: records its syncs. */
public class TestSyncService extends Service {
  static final List<String> sSyncs = new ArrayList<>();
  private static Adapter sAdapter;

  @Override public void onCreate() {
    synchronized (TestSyncService.class) { if (sAdapter == null) sAdapter = new Adapter(this); }
  }

  @Override public IBinder onBind(Intent intent) { return sAdapter.getSyncAdapterBinder(); }

  static final class Adapter extends AbstractThreadedSyncAdapter {
    Adapter(Service s) { super(s, true); }

    @Override public void onPerformSync(Account account, Bundle extras, String authority, ContentProviderClient provider, SyncResult syncResult) {
      synchronized (sSyncs) {
        sSyncs.add(account.name + "/" + authority + "/" + extras.getBoolean("force", false) + "/" + (provider != null) + "/"
            + extras.getBoolean("upload", false));
      }
      syncResult.stats.numUpdates++;
    }
  }
}

package com.a2w.jnitest;

import android.app.backup.BackupAgentHelper;
import android.app.backup.BackupDataInput;
import android.app.backup.BackupDataInputStream;
import android.app.backup.BackupDataOutput;
import android.app.backup.BackupHelper;
import android.app.backup.FileBackupHelper;
import android.app.backup.FullBackupDataOutput;
import android.app.backup.SharedPreferencesBackupHelper;
import android.os.ParcelFileDescriptor;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/** The test's backup agent (android:backupAgent): preferences, a file and a counter of its own, each a helper. */
public class TestBackupAgent extends BackupAgentHelper {
  static final String PREFS = "backup_prefs", FILE = "backup_file.txt";
  /** what the agent saw (the test reads them) */
  static volatile int created, backups, restores, restoreFinished, fullBackups, restoredFiles, counter = 1, restoredCounter = -1, wroteCounter;
  static final StringBuilder keys = new StringBuilder();

  @Override public void onCreate() {
    created++;
    addHelper("prefs", new SharedPreferencesBackupHelper(this, PREFS));
    addHelper("file", new FileBackupHelper(this, FILE));
    addHelper("custom", new CounterHelper());
  }
  @Override public void onBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState) throws IOException {
    backups++;
    super.onBackup(oldState, data, newState);
  }
  @Override public void onRestore(BackupDataInput data, int appVersionCode, ParcelFileDescriptor newState) throws IOException {
    restores++;
    super.onRestore(data, appVersionCode, newState);
  }
  @Override public void onFullBackup(FullBackupDataOutput data) throws IOException {
    fullBackups++;
    super.onFullBackup(data);
  }
  @Override public void onRestoreFile(ParcelFileDescriptor data, long size, File destination, int type, long mode, long mtime) throws IOException {
    restoredFiles++;
    synchronized (keys) { keys.append(destination.getName()).append(' '); }
    super.onRestoreFile(data, size, destination, type, mode, mtime);
  }
  @Override public void onRestoreFinished() { restoreFinished++; }

  /** a helper that sends its counter only when it changed since the last backup (the state files carry it) */
  static final class CounterHelper implements BackupHelper {
    int restored = -1;
    @Override public void performBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState) {
      int old = -1;
      try {
        DataInputStream in = new DataInputStream(new FileInputStream(oldState.getFileDescriptor()));
        old = in.readInt();
      } catch (IOException e) {
        // no state: the first backup
      }
      try {
        int now = counter;
        if (now != old) {
          byte[] b = {(byte) (now >> 24), (byte) (now >> 16), (byte) (now >> 8), (byte) now};
          data.writeEntityHeader("count", 4);
          data.writeEntityData(b, 4);
          wroteCounter++;
        }
        new DataOutputStream(new FileOutputStream(newState.getFileDescriptor())).writeInt(now);
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    }
    @Override public void restoreEntity(BackupDataInputStream data) {
      synchronized (keys) { keys.append(data.getKey()).append(' '); }
      try {
        byte[] b = new byte[data.size()];
        int n = 0;
        while (n < b.length) {
          int r = data.read(b, n, b.length - n);
          if (r <= 0) break;
          n += r;
        }
        restored = (b[0] & 0xff) << 24 | (b[1] & 0xff) << 16 | (b[2] & 0xff) << 8 | (b[3] & 0xff);
        restoredCounter = restored;
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    }
    @Override public void writeNewStateDescription(ParcelFileDescriptor newState) {
      try {
        new DataOutputStream(new FileOutputStream(newState.getFileDescriptor())).writeInt(restored);
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    }
  }
}

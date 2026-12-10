// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

import android.content.Context;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.security.GeneralSecurityException;
import a2w.jdk.security.SignatureException;

/**
 * Over-the-air packages: verifyPackage checks the signed zip's footer and end-of-central-directory record as AOSP
 * does; the page knows no trusted OTA keys, so a well-formed package still isn't trusted. Rebooting into recovery
 * needs the REBOOT permission, which apps can't hold.
 */
public class RecoverySystem {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RecoverySystem(a2w.Hidden hidden) { }
  public RecoverySystem() { this((a2w.Hidden) null); }

  public static void verifyPackage(File packageFile, ProgressListener listener, File deviceCertsZipFile) throws GeneralSecurityException, IOException {
    try (RandomAccessFile raf = new RandomAccessFile(packageFile, "r")) {
      long fileLen = raf.length();
      if (listener != null) listener.onProgress(0);
      if (fileLen < 6) throw new SignatureException("no signature in file (no footer)");
      raf.seek(fileLen - 6);
      byte[] footer = new byte[6];
      raf.readFully(footer);
      if (footer[2] != (byte) 0xff || footer[3] != (byte) 0xff) throw new SignatureException("no signature in file (no footer)");
      int commentSize = (footer[4] & 0xff) | ((footer[5] & 0xff) << 8);
      int signatureStart = (footer[0] & 0xff) | ((footer[1] & 0xff) << 8);
      if (commentSize + 22 > fileLen) throw new SignatureException("no signature in file (bad footer)");
      byte[] eocd = new byte[commentSize + 22];
      raf.seek(fileLen - (commentSize + 22));
      raf.readFully(eocd);
      if (eocd[0] != (byte) 0x50 || eocd[1] != (byte) 0x4b || eocd[2] != (byte) 0x05 || eocd[3] != (byte) 0x06) {
        throw new SignatureException("no signature in file (bad footer)");
      }
      for (int i = 4; i < eocd.length - 3; ++i) {
        if (eocd[i] == (byte) 0x50 && eocd[i + 1] == (byte) 0x4b && eocd[i + 2] == (byte) 0x05 && eocd[i + 3] == (byte) 0x06) {
          throw new SignatureException("EOCD marker found after start of EOCD");
        }
      }
      if (signatureStart > commentSize + 22 || signatureStart < 6) throw new SignatureException("no signature in file (bad footer)");
      if (listener != null) listener.onProgress(100);
      throw new SignatureException("signature doesn't match any trusted key");
    }
  }

  public static void installPackage(Context context, File packageFile) throws IOException {
    throw new SecurityException("Neither user " + Process.myUid() + " nor current process has android.permission.REBOOT.");
  }
  public static void rebootWipeUserData(Context context) throws IOException {
    throw new SecurityException("Neither user " + Process.myUid() + " nor current process has android.permission.REBOOT.");
  }
  public static void rebootWipeCache(Context context) throws IOException {
    throw new SecurityException("Neither user " + Process.myUid() + " nor current process has android.permission.REBOOT.");
  }

  public interface ProgressListener {
    void onProgress(int progress);
  }
}

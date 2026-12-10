package android.security;

import android.content.Context;
import a2w.jdk.security.cert.CertificateEncodingException;
import a2w.jdk.security.cert.X509Certificate;

/**
 * The file integrity service ("file_integrity"): fs-verity. The page's file system has none, as a device whose kernel
 * lacks it: APK verity is unsupported, and no certificate is trusted as an app source.
 */
public final class FileIntegrityManager {
  private final Context mContext;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public FileIntegrityManager(a2w.Hidden hidden) { this((Context) null); }

  /** @hide */
  public FileIntegrityManager(Context context) { mContext = context; }

  public boolean isApkVeritySupported() { return false; }

  /** whether the certificate is trusted as an app source (with fs-verity): never here */
  @Deprecated
  public boolean isAppSourceCertificateTrusted(X509Certificate certificate) throws CertificateEncodingException {
    certificate.getEncoded();
    return false;
  }
}

// From the Android SDK's declaration (tools/genapi.sh), moved here: the AIDL interface of API 1-3's
// PackageManager.installPackage observers, a local binder.
package android.content.pm;

public interface IPackageInstallObserver extends android.os.IInterface {
  void packageInstalled(java.lang.String packageName, int returnCode) throws android.os.RemoteException;

  public static abstract class Stub extends android.os.Binder implements android.content.pm.IPackageInstallObserver {
    private static final String DESCRIPTOR = "android.content.pm.IPackageInstallObserver";
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Stub(a2w.Hidden hidden) { super(); }
    public Stub() { this((a2w.Hidden) null); attachInterface(this, DESCRIPTOR); }
    public static android.content.pm.IPackageInstallObserver asInterface(android.os.IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
      return iin instanceof IPackageInstallObserver ? (IPackageInstallObserver) iin : null;
    }
    @Override public android.os.IBinder asBinder() { return this; }
  }
}

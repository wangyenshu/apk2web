package android.security.apc;

/**
 * The protected confirmation service's callback (keystore2's AIDL interface).
 *
 * @hide
 */
public interface IConfirmationCallback {
  void onCompleted(int result, byte[] dataConfirmed) throws android.os.RemoteException;

  /** the local implementation (no binder crosses a process here) */
  abstract class Stub implements IConfirmationCallback {
    public Stub() {}
  }
}

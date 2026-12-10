package android.provider;

/**
 * The photo picker's asynchronous open of a provider's media (AIDL in AOSP; in one page, a plain interface).
 * @hide
 */
public interface IAsyncContentProvider extends android.os.IInterface {
  void openMedia(String mediaId, android.os.RemoteCallback remoteCallback);

  abstract class Stub extends android.os.Binder implements IAsyncContentProvider {
    public android.os.IBinder asBinder() { return this; }
    public static IAsyncContentProvider asInterface(android.os.IBinder b) {
      return b instanceof IAsyncContentProvider ? (IAsyncContentProvider) b : null;
    }
  }
}

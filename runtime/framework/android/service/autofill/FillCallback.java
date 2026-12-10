// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.service.autofill;

/** Handles autofill requests from the AutofillService into the system (a2w.Autofills): once. */
public final class FillCallback {
  private static final String TAG = "FillCallback";
  /** the system's side: the response or the failure, for the request */
  public interface A2wReceiver {
    void onSuccess(int requestId, FillResponse response);
    void onFailure(int requestId, CharSequence message);
  }
  private final A2wReceiver mCallback;
  private final int mRequestId;
  private boolean mCalled;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public FillCallback(a2w.Hidden hidden) { this(null, 0); }
  /** (hidden) */
  public FillCallback(A2wReceiver callback, int requestId) {
    mCallback = callback;
    mRequestId = requestId;
  }

  /** Notifies the Android System that a fill request (AutofillService#onFillRequest) was successfully fulfilled. */
  public void onSuccess(FillResponse response) {
    assertNotCalled();
    mCalled = true;
    if (response != null) response.setRequestId(mRequestId);
    if (mCallback != null) mCallback.onSuccess(mRequestId, response);
  }

  /** Notifies the Android System that a fill request could not be fulfilled. */
  public void onFailure(CharSequence message) {
    android.util.Log.w(TAG, "onFailure(): " + message);
    assertNotCalled();
    mCalled = true;
    if (mCallback != null) mCallback.onFailure(mRequestId, message);
  }

  private void assertNotCalled() {
    if (mCalled) throw new IllegalStateException("Already called");
  }
}

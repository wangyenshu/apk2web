// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.service.autofill;

import java.util.Objects;

/** Handles save requests from the AutofillService into the system (a2w.Autofills): once. */
public final class SaveCallback {
  private static final String TAG = "SaveCallback";
  /** the system's side: done (maybe with an intent to start) or failed */
  public interface A2wReceiver {
    void onSuccess(android.content.IntentSender intentSender);
    void onFailure(CharSequence message);
  }
  private final A2wReceiver mCallback;
  private boolean mCalled;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SaveCallback(a2w.Hidden hidden) { this((A2wReceiver) null); }
  /** (hidden) */
  public SaveCallback(A2wReceiver callback) { mCallback = callback; }

  /** Notifies the Android System that an AutofillService#onSaveRequest was successfully handled. */
  public void onSuccess() { onSuccessInternal(null); }

  /** Notifies success, with an activity to start (an authentication or confirmation, say). */
  public void onSuccess(android.content.IntentSender intentSender) { onSuccessInternal(Objects.requireNonNull(intentSender)); }

  private void onSuccessInternal(android.content.IntentSender intentSender) {
    assertNotCalled();
    mCalled = true;
    if (mCallback != null) mCallback.onSuccess(intentSender);
  }

  /** Notifies the Android System that an AutofillService#onSaveRequest could not be handled. */
  public void onFailure(CharSequence message) {
    android.util.Log.w(TAG, "onFailure(): " + message);
    assertNotCalled();
    mCalled = true;
    if (mCallback != null) mCallback.onFailure(message);
  }

  private void assertNotCalled() {
    if (mCalled) throw new IllegalStateException("Already called");
  }
}

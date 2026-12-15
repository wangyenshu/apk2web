// The handle of one request an IsolatedService serves (AOSP's, hidden contents): the on-device personalization service
// makes one per request; the page has no such service, so none is made.
package android.adservices.ondevicepersonalization;

public class RequestToken {
  private final UserData mUserData;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RequestToken(a2w.Hidden hidden) { mUserData = null; }
  /** @hide */
  RequestToken(UserData userData) { mUserData = userData; }
  /** @hide */
  UserData getUserData() { return mUserData; }
}

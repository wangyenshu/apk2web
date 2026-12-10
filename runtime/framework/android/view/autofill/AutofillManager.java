// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: the app's side of autofill, the
// system's being a2w.Autofills.
package android.view.autofill;

public final class AutofillManager {
  public static final java.lang.String EXTRA_ASSIST_STRUCTURE = "android.view.autofill.extra.ASSIST_STRUCTURE";
  public static final java.lang.String EXTRA_AUTHENTICATION_RESULT = "android.view.autofill.extra.AUTHENTICATION_RESULT";
  public static final java.lang.String EXTRA_AUTHENTICATION_RESULT_EPHEMERAL_DATASET = "android.view.autofill.extra.AUTHENTICATION_RESULT_EPHEMERAL_DATASET";
  public static final java.lang.String EXTRA_CLIENT_STATE = "android.view.autofill.extra.CLIENT_STATE";
  public static final java.lang.String EXTRA_INLINE_SUGGESTIONS_REQUEST = "android.view.autofill.extra.INLINE_SUGGESTIONS_REQUEST";
  /** (hidden) a field's any-hint key (UserData) */
  public static final String ANY_HINT = "any";
  /** (hidden) no authentication's dataset id */
  public static final int AUTHENTICATION_ID_DATASET_ID_UNDEFINED = 0xFFFF;
  /** (hidden) no session */
  public static final int NO_SESSION = Integer.MAX_VALUE;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AutofillManager(a2w.Hidden hidden) { }
  /** Cancels the current autofill context: the sessions end without saving. */
  public void cancel() { a2w.Autofills.cancel(null); }
  /** Called to indicate the current autofill context should be commited: the save UI when there is something to save. */
  public void commit() { a2w.Autofills.commit((android.content.Context) null); }
  /** Disables autofill for the app: only the app that owns the autofill service may (here, the app's own). */
  public void disableAutofillServices() { a2w.Autofills.disable(); }
  public android.content.ComponentName getAutofillServiceComponentName() { return a2w.Autofills.serviceComponent(); }
  /** the field classification algorithms (AOSP's ExtServices ones: edit distance, exact match) */
  public java.util.List<java.lang.String> getAvailableFieldClassificationAlgorithms() { return java.util.Arrays.asList("EDIT_DISTANCE", "EXACT_MATCH"); }
  public java.lang.String getDefaultFieldClassificationAlgorithm() { return "EDIT_DISTANCE"; }
  /** an autofill id for a view the app makes outside a view hierarchy */
  public android.view.autofill.AutofillId getNextAutofillId() { return new AutofillId(android.view.View.a2w$nextAutofillViewId()); }
  public android.service.autofill.UserData getUserData() { return a2w.Autofills.userData; }
  public java.lang.String getUserDataId() { return a2w.Autofills.userData == null ? null : a2w.Autofills.userData.getId(); }
  /** the app's own service is the one the user set */
  public boolean hasEnabledAutofillServices() { return a2w.Autofills.enabled(); }
  public boolean isAutofillSupported() { return true; }
  public boolean isEnabled() { return a2w.Autofills.enabled(); }
  public boolean isFieldClassificationEnabled() {
    android.content.Context c = a2w.ActivityThread.baseContext();
    return c != null && android.provider.Settings.Secure.getInt(c.getContentResolver(), android.provider.Settings.Secure.AUTOFILL_FEATURE_FIELD_CLASSIFICATION, 1) != 0;
  }
  public void notifyValueChanged(android.view.View view) { if (view != null) a2w.Autofills.valueChanged(view); }
  public void notifyValueChanged(android.view.View view, int virtualId, android.view.autofill.AutofillValue value) { if (view != null) a2w.Autofills.valueChanged(view); }
  public void notifyViewClicked(android.view.View view) { if (view != null) a2w.Autofills.viewClicked(view); }
  public void notifyViewClicked(android.view.View view, int virtualId) { notifyViewClicked(view); }
  public void notifyViewEntered(android.view.View view) { if (view != null) a2w.Autofills.viewEntered(view, false); }
  public void notifyViewEntered(android.view.View view, int virtualId, android.graphics.Rect absBounds) { notifyViewEntered(view); }
  public void notifyViewExited(android.view.View view) { if (view != null) a2w.Autofills.viewExited(view); }
  public void notifyViewExited(android.view.View view, int virtualId) { notifyViewExited(view); }
  public void notifyViewVisibilityChanged(android.view.View view, int virtualId, boolean isVisible) { notifyViewVisibilityChanged(view, isVisible); }
  public void notifyViewVisibilityChanged(android.view.View view, boolean isVisible) { if (view != null) a2w.Autofills.visibilityChanged(view, isVisible); }
  /** the virtual views' infos (their autofill hints) are part of the host view's structure already */
  public void notifyVirtualViewsReady(android.view.View view, android.util.SparseArray<android.view.autofill.VirtualViewFillInfo> infos) {
    java.util.Objects.requireNonNull(infos);
    if (infos.size() == 0) throw new IllegalArgumentException("infos must not be empty");
  }
  public void registerCallback(android.view.autofill.AutofillManager.AutofillCallback callback) {
    if (callback == null) return;
    synchronized (a2w.Autofills.callbacks) { if (!a2w.Autofills.callbacks.contains(callback)) a2w.Autofills.callbacks.add(callback); }
  }
  public void unregisterCallback(android.view.autofill.AutofillManager.AutofillCallback callback) {
    if (callback == null) return;
    synchronized (a2w.Autofills.callbacks) { a2w.Autofills.callbacks.remove(callback); }
  }
  /** an explicit request: a new fill request for the view (FillRequest.FLAG_MANUAL_REQUEST) */
  public void requestAutofill(android.view.View view) { if (view != null) a2w.Autofills.viewEntered(view, true); }
  public void requestAutofill(android.view.View view, int virtualId, android.graphics.Rect absBounds) { requestAutofill(view); }
  public void setUserData(android.service.autofill.UserData userData) { a2w.Autofills.userData = userData; }
  /** the response's fill dialog for a trigger field: its datasets in a dialog */
  public boolean showAutofillDialog(android.view.View view) { return view != null && a2w.Autofills.showFillDialog(view); }
  public boolean showAutofillDialog(android.view.View view, int virtualId) { return showAutofillDialog(view); }

    public static abstract class AutofillCallback {
    public static final int EVENT_INPUT_HIDDEN = 2;
    public static final int EVENT_INPUT_SHOWN = 1;
    public static final int EVENT_INPUT_UNAVAILABLE = 3;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public AutofillCallback(a2w.Hidden hidden) { }
    public AutofillCallback() { this((a2w.Hidden) null); }
    public void onAutofillEvent(android.view.View view, int event) { }
    public void onAutofillEvent(android.view.View view, int virtualId, int event) { }
  }
}

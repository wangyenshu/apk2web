package android.view.accessibility;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Context;
import android.os.Handler;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * The accessibility state of a page: no accessibility service is installed or running, so accessibility, touch
 * exploration and audio description are off, events cannot be sent, and the state never changes. Listeners are kept,
 * as on a device where nothing changes.
 */
public final class AccessibilityManager {
  public static final int FLAG_CONTENT_CONTROLS = 4;
  public static final int FLAG_CONTENT_ICONS = 1;
  public static final int FLAG_CONTENT_TEXT = 2;

  public interface AccessibilityStateChangeListener { void onAccessibilityStateChanged(boolean enabled); }
  public interface TouchExplorationStateChangeListener { void onTouchExplorationStateChanged(boolean enabled); }
  public interface AccessibilityServicesStateChangeListener { void onAccessibilityServicesStateChanged(AccessibilityManager manager); }
  public interface AudioDescriptionRequestedChangeListener { void onAudioDescriptionRequestedChanged(boolean enabled); }

  private static AccessibilityManager sInstance;
  private final ArrayList<Object> mListeners = new ArrayList<>();
  private final ArrayList<AccessibilityRequestPreparer> mPreparers = new ArrayList<>();
  /** user settings: the timeouts (0: the app's own) and the focus highlight (the platform's defaults) */
  private final int mInteractiveUiTimeout = 0, mNonInteractiveUiTimeout = 0;
  private static int sFocusColor = 0xbf39b500;
  private static int sFocusStrokeWidth = Math.round(4 * a2w.Screen.DENSITY);
  /** (runtime) AccessibilityService.setAccessibilityFocusAppearance */
  public static void a2w$setFocusAppearance(int strokeWidth, int color) {
    sFocusStrokeWidth = strokeWidth;
    sFocusColor = color;
  }

  public AccessibilityManager() {}
  /** (hidden in AOSP) */
  public static AccessibilityManager getInstance(Context context) {
    if (sInstance == null) sInstance = new AccessibilityManager();
    return sInstance;
  }

  /** (runtime) where the app's accessibility events go while UI automation wants them (accessibility is on then) */
  private static java.util.function.Consumer<AccessibilityEvent> sSink;
  public static void a2w$setSink(java.util.function.Consumer<AccessibilityEvent> sink) { sSink = sink; }
  public boolean isEnabled() { return sSink != null || a2w.A11yServices.anyBound(); }
  /** a bound service of the app asks for touch exploration */
  public boolean isTouchExplorationEnabled() { return a2w.A11yServices.touchExploration(); }
  public boolean isAudioDescriptionRequested() { return false; }
  /** the page has no navigation bar for an accessibility button */
  @Deprecated public static boolean isAccessibilityButtonSupported() { return false; }
  /** (requests come from accessibility tools only) */
  public boolean isRequestFromAccessibilityTool() { return false; }
  /** the app's accessibility services (other packages are not visible on the page) */
  public List<AccessibilityServiceInfo> getInstalledAccessibilityServiceList() { return a2w.A11yServices.installed(); }
  /** the app's services the user turned on, of the feedback types asked for */
  public List<AccessibilityServiceInfo> getEnabledAccessibilityServiceList(int feedbackTypeFlags) { return a2w.A11yServices.enabledInfos(feedbackTypeFlags); }
  @Deprecated public List<android.content.pm.ServiceInfo> getAccessibilityServiceList() {
    List<android.content.pm.ServiceInfo> l = new ArrayList<>();
    for (AccessibilityServiceInfo i : getInstalledAccessibilityServiceList()) if (i.getResolveInfo() != null) l.add(i.getResolveInfo().serviceInfo);
    return Collections.unmodifiableList(l);
  }
  public void sendAccessibilityEvent(AccessibilityEvent event) {
    if (!isEnabled()) throw new IllegalStateException("Accessibility off. Did you forget to check that?");
    java.util.function.Consumer<AccessibilityEvent> sink = sSink;
    if (event.getEventTime() == 0) event.setEventTime(android.os.SystemClock.uptimeMillis());
    if (sink != null) sink.accept(event);
    a2w.A11yServices.dispatch(event);
  }
  public void interrupt() {
    if (!isEnabled()) throw new IllegalStateException("Accessibility off. Did you forget to check that?");
    a2w.A11yServices.interrupt();
  }
  public int getRecommendedTimeoutMillis(int originalTimeout, int uiContentFlags) {
    boolean hasControls = (uiContentFlags & FLAG_CONTENT_CONTROLS) != 0;
    boolean hasIconsOrText = (uiContentFlags & FLAG_CONTENT_ICONS) != 0 || (uiContentFlags & FLAG_CONTENT_TEXT) != 0;
    int recommendedTimeout = originalTimeout;
    if (hasControls) recommendedTimeout = Math.max(recommendedTimeout, mInteractiveUiTimeout);
    if (hasIconsOrText) recommendedTimeout = Math.max(recommendedTimeout, mNonInteractiveUiTimeout);
    return recommendedTimeout;
  }
  public int getAccessibilityFocusColor() { return sFocusColor; }
  public int getAccessibilityFocusStrokeWidth() { return sFocusStrokeWidth; }

  // ---------------------------------------------------------------- listeners (the state changes as the app's services bind)
  /** (runtime) a service bound or unbound: the listeners hear the new state, on their handlers or the main thread */
  public static void a2w$stateChanged() {
    final AccessibilityManager m = sInstance;
    if (m == null) return;
    final boolean enabled = m.isEnabled(), touch = m.isTouchExplorationEnabled();
    final ArrayList<Object> l = new ArrayList<>(m.mListeners);
    new Handler(android.os.Looper.getMainLooper()).post(() -> {
      for (Object o : l) {
        if (o instanceof AccessibilityStateChangeListener) ((AccessibilityStateChangeListener) o).onAccessibilityStateChanged(enabled);
        if (o instanceof TouchExplorationStateChangeListener) ((TouchExplorationStateChangeListener) o).onTouchExplorationStateChanged(touch);
        if (o instanceof AccessibilityServicesStateChangeListener) ((AccessibilityServicesStateChangeListener) o).onAccessibilityServicesStateChanged(m);
      }
    });
  }
  private boolean add(Object l) {
    if (l == null) throw new NullPointerException("listener cannot be null");
    if (!mListeners.contains(l)) mListeners.add(l);
    return true;
  }
  private boolean remove(Object l) { return mListeners.remove(l); }
  public boolean addAccessibilityStateChangeListener(AccessibilityStateChangeListener listener) { return add(listener); }
  public void addAccessibilityStateChangeListener(AccessibilityStateChangeListener listener, Handler handler) { add(listener); }
  public boolean removeAccessibilityStateChangeListener(AccessibilityStateChangeListener listener) { return remove(listener); }
  public boolean addTouchExplorationStateChangeListener(TouchExplorationStateChangeListener listener) { return add(listener); }
  public void addTouchExplorationStateChangeListener(TouchExplorationStateChangeListener listener, Handler handler) { add(listener); }
  public boolean removeTouchExplorationStateChangeListener(TouchExplorationStateChangeListener listener) { return remove(listener); }
  public void addAccessibilityServicesStateChangeListener(Executor executor, AccessibilityServicesStateChangeListener listener) { add(listener); }
  public void addAccessibilityServicesStateChangeListener(AccessibilityServicesStateChangeListener listener) { add(listener); }
  public boolean removeAccessibilityServicesStateChangeListener(AccessibilityServicesStateChangeListener listener) { return remove(listener); }
  public void addAudioDescriptionRequestedChangeListener(Executor executor, AudioDescriptionRequestedChangeListener listener) { add(listener); }
  public boolean removeAudioDescriptionRequestedChangeListener(AudioDescriptionRequestedChangeListener listener) { return remove(listener); }
  public void addAccessibilityRequestPreparer(AccessibilityRequestPreparer preparer) {
    if (!mPreparers.contains(preparer)) mPreparers.add(preparer);
  }
  public void removeAccessibilityRequestPreparer(AccessibilityRequestPreparer preparer) { mPreparers.remove(preparer); }
  /** (hidden in AOSP) the preparers registered for a view */
  public List<AccessibilityRequestPreparer> getRequestPreparersForAccessibilityId(int id) {
    ArrayList<AccessibilityRequestPreparer> l = new ArrayList<>();
    for (AccessibilityRequestPreparer p : mPreparers) if (p.getAccessibilityViewId() == id) l.add(p);
    return l;
  }
}

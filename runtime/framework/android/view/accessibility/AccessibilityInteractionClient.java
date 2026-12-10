package android.view.accessibility;

import android.os.Bundle;
import android.os.IBinder;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * (hidden in AOSP) Answers node queries. No accessibility service runs in the page, so the only connection is the app's
 * own direct connection (AccessibilityNodeInfo.setQueryFromAppProcessEnabled): its queries go straight to the views of
 * the app's windows, as DirectAccessibilityConnection does with the AccessibilityInteractionController.
 */
public final class AccessibilityInteractionClient {
  /** the app's direct connection */
  public static final int DIRECT_CONNECTION_ID = 1;
  /** the private action id (R.id.accessibilityActionClickOnClickableSpan) that clicks an AccessibilityClickableSpan */
  public static final int ACTION_CLICK_ON_CLICKABLE_SPAN = 0x010201f0;
  private static final AccessibilityInteractionClient INSTANCE = new AccessibilityInteractionClient();
  private AccessibilityInteractionClient() {}
  public static AccessibilityInteractionClient getInstance() { return INSTANCE; }
  /** the direct connection, or null: no accessibility service connections exist */
  public static Object getConnection(int connectionId) { return connectionId == DIRECT_CONNECTION_ID ? INSTANCE : null; }
  static boolean direct(int connectionId) { return connectionId == DIRECT_CONNECTION_ID; }

  // ---------------------------------------------------------------- resolving ids to views
  private static View root(int windowId) {
    View any = null;
    for (View r : a2w.Windows.rootViews()) {
      if (windowId == AccessibilityWindowInfo.ANY_WINDOW_ID || r.getAccessibilityWindowId() == windowId) return r;
      if (any == null) any = r;
    }
    return windowId == AccessibilityWindowInfo.UNDEFINED_WINDOW_ID ? any : null;
  }
  /** the view of a node id in a window: ROOT_ITEM_ID is the window's root view */
  static View view(int windowId, long nodeId) {
    View root = root(windowId);
    if (root == null) return null;
    int viewId = AccessibilityNodeInfo.getAccessibilityViewId(nodeId);
    if (viewId == AccessibilityNodeInfo.ROOT_ITEM_ID) return root;
    View v = root.findViewByAccessibilityIdTraversal(viewId);
    if (v == null) {
      for (View r : a2w.Windows.rootViews()) if ((v = r.findViewByAccessibilityIdTraversal(viewId)) != null) break;
    }
    return v;
  }
  private static AccessibilityNodeInfo node(View v, int virtualId) {
    if (v == null || !v.isShown()) return null;
    AccessibilityNodeProvider p = v.getAccessibilityNodeProvider();
    if (virtualId != AccessibilityNodeProvider.HOST_VIEW_ID) return p != null ? p.createAccessibilityNodeInfo(virtualId) : null;
    return v.createAccessibilityNodeInfo();
  }
  private static AccessibilityNodeInfo seal(AccessibilityNodeInfo info, int connectionId) {
    if (info != null) {
      info.setConnectionId(connectionId);
      info.setSealed(true);
    }
    return info;
  }
  private static List<AccessibilityNodeInfo> seal(List<AccessibilityNodeInfo> infos, int connectionId) {
    for (AccessibilityNodeInfo i : infos) seal(i, connectionId);
    return infos;
  }

  // ---------------------------------------------------------------- queries
  public AccessibilityNodeInfo findAccessibilityNodeInfoByAccessibilityId(int connectionId, int accessibilityWindowId,
      long accessibilityNodeId, boolean bypassCache, int prefetchFlags, Bundle arguments) {
    if (!direct(connectionId)) return null;
    View v = view(accessibilityWindowId, accessibilityNodeId);
    AccessibilityNodeInfo info = node(v, AccessibilityNodeInfo.getVirtualDescendantId(accessibilityNodeId));
    if (info != null && arguments != null) {
      String key = arguments.getString(AccessibilityNodeInfo.EXTRA_DATA_REQUESTED_KEY);
      if (key != null) {
        AccessibilityNodeProvider p = v.getAccessibilityNodeProvider();
        int virtualId = AccessibilityNodeInfo.getVirtualDescendantId(accessibilityNodeId);
        if (p != null) p.addExtraDataToAccessibilityNodeInfo(virtualId, info, key, arguments);
        else v.addExtraDataToAccessibilityNodeInfo(info, key, arguments);
      }
    }
    return seal(info, connectionId);
  }
  public AccessibilityNodeInfo findAccessibilityNodeInfoByAccessibilityId(int connectionId, IBinder leashToken, long accessibilityNodeId,
      boolean bypassCache, int prefetchFlags, Bundle arguments) {
    return null;
  }
  public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByText(int connectionId, int accessibilityWindowId, long accessibilityNodeId,
      String text) {
    if (!direct(connectionId)) return Collections.emptyList();
    View root = view(accessibilityWindowId, accessibilityNodeId);
    ArrayList<AccessibilityNodeInfo> out = new ArrayList<>();
    if (root == null || !root.isShown()) return out;
    int virtualId = AccessibilityNodeInfo.getVirtualDescendantId(accessibilityNodeId);
    AccessibilityNodeProvider provider = root.getAccessibilityNodeProvider();
    if (provider != null) {
      List<AccessibilityNodeInfo> l = provider.findAccessibilityNodeInfosByText(text, virtualId);
      if (l != null) out.addAll(l);
    } else if (virtualId == AccessibilityNodeProvider.HOST_VIEW_ID) {
      ArrayList<View> found = new ArrayList<>();
      root.findViewsWithText(found, text, View.FIND_VIEWS_WITH_TEXT | View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION
          | View.FIND_VIEWS_WITH_ACCESSIBILITY_NODE_PROVIDERS);
      for (View v : found) {
        if (!v.isShown()) continue;
        AccessibilityNodeProvider p = v.getAccessibilityNodeProvider();
        if (p != null) {
          List<AccessibilityNodeInfo> l = p.findAccessibilityNodeInfosByText(text, AccessibilityNodeProvider.HOST_VIEW_ID);
          if (l != null) out.addAll(l);
        } else {
          out.add(v.createAccessibilityNodeInfo());
        }
      }
    }
    return seal(out, connectionId);
  }
  public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByViewId(int connectionId, int accessibilityWindowId, long accessibilityNodeId,
      String viewId) {
    if (!direct(connectionId)) return Collections.emptyList();
    View root = view(accessibilityWindowId, accessibilityNodeId);
    ArrayList<AccessibilityNodeInfo> out = new ArrayList<>();
    if (root == null || !root.isShown() || viewId == null) return out;
    int id = root.getContext().getResources().getIdentifier(viewId, null, null);
    if (id <= 0) return out;
    ArrayList<View> found = new ArrayList<>();
    collect(root, id, found);
    for (View v : found) if (v.isShown()) out.add(v.createAccessibilityNodeInfo());
    return seal(out, connectionId);
  }
  private static void collect(View v, int id, ArrayList<View> out) {
    if (v.getId() == id) out.add(v);
    if (v instanceof ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), id, out);
  }
  /** input focus is the focused view; no accessibility service puts its focus anywhere */
  public AccessibilityNodeInfo findFocus(int connectionId, int accessibilityWindowId, long accessibilityNodeId, int focusType) {
    if (!direct(connectionId) || focusType != AccessibilityNodeInfo.FOCUS_INPUT) return null;
    View root = view(accessibilityWindowId, accessibilityNodeId);
    if (root == null) return null;
    View f = root.findFocus();
    return f == null || !f.isShown() ? null : seal(f.createAccessibilityNodeInfo(), connectionId);
  }
  public AccessibilityNodeInfo focusSearch(int connectionId, int accessibilityWindowId, long accessibilityNodeId, int direction) {
    if (!direct(connectionId)) return null;
    View v = view(accessibilityWindowId, accessibilityNodeId);
    if (v == null) return null;
    View next = v.focusSearch(direction);
    return next == null || !next.isShown() ? null : seal(next.createAccessibilityNodeInfo(), connectionId);
  }
  public boolean performAccessibilityAction(int connectionId, int accessibilityWindowId, long accessibilityNodeId, int action,
      Bundle arguments) {
    if (!direct(connectionId)) return false;
    View v = view(accessibilityWindowId, accessibilityNodeId);
    if (v == null) return false;
    return performOnViewThread(v, accessibilityNodeId, action, arguments);
  }
  private static boolean performOnViewThread(View v, long accessibilityNodeId, int action, Bundle arguments) {
    if (!v.isShown()) return false;
    int virtualId = AccessibilityNodeInfo.getVirtualDescendantId(accessibilityNodeId);
    AccessibilityNodeProvider p = v.getAccessibilityNodeProvider();
    if (action == ACTION_CLICK_ON_CLICKABLE_SPAN) {
      // the original span, if the node still has it
      android.os.Parcelable span = arguments != null ? arguments.getParcelable(AccessibilityNodeInfo.ACTION_ARGUMENT_ACCESSIBLE_CLICKABLE_SPAN) : null;
      if (!(span instanceof android.text.style.AccessibilityClickableSpan)) return false;
      AccessibilityNodeInfo withSpan = p != null ? p.createAccessibilityNodeInfo(virtualId)
          : virtualId == AccessibilityNodeProvider.HOST_VIEW_ID ? v.createAccessibilityNodeInfo() : null;
      if (withSpan == null) return false;
      android.text.style.ClickableSpan original = ((android.text.style.AccessibilityClickableSpan) span).findClickableSpan(withSpan.getOriginalText());
      if (original == null) return false;
      original.onClick(v);
      return true;
    }
    if (virtualId != AccessibilityNodeProvider.HOST_VIEW_ID) return p != null && p.performAction(virtualId, action, arguments);
    if (p != null) return p.performAction(AccessibilityNodeProvider.HOST_VIEW_ID, action, arguments);
    return v.performAccessibilityAction(action, arguments);
  }
  /** windows are reported to accessibility services only */
  public AccessibilityWindowInfo getWindow(int connectionId, int accessibilityWindowId) { return null; }
  public AccessibilityWindowInfo getWindow(int connectionId, int accessibilityWindowId, boolean bypassCache) { return null; }
}

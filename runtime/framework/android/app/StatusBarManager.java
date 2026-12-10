// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.app;

/**
 * The status bar's services for apps, over the runtime's shade ({@link a2w.Shade}, {@link a2w.QsService}): a request
 * to add a quick settings tile passes StatusBarManagerService's checks, then SystemUI's prompt asks (a tile already
 * added is answered at once); no notes app takes content captures.
 */
public class StatusBarManager {
  public static final int TILE_ADD_REQUEST_ERROR_APP_NOT_IN_FOREGROUND = 1004;
  public static final int TILE_ADD_REQUEST_ERROR_BAD_COMPONENT = 1002;
  public static final int TILE_ADD_REQUEST_ERROR_MISMATCHED_PACKAGE = 1000;
  public static final int TILE_ADD_REQUEST_ERROR_NOT_CURRENT_USER = 1003;
  public static final int TILE_ADD_REQUEST_ERROR_NO_STATUS_BAR_SERVICE = 1005;
  public static final int TILE_ADD_REQUEST_ERROR_REQUEST_IN_PROGRESS = 1001;
  public static final int TILE_ADD_REQUEST_RESULT_TILE_ADDED = 2;
  public static final int TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED = 1;
  public static final int TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED = 0;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public StatusBarManager(a2w.Hidden hidden) { }

  /** whether the activity may launch the content capture for notes: no notes role holder runs here */
  public boolean canLaunchCaptureContentActivityForNote(Activity activity) {
    java.util.Objects.requireNonNull(activity);
    return false;
  }

  /**
   * Requests the user to add a TileService to the set of current QS tiles: the package must be the app's, the
   * component one of its tile services, and the app in the foreground; there is then no status bar to ask.
   */
  public void requestAddTileService(android.content.ComponentName tileServiceComponentName, CharSequence tileLabel,
      android.graphics.drawable.Icon icon, java.util.concurrent.Executor resultExecutor, java.util.function.Consumer<Integer> resultCallback) {
    java.util.Objects.requireNonNull(tileServiceComponentName);
    java.util.Objects.requireNonNull(tileLabel);
    java.util.Objects.requireNonNull(icon);
    java.util.Objects.requireNonNull(resultExecutor);
    java.util.Objects.requireNonNull(resultCallback);
    android.content.Context c = a2w.ActivityThread.baseContext();
    int result;
    if (!c.getPackageName().equals(tileServiceComponentName.getPackageName())) {
      result = TILE_ADD_REQUEST_ERROR_MISMATCHED_PACKAGE;
    } else if (!isTileService(c, tileServiceComponentName)) {
      result = TILE_ADD_REQUEST_ERROR_BAD_COMPONENT;
    } else if (!a2w.Power.visible()) {
      result = TILE_ADD_REQUEST_ERROR_APP_NOT_IN_FOREGROUND;
    } else if (a2w.QsService.get().isAdded(tileServiceComponentName)) {
      result = TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED;
    } else if (sRequesting) {
      result = TILE_ADD_REQUEST_ERROR_REQUEST_IN_PROGRESS;
    } else {
      sRequesting = true;
      final android.content.ComponentName cn = tileServiceComponentName;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> askToAdd(c, cn, tileLabel, icon, code -> {
        sRequesting = false;
        resultExecutor.execute(() -> resultCallback.accept(code));
      }));
      return;
    }
    final int r = result;
    resultExecutor.execute(() -> resultCallback.accept(r));
  }
  private static boolean sRequesting;

  /** SystemUI's TileRequestDialog: the app's tile, "Add tile" or "Do not add tile" (dismissing it is not adding) */
  private static void askToAdd(android.content.Context c, android.content.ComponentName cn, CharSequence label, android.graphics.drawable.Icon icon,
      java.util.function.IntConsumer done) {
    android.content.Context dc = new android.view.ContextThemeWrapper(c.getApplicationContext(), a2w.Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    CharSequence app = c.getApplicationInfo().loadLabel(c.getPackageManager());
    android.widget.LinearLayout box = new android.widget.LinearLayout(dc);
    box.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad = Math.round(24 * dc.getResources().getDisplayMetrics().density);
    box.setPadding(pad, pad / 2, pad, 0);
    android.widget.TextView text = new android.widget.TextView(dc);
    text.setText(app + " wants to add the following tile to Quick Settings");
    box.addView(text);
    android.widget.LinearLayout tile = new android.widget.LinearLayout(dc);
    tile.setOrientation(android.widget.LinearLayout.HORIZONTAL);
    tile.setGravity(android.view.Gravity.CENTER_VERTICAL);
    tile.setPadding(0, pad / 2, 0, 0);
    android.graphics.drawable.Drawable d = icon.loadDrawable(dc);
    if (d != null) {
      android.widget.ImageView iv = new android.widget.ImageView(dc);
      iv.setImageDrawable(d);
      int s = Math.round(24 * dc.getResources().getDisplayMetrics().density);
      tile.addView(iv, new android.widget.LinearLayout.LayoutParams(s, s));
    }
    android.widget.TextView name = new android.widget.TextView(dc);
    name.setText(label);
    name.setPadding(pad / 2, 0, 0, 0);
    tile.addView(name);
    box.addView(tile);
    final boolean[] answered = {false};
    new AlertDialog.Builder(dc)
        .setView(box)
        .setPositiveButton("Add tile", (x, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          a2w.QsService.get().add(cn);
          done.accept(TILE_ADD_REQUEST_RESULT_TILE_ADDED);
        })
        .setNegativeButton("Do not add tile", (x, w) -> { if (!answered[0]) { answered[0] = true; done.accept(TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED); } })
        .setOnCancelListener(x -> { if (!answered[0]) { answered[0] = true; done.accept(TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED); } })
        .show();
  }

  /** (hidden) TileService.requestListeningState: the app's own added active tile listens for a while */
  public void requestTileServiceListeningState(android.content.ComponentName componentName) {
    java.util.Objects.requireNonNull(componentName);
    android.content.Context c = a2w.ActivityThread.baseContext();
    if (!c.getPackageName().equals(componentName.getPackageName())) {
      throw new SecurityException("Component package " + componentName.getPackageName() + " does not match the calling package " + c.getPackageName());
    }
    a2w.QsService.get().requestListening(componentName);
  }
  /** (hidden) the shade, opened or closed (EXPAND_STATUS_BAR) */
  public void expandNotificationsPanel() { a2w.Shade.expand(); }
  public void expandSettingsPanel() { a2w.Shade.expand(); }
  public void collapsePanels() { a2w.Shade.collapse(); }
  /** an enabled, exported service of the app taking ACTION_QS_TILE and guarded by BIND_QUICK_SETTINGS_TILE */
  private static boolean isTileService(android.content.Context c, android.content.ComponentName cn) {
    android.content.Intent i = new android.content.Intent("android.service.quicksettings.action.QS_TILE").setComponent(cn);
    java.util.List<android.content.pm.ResolveInfo> l = c.getPackageManager().queryIntentServices(i, 0);
    for (android.content.pm.ResolveInfo ri : l) {
      if (ri.serviceInfo != null && "android.permission.BIND_QUICK_SETTINGS_TILE".equals(ri.serviceInfo.permission)) return true;
    }
    return false;
  }
}

package a2w;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.StatusBarNotification;
import android.service.quicksettings.Tile;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * (not API) The notification shade: pulled down from the top edge of the page (a touch starting in the top 16dp
 * that travels 48dp down; the app's touch is cancelled, as for a system gesture), by Meta+N or KEYCODE_NOTIFICATION,
 * the accessibility global actions, or `cmd statusbar expand-notifications`/`expand-settings`. It shows the app's
 * quick settings tiles ({@link QsService}: a tap is the tile's click, a long press its preferences), an editor to add
 * and remove them, the device controls panel when the app has controls providers, and the app's notifications (a tap
 * sends the content intent, "Clear all" dismisses the clearable ones).
 */
public final class Shade {
  private static final String TAG = "Shade";
  private Shade() {}

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static Handler main() { return new Handler(Looper.getMainLooper()); }

  private static Dialog sDialog;
  private static LinearLayout sTiles, sNotifications;
  private static final Binder WINDOW_TOKEN = new Binder();

  public static boolean isExpanded() { return sDialog != null && sDialog.isShowing(); }
  /** the shade's window token, which a tile's dialog takes (TileService.showDialog) */
  public static boolean isWindowToken(android.os.IBinder token) {
    if (token == null || !isExpanded()) return false;
    if (token == WINDOW_TOKEN) return true;
    Window w = sDialog.getWindow();
    return w != null && token == w.getDecorView().getWindowToken();
  }

  /** opens the shade (on the main thread) */
  public static void expand() {
    main().post(() -> {
      if (isExpanded()) { refreshNow(); return; }
      show();
    });
  }
  public static void collapse() {
    main().post(() -> { if (sDialog != null) sDialog.dismiss(); });
  }
  public static void toggle() {
    main().post(() -> { if (isExpanded()) sDialog.dismiss(); else show(); });
  }
  /** the tiles or notifications changed */
  public static void refresh() {
    main().post(() -> { if (isExpanded()) refreshNow(); });
  }

  private static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

  private static void show() {
    Context c = new android.view.ContextThemeWrapper(ctx().getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    final Dialog d = new Dialog(c);
    d.requestWindowFeature(Window.FEATURE_NO_TITLE);
    ScrollView scroll = new ScrollView(c);
    LinearLayout box = new LinearLayout(c);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 8));
    scroll.addView(box);
    sTiles = new LinearLayout(c);
    sTiles.setOrientation(LinearLayout.VERTICAL);
    box.addView(sTiles);
    LinearLayout buttons = new LinearLayout(c);
    buttons.setOrientation(LinearLayout.HORIZONTAL);
    buttons.setGravity(Gravity.END);
    Button edit = new Button(c);
    edit.setText("Edit tiles");
    edit.setOnClickListener(v -> editTiles(c));
    buttons.addView(edit);
    if (!ControlsService.providers().isEmpty()) {
      Button controls = new Button(c);
      controls.setText("Device controls");
      controls.setOnClickListener(v -> {
        d.dismiss();
        ControlsService.showPanel(null, new Intent());
      });
      buttons.addView(controls);
    }
    box.addView(buttons);
    sNotifications = new LinearLayout(c);
    sNotifications.setOrientation(LinearLayout.VERTICAL);
    box.addView(sNotifications);
    d.setContentView(scroll);
    d.setCanceledOnTouchOutside(true);
    Window w = d.getWindow();
    if (w != null) {
      w.setGravity(Gravity.TOP);
      w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      w.getAttributes().setTitle("NotificationShade");
    }
    d.setOnDismissListener(x -> {
      if (sDialog == d) { sDialog = null; sTiles = null; sNotifications = null; }
      QsService.get().setShadeListening(false);
    });
    sDialog = d;
    refreshNow();
    d.show();
    QsService.get().setShadeListening(true);
  }

  private static void refreshNow() {
    if (sTiles == null) return;
    Context c = sTiles.getContext();
    sTiles.removeAllViews();
    List<QsService.Record> tiles = QsService.get().tiles();
    LinearLayout row = null;
    for (int i = 0; i < tiles.size(); i++) {
      if (i % 2 == 0) {
        row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        sTiles.addView(row);
      }
      View v = tileView(c, tiles.get(i));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
      lp.setMargins(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
      row.addView(v, lp);
    }
    if (row != null && tiles.size() % 2 == 1) row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1));
    if (tiles.isEmpty()) {
      TextView t = new TextView(c);
      t.setText("No tiles");
      t.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
      sTiles.addView(t);
    }
    notifications(c);
  }

  /** a tile: its icon, label and secondary label on the state's color */
  private static View tileView(Context c, final QsService.Record r) {
    Tile t = r.tile;
    int state = t.getState();
    LinearLayout v = new LinearLayout(c);
    v.setOrientation(LinearLayout.HORIZONTAL);
    v.setGravity(Gravity.CENTER_VERTICAL);
    v.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(dp(c, 20));
    int fg;
    if (state == Tile.STATE_ACTIVE) { bg.setColor(0xFF0B57D0); fg = Color.WHITE; }
    else if (state == Tile.STATE_INACTIVE) { bg.setColor(0xFFE3E3E3); fg = 0xFF1F1F1F; }
    else { bg.setColor(0xFFF1F1F1); fg = 0xFF9E9E9E; }
    v.setBackground(bg);
    if (t.getIcon() != null) {
      ImageView icon = new ImageView(c);
      Drawable dr = t.getIcon().loadDrawable(c);
      if (dr != null) {
        dr = dr.mutate();
        dr.setTint(fg);
        icon.setImageDrawable(dr);
      }
      v.addView(icon, new LinearLayout.LayoutParams(dp(c, 24), dp(c, 24)));
    }
    LinearLayout texts = new LinearLayout(c);
    texts.setOrientation(LinearLayout.VERTICAL);
    texts.setPadding(dp(c, 10), 0, 0, 0);
    TextView label = new TextView(c);
    label.setText(t.getLabel());
    label.setTextColor(fg);
    label.setTextSize(14);
    label.setSingleLine(true);
    texts.addView(label);
    CharSequence secondary = t.getSubtitle();
    if (secondary == null || secondary.length() == 0) {
      secondary = state == Tile.STATE_ACTIVE ? "On" : state == Tile.STATE_INACTIVE ? "Off" : "Unavailable";
    }
    TextView sub = new TextView(c);
    sub.setText(secondary);
    sub.setTextColor(fg);
    sub.setTextSize(12);
    sub.setSingleLine(true);
    texts.addView(sub);
    v.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    v.setClickable(true);
    v.setLongClickable(true);
    v.setContentDescription(t.getContentDescription() != null ? t.getContentDescription() : t.getLabel());
    if (t.getStateDescription() != null) v.setStateDescription(t.getStateDescription());
    v.setEnabled(state != Tile.STATE_UNAVAILABLE);
    v.setOnClickListener(x -> {
      android.os.IBinder token = sDialog != null && sDialog.getWindow() != null ? sDialog.getWindow().getDecorView().getWindowToken() : null;
      QsService.get().click(r, token != null ? token : WINDOW_TOKEN);
    });
    v.setOnLongClickListener(x -> { QsService.get().longClick(r); return true; });
    return v;
  }

  /** QS edit mode: the app's tile services, the added ones checked */
  private static void editTiles(Context c) {
    final List<ComponentName> services = QsService.tileServices();
    final List<ComponentName> added = QsService.get().added();
    CharSequence[] labels = new CharSequence[services.size()];
    final boolean[] checked = new boolean[services.size()];
    for (int i = 0; i < labels.length; i++) {
      labels[i] = QsService.get().record(services.get(i)).tile.getLabel();
      checked[i] = added.contains(services.get(i));
    }
    new AlertDialog.Builder(c)
        .setTitle("Edit tiles")
        .setMultiChoiceItems(labels, checked, (dd, which, isChecked) -> checked[which] = isChecked)
        .setPositiveButton("Save", (dd, w) -> {
          for (int i = 0; i < checked.length; i++) {
            if (checked[i] && !added.contains(services.get(i))) QsService.get().add(services.get(i));
            if (!checked[i] && added.contains(services.get(i))) QsService.get().remove(services.get(i));
          }
          refresh();
        })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  /** the app's notifications: title and text; a tap sends the content intent */
  private static void notifications(Context c) {
    if (sNotifications == null) return;
    sNotifications.removeAllViews();
    NotificationManager nm = ctx().getSystemService(NotificationManager.class);
    StatusBarNotification[] active = nm == null ? new StatusBarNotification[0] : nm.getActiveNotifications();
    final ArrayList<StatusBarNotification> clearable = new ArrayList<>();
    for (final StatusBarNotification sbn : active) {
      Notification n = sbn.getNotification();
      Bundle ex = n.extras;
      LinearLayout v = new LinearLayout(c);
      v.setOrientation(LinearLayout.VERTICAL);
      v.setPadding(dp(c, 4), dp(c, 8), dp(c, 4), dp(c, 8));
      CharSequence title = ex == null ? null : ex.getCharSequence(Notification.EXTRA_TITLE);
      CharSequence text = ex == null ? null : ex.getCharSequence(Notification.EXTRA_TEXT);
      TextView tv = new TextView(c);
      tv.setText(title != null ? title : ctx().getApplicationInfo().loadLabel(ctx().getPackageManager()));
      tv.setTextSize(15);
      v.addView(tv);
      if (text != null) {
        TextView tx = new TextView(c);
        tx.setText(text);
        tx.setTextSize(13);
        v.addView(tx);
      }
      v.setClickable(true);
      v.setContentDescription(text != null ? tv.getText() + ", " + text : tv.getText());
      v.setOnClickListener(x -> {
        collapse();
        NotificationManager.onPageEvent(NotificationManager.a2w$key(sbn.getTag(), sbn.getId()), 0);
      });
      sNotifications.addView(v);
      if (sbn.isClearable()) clearable.add(sbn);
    }
    if (!clearable.isEmpty()) {
      Button clear = new Button(c);
      clear.setText("Clear all");
      clear.setOnClickListener(x -> {
        for (StatusBarNotification sbn : clearable) NotificationManager.onPageEvent(NotificationManager.a2w$key(sbn.getTag(), sbn.getId()), 1);
        collapse();
      });
      sNotifications.addView(clear);
    }
  }

  // ---------------------------------------------------------------- the pull-down gesture

  private static boolean sTracking, sSwallowing;
  private static float sDownX, sDownY;

  /** what {@link #edge} says of a touch event: the app's, the pull-down starting (cancel the app's touch), the shade's */
  public static final int APP = 0, PULLED = 1, SWALLOWED = 2;

  /** follows a touch's first pointer (screen pixels; 0 down, 1 up, 2 move, 3 cancel) */
  public static int edge(int action, float x, float y) {
    float density = Values.METRICS.density;
    if (action == 0) {
      sSwallowing = false;
      sTracking = y <= 16 * density && !isExpanded();
      sDownX = x;
      sDownY = y;
      return APP;
    }
    if (sSwallowing) {
      if (action == 1 || action == 3) sSwallowing = false;
      return SWALLOWED;
    }
    if (action == 1 || action == 3) { sTracking = false; return APP; }
    if (sTracking && action == 2) {
      float dy = y - sDownY, dx = Math.abs(x - sDownX);
      if (dy >= 48 * density && dx < dy) {
        sTracking = false;
        sSwallowing = true;
        expand();
        return PULLED;
      }
    }
    return APP;
  }
  /** whether the touch going on is the shade's (after the pull-down) */
  public static boolean swallowing() { return sSwallowing; }
}

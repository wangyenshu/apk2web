// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.widget;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.view.ActionProvider;
import android.view.Menu;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * A share action: the activities that handle the share intent (the app's own here) and the page's share sheet, most
 * used first by the share history (choices counted in a file under the app's files, as AOSP's history file). The
 * action view is a share button that pops the targets up; the submenu lists the first four and a "See all" item.
 */
public class ShareActionProvider extends ActionProvider {
  public static final String DEFAULT_SHARE_HISTORY_FILE_NAME = "share_history.xml";
  private static final int DEFAULT_INITIAL_ACTIVITY_COUNT = 4;
  private static final String PAGE_TARGET = "a2w:page-share";
  private final Context mContext;
  private Intent mShareIntent;
  private String mShareHistoryFileName = DEFAULT_SHARE_HISTORY_FILE_NAME;
  private OnShareTargetSelectedListener mListener;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ShareActionProvider(a2w.Hidden hidden) { super((Context) null); mContext = null; }
  public ShareActionProvider(Context context) { super(context); mContext = context; }

  public void setOnShareTargetSelectedListener(OnShareTargetSelectedListener listener) { mListener = listener; }
  public void setShareHistoryFileName(String shareHistoryFile) { mShareHistoryFileName = shareHistoryFile; }
  public void setShareIntent(Intent shareIntent) {
    if (shareIntent != null) {
      String action = shareIntent.getAction();
      if (Intent.ACTION_SEND.equals(action) || Intent.ACTION_SEND_MULTIPLE.equals(action)) {
        shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
      }
    }
    mShareIntent = shareIntent;
  }

  /** a target: an activity, or the page's share sheet (info null) */
  private static final class Target {
    final ResolveInfo info;
    final CharSequence label;
    final String key;
    Target(ResolveInfo info, CharSequence label, String key) { this.info = info; this.label = label; this.key = key; }
  }

  private List<Target> targets() {
    ArrayList<Target> list = new ArrayList<>();
    if (mShareIntent == null) return list;
    PackageManager pm = mContext.getPackageManager();
    for (ResolveInfo ri : pm.queryIntentActivities(mShareIntent, 0)) {
      list.add(new Target(ri, ri.loadLabel(pm), ri.activityInfo.packageName + "/" + ri.activityInfo.name));
    }
    String action = mShareIntent.getAction();
    if (Intent.ACTION_SEND.equals(action)) list.add(new Target(null, "Share", PAGE_TARGET));
    HashMap<String, Integer> history = readHistory();
    list.sort((a, b) -> Integer.compare(history.getOrDefault(b.key, 0), history.getOrDefault(a.key, 0)));
    return list;
  }

  private File historyFile() { return mShareHistoryFileName == null ? null : new File(mContext.getFilesDir(), mShareHistoryFileName); }
  private HashMap<String, Integer> readHistory() {
    HashMap<String, Integer> h = new HashMap<>();
    File f = historyFile();
    if (f == null || !f.exists()) return h;
    try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f))) {
      for (String line; (line = r.readLine()) != null; ) {
        int sp = line.lastIndexOf(' ');
        if (sp > 0) try { h.put(line.substring(0, sp), Integer.parseInt(line.substring(sp + 1))); } catch (NumberFormatException e) { }
      }
    } catch (java.io.IOException e) { }
    return h;
  }
  private void recordChoice(String key) {
    File f = historyFile();
    if (f == null) return;
    HashMap<String, Integer> h = readHistory();
    h.merge(key, 1, Integer::sum);
    try (java.io.Writer w = new java.io.FileWriter(f)) {
      for (java.util.Map.Entry<String, Integer> e : h.entrySet()) w.write(e.getKey() + " " + e.getValue() + "\n");
    } catch (java.io.IOException e) { }
  }

  /** the target chosen: the listener may handle it; else the activity starts (or the page shares) */
  private void choose(Target t) {
    Intent intent = new Intent(mShareIntent);
    if (t.info != null) intent.setComponent(new ComponentName(t.info.activityInfo.packageName, t.info.activityInfo.name));
    recordChoice(t.key);
    if (mListener != null && mListener.onShareTargetSelected(this, intent)) return;
    if (t.info != null) mContext.startActivity(intent);
    else {
      CharSequence text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
      String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
      a2w.Host.share(text != null ? text.toString() : subject != null ? subject : "", subject);
    }
  }

  @Override public View onCreateActionView() {
    ImageButton button = new ImageButton(mContext);
    button.setImageResource(android.R.drawable.ic_menu_share);
    button.setContentDescription("Share with");
    button.setOnClickListener(v -> {
      List<Target> list = targets();
      PopupMenu popup = new PopupMenu(mContext, v);
      for (int i = 0; i < list.size(); i++) popup.getMenu().add(Menu.NONE, i, i, list.get(i).label);
      popup.setOnMenuItemClickListener(item -> { choose(list.get(item.getItemId())); return true; });
      popup.show();
    });
    return button;
  }

  @Override public boolean hasSubMenu() { return true; }

  @Override public void onPrepareSubMenu(SubMenu subMenu) {
    subMenu.clear();
    List<Target> list = targets();
    PackageManager pm = mContext.getPackageManager();
    int shown = Math.min(list.size(), DEFAULT_INITIAL_ACTIVITY_COUNT);
    for (int i = 0; i < shown; i++) addTarget(subMenu, list.get(i), i, pm);
    if (shown < list.size()) {
      SubMenu more = subMenu.addSubMenu(Menu.NONE, shown, shown, "See all");
      for (int i = 0; i < list.size(); i++) addTarget(more, list.get(i), i, pm);
    }
  }
  private void addTarget(Menu menu, Target t, int order, PackageManager pm) {
    MenuItem item = menu.add(Menu.NONE, order, order, t.label);
    if (t.info != null) item.setIcon(t.info.loadIcon(pm));
    item.setOnMenuItemClickListener(mi -> { choose(t); return true; });
  }

  public interface OnShareTargetSelectedListener {
    boolean onShareTargetSelected(ShareActionProvider source, Intent intent);
  }
}

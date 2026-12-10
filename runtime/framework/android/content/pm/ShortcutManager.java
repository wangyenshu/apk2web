package android.content.pm;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.IntentSender;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.drawable.Icon;
import android.os.PersistableBundle;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.util.Xml;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The app's shortcuts, as ShortcutService and ShortcutPackage keep them for the app: the manifest's shortcuts (the
 * android.app.shortcuts meta-data of its launcher activities, immutable), and the dynamic ones it publishes, checked as the
 * service checks them (the package, a main activity of the app, the mandatory fields, at most 15 per activity, manifest
 * ids not touched) and ranked per activity as the service ranks them. The dynamic shortcuts are kept in the page's
 * storage (their icons as resource icons only). No launcher on the page pins shortcuts, so pin requests are not
 * supported; the app is in front, so the rate limit never applies.
 */
public class ShortcutManager {
  private static final String TAG = "ShortcutManager";
  public static final int FLAG_MATCH_CACHED = 8;
  public static final int FLAG_MATCH_DYNAMIC = 2;
  public static final int FLAG_MATCH_MANIFEST = 1;
  public static final int FLAG_MATCH_PINNED = 4;

  /** ShortcutService's defaults */
  private static final int MAX_SHORTCUTS_PER_ACTIVITY = 15, MAX_ICON_DIMENSION_DP = 96;
  private static final String STORE = "a2w.shortcuts";
  private static final String NS = "http://schemas.android.com/apk/res/android";

  private static final Object sLock = new Object();
  private static LinkedHashMap<String, ShortcutInfo> sShortcuts;   // the package's shortcuts by id

  private final Context mContext;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ShortcutManager(a2w.Hidden hidden) { mContext = null; }

  /** @hide the service object for a context */
  public ShortcutManager(Context context) { mContext = context; }

  private Context context() {
    if (mContext != null) return mContext;
    Context c = a2w.ActivityThread.application();
    if (c == null) throw new IllegalStateException("no application");
    return c;
  }

  private String pkg() { return context().getPackageName(); }

  // ---------------------------------------------------------------- the store

  private LinkedHashMap<String, ShortcutInfo> shortcuts() {
    synchronized (sLock) {
      if (sShortcuts != null) return sShortcuts;
      sShortcuts = new LinkedHashMap<>();
      for (ShortcutInfo si : parseManifest()) sShortcuts.put(si.getId(), si);
      for (ShortcutInfo si : load()) {
        ShortcutInfo m = sShortcuts.get(si.getId());
        if (m != null) continue;   // a manifest id now: the manifest wins
        sShortcuts.put(si.getId(), si);
      }
      adjustRanks();
      return sShortcuts;
    }
  }

  private List<ShortcutInfo> load() {
    ArrayList<ShortcutInfo> out = new ArrayList<>();
    String json = a2w.Host.prefsLoad(STORE);
    if (json == null || json.isEmpty()) return out;
    try {
      org.json.JSONArray a = new org.json.JSONArray(json);
      for (int i = 0; i < a.length(); i++) {
        org.json.JSONObject o = a.getJSONObject(i);
        org.json.JSONArray ia = o.getJSONArray("intents");
        Intent[] intents = new Intent[ia.length()];
        for (int k = 0; k < intents.length; k++) intents[k] = Intent.parseUri(ia.getString(k), Intent.URI_INTENT_SCHEME);
        java.util.HashSet<String> cats = null;
        if (o.has("categories")) {
          cats = new java.util.HashSet<>();
          org.json.JSONArray ca = o.getJSONArray("categories");
          for (int k = 0; k < ca.length(); k++) cats.add(ca.getString(k));
        }
        PersistableBundle extras = null;
        if (o.has("extras")) extras = PersistableBundle.readFromStream(new java.io.ByteArrayInputStream(o.getString("extras").getBytes("UTF-8")));
        int iconResId = o.optInt("iconResId", 0);
        int flags = o.getInt("flags") & ~ShortcutInfo.FLAG_HAS_ICON_FILE;
        ShortcutInfo si = new ShortcutInfo(android.os.UserHandle.myUserId(), o.getString("id"), pkg(),
            ComponentName.unflattenFromString(o.getString("activity")), null,
            o.optString("title", null), o.optInt("titleResId", 0), null, o.optString("text", null), o.optInt("textResId", 0), null,
            o.optString("disabledMessage", null), o.optInt("disabledMessageResId", 0), null, cats, intents, o.getInt("rank"), extras,
            o.getLong("timestamp"), iconResId != 0 ? flags | ShortcutInfo.FLAG_HAS_ICON_RES : flags & ~ShortcutInfo.FLAG_HAS_ICON_RES,
            iconResId, null, null, null, o.optInt("disabledReason", 0), null,
            o.has("locusId") ? new android.content.LocusId(o.getString("locusId")) : null, null, null);
        fixUpResources(si);
        out.add(si);
      }
    } catch (Exception e) {
      Log.w(TAG, "shortcuts not read", e);
    }
    return out;
  }

  private void save() {
    try {
      org.json.JSONArray a = new org.json.JSONArray();
      synchronized (sLock) {
        for (ShortcutInfo si : shortcuts().values()) {
          if (si.isManifestShortcut() || (!si.isDynamic() && !si.isPinned())) continue;
          org.json.JSONObject o = new org.json.JSONObject();
          o.put("id", si.getId()).put("activity", si.getActivity().flattenToString()).put("rank", si.getRank())
              .put("flags", si.getFlags()).put("timestamp", si.getLastChangedTimestamp()).put("disabledReason", si.getDisabledReason());
          if (si.getTitleResId() != 0) o.put("titleResId", si.getTitleResId()); else if (si.getShortLabel() != null) o.put("title", si.getShortLabel().toString());
          if (si.getLongLabelResourceId() != 0) o.put("textResId", si.getLongLabelResourceId()); else if (si.getLongLabel() != null) o.put("text", si.getLongLabel().toString());
          if (si.getDisabledMessageResourceId() != 0) o.put("disabledMessageResId", si.getDisabledMessageResourceId());
          else if (si.getDisabledMessage() != null) o.put("disabledMessage", si.getDisabledMessage().toString());
          if (si.hasIconResource()) o.put("iconResId", si.getIconResourceId());
          org.json.JSONArray ia = new org.json.JSONArray();
          for (Intent i : si.getIntents()) ia.put(i.toUri(Intent.URI_INTENT_SCHEME));
          o.put("intents", ia);
          if (si.getCategories() != null) o.put("categories", new org.json.JSONArray(si.getCategories()));
          if (si.getExtras() != null) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            si.getExtras().writeToStream(bo);
            o.put("extras", bo.toString("UTF-8"));
          }
          if (si.getLocusId() != null) o.put("locusId", si.getLocusId().getId());
          a.put(o);
        }
      }
      a2w.Host.prefsSave(STORE, a.toString());
    } catch (Exception e) {
      Log.w(TAG, "shortcuts not saved", e);
    }
  }

  // ---------------------------------------------------------------- the manifest's shortcuts (ShortcutParser)

  private List<ComponentName> mainActivities() {
    ArrayList<ComponentName> out = new ArrayList<>();
    Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg());
    for (ResolveInfo ri : context().getPackageManager().queryIntentActivities(main, 0)) {
      if (ri.activityInfo != null) out.add(new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name));
    }
    return out;
  }

  private List<ShortcutInfo> parseManifest() {
    ArrayList<ShortcutInfo> out = new ArrayList<>();
    PackageManager pm = context().getPackageManager();
    for (ComponentName activity : mainActivities()) {
      XmlResourceParser parser = null;
      try {
        ActivityInfo ai = pm.getActivityInfo(activity, PackageManager.GET_META_DATA);
        parser = ai.loadXmlMetaData(pm, "android.app.shortcuts");
        if (parser != null) parse(parser, activity, out);
      } catch (Exception e) {
        Log.e(TAG, "Exception caught while parsing shortcut XML for package=" + pkg(), e);
      } finally {
        if (parser != null) parser.close();
      }
    }
    return out;
  }

  private void parse(XmlResourceParser parser, ComponentName activity, List<ShortcutInfo> out) throws Exception {
    Resources res = context().getResources();
    AttributeSet attrs = Xml.asAttributeSet(parser);
    int type, rank = 0, count = 0;
    ShortcutInfo current = null;
    java.util.Set<String> categories = null;
    ArrayList<Intent> intents = new ArrayList<>();
    ArrayList<String> ids = new ArrayList<>();
    while ((type = parser.next()) != XmlResourceParser.END_DOCUMENT) {
      int depth = parser.getDepth();
      String tag = parser.getName();
      if (type == XmlResourceParser.END_TAG && depth == 2 && "shortcut".equals(tag)) {
        if (current == null) continue;
        ShortcutInfo si = current;
        current = null;
        if (si.isEnabled()) {
          if (intents.isEmpty()) { Log.e(TAG, "Shortcut " + si.getId() + " has no intent. Skipping it."); continue; }
        } else {
          intents.clear();
          intents.add(new Intent(Intent.ACTION_VIEW));
        }
        if (count >= MAX_SHORTCUTS_PER_ACTIVITY) {
          Log.e(TAG, "More than " + MAX_SHORTCUTS_PER_ACTIVITY + " shortcuts found for " + activity + ". Skipping the rest.");
          return;
        }
        // the flags TaskStackBuilder adds
        intents.get(0).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_TASK_ON_HOME);
        si.setIntents(intents.toArray(new Intent[0]));
        intents.clear();
        if (categories != null) { si.setCategories(categories); categories = null; }
        count++;
        rank++;
        ids.add(si.getId());
        if (si.isEnabled()) {   // a disabled manifest shortcut is published only when pinned (here: never)
          fixUpResources(si);
          out.add(si);
        }
        continue;
      }
      if (type != XmlResourceParser.START_TAG) continue;
      if (depth == 2 && "shortcut".equals(tag)) {
        String id = attrs.getAttributeValue(NS, "shortcutId");
        if (id != null && id.startsWith("@")) { Log.w(TAG, "android:shortcutId must be string literal. activity=" + activity); continue; }
        if (id == null || id.isEmpty()) { Log.w(TAG, "android:shortcutId must be provided. activity=" + activity); continue; }
        int titleResId = attrs.getAttributeResourceValue(NS, "shortcutShortLabel", 0);
        if (titleResId == 0) { Log.w(TAG, "android:shortcutShortLabel must be provided. activity=" + activity); continue; }
        if (ids.contains(id)) { Log.e(TAG, "Duplicate shortcut ID detected. Skipping it."); continue; }
        boolean enabled = attrs.getAttributeBooleanValue(NS, "enabled", true);
        int iconResId = attrs.getAttributeResourceValue(NS, "icon", 0);
        int textResId = attrs.getAttributeResourceValue(NS, "shortcutLongLabel", 0);
        int disabledResId = attrs.getAttributeResourceValue(NS, "shortcutDisabledMessage", 0);
        int flags = (enabled ? ShortcutInfo.FLAG_MANIFEST : ShortcutInfo.FLAG_DISABLED) | ShortcutInfo.FLAG_IMMUTABLE
            | (iconResId != 0 ? ShortcutInfo.FLAG_HAS_ICON_RES : 0);
        current = new ShortcutInfo(android.os.UserHandle.myUserId(), id, pkg(), activity, null, null, titleResId, null, null, textResId,
            null, null, disabledResId, null, null, null, rank, null, System.currentTimeMillis(), flags, iconResId, null, null, null,
            enabled ? ShortcutInfo.DISABLED_REASON_NOT_DISABLED : ShortcutInfo.DISABLED_REASON_BY_APP, null, null, null, null);
        categories = null;
        continue;
      }
      if (depth == 3 && "intent".equals(tag)) {
        if (current == null || !current.isEnabled()) { Log.e(TAG, "Ignoring excessive intent tag."); continue; }
        Intent intent = Intent.parseIntent(res, parser, attrs);
        if (intent.getAction() == null || intent.getAction().isEmpty()) {
          Log.e(TAG, "Shortcut intent action must be provided. activity=" + activity);
          current = null;
          continue;
        }
        intents.add(intent);
        continue;
      }
      if (depth == 3 && "categories".equals(tag)) {
        if (current == null || current.getCategories() != null) continue;
        String name = attrs.getAttributeValue(NS, "name");
        if (name == null || name.isEmpty()) { Log.e(TAG, "Empty category found. activity=" + activity); continue; }
        if (categories == null) categories = new java.util.HashSet<>();
        categories.add(name);
      }
    }
  }

  /** fixUpShortcutResourceNamesAndValues: the resource names and strings of the app's resources */
  private void fixUpResources(ShortcutInfo si) {
    Resources res = context().getResources();
    try { si.lookupAndFillInResourceNames(res); } catch (RuntimeException e) { /* names are optional */ }
    try { si.resolveResourceStrings(res); } catch (RuntimeException e) { Log.w(TAG, "strings", e); }
  }

  // ---------------------------------------------------------------- the service's checks

  private void verifyPackage(ShortcutInfo si) {
    if (si == null) return;
    if (!Objects.equals(pkg(), si.getPackage())) throw new SecurityException("Shortcut package name mismatch");
  }

  private void verifyPackages(List<ShortcutInfo> list) {
    for (ShortcutInfo si : list) verifyPackage(si);
  }

  /** fixUpIncomingShortcutInfo and fillInDefaultActivity on a copy of the app's shortcut */
  private ShortcutInfo incoming(ShortcutInfo in, boolean forUpdate) {
    Objects.requireNonNull(in, "Null shortcut detected");
    if (in.isReturnedByServer()) {
      Log.w(TAG, "Re-publishing ShortcutInfo returned by server is not supported. Some information such as icon may lost from shortcut.");
    }
    ShortcutInfo si = in.clone(0);
    List<ComponentName> mains = mainActivities();
    if (si.getActivity() != null) {
      if (!pkg().equals(si.getActivity().getPackageName())) {
        throw new IllegalStateException("Cannot publish shortcut: activity " + si.getActivity() + " does not belong to package " + si.getPackage());
      }
      if (!mains.contains(si.getActivity())) {
        throw new IllegalStateException("Cannot publish shortcut: activity " + si.getActivity() + " is not main activity");
      }
    }
    if (!forUpdate) {
      if (si.getActivity() == null) {
        if (mains.isEmpty()) throw new IllegalStateException("Launcher activity not found for package " + si.getPackage());
        si.setActivity(mains.get(0));
      }
      si.enforceMandatoryFields(false);
    }
    if (si.getIcon() != null) ShortcutInfo.validateIcon(si.getIcon());
    si.setTimestamp(System.currentTimeMillis());
    Icon icon = si.getIcon();
    if (icon != null && icon.getType() == Icon.TYPE_RESOURCE) {
      si.setIconResourceId(icon.getResId());
      si.addFlags(ShortcutInfo.FLAG_HAS_ICON_RES);
    }
    fixUpResources(si);
    return si;
  }

  private void ensureNotImmutable(String id) {
    ShortcutInfo si = shortcuts().get(id);
    if (si != null && si.isImmutable() && si.isVisibleToPublisher()) {
      throw new IllegalArgumentException("Manifest shortcut ID=" + id + " may not be manipulated via APIs");
    }
  }

  private static final int OPERATION_SET = 0, OPERATION_ADD = 1, OPERATION_UPDATE = 2;

  /** ShortcutPackage.enforceShortcutCountsBeforeOperation: at most 15 manifest and dynamic shortcuts per activity */
  private void enforceCounts(List<ShortcutInfo> newList, int operation) {
    HashMap<ComponentName, Integer> counts = new HashMap<>();
    for (ShortcutInfo si : shortcuts().values()) {
      if (si.isManifestShortcut()) counts.merge(si.getActivity(), 1, Integer::sum);
      else if (si.isDynamic() && operation != OPERATION_SET) counts.merge(si.getActivity(), 1, Integer::sum);
    }
    for (int i = newList.size() - 1; i >= 0; i--) {
      ShortcutInfo n = newList.get(i);
      if (n.getActivity() == null) continue;
      ShortcutInfo original = shortcuts().get(n.getId());
      if (original == null) {
        if (operation == OPERATION_UPDATE) continue;
        counts.merge(n.getActivity(), 1, Integer::sum);
        continue;
      }
      if (original.isFloating() && operation == OPERATION_UPDATE) continue;
      if (operation != OPERATION_SET && !original.isFloating()) counts.merge(original.getActivity(), -1, Integer::sum);
      counts.merge(n.getActivity(), 1, Integer::sum);
    }
    for (int c : counts.values()) {
      if (c > MAX_SHORTCUTS_PER_ACTIVITY) throw new IllegalArgumentException("Max number of dynamic shortcuts exceeded");
    }
  }

  /** ShortcutPackage.adjustRanks: the dynamic shortcuts of each activity ranked 0.. by rank, then the latest change, then order */
  private void adjustRanks() {
    long now = System.currentTimeMillis();
    HashMap<ComponentName, ArrayList<ShortcutInfo>> all = new HashMap<>();
    for (ShortcutInfo si : sShortcuts.values()) {
      if (si.isFloating()) {
        if (si.getRank() != 0) { si.setTimestamp(now); si.setRank(0); }
        continue;
      }
      if (si.isDynamic() || si.isManifestShortcut()) all.computeIfAbsent(si.getActivity(), k -> new ArrayList<>()).add(si);
    }
    for (ArrayList<ShortcutInfo> list : all.values()) {
      Collections.sort(list, (a, b) -> {
        int ret = Integer.compare(a.getRank(), b.getRank());
        if (ret != 0) return ret;
        if (a.isRankChanged() != b.isRankChanged()) return a.isRankChanged() ? -1 : 1;
        ret = Integer.compare(a.getImplicitRank(), b.getImplicitRank());
        if (ret != 0) return ret;
        return a.getId().compareTo(b.getId());
      });
      int rank = 0;
      for (ShortcutInfo si : list) {
        if (si.isManifestShortcut()) continue;
        int thisRank = rank++;
        if (si.getRank() != thisRank) { si.setTimestamp(now); si.setRank(thisRank); }
      }
    }
    for (ShortcutInfo si : sShortcuts.values()) si.clearImplicitRankAndRankChangedFlag();
  }

  /** deleteDynamicWithId: a pinned or cached shortcut stays (no longer dynamic), else it goes */
  private void deleteDynamic(String id) {
    ShortcutInfo si = shortcuts().get(id);
    if (si == null || !si.isDynamic()) return;
    if (si.isPinned() || si.isCached()) si.clearFlags(ShortcutInfo.FLAG_DYNAMIC);
    else shortcuts().remove(id);
  }

  private void changed() {
    adjustRanks();
    save();
  }

  // ---------------------------------------------------------------- the API

  public boolean setDynamicShortcuts(List<ShortcutInfo> shortcutInfoList) {
    Objects.requireNonNull(shortcutInfoList, "shortcutInfoList cannot be null");
    verifyPackages(shortcutInfoList);
    synchronized (sLock) {
      ArrayList<ShortcutInfo> list = new ArrayList<>();
      for (ShortcutInfo si : shortcutInfoList) list.add(incoming(si, false));
      for (ShortcutInfo si : list) ensureNotImmutable(si.getId());
      enforceCounts(list, OPERATION_SET);
      for (String id : new ArrayList<>(shortcuts().keySet())) deleteDynamic(id);
      int implicitRank = 0;
      for (ShortcutInfo si : list) {
        si.setImplicitRank(implicitRank++);
        si.setRankChanged();
        ShortcutInfo old = shortcuts().get(si.getId());
        if (old != null && old.isPinned()) si.addFlags(ShortcutInfo.FLAG_PINNED);
        si.addFlags(ShortcutInfo.FLAG_DYNAMIC);
        shortcuts().put(si.getId(), si);
      }
      changed();
    }
    return true;
  }

  public boolean addDynamicShortcuts(List<ShortcutInfo> shortcutInfoList) {
    Objects.requireNonNull(shortcutInfoList, "shortcutInfoList cannot be null");
    verifyPackages(shortcutInfoList);
    synchronized (sLock) {
      ArrayList<ShortcutInfo> list = new ArrayList<>();
      for (ShortcutInfo si : shortcutInfoList) list.add(incoming(si, false));
      for (ShortcutInfo si : list) ensureNotImmutable(si.getId());
      enforceCounts(list, OPERATION_ADD);
      int implicitRank = 0;
      for (ShortcutInfo si : list) {
        si.setImplicitRank(implicitRank++);
        si.setRankChanged();
        ShortcutInfo old = shortcuts().get(si.getId());
        if (old != null) {
          old.ensureUpdatableWith(si, false);
          if (old.isPinned()) si.addFlags(ShortcutInfo.FLAG_PINNED);
        }
        si.addFlags(ShortcutInfo.FLAG_DYNAMIC);
        shortcuts().put(si.getId(), si);
      }
      changed();
    }
    return true;
  }

  public void pushDynamicShortcut(ShortcutInfo shortcut) {
    Objects.requireNonNull(shortcut, "shortcut cannot be null");
    verifyPackage(shortcut);
    synchronized (sLock) {
      ShortcutInfo si = incoming(shortcut, false);
      ensureNotImmutable(si.getId());
      if (!si.hasRank()) si.setRank(0);   // an unranked shortcut goes on top
      si.setRankChanged();
      if (!si.isEnabled()) throw new IllegalArgumentException("pushDynamicShortcuts() cannot publish disabled shortcuts");
      si.addFlags(ShortcutInfo.FLAG_DYNAMIC);
      ShortcutInfo old = shortcuts().get(si.getId());
      if (old == null || !old.isDynamic()) {
        ArrayList<ShortcutInfo> same = new ArrayList<>();
        for (ShortcutInfo s : shortcuts().values()) {
          if (!s.isFloating() && (s.isDynamic() || s.isManifestShortcut()) && si.getActivity().equals(s.getActivity())) same.add(s);
        }
        if (same.size() == MAX_SHORTCUTS_PER_ACTIVITY) {
          // the lowest ranked dynamic shortcut makes room (manifest shortcuts first, then by rank)
          Collections.sort(same, (a, b) -> a.isManifestShortcut() != b.isManifestShortcut() ? (a.isManifestShortcut() ? -1 : 1)
              : Integer.compare(a.getRank(), b.getRank()));
          ShortcutInfo last = same.get(MAX_SHORTCUTS_PER_ACTIVITY - 1);
          if (last.isManifestShortcut()) {
            Log.e(TAG, "Failed to remove manifest shortcut while pushing dynamic shortcut " + si.getId());
            return;
          }
          deleteDynamic(last.getId());
        }
      }
      if (old != null) {
        old.ensureUpdatableWith(si, false);
        si.addFlags(old.getFlags() & (ShortcutInfo.FLAG_PINNED | ShortcutInfo.FLAG_CACHED_ALL));
      }
      shortcuts().put(si.getId(), si);
      changed();
    }
  }

  public boolean updateShortcuts(List<ShortcutInfo> shortcutInfoList) {
    Objects.requireNonNull(shortcutInfoList, "shortcutInfoList cannot be null");
    verifyPackages(shortcutInfoList);
    synchronized (sLock) {
      ArrayList<ShortcutInfo> list = new ArrayList<>();
      for (ShortcutInfo si : shortcutInfoList) list.add(incoming(si, true));
      for (ShortcutInfo si : list) ensureNotImmutable(si.getId());
      enforceCounts(list, OPERATION_UPDATE);
      for (ShortcutInfo source : list) {
        ShortcutInfo target = shortcuts().get(source.getId());
        if (target == null || !target.isVisibleToPublisher()) continue;
        if (target.isEnabled() != source.isEnabled()) Log.w(TAG, "ShortcutInfo.enabled cannot be changed with updateShortcuts()");
        if (target.isLongLived() != source.isLongLived()) Log.w(TAG, "ShortcutInfo.longLived cannot be changed with updateShortcuts()");
        if (source.hasRank()) {
          target.setRankChanged();
          target.setImplicitRank(source.getImplicitRank());
        }
        target.copyNonNullFieldsFrom(source);
        target.setTimestamp(System.currentTimeMillis());
        fixUpResources(target);
      }
      changed();
    }
    return true;
  }

  public void removeDynamicShortcuts(List<String> shortcutIds) {
    Objects.requireNonNull(shortcutIds, "shortcutIds cannot be null");
    synchronized (sLock) {
      for (String id : shortcutIds) ensureNotImmutable(id);
      for (String id : shortcutIds) deleteDynamic(id);
      changed();
    }
  }

  public void removeAllDynamicShortcuts() {
    synchronized (sLock) {
      for (String id : new ArrayList<>(shortcuts().keySet())) deleteDynamic(id);
      changed();
    }
  }

  public void removeLongLivedShortcuts(List<String> shortcutIds) {
    Objects.requireNonNull(shortcutIds, "shortcutIds cannot be null");
    synchronized (sLock) {
      for (String id : shortcutIds) ensureNotImmutable(id);
      for (String id : shortcutIds) {
        ShortcutInfo si = shortcuts().get(id);
        if (si == null) continue;
        si.clearFlags(ShortcutInfo.FLAG_CACHED_ALL);
        if (si.isDynamic()) deleteDynamic(id);
        else if (!si.isPinned() && !si.isManifestShortcut()) shortcuts().remove(id);
      }
      changed();
    }
  }

  public void disableShortcuts(List<String> shortcutIds) { disable(shortcutIds, null); }

  public void disableShortcuts(List<String> shortcutIds, CharSequence disabledMessage) { disable(shortcutIds, disabledMessage); }

  private void disable(List<String> shortcutIds, CharSequence message) {
    Objects.requireNonNull(shortcutIds, "shortcutIds cannot be null");
    synchronized (sLock) {
      for (String id : shortcutIds) ensureNotImmutable(id);
      for (String id : shortcutIds) {
        ShortcutInfo si = shortcuts().get(id);
        if (si == null || !si.isVisibleToPublisher()) continue;
        deleteDynamic(id);
        si = shortcuts().get(id);
        if (si == null) continue;   // not pinned or cached: gone
        si.setTimestamp(System.currentTimeMillis());
        si.addFlags(ShortcutInfo.FLAG_DISABLED);
        si.setDisabledReason(ShortcutInfo.DISABLED_REASON_BY_APP);
        if (message != null) si.setDisabledMessage(message.toString());
      }
      changed();
    }
  }

  public void enableShortcuts(List<String> shortcutIds) {
    Objects.requireNonNull(shortcutIds, "shortcutIds cannot be null");
    synchronized (sLock) {
      for (String id : shortcutIds) ensureNotImmutable(id);
      for (String id : shortcutIds) {
        ShortcutInfo si = shortcuts().get(id);
        if (si == null || !si.isVisibleToPublisher()) continue;
        si.clearFlags(ShortcutInfo.FLAG_DISABLED);
        si.setDisabledReason(ShortcutInfo.DISABLED_REASON_NOT_DISABLED);
      }
      changed();
    }
  }

  public List<ShortcutInfo> getShortcuts(int matchFlags) {
    int flags = ((matchFlags & FLAG_MATCH_DYNAMIC) != 0 ? ShortcutInfo.FLAG_DYNAMIC : 0)
        | ((matchFlags & FLAG_MATCH_PINNED) != 0 ? ShortcutInfo.FLAG_PINNED : 0)
        | ((matchFlags & FLAG_MATCH_MANIFEST) != 0 ? ShortcutInfo.FLAG_MANIFEST : 0)
        | ((matchFlags & FLAG_MATCH_CACHED) != 0 ? ShortcutInfo.FLAG_CACHED_ALL : 0);
    ArrayList<ShortcutInfo> out = new ArrayList<>();
    synchronized (sLock) {
      for (ShortcutInfo si : shortcuts().values()) {
        if (si.isVisibleToPublisher() && (si.getFlags() & flags) != 0) out.add(si.clone(ShortcutInfo.CLONE_REMOVE_FOR_CREATOR));
      }
    }
    return out;
  }

  public List<ShortcutInfo> getDynamicShortcuts() { return getShortcuts(FLAG_MATCH_DYNAMIC); }

  public List<ShortcutInfo> getManifestShortcuts() { return getShortcuts(FLAG_MATCH_MANIFEST); }

  public List<ShortcutInfo> getPinnedShortcuts() { return getShortcuts(FLAG_MATCH_PINNED); }

  public void reportShortcutUsed(String shortcutId) {
    Objects.requireNonNull(shortcutId, "shortcutId cannot be null");
    synchronized (sLock) {
      if (!shortcuts().containsKey(shortcutId)) Log.w(TAG, "reportShortcutUsed: shortcut " + shortcutId + " not found");
    }
  }

  public int getMaxShortcutCountPerActivity() { return MAX_SHORTCUTS_PER_ACTIVITY; }

  public boolean isRateLimitingActive() { return false; }

  public int getIconMaxWidth() { return iconMax(); }

  public int getIconMaxHeight() { return iconMax(); }

  private int iconMax() {
    return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, MAX_ICON_DIMENSION_DP, context().getResources().getDisplayMetrics());
  }

  /** a launcher that pins shortcuts: none on the page */
  public boolean isRequestPinShortcutSupported() { return false; }

  public boolean requestPinShortcut(ShortcutInfo shortcut, IntentSender resultIntent) {
    Objects.requireNonNull(shortcut, "shortcut cannot be null");
    verifyPackage(shortcut);
    if (!shortcut.isEnabled()) throw new IllegalArgumentException("Shortcut must be enabled");
    if (a2w.ActivityThread.front() == null) {
      throw new IllegalStateException("Calling application must have a foreground activity or a foreground service");
    }
    return false;
  }

  public Intent createShortcutResultIntent(ShortcutInfo shortcut) {
    Objects.requireNonNull(shortcut, "shortcut cannot be null");
    verifyPackage(shortcut);
    return null;   // no launcher accepts the request
  }
}

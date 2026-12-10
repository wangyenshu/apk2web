package android.app;

import a2w.Device;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.Process;
import android.os.UserHandle;
import android.service.notification.Condition;
import android.service.notification.StatusBarNotification;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Notifications on the page: each posted notification is kept (getActiveNotifications) and shown with the browser's
 * Notification API once the user allows it (asked at the first notification). A click sends the content intent (and
 * cancels an auto-cancel notification); closing it sends the delete intent. Channels and groups are kept as the app
 * creates them. Do-not-disturb policy and automatic rules need an access the app does not have, as on a device where
 * the user did not grant it.
 */
public class NotificationManager {
  public static final String ACTION_APP_BLOCK_STATE_CHANGED = "android.app.action.APP_BLOCK_STATE_CHANGED";
  public static final String ACTION_AUTOMATIC_ZEN_RULE = "android.app.action.AUTOMATIC_ZEN_RULE";
  public static final String ACTION_AUTOMATIC_ZEN_RULE_STATUS_CHANGED = "android.app.action.AUTOMATIC_ZEN_RULE_STATUS_CHANGED";
  public static final String ACTION_CONSOLIDATED_NOTIFICATION_POLICY_CHANGED = "android.app.action.CONSOLIDATED_NOTIFICATION_POLICY_CHANGED";
  public static final String ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED = "android.app.action.NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED";
  public static final String ACTION_NOTIFICATION_CHANNEL_GROUP_BLOCK_STATE_CHANGED = "android.app.action.NOTIFICATION_CHANNEL_GROUP_BLOCK_STATE_CHANGED";
  public static final String ACTION_NOTIFICATION_POLICY_CHANGED = "android.app.action.NOTIFICATION_POLICY_CHANGED";
  public static final String EXTRA_AUTOMATIC_RULE_ID = "android.app.extra.AUTOMATIC_RULE_ID";
  public static final String EXTRA_AUTOMATIC_ZEN_RULE_ID = "android.app.extra.AUTOMATIC_ZEN_RULE_ID";
  public static final String EXTRA_AUTOMATIC_ZEN_RULE_STATUS = "android.app.extra.AUTOMATIC_ZEN_RULE_STATUS";
  public static final String EXTRA_BLOCKED_STATE = "android.app.extra.BLOCKED_STATE";
  public static final String EXTRA_NOTIFICATION_CHANNEL_GROUP_ID = "android.app.extra.NOTIFICATION_CHANNEL_GROUP_ID";
  public static final String EXTRA_NOTIFICATION_CHANNEL_ID = "android.app.extra.NOTIFICATION_CHANNEL_ID";
  public static final String EXTRA_NOTIFICATION_POLICY = "android.app.extra.NOTIFICATION_POLICY";
  public static final String META_DATA_AUTOMATIC_RULE_TYPE = "android.service.zen.automatic.ruleType";
  public static final String META_DATA_RULE_INSTANCE_LIMIT = "android.service.zen.automatic.ruleInstanceLimit";
  public static final int IMPORTANCE_UNSPECIFIED = -1000, IMPORTANCE_NONE = 0, IMPORTANCE_MIN = 1, IMPORTANCE_LOW = 2, IMPORTANCE_DEFAULT = 3,
      IMPORTANCE_HIGH = 4, IMPORTANCE_MAX = 5;
  public static final int INTERRUPTION_FILTER_UNKNOWN = 0, INTERRUPTION_FILTER_ALL = 1, INTERRUPTION_FILTER_PRIORITY = 2,
      INTERRUPTION_FILTER_NONE = 3, INTERRUPTION_FILTER_ALARMS = 4;
  /** @hide */
  public static final int VISIBILITY_NO_OVERRIDE = -1000;
  public static final int BUBBLE_PREFERENCE_NONE = 0, BUBBLE_PREFERENCE_ALL = 1, BUBBLE_PREFERENCE_SELECTED = 2;
  public static final int AUTOMATIC_RULE_STATUS_UNKNOWN = -1, AUTOMATIC_RULE_STATUS_ENABLED = 1, AUTOMATIC_RULE_STATUS_DISABLED = 2,
      AUTOMATIC_RULE_STATUS_REMOVED = 3, AUTOMATIC_RULE_STATUS_ACTIVATED = 4, AUTOMATIC_RULE_STATUS_DEACTIVATED = 5;
  public static final String ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED = "android.app.action.NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED",
      ACTION_INTERRUPTION_FILTER_CHANGED = "android.app.action.INTERRUPTION_FILTER_CHANGED";
  private static final String TAG = "NotificationManager";

  private static final class Posted {
    final String tag;
    final int id;
    final Notification n;
    final long postTime;
    Posted(String tag, int id, Notification n, long postTime) { this.tag = tag; this.id = id; this.n = n; this.postTime = postTime; }
  }
  private static final LinkedHashMap<String, Posted> sActive = new LinkedHashMap<>();
  private static final LinkedHashMap<String, NotificationChannel> sChannels = new LinkedHashMap<>();
  private static final LinkedHashMap<String, NotificationChannelGroup> sGroups = new LinkedHashMap<>();
  private static String sDelegate;
  private static Handler sMain;
  private final Context mContext;

  /** not part of the API */
  public NotificationManager(Context context) { mContext = context; }
  /** not part of the API */
  public NotificationManager() { this(null); }

  private Context context() {
    Context c = mContext != null ? mContext : a2w.ActivityThread.application();
    return c != null ? c : a2w.ActivityThread.baseContext();
  }
  private String pkg() { Context c = context(); return c != null ? c.getPackageName() : "android"; }
  private static String key(String tag, int id) { return (tag == null ? "" : tag) + ":" + id; }
  /** (runtime) the key onPageEvent takes for a notification */
  public static String a2w$key(String tag, int id) { return key(tag, id); }
  private static Handler main() { if (sMain == null) sMain = new Handler(Looper.getMainLooper()); return sMain; }

  // ------------------------------------------------------------ posting
  public void notify(int id, Notification notification) { notify(null, id, notification); }
  public void notify(String tag, int id, Notification notification) {
    if (notification == null) throw new IllegalArgumentException("notification cannot be null");
    if (notification.getSmallIcon() == null && notification.icon == 0) throw new IllegalArgumentException("Invalid notification (no valid small icon): " + notification);
    String k = key(tag, id);
    boolean update = sActive.containsKey(k);
    NotificationChannel ch = notification.getChannelId() == null ? null : sChannels.get(notification.getChannelId());
    if (ch == null && a2w.Res.targetSdk() >= 26) {
      android.util.Log.e(TAG, "No Channel found for pkg=" + pkg() + ", channelId=" + notification.getChannelId() + ", id=" + id + ", tag=" + tag);
      return;   // the platform drops it (and shows a toast to developers)
    }
    Posted posted = new Posted(tag, id, notification.clone(), System.currentTimeMillis());
    sActive.put(k, posted);
    if (ch != null && ch.getImportance() == IMPORTANCE_NONE) return;
    show(k, notification, update);
    a2w.NotificationListeners.posted(sbn(posted), update);
    a2w.Shade.refresh();
    long timeout = notification.getTimeoutAfter();
    if (timeout > 0) main().postDelayed(() -> { Posted p = sActive.get(k); if (p != null && p.n.getTimeoutAfter() == timeout) remove(k, REASON_TIMEOUT); }, timeout);
  }
  public void notifyAsPackage(String targetPackage, String tag, int id, Notification notification) {
    if (!pkg().equals(targetPackage)) throw new SecurityException("Caller " + pkg() + " cannot post on behalf of " + targetPackage);
    notify(tag, id, notification);
  }
  public boolean canNotifyAsPackage(String pkg) { return pkg().equals(pkg); }
  public void cancel(int id) { cancel(null, id); }
  public void cancel(String tag, int id) { remove(key(tag, id), REASON_APP_CANCEL); }
  public void cancelAsPackage(String targetPackage, String tag, int id) {
    if (!pkg().equals(targetPackage)) throw new SecurityException("Caller " + pkg() + " cannot cancel on behalf of " + targetPackage);
    cancel(tag, id);
  }
  public void cancelAll() {
    for (String k : new ArrayList<>(sActive.keySet())) remove(k, REASON_APP_CANCEL_ALL);
  }

  // ------------------------------------------------------------ the system's side: removal reasons, listeners
  // (NotificationListenerService.REASON_*)
  private static final int REASON_CLICK = 1, REASON_CANCEL = 2, REASON_APP_CANCEL = 8, REASON_APP_CANCEL_ALL = 9, REASON_TIMEOUT = 19;
  /** removes an active notification and tells the listeners why */
  private static boolean remove(String k, int reason) {
    Posted p = sActive.remove(k);
    if (p == null) return false;
    Device.notificationClose(k);
    a2w.NotificationListeners.removed(sbn(p), reason);
    a2w.Shade.refresh();
    return true;
  }
  private static String sPkg() {
    Context c = a2w.ActivityThread.application();
    if (c == null) c = a2w.ActivityThread.baseContext();
    return c != null ? c.getPackageName() : "android";
  }
  private static StatusBarNotification sbn(Posted p) {
    int uid = Process.myUid();
    String pkg = sPkg();
    return new StatusBarNotification(pkg, pkg, p.id, p.tag, uid, Process.myPid(), p.n.clone(), UserHandle.getUserHandleForUid(uid), null, p.postTime);
  }
  /** @hide the active notifications, oldest first (the system's listeners see them: a2w.NotificationListeners) */
  public static List<StatusBarNotification> a2w$active() {
    ArrayList<StatusBarNotification> l = new ArrayList<>();
    for (Posted p : sActive.values()) l.add(sbn(p));
    return l;
  }
  /** @hide a notification's channel (null: none, or a notification without one) */
  public static NotificationChannel a2w$channel(Notification n) { return n.getChannelId() == null ? null : sChannels.get(n.getChannelId()); }
  /**
   * @hide a cancellation by the system or a listener: the notification with the key, unless it has one of the
   * flags; whether it was removed
   */
  public static boolean a2w$cancel(String sbnKey, int mustNotHaveFlags, int reason) {
    for (java.util.Map.Entry<String, Posted> e : new ArrayList<>(sActive.entrySet())) {
      if (!sbn(e.getValue()).getKey().equals(sbnKey)) continue;
      if ((e.getValue().n.flags & mustNotHaveFlags) != 0) return false;
      return remove(e.getKey(), reason);
    }
    return false;
  }
  /** @hide a snoozed notification posted again */
  public static void a2w$repost(StatusBarNotification sbn) {
    new NotificationManager(null).notify(sbn.getTag(), sbn.getId(), sbn.getNotification());
  }
  public StatusBarNotification[] getActiveNotifications() {
    ArrayList<StatusBarNotification> l = new ArrayList<>();
    int uid = Process.myUid();
    for (Posted p : sActive.values()) {
      l.add(new StatusBarNotification(pkg(), pkg(), p.id, p.tag, uid, Process.myPid(), p.n.clone(), UserHandle.getUserHandleForUid(uid), null, p.postTime));
    }
    return l.toArray(new StatusBarNotification[0]);
  }

  /** the page's notification: title and text from the extras, an icon from the large or small icon */
  private void show(String k, Notification n, boolean update) {
    String perm = Device.notificationPermission();
    if ("default".equals(perm)) Device.notificationRequest();
    if (!"granted".equals(perm) && !"default".equals(perm)) return;
    Bundle x = n.extras;
    CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE), text = x.getCharSequence(Notification.EXTRA_BIG_TEXT);
    if (text == null) text = x.getCharSequence(Notification.EXTRA_TEXT);
    if (title == null) title = n.tickerText;
    String body = text == null ? "" : text.toString();
    CharSequence[] lines = x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
    if (lines != null && lines.length > 0) {
      StringBuilder b = new StringBuilder(body);
      for (CharSequence l : lines) b.append(b.length() > 0 ? "\n" : "").append(l);
      body = b.toString();
    }
    boolean silent = update && (n.flags & Notification.FLAG_ONLY_ALERT_ONCE) != 0;
    boolean sticky = (n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR)) != 0;
    Device.notificationShow(k, title == null ? "" : title.toString(), body, iconUrl(n), silent, sticky);
  }
  private String iconUrl(Notification n) {
    try {
      Context c = context();
      Bitmap bmp = null;
      Icon large = n.getLargeIcon();
      if (large != null && large.getType() == Icon.TYPE_BITMAP) bmp = large.getBitmap();
      else if (n.largeIcon != null) bmp = n.largeIcon;
      if (bmp == null && c != null) {
        Icon small = n.getSmallIcon();
        Drawable d = small != null ? small.loadDrawable(c) : n.icon != 0 ? c.getResources().getDrawable(n.icon) : null;
        if (d == null) return "";
        bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        d.setBounds(0, 0, 96, 96);
        if (n.color != Notification.COLOR_DEFAULT) d.setTint(n.color);
        d.draw(cv);
      }
      if (bmp == null) return "";
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
      return "data:image/png;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP);
    } catch (RuntimeException e) {
      return "";
    }
  }
  // ------------------------------------------------------------ the system's own notifications (DownloadProvider's)
  private static final LinkedHashMap<String, Runnable[]> sSystem = new LinkedHashMap<>();   // key -> {click, close}
  /**
   * @hide a notification of a system component (not the app's: not in getActiveNotifications, no channel); the
   * page shows it when the user allowed notifications. click and close run on the main thread.
   */
  public static void showSystem(String key, String title, String text, boolean ongoing, boolean silent, Runnable click, Runnable close) {
    String k = "system:" + key;
    sSystem.put(k, new Runnable[] {click, close});
    String perm = Device.notificationPermission();
    if ("default".equals(perm)) Device.notificationRequest();
    if (!"granted".equals(perm) && !"default".equals(perm)) return;
    Device.notificationShow(k, title, text, "", silent, ongoing);
  }
  /** @hide */
  public static void cancelSystem(String key) {
    String k = "system:" + key;
    if (sSystem.remove(k) != null) Device.notificationClose(k);
  }

  /** a click (0) or a close (1) of a page notification, on the main thread */
  public static void onPageEvent(String k, int event) {
    Runnable[] sys = sSystem.get(k);
    if (sys != null) {
      sSystem.remove(k);
      if (event == 0) Device.notificationClose(k);
      Runnable r = sys[event == 0 ? 0 : 1];
      if (r != null) { try { r.run(); } catch (RuntimeException e) { android.util.Log.w(TAG, "system notification: " + e); } }
      return;
    }
    Posted p = sActive.get(k);
    if (p == null) return;
    Context c = a2w.ActivityThread.application();
    try {
      if (event == 0) {
        if ((p.n.flags & Notification.FLAG_AUTO_CANCEL) != 0) remove(k, REASON_CLICK);
        if (p.n.contentIntent != null) p.n.contentIntent.send(c, 0, null);
      } else if ((p.n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR)) == 0) {
        remove(k, REASON_CANCEL);
        if (p.n.deleteIntent != null) p.n.deleteIntent.send(c, 0, null);
      }
    } catch (PendingIntent.CanceledException e) {
      android.util.Log.w(TAG, "notification intent canceled: " + e);
    }
  }

  // ------------------------------------------------------------ channels
  public void createNotificationChannel(NotificationChannel channel) { createNotificationChannels(Collections.singletonList(channel)); }
  /** a new channel is kept as given; an existing one takes the new name, description, group and a lower importance */
  public void createNotificationChannels(List<NotificationChannel> channels) {
    for (NotificationChannel c : channels) {
      if (c == null || c.getId() == null) throw new IllegalArgumentException("Channel id must not be null");
      int imp = c.getImportance();
      if (imp < IMPORTANCE_NONE || imp > IMPORTANCE_MAX) throw new IllegalArgumentException("Invalid importance level");
      if (c.getGroup() != null && !sGroups.containsKey(c.getGroup())) throw new IllegalArgumentException("NotificationChannelGroup doesn't exist");
      NotificationChannel old = sChannels.get(c.getId());
      if (old == null) {
        sChannels.put(c.getId(), c);
        continue;
      }
      old.setName(c.getName());
      old.setDescription(c.getDescription());
      if (c.getGroup() != null) old.setGroup(c.getGroup());
      if (imp < old.getImportance()) old.setImportance(imp);
    }
  }
  public NotificationChannel getNotificationChannel(String channelId) { return sChannels.get(channelId); }
  public NotificationChannel getNotificationChannel(String channelId, String conversationId) {
    for (NotificationChannel c : sChannels.values()) if (channelId.equals(c.getParentChannelId()) && conversationId.equals(c.getConversationId())) return c;
    return sChannels.get(channelId);
  }
  public List<NotificationChannel> getNotificationChannels() { return new ArrayList<>(sChannels.values()); }
  public void deleteNotificationChannel(String channelId) {
    if (NotificationChannel.DEFAULT_CHANNEL_ID.equals(channelId)) throw new IllegalArgumentException("Cannot delete default channel");
    sChannels.remove(channelId);
    for (Map.Entry<String, Posted> e : new ArrayList<>(sActive.entrySet())) {
      if (channelId.equals(e.getValue().n.getChannelId())) cancel(e.getValue().tag, e.getValue().id);
    }
  }
  public void createNotificationChannelGroup(NotificationChannelGroup group) { createNotificationChannelGroups(Collections.singletonList(group)); }
  public void createNotificationChannelGroups(List<NotificationChannelGroup> groups) {
    for (NotificationChannelGroup g : groups) {
      NotificationChannelGroup old = sGroups.get(g.getId());
      if (old != null) {
        if (g.getDescription() != null) old.setDescription(g.getDescription());
        NotificationChannelGroup renamed = new NotificationChannelGroup(g.getId(), g.getName());
        renamed.setDescription(old.getDescription());
        sGroups.put(g.getId(), renamed);
      } else {
        sGroups.put(g.getId(), g);
      }
    }
  }
  public NotificationChannelGroup getNotificationChannelGroup(String channelGroupId) {
    NotificationChannelGroup g = sGroups.get(channelGroupId);
    return g == null ? null : withChannels(g);
  }
  public List<NotificationChannelGroup> getNotificationChannelGroups() {
    ArrayList<NotificationChannelGroup> l = new ArrayList<>();
    for (NotificationChannelGroup g : sGroups.values()) l.add(withChannels(g));
    return l;
  }
  private static NotificationChannelGroup withChannels(NotificationChannelGroup g) {
    NotificationChannelGroup c = g.clone();
    ArrayList<NotificationChannel> chs = new ArrayList<>();
    for (NotificationChannel ch : sChannels.values()) if (g.getId().equals(ch.getGroup())) chs.add(ch);
    c.getChannels().clear();
    c.getChannels().addAll(chs);
    return c;
  }
  public void deleteNotificationChannelGroup(String groupId) {
    sGroups.remove(groupId);
    for (NotificationChannel c : new ArrayList<>(sChannels.values())) if (groupId.equals(c.getGroup())) deleteNotificationChannel(c.getId());
  }

  // ------------------------------------------------------------ the user's settings (the browser's permission)
  public boolean areNotificationsEnabled() { return !"denied".equals(Device.notificationPermission()); }
  public int getImportance() { return areNotificationsEnabled() ? IMPORTANCE_DEFAULT : IMPORTANCE_NONE; }
  public boolean areNotificationsPaused() { return false; }
  @Deprecated public boolean areBubblesAllowed() { return false; }
  public boolean areBubblesEnabled() { return false; }
  public int getBubblePreference() { return BUBBLE_PREFERENCE_NONE; }
  public boolean canUseFullScreenIntent() { return true; }
  public boolean shouldHideSilentStatusBarIcons() { return false; }
  public void setNotificationDelegate(String delegate) { sDelegate = delegate; }
  public String getNotificationDelegate() { return sDelegate; }
  /** the user's grant in Settings' notification access screen (the app's own listeners) */
  public boolean isNotificationListenerAccessGranted(ComponentName listener) { return a2w.NotificationListeners.isGranted(listener); }
  public boolean matchesCallFilter(Uri uri) { return true; }

  // ------------------------------------------------------------ do not disturb: the app has no policy access
  public boolean isNotificationPolicyAccessGranted() { return false; }
  /** do not disturb as a listener with notification access set it (NotificationListenerService.requestInterruptionFilter) */
  public int getCurrentInterruptionFilter() { return a2w.NotificationListeners.interruptionFilter(); }
  private static SecurityException noAccess() { return new SecurityException("Notification policy access denied"); }
  public void setInterruptionFilter(int interruptionFilter) { throw noAccess(); }
  public Policy getNotificationPolicy() { return new Policy(0, Policy.PRIORITY_SENDERS_ANY, Policy.PRIORITY_SENDERS_ANY); }
  public Policy getConsolidatedNotificationPolicy() { return getNotificationPolicy(); }
  public void setNotificationPolicy(Policy policy) { throw noAccess(); }
  public Map<String, AutomaticZenRule> getAutomaticZenRules() { return new LinkedHashMap<>(); }
  public AutomaticZenRule getAutomaticZenRule(String id) { return null; }
  public String addAutomaticZenRule(AutomaticZenRule automaticZenRule) { throw noAccess(); }
  public boolean updateAutomaticZenRule(String id, AutomaticZenRule automaticZenRule) { throw noAccess(); }
  public boolean removeAutomaticZenRule(String id) { throw noAccess(); }
  public void setAutomaticZenRuleState(String id, Condition condition) { throw noAccess(); }
  public int getAutomaticZenRuleState(String id) { return AUTOMATIC_RULE_STATUS_UNKNOWN; }
  public boolean areAutomaticZenRulesUserManaged() { return false; }

  /** what do-not-disturb lets through */
  public static class Policy implements Parcelable {
    public static final int PRIORITY_CATEGORY_REMINDERS = 1, PRIORITY_CATEGORY_EVENTS = 2, PRIORITY_CATEGORY_MESSAGES = 4,
        PRIORITY_CATEGORY_CALLS = 8, PRIORITY_CATEGORY_REPEAT_CALLERS = 16, PRIORITY_CATEGORY_ALARMS = 32, PRIORITY_CATEGORY_MEDIA = 64,
        PRIORITY_CATEGORY_SYSTEM = 128, PRIORITY_CATEGORY_CONVERSATIONS = 256;
    public static final int PRIORITY_SENDERS_ANY = 0, PRIORITY_SENDERS_CONTACTS = 1, PRIORITY_SENDERS_STARRED = 2;
    public static final int CONVERSATION_SENDERS_ANYONE = 1, CONVERSATION_SENDERS_IMPORTANT = 2, CONVERSATION_SENDERS_NONE = 3;
    public static final int SUPPRESSED_EFFECT_SCREEN_OFF = 1, SUPPRESSED_EFFECT_SCREEN_ON = 2, SUPPRESSED_EFFECT_FULL_SCREEN_INTENT = 4,
        SUPPRESSED_EFFECT_LIGHTS = 8, SUPPRESSED_EFFECT_PEEK = 16, SUPPRESSED_EFFECT_STATUS_BAR = 32, SUPPRESSED_EFFECT_BADGE = 64,
        SUPPRESSED_EFFECT_AMBIENT = 128, SUPPRESSED_EFFECT_NOTIFICATION_LIST = 256;
    static final int SUPPRESSED_EFFECTS_UNSET = -1, CONVERSATION_SENDERS_UNSET = -1;
    public final int priorityCategories, priorityCallSenders, priorityMessageSenders, suppressedVisualEffects, priorityConversationSenders;

    public Policy(int priorityCategories, int priorityCallSenders, int priorityMessageSenders) {
      this(priorityCategories, priorityCallSenders, priorityMessageSenders, SUPPRESSED_EFFECTS_UNSET, CONVERSATION_SENDERS_UNSET);
    }
    public Policy(int priorityCategories, int priorityCallSenders, int priorityMessageSenders, int suppressedVisualEffects) {
      this(priorityCategories, priorityCallSenders, priorityMessageSenders, suppressedVisualEffects, CONVERSATION_SENDERS_UNSET);
    }
    public Policy(int priorityCategories, int priorityCallSenders, int priorityMessageSenders, int suppressedVisualEffects,
        int priorityConversationSenders) {
      this.priorityCategories = priorityCategories;
      this.priorityCallSenders = priorityCallSenders;
      this.priorityMessageSenders = priorityMessageSenders;
      this.suppressedVisualEffects = suppressedVisualEffects;
      this.priorityConversationSenders = priorityConversationSenders;
    }
    @Override public int hashCode() {
      return java.util.Objects.hash(priorityCategories, priorityCallSenders, priorityMessageSenders, suppressedVisualEffects, priorityConversationSenders);
    }
    @Override public boolean equals(Object o) {
      if (!(o instanceof Policy)) return false;
      if (o == this) return true;
      Policy p = (Policy) o;
      return p.priorityCategories == priorityCategories && p.priorityCallSenders == priorityCallSenders
          && p.priorityMessageSenders == priorityMessageSenders && p.suppressedVisualEffects == suppressedVisualEffects
          && p.priorityConversationSenders == priorityConversationSenders;
    }
    @Override public String toString() {
      return "NotificationManager.Policy[priorityCategories=" + priorityCategoriesToString(priorityCategories) + ",priorityCallSenders="
          + prioritySendersToString(priorityCallSenders) + ",priorityMessageSenders=" + prioritySendersToString(priorityMessageSenders)
          + ",priorityConvSenders=" + priorityConversationSenders + ",suppressedVisualEffects=" + suppressedEffectsToString(suppressedVisualEffects) + "]";
    }
    private static String flags(int bits, String[] names) {
      if (bits == 0) return "";
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < names.length; i++) {
        if ((bits & (1 << i)) == 0) continue;
        if (sb.length() > 0) sb.append(',');
        sb.append(names[i]);
        bits &= ~(1 << i);
      }
      if (bits != 0) sb.append(sb.length() > 0 ? "," : "").append("UNKNOWN_").append(bits);
      return sb.toString();
    }
    public static String suppressedEffectsToString(int effects) {
      if (effects <= 0) return "";
      return flags(effects, new String[] {"SUPPRESSED_EFFECT_SCREEN_OFF", "SUPPRESSED_EFFECT_SCREEN_ON", "SUPPRESSED_EFFECT_FULL_SCREEN_INTENT",
          "SUPPRESSED_EFFECT_LIGHTS", "SUPPRESSED_EFFECT_PEEK", "SUPPRESSED_EFFECT_STATUS_BAR", "SUPPRESSED_EFFECT_BADGE", "SUPPRESSED_EFFECT_AMBIENT",
          "SUPPRESSED_EFFECT_NOTIFICATION_LIST"});
    }
    public static String priorityCategoriesToString(int priorityCategories) {
      return flags(priorityCategories, new String[] {"PRIORITY_CATEGORY_REMINDERS", "PRIORITY_CATEGORY_EVENTS", "PRIORITY_CATEGORY_MESSAGES",
          "PRIORITY_CATEGORY_CALLS", "PRIORITY_CATEGORY_REPEAT_CALLERS", "PRIORITY_CATEGORY_ALARMS", "PRIORITY_CATEGORY_MEDIA",
          "PRIORITY_CATEGORY_SYSTEM", "PRIORITY_CATEGORY_CONVERSATIONS"});
    }
    public static String prioritySendersToString(int prioritySenders) {
      switch (prioritySenders) {
        case PRIORITY_SENDERS_ANY: return "PRIORITY_SENDERS_ANY";
        case PRIORITY_SENDERS_CONTACTS: return "PRIORITY_SENDERS_CONTACTS";
        case PRIORITY_SENDERS_STARRED: return "PRIORITY_SENDERS_STARRED";
        default: return "PRIORITY_SENDERS_UNKNOWN_" + prioritySenders;
      }
    }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) {
      dest.writeInt(priorityCategories);
      dest.writeInt(priorityCallSenders);
      dest.writeInt(priorityMessageSenders);
      dest.writeInt(suppressedVisualEffects);
      dest.writeInt(priorityConversationSenders);
    }
    public static final Parcelable.Creator<Policy> CREATOR = new Parcelable.Creator<Policy>() {
      @Override public Policy createFromParcel(Parcel in) { return new Policy(in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt()); }
      @Override public Policy[] newArray(int size) { return new Policy[size]; }
    };
  }
}

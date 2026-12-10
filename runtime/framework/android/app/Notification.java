package android.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.session.MediaSession;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.Pair;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A notification, as the platform builds it: the builder writes its fields and the extras (android.title,
 * android.text, ...) that NotificationManager, listeners and AndroidX read back; styles add theirs at build time.
 * NotificationManager shows it with the page's Notification API. No system templates: the create*View methods return
 * the custom views (null without them).
 */
public class Notification implements Parcelable, Cloneable {
  public static final String EXTRA_AUDIO_CONTENTS_URI = "android.audioContents";
  public static final String EXTRA_REMOTE_INPUT_DRAFT = "android.remoteInputDraft";
  public static final int DEFAULT_ALL = -1, DEFAULT_SOUND = 1, DEFAULT_VIBRATE = 2, DEFAULT_LIGHTS = 4;
  public static final int FLAG_SHOW_LIGHTS = 1, FLAG_ONGOING_EVENT = 2, FLAG_INSISTENT = 4, FLAG_ONLY_ALERT_ONCE = 8, FLAG_AUTO_CANCEL = 16,
      FLAG_NO_CLEAR = 32, FLAG_FOREGROUND_SERVICE = 64, FLAG_HIGH_PRIORITY = 128, FLAG_LOCAL_ONLY = 256, FLAG_GROUP_SUMMARY = 512, FLAG_BUBBLE = 4096;
  public static final int PRIORITY_MIN = -2, PRIORITY_LOW = -1, PRIORITY_DEFAULT = 0, PRIORITY_HIGH = 1, PRIORITY_MAX = 2;
  public static final int VISIBILITY_PUBLIC = 1, VISIBILITY_PRIVATE = 0, VISIBILITY_SECRET = -1;
  public static final int COLOR_DEFAULT = 0, STREAM_DEFAULT = -1;
  public static final int BADGE_ICON_NONE = 0, BADGE_ICON_SMALL = 1, BADGE_ICON_LARGE = 2;
  public static final int GROUP_ALERT_ALL = 0, GROUP_ALERT_SUMMARY = 1, GROUP_ALERT_CHILDREN = 2;
  public static final int FOREGROUND_SERVICE_DEFAULT = 0, FOREGROUND_SERVICE_IMMEDIATE = 1, FOREGROUND_SERVICE_DEFERRED = 2;
  public static final String CATEGORY_CALL = "call", CATEGORY_NAVIGATION = "navigation", CATEGORY_MESSAGE = "msg", CATEGORY_EMAIL = "email",
      CATEGORY_EVENT = "event", CATEGORY_PROMO = "promo", CATEGORY_ALARM = "alarm", CATEGORY_PROGRESS = "progress", CATEGORY_SOCIAL = "social",
      CATEGORY_ERROR = "err", CATEGORY_TRANSPORT = "transport", CATEGORY_SYSTEM = "sys", CATEGORY_SERVICE = "service", CATEGORY_REMINDER = "reminder",
      CATEGORY_RECOMMENDATION = "recommendation", CATEGORY_STATUS = "status", CATEGORY_WORKOUT = "workout", CATEGORY_LOCATION_SHARING = "location_sharing",
      CATEGORY_STOPWATCH = "stopwatch", CATEGORY_MISSED_CALL = "missed_call", CATEGORY_VOICEMAIL = "voicemail";
  public static final String EXTRA_TITLE = "android.title", EXTRA_TITLE_BIG = "android.title.big", EXTRA_TEXT = "android.text",
      EXTRA_SUB_TEXT = "android.subText", EXTRA_REMOTE_INPUT_HISTORY = "android.remoteInputHistory", EXTRA_INFO_TEXT = "android.infoText",
      EXTRA_SUMMARY_TEXT = "android.summaryText", EXTRA_BIG_TEXT = "android.bigText", EXTRA_SMALL_ICON = "android.icon",
      EXTRA_LARGE_ICON = "android.largeIcon", EXTRA_LARGE_ICON_BIG = "android.largeIcon.big", EXTRA_PROGRESS = "android.progress",
      EXTRA_PROGRESS_MAX = "android.progressMax", EXTRA_PROGRESS_INDETERMINATE = "android.progressIndeterminate",
      EXTRA_SHOW_CHRONOMETER = "android.showChronometer", EXTRA_CHRONOMETER_COUNT_DOWN = "android.chronometerCountDown",
      EXTRA_COLORIZED = "android.colorized", EXTRA_SHOW_WHEN = "android.showWhen", EXTRA_PICTURE = "android.picture",
      EXTRA_PICTURE_ICON = "android.pictureIcon", EXTRA_PICTURE_CONTENT_DESCRIPTION = "android.pictureContentDescription",
      EXTRA_SHOW_BIG_PICTURE_WHEN_COLLAPSED = "android.showBigPictureWhenCollapsed", EXTRA_TEXT_LINES = "android.textLines",
      EXTRA_TEMPLATE = "android.template", EXTRA_PEOPLE = "android.people", EXTRA_PEOPLE_LIST = "android.people.list",
      EXTRA_BACKGROUND_IMAGE_URI = "android.backgroundImageUri", EXTRA_MEDIA_SESSION = "android.mediaSession",
      EXTRA_COMPACT_ACTIONS = "android.compactActions", EXTRA_SELF_DISPLAY_NAME = "android.selfDisplayName",
      EXTRA_MESSAGING_PERSON = "android.messagingUser", EXTRA_CONVERSATION_TITLE = "android.conversationTitle", EXTRA_MESSAGES = "android.messages",
      EXTRA_HISTORIC_MESSAGES = "android.messages.historic", EXTRA_IS_GROUP_CONVERSATION = "android.isGroupConversation",
      EXTRA_CALL_TYPE = "android.callType", EXTRA_CALL_IS_VIDEO = "android.callIsVideo", EXTRA_CALL_PERSON = "android.callPerson",
      EXTRA_VERIFICATION_ICON = "android.verificationIcon", EXTRA_VERIFICATION_TEXT = "android.verificationText",
      EXTRA_ANSWER_INTENT = "android.answerIntent", EXTRA_DECLINE_INTENT = "android.declineIntent", EXTRA_HANG_UP_INTENT = "android.hangUpIntent",
      EXTRA_ANSWER_COLOR = "android.answerColor", EXTRA_DECLINE_COLOR = "android.declineColor",
      EXTRA_MEDIA_REMOTE_DEVICE = "android.mediaRemoteDevice", EXTRA_MEDIA_REMOTE_ICON = "android.mediaRemoteIcon",
      EXTRA_MEDIA_REMOTE_INTENT = "android.mediaRemoteIntent", EXTRA_NOTIFICATION_ID = "android.intent.extra.NOTIFICATION_ID",
      EXTRA_NOTIFICATION_TAG = "android.intent.extra.NOTIFICATION_TAG", EXTRA_CHANNEL_ID = "android.intent.extra.CHANNEL_ID",
      EXTRA_CHANNEL_GROUP_ID = "android.intent.extra.CHANNEL_GROUP_ID", INTENT_CATEGORY_NOTIFICATION_PREFERENCES = "android.intent.category.NOTIFICATION_PREFERENCES";
  public static final AudioAttributes AUDIO_ATTRIBUTES_DEFAULT = new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .setUsage(AudioAttributes.USAGE_NOTIFICATION).build();

  public long when;
  public int icon, iconLevel, number, defaults, flags, ledARGB, ledOnMS, ledOffMS, priority;
  @Deprecated public int audioStreamType = STREAM_DEFAULT;
  public PendingIntent contentIntent, deleteIntent, fullScreenIntent;
  public CharSequence tickerText;
  @Deprecated public RemoteViews tickerView, contentView, bigContentView, headsUpContentView;
  @Deprecated public Bitmap largeIcon;
  public Uri sound;
  @Deprecated public AudioAttributes audioAttributes = AUDIO_ATTRIBUTES_DEFAULT;
  public long[] vibrate;
  public String category;
  public Bundle extras = new Bundle();
  public Action[] actions;
  public int color = COLOR_DEFAULT;
  public int visibility;
  public Notification publicVersion;
  // the API 20+ state without public fields
  String mGroupKey, mSortKey, mChannelId, mShortcutId, mSettingsText;
  long mTimeout;
  int mBadgeIcon, mGroupAlertBehavior, mFgsDeferBehavior;
  Icon mSmallIcon, mLargeIcon;
  android.content.LocusId mLocusId;
  BubbleMetadata mBubbleMetadata;
  boolean mAllowSystemGeneratedContextualActions = true;

  public Notification() {
    when = System.currentTimeMillis();
    priority = PRIORITY_DEFAULT;
  }
  @Deprecated public Notification(int icon, CharSequence tickerText, long when) {
    this.icon = icon;
    this.tickerText = tickerText;
    this.when = when;
    if (icon != 0) mSmallIcon = Icon.createWithResource("", icon);
  }
  public Notification(Parcel p) { readFromParcel(p); }

  @Deprecated public void setLatestEventInfo(Context context, CharSequence contentTitle, CharSequence contentText, PendingIntent contentIntent) {
    if (contentTitle != null) extras.putCharSequence(EXTRA_TITLE, contentTitle);
    if (contentText != null) extras.putCharSequence(EXTRA_TEXT, contentText);
    this.contentIntent = contentIntent;
  }

  public String getChannelId() { return mChannelId; }
  public long getTimeoutAfter() { return mTimeout; }
  public String getGroup() { return mGroupKey; }
  public String getSortKey() { return mSortKey; }
  public String getShortcutId() { return mShortcutId; }
  public CharSequence getSettingsText() { return mSettingsText; }
  public int getBadgeIconType() { return mBadgeIcon; }
  public int getGroupAlertBehavior() { return mGroupAlertBehavior; }
  public Icon getSmallIcon() { return mSmallIcon; }
  public Icon getLargeIcon() { return mLargeIcon; }
  public android.content.LocusId getLocusId() { return mLocusId; }
  public BubbleMetadata getBubbleMetadata() { return mBubbleMetadata; }
  public boolean getAllowSystemGeneratedContextualActions() { return mAllowSystemGeneratedContextualActions; }
  /** actions marked contextual */
  public List<Action> getContextualActions() {
    ArrayList<Action> l = new ArrayList<>();
    if (actions != null) for (Action a : actions) if (a.isContextual()) l.add(a);
    return l;
  }
  /** a big picture, a picture-bearing message or a large icon */
  public boolean hasImage() {
    if (extras.get(EXTRA_PICTURE) != null || extras.get(EXTRA_PICTURE_ICON) != null) return true;
    return mLargeIcon != null || largeIcon != null;
  }
  /** the first action with a free-form remote input, and that input */
  public Pair<RemoteInput, Action> findRemoteInputActionPair(boolean requiresFreeform) {
    if (actions == null) return null;
    for (Action a : actions) {
      RemoteInput[] ins = a.getRemoteInputs();
      if (ins == null) continue;
      RemoteInput resultInput = null;
      for (RemoteInput r : ins) if (r.getAllowFreeFormInput() || !requiresFreeform) resultInput = r;
      if (resultInput != null) return Pair.create(resultInput, a);
    }
    return null;
  }

  @Override public Notification clone() {
    Notification n = new Notification();
    cloneInto(n);
    return n;
  }
  void cloneInto(Notification n) {
    n.when = when; n.icon = icon; n.iconLevel = iconLevel; n.number = number; n.defaults = defaults; n.flags = flags;
    n.ledARGB = ledARGB; n.ledOnMS = ledOnMS; n.ledOffMS = ledOffMS; n.priority = priority; n.audioStreamType = audioStreamType;
    n.contentIntent = contentIntent; n.deleteIntent = deleteIntent; n.fullScreenIntent = fullScreenIntent; n.tickerText = tickerText;
    n.tickerView = tickerView; n.contentView = contentView; n.bigContentView = bigContentView; n.headsUpContentView = headsUpContentView;
    n.largeIcon = largeIcon; n.sound = sound; n.audioAttributes = audioAttributes; n.vibrate = vibrate == null ? null : vibrate.clone();
    n.category = category; n.extras = new Bundle(extras); n.actions = actions == null ? null : actions.clone(); n.color = color;
    n.visibility = visibility; n.publicVersion = publicVersion == null ? null : publicVersion.clone();
    n.mGroupKey = mGroupKey; n.mSortKey = mSortKey; n.mChannelId = mChannelId; n.mShortcutId = mShortcutId; n.mSettingsText = mSettingsText;
    n.mTimeout = mTimeout; n.mBadgeIcon = mBadgeIcon; n.mGroupAlertBehavior = mGroupAlertBehavior; n.mFgsDeferBehavior = mFgsDeferBehavior;
    n.mSmallIcon = mSmallIcon; n.mLargeIcon = mLargeIcon; n.mLocusId = mLocusId; n.mBubbleMetadata = mBubbleMetadata;
    n.mAllowSystemGeneratedContextualActions = mAllowSystemGeneratedContextualActions;
  }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel p, int flags) {
    p.writeLong(when); p.writeInt(icon); p.writeInt(iconLevel); p.writeInt(number); p.writeInt(defaults); p.writeInt(this.flags);
    p.writeInt(ledARGB); p.writeInt(ledOnMS); p.writeInt(ledOffMS); p.writeInt(priority); p.writeInt(audioStreamType);
    p.writeParcelable(contentIntent, flags); p.writeParcelable(deleteIntent, flags); p.writeParcelable(fullScreenIntent, flags);
    android.text.TextUtils.writeToParcel(tickerText, p, 0); p.writeParcelable(largeIcon, flags); p.writeParcelable(sound, flags);
    p.writeParcelable(audioAttributes, flags); p.writeLongArray(vibrate); p.writeString(category); p.writeBundle(extras);
    p.writeTypedArray(actions, flags); p.writeInt(color); p.writeInt(visibility); p.writeParcelable(publicVersion, flags);
    p.writeString(mGroupKey); p.writeString(mSortKey); p.writeString(mChannelId); p.writeString(mShortcutId);
    p.writeString(mSettingsText); p.writeLong(mTimeout); p.writeInt(mBadgeIcon); p.writeInt(mGroupAlertBehavior); p.writeInt(mFgsDeferBehavior);
    p.writeParcelable(mSmallIcon, flags); p.writeParcelable(mLargeIcon, flags); p.writeParcelable(mBubbleMetadata, flags);
    p.writeInt(mAllowSystemGeneratedContextualActions ? 1 : 0);
  }
  private void readFromParcel(Parcel p) {
    ClassLoader cl = Notification.class.getClassLoader();
    when = p.readLong(); icon = p.readInt(); iconLevel = p.readInt(); number = p.readInt(); defaults = p.readInt(); flags = p.readInt();
    ledARGB = p.readInt(); ledOnMS = p.readInt(); ledOffMS = p.readInt(); priority = p.readInt(); audioStreamType = p.readInt();
    contentIntent = p.readParcelable(cl); deleteIntent = p.readParcelable(cl); fullScreenIntent = p.readParcelable(cl);
    tickerText = android.text.TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(p); largeIcon = p.readParcelable(cl); sound = p.readParcelable(cl);
    audioAttributes = p.readParcelable(cl); vibrate = p.createLongArray(); category = p.readString(); extras = p.readBundle(cl);
    if (extras == null) extras = new Bundle();
    actions = p.createTypedArray(Action.CREATOR); color = p.readInt(); visibility = p.readInt(); publicVersion = p.readParcelable(cl);
    mGroupKey = p.readString(); mSortKey = p.readString(); mChannelId = p.readString(); mShortcutId = p.readString();
    mSettingsText = p.readString(); mTimeout = p.readLong(); mBadgeIcon = p.readInt(); mGroupAlertBehavior = p.readInt(); mFgsDeferBehavior = p.readInt();
    mSmallIcon = p.readParcelable(cl); mLargeIcon = p.readParcelable(cl); mBubbleMetadata = p.readParcelable(cl);
    mAllowSystemGeneratedContextualActions = p.readInt() != 0;
  }
  public static final Parcelable.Creator<Notification> CREATOR = new Parcelable.Creator<Notification>() {
    @Override public Notification createFromParcel(Parcel in) { return new Notification(in); }
    @Override public Notification[] newArray(int size) { return new Notification[size]; }
  };

  @Override public String toString() {
    StringBuilder sb = new StringBuilder("Notification(channel=").append(mChannelId).append(" shortcut=").append(mShortcutId)
        .append(" contentView=").append(contentView != null ? "custom" : "null").append(" vibrate=")
        .append(vibrate != null ? Arrays.toString(vibrate) : (defaults & DEFAULT_VIBRATE) != 0 ? "default" : "null")
        .append(" sound=").append(sound != null ? sound.toString() : (defaults & DEFAULT_SOUND) != 0 ? "default" : "null");
    if (tickerText != null) sb.append(" tick");
    sb.append(" defaults=0x").append(Integer.toHexString(defaults)).append(" flags=0x").append(Integer.toHexString(flags))
        .append(String.format(" color=0x%08x", color));
    if (category != null) sb.append(" category=").append(category);
    if (mGroupKey != null) sb.append(" groupKey=").append(mGroupKey);
    if (mSortKey != null) sb.append(" sortKey=").append(mSortKey);
    if (actions != null) sb.append(" actions=").append(actions.length);
    sb.append(" vis=").append(visibility == VISIBILITY_PUBLIC ? "PUBLIC" : visibility == VISIBILITY_SECRET ? "SECRET" : "PRIVATE");
    if (publicVersion != null) sb.append(" publicVersion=").append(publicVersion);
    return sb.append(")").toString();
  }

  /** the class name a style records in EXTRA_TEMPLATE */
  static String templateOf(Style s) { return s == null ? null : "android.app.Notification$" + s.getClass().getSimpleName(); }

  // ================================================================ Builder
  public static class Builder {
    private final Context mContext;
    private Notification mN;
    private Bundle mUserExtras = new Bundle();
    private Style mStyle;
    private final ArrayList<Action> mActions = new ArrayList<>();
    private final ArrayList<Person> mPersonList = new ArrayList<>();

    public Builder(Context context, String channelId) { this(context, (Notification) null); mN.mChannelId = channelId; }
    @Deprecated public Builder(Context context) { this(context, (Notification) null); }
    /** not part of the API: a builder seeded with a notification (recoverBuilder) */
    Builder(Context context, Notification toAdopt) {
      mContext = context;
      if (toAdopt == null) {
        mN = new Notification();
        return;
      }
      mN = toAdopt.clone();
      if (mN.actions != null) mActions.addAll(Arrays.asList(mN.actions));
      ArrayList<Person> people = mN.extras.getParcelableArrayList(EXTRA_PEOPLE_LIST);
      if (people != null) mPersonList.addAll(people);
      String template = mN.extras.getString(EXTRA_TEMPLATE);
      Style s = template == null ? null : styleFor(template);
      if (s != null) {
        s.restoreFromExtras(mN.extras);
        setStyle(s);
      }
    }
    private static Style styleFor(String template) {
      String n = template.substring(template.lastIndexOf('$') + 1);
      switch (n) {
        case "BigTextStyle": return new BigTextStyle();
        case "BigPictureStyle": return new BigPictureStyle();
        case "InboxStyle": return new InboxStyle();
        case "MediaStyle": return new MediaStyle();
        case "DecoratedCustomViewStyle": return new DecoratedCustomViewStyle();
        case "DecoratedMediaCustomViewStyle": return new DecoratedMediaCustomViewStyle();
        case "MessagingStyle": return new MessagingStyle("");
        case "CallStyle": return new CallStyle();
        default: return null;
      }
    }
    public static Builder recoverBuilder(Context context, Notification n) { return new Builder(context, n); }

    public Builder setShortcutId(String shortcutId) { mN.mShortcutId = shortcutId; return this; }
    public Builder setLocusId(android.content.LocusId locusId) { mN.mLocusId = locusId; return this; }
    public Builder setBadgeIconType(int icon) { mN.mBadgeIcon = icon; return this; }
    public Builder setGroupAlertBehavior(int groupAlertBehavior) { mN.mGroupAlertBehavior = groupAlertBehavior; return this; }
    public Builder setBubbleMetadata(BubbleMetadata data) { mN.mBubbleMetadata = data; return this; }
    public Builder setChannelId(String channelId) { mN.mChannelId = channelId; return this; }
    public Builder setTimeoutAfter(long durationMs) { mN.mTimeout = durationMs; return this; }
    public Builder setWhen(long when) { mN.when = when; return this; }
    public Builder setShowWhen(boolean show) { mN.extras.putBoolean(EXTRA_SHOW_WHEN, show); return this; }
    public Builder setUsesChronometer(boolean b) { mN.extras.putBoolean(EXTRA_SHOW_CHRONOMETER, b); return this; }
    public Builder setChronometerCountDown(boolean countDown) { mN.extras.putBoolean(EXTRA_CHRONOMETER_COUNT_DOWN, countDown); return this; }
    public Builder setSmallIcon(int icon) { return setSmallIcon(icon != 0 ? Icon.createWithResource(mContext, icon) : null); }
    public Builder setSmallIcon(int icon, int level) { mN.iconLevel = level; return setSmallIcon(icon); }
    public Builder setSmallIcon(Icon icon) {
      mN.mSmallIcon = icon;
      if (icon != null && icon.getType() == Icon.TYPE_RESOURCE) mN.icon = icon.getResId();
      return this;
    }
    public Builder setContentTitle(CharSequence title) { mN.extras.putCharSequence(EXTRA_TITLE, title); return this; }
    public Builder setContentText(CharSequence text) { mN.extras.putCharSequence(EXTRA_TEXT, text); return this; }
    public Builder setSubText(CharSequence text) { mN.extras.putCharSequence(EXTRA_SUB_TEXT, text); return this; }
    public Builder setSettingsText(CharSequence text) { mN.mSettingsText = text == null ? null : text.toString(); return this; }
    public Builder setRemoteInputHistory(CharSequence[] text) {
      if (text == null) mN.extras.remove(EXTRA_REMOTE_INPUT_HISTORY);
      else mN.extras.putCharSequenceArray(EXTRA_REMOTE_INPUT_HISTORY, Arrays.copyOf(text, Math.min(5, text.length)));
      return this;
    }
    @Deprecated public Builder setContentInfo(CharSequence info) { mN.extras.putCharSequence(EXTRA_INFO_TEXT, info); return this; }
    public Builder setNumber(int number) { mN.number = number; return this; }
    public Builder setProgress(int max, int progress, boolean indeterminate) {
      mN.extras.putInt(EXTRA_PROGRESS, progress);
      mN.extras.putInt(EXTRA_PROGRESS_MAX, max);
      mN.extras.putBoolean(EXTRA_PROGRESS_INDETERMINATE, indeterminate);
      return this;
    }
    @Deprecated public Builder setContent(RemoteViews views) { return setCustomContentView(views); }
    public Builder setCustomContentView(RemoteViews contentView) { mN.contentView = contentView; return this; }
    public Builder setCustomBigContentView(RemoteViews contentView) { mN.bigContentView = contentView; return this; }
    public Builder setCustomHeadsUpContentView(RemoteViews contentView) { mN.headsUpContentView = contentView; return this; }
    public Builder setContentIntent(PendingIntent intent) { mN.contentIntent = intent; return this; }
    public Builder setDeleteIntent(PendingIntent intent) { mN.deleteIntent = intent; return this; }
    public Builder setFullScreenIntent(PendingIntent intent, boolean highPriority) {
      mN.fullScreenIntent = intent;
      return setFlag(FLAG_HIGH_PRIORITY, highPriority);
    }
    public Builder setTicker(CharSequence tickerText) { mN.tickerText = tickerText; return this; }
    @Deprecated public Builder setTicker(CharSequence tickerText, RemoteViews views) { mN.tickerText = tickerText; mN.tickerView = views; return this; }
    public Builder setLargeIcon(Bitmap b) { return setLargeIcon(b != null ? Icon.createWithBitmap(b) : null); }
    public Builder setLargeIcon(Icon icon) {
      mN.mLargeIcon = icon;
      mN.extras.putParcelable(EXTRA_LARGE_ICON, icon);
      return this;
    }
    @Deprecated public Builder setSound(Uri sound) {
      mN.sound = sound;
      mN.audioAttributes = AUDIO_ATTRIBUTES_DEFAULT;
      return this;
    }
    @Deprecated public Builder setSound(Uri sound, int streamType) {
      mN.sound = sound;
      mN.audioStreamType = streamType;
      return this;
    }
    @Deprecated public Builder setSound(Uri sound, AudioAttributes audioAttributes) {
      mN.sound = sound;
      mN.audioAttributes = audioAttributes;
      return this;
    }
    @Deprecated public Builder setVibrate(long[] pattern) { mN.vibrate = pattern; return this; }
    @Deprecated public Builder setLights(int argb, int onMs, int offMs) {
      mN.ledARGB = argb;
      mN.ledOnMS = onMs;
      mN.ledOffMS = offMs;
      if (onMs != 0 || offMs != 0) mN.flags |= FLAG_SHOW_LIGHTS;
      return this;
    }
    public Builder setOngoing(boolean ongoing) { return setFlag(FLAG_ONGOING_EVENT, ongoing); }
    public Builder setColorized(boolean colorize) { mN.extras.putBoolean(EXTRA_COLORIZED, colorize); return this; }
    public Builder setOnlyAlertOnce(boolean onlyAlertOnce) { return setFlag(FLAG_ONLY_ALERT_ONCE, onlyAlertOnce); }
    public Builder setAutoCancel(boolean autoCancel) { return setFlag(FLAG_AUTO_CANCEL, autoCancel); }
    public Builder setLocalOnly(boolean localOnly) { return setFlag(FLAG_LOCAL_ONLY, localOnly); }
    @Deprecated public Builder setDefaults(int defaults) { mN.defaults = defaults; return this; }
    @Deprecated public Builder setPriority(int pri) { mN.priority = pri; return this; }
    public Builder setCategory(String category) { mN.category = category; return this; }
    @Deprecated public Builder addPerson(String uri) { return addPerson(new Person.Builder().setUri(uri).build()); }
    public Builder addPerson(Person person) { mPersonList.add(person); return this; }
    public Builder setGroup(String groupKey) { mN.mGroupKey = groupKey; return this; }
    public Builder setGroupSummary(boolean isGroupSummary) { return setFlag(FLAG_GROUP_SUMMARY, isGroupSummary); }
    public Builder setSortKey(String sortKey) { mN.mSortKey = sortKey; return this; }
    public Builder addExtras(Bundle extras) { if (extras != null) mUserExtras.putAll(extras); return this; }
    public Builder setExtras(Bundle extras) { if (extras != null) mUserExtras = extras; return this; }
    public Bundle getExtras() { return mUserExtras; }
    @Deprecated public Builder addAction(int icon, CharSequence title, PendingIntent intent) { mActions.add(new Action(icon, title, intent)); return this; }
    public Builder addAction(Action action) { if (action != null) mActions.add(action); return this; }
    public Builder setActions(Action... actions) {
      mActions.clear();
      for (Action a : actions) if (a != null) mActions.add(a);
      return this;
    }
    public Builder setStyle(Style style) {
      if (mStyle != style) {
        mStyle = style;
        if (mStyle != null) {
          mStyle.setBuilder(this);
          mN.extras.putString(EXTRA_TEMPLATE, templateOf(style));
        } else {
          mN.extras.remove(EXTRA_TEMPLATE);
        }
      }
      return this;
    }
    public Style getStyle() { return mStyle; }
    public Builder setVisibility(int visibility) { mN.visibility = visibility; return this; }
    public Builder setPublicVersion(Notification n) { mN.publicVersion = n == null ? null : n.clone(); return this; }
    public Builder extend(Extender extender) { extender.extend(this); return this; }
    public Builder setFlag(int mask, boolean value) {
      if (value) mN.flags |= mask;
      else mN.flags &= ~mask;
      return this;
    }
    public Builder setColor(int argb) { mN.color = argb; return this; }
    public Builder setAllowSystemGeneratedContextualActions(boolean allowed) { mN.mAllowSystemGeneratedContextualActions = allowed; return this; }
    public Builder setForegroundServiceBehavior(int behavior) { mN.mFgsDeferBehavior = behavior; return this; }

    /** custom views: the system's templates are not drawn on the page */
    @Deprecated public RemoteViews createContentView() { return mN.contentView; }
    @Deprecated public RemoteViews createBigContentView() { return mN.bigContentView; }
    @Deprecated public RemoteViews createHeadsUpContentView() { return mN.headsUpContentView; }

    Context context() { return mContext; }
    Notification notificationUnderConstruction() { return mN; }

    public Notification build() {
      // the user's extras, then the builder's
      Bundle all = new Bundle(mUserExtras);
      all.putAll(mN.extras);
      mN.extras = all;
      if (mN.mSmallIcon != null) mN.extras.putParcelable(EXTRA_SMALL_ICON, mN.mSmallIcon);
      mN.actions = mActions.isEmpty() ? null : mActions.toArray(new Action[0]);
      if (!mPersonList.isEmpty()) mN.extras.putParcelableArrayList(EXTRA_PEOPLE_LIST, new ArrayList<>(mPersonList));
      if (mN.mLargeIcon != null && mN.mLargeIcon.getType() == Icon.TYPE_BITMAP) mN.largeIcon = mN.mLargeIcon.getBitmap();
      if (mStyle != null) mStyle.buildStyled(mN);
      Notification out = mN.clone();
      return out;
    }
    @Deprecated public Notification getNotification() { return build(); }
  }

  // ================================================================ Action
  public static class Action implements Parcelable {
    public static final int SEMANTIC_ACTION_NONE = 0, SEMANTIC_ACTION_REPLY = 1, SEMANTIC_ACTION_MARK_AS_READ = 2, SEMANTIC_ACTION_MARK_AS_UNREAD = 3,
        SEMANTIC_ACTION_DELETE = 4, SEMANTIC_ACTION_ARCHIVE = 5, SEMANTIC_ACTION_MUTE = 6, SEMANTIC_ACTION_UNMUTE = 7, SEMANTIC_ACTION_THUMBS_UP = 8,
        SEMANTIC_ACTION_THUMBS_DOWN = 9, SEMANTIC_ACTION_CALL = 10, SEMANTIC_ACTION_MARK_CONVERSATION_AS_PRIORITY = 11,
        SEMANTIC_ACTION_CONVERSATION_IS_PHISHING = 12;
    @Deprecated public int icon;
    public CharSequence title;
    public PendingIntent actionIntent;
    private Icon mIcon;
    private final Bundle mExtras;
    private RemoteInput[] mRemoteInputs;
    private boolean mAllowGeneratedReplies = true, mIsContextual, mAuthenticationRequired;
    private int mSemanticAction;

    @Deprecated public Action(int icon, CharSequence title, PendingIntent intent) {
      this(icon != 0 ? Icon.createWithResource("", icon) : null, title, intent, new Bundle(), null, true, SEMANTIC_ACTION_NONE, false, false);
    }
    Action(Icon icon, CharSequence title, PendingIntent intent, Bundle extras, RemoteInput[] remoteInputs, boolean allowGeneratedReplies,
        int semanticAction, boolean isContextual, boolean requireAuth) {
      mIcon = icon;
      if (icon != null && icon.getType() == Icon.TYPE_RESOURCE) this.icon = icon.getResId();
      this.title = title;
      actionIntent = intent;
      mExtras = extras != null ? extras : new Bundle();
      mRemoteInputs = remoteInputs;
      mAllowGeneratedReplies = allowGeneratedReplies;
      mSemanticAction = semanticAction;
      mIsContextual = isContextual;
      mAuthenticationRequired = requireAuth;
    }
    public Icon getIcon() {
      if (mIcon == null && icon != 0) mIcon = Icon.createWithResource("", icon);
      return mIcon;
    }
    public Bundle getExtras() { return mExtras; }
    public boolean getAllowGeneratedReplies() { return mAllowGeneratedReplies; }
    public RemoteInput[] getRemoteInputs() { return mRemoteInputs; }
    public boolean isAuthenticationRequired() { return mAuthenticationRequired; }
    public int getSemanticAction() { return mSemanticAction; }
    public boolean isContextual() { return mIsContextual; }
    /** remote inputs that only take data (no free-form text and no choices) */
    public RemoteInput[] getDataOnlyRemoteInputs() {
      if (mRemoteInputs == null) return null;
      ArrayList<RemoteInput> l = new ArrayList<>();
      for (RemoteInput r : mRemoteInputs) if (r.isDataOnly()) l.add(r);
      return l.isEmpty() ? null : l.toArray(new RemoteInput[0]);
    }
    @Override public Action clone() {
      return new Action(getIcon(), title, actionIntent, new Bundle(mExtras), mRemoteInputs == null ? null : mRemoteInputs.clone(),
          mAllowGeneratedReplies, mSemanticAction, mIsContextual, mAuthenticationRequired);
    }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel out, int flags) {
      out.writeParcelable(getIcon(), flags);
      android.text.TextUtils.writeToParcel(title, out, 0);
      out.writeParcelable(actionIntent, flags);
      out.writeBundle(mExtras);
      out.writeTypedArray(mRemoteInputs, flags);
      out.writeInt(mAllowGeneratedReplies ? 1 : 0);
      out.writeInt(mSemanticAction);
      out.writeInt(mIsContextual ? 1 : 0);
      out.writeInt(mAuthenticationRequired ? 1 : 0);
    }
    public static final Parcelable.Creator<Action> CREATOR = new Parcelable.Creator<Action>() {
      @Override public Action createFromParcel(Parcel in) {
        ClassLoader cl = Action.class.getClassLoader();
        return new Action((Icon) in.readParcelable(cl), android.text.TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in), (PendingIntent) in.readParcelable(cl), in.readBundle(cl),
            in.createTypedArray(RemoteInput.CREATOR), in.readInt() != 0, in.readInt(), in.readInt() != 0, in.readInt() != 0);
      }
      @Override public Action[] newArray(int size) { return new Action[size]; }
    };

    public interface Extender { Builder extend(Builder builder); }

    public static final class Builder {
      private final Icon mIcon;
      private final CharSequence mTitle;
      private final PendingIntent mIntent;
      private boolean mAllowGeneratedReplies = true, mIsContextual, mAuthenticationRequired;
      private final Bundle mExtras;
      private ArrayList<RemoteInput> mRemoteInputs;
      private int mSemanticAction;

      @Deprecated public Builder(int icon, CharSequence title, PendingIntent intent) {
        this(icon != 0 ? Icon.createWithResource("", icon) : null, title, intent);
      }
      public Builder(Icon icon, CharSequence title, PendingIntent intent) { this(icon, title, intent, new Bundle(), null, true, SEMANTIC_ACTION_NONE, false, false); }
      public Builder(Action action) {
        this(action.getIcon(), action.title, action.actionIntent, new Bundle(action.mExtras), action.getRemoteInputs(),
            action.getAllowGeneratedReplies(), action.getSemanticAction(), action.isContextual(), action.isAuthenticationRequired());
      }
      private Builder(Icon icon, CharSequence title, PendingIntent intent, Bundle extras, RemoteInput[] remoteInputs, boolean allowGeneratedReplies,
          int semanticAction, boolean isContextual, boolean requireAuth) {
        mIcon = icon;
        mTitle = title;
        mIntent = intent;
        mExtras = extras;
        if (remoteInputs != null) mRemoteInputs = new ArrayList<>(Arrays.asList(remoteInputs));
        mAllowGeneratedReplies = allowGeneratedReplies;
        mSemanticAction = semanticAction;
        mIsContextual = isContextual;
        mAuthenticationRequired = requireAuth;
      }
      public Builder addExtras(Bundle extras) { if (extras != null) mExtras.putAll(extras); return this; }
      public Bundle getExtras() { return mExtras; }
      public Builder addRemoteInput(RemoteInput remoteInput) {
        if (mRemoteInputs == null) mRemoteInputs = new ArrayList<>();
        mRemoteInputs.add(remoteInput);
        return this;
      }
      public Builder setAllowGeneratedReplies(boolean allowGeneratedReplies) { mAllowGeneratedReplies = allowGeneratedReplies; return this; }
      public Builder setSemanticAction(int semanticAction) { mSemanticAction = semanticAction; return this; }
      public Builder setContextual(boolean isContextual) { mIsContextual = isContextual; return this; }
      public Builder setAuthenticationRequired(boolean authenticationRequired) { mAuthenticationRequired = authenticationRequired; return this; }
      public Builder extend(Extender extender) { extender.extend(this); return this; }
      public Action build() {
        if (mIsContextual && (mIcon == null || mIntent == null)) throw new NullPointerException("Contextual Actions must contain a valid PendingIntent and an icon");
        RemoteInput[] r = mRemoteInputs == null ? null : mRemoteInputs.toArray(new RemoteInput[0]);
        return new Action(mIcon, mTitle, mIntent, mExtras, r, mAllowGeneratedReplies, mSemanticAction, mIsContextual, mAuthenticationRequired);
      }
    }

    /** wearable options of an action, kept in its extras (android.wearable.EXTENSIONS) */
    public static final class WearableExtender implements Extender {
      private static final String EXTRA = "android.wearable.EXTENSIONS";
      private static final int FLAG_AVAILABLE_OFFLINE = 1, FLAG_HINT_LAUNCHES_ACTIVITY = 2, FLAG_HINT_DISPLAY_INLINE = 4;
      private int mFlags = FLAG_AVAILABLE_OFFLINE;
      private CharSequence mInProgressLabel, mConfirmLabel, mCancelLabel;
      public WearableExtender() {}
      public WearableExtender(Action action) {
        Bundle w = action.getExtras().getBundle(EXTRA);
        if (w != null) {
          mFlags = w.getInt("flags", FLAG_AVAILABLE_OFFLINE);
          mInProgressLabel = w.getCharSequence("inProgressLabel");
          mConfirmLabel = w.getCharSequence("confirmLabel");
          mCancelLabel = w.getCharSequence("cancelLabel");
        }
      }
      @Override public Action.Builder extend(Action.Builder builder) {
        Bundle w = new Bundle();
        if (mFlags != FLAG_AVAILABLE_OFFLINE) w.putInt("flags", mFlags);
        if (mInProgressLabel != null) w.putCharSequence("inProgressLabel", mInProgressLabel);
        if (mConfirmLabel != null) w.putCharSequence("confirmLabel", mConfirmLabel);
        if (mCancelLabel != null) w.putCharSequence("cancelLabel", mCancelLabel);
        builder.getExtras().putBundle(EXTRA, w);
        return builder;
      }
      @Override public WearableExtender clone() {
        WearableExtender e = new WearableExtender();
        e.mFlags = mFlags; e.mInProgressLabel = mInProgressLabel; e.mConfirmLabel = mConfirmLabel; e.mCancelLabel = mCancelLabel;
        return e;
      }
      private WearableExtender flag(int mask, boolean value) { if (value) mFlags |= mask; else mFlags &= ~mask; return this; }
      public WearableExtender setAvailableOffline(boolean availableOffline) { return flag(FLAG_AVAILABLE_OFFLINE, availableOffline); }
      public boolean isAvailableOffline() { return (mFlags & FLAG_AVAILABLE_OFFLINE) != 0; }
      @Deprecated public WearableExtender setInProgressLabel(CharSequence label) { mInProgressLabel = label; return this; }
      @Deprecated public CharSequence getInProgressLabel() { return mInProgressLabel; }
      @Deprecated public WearableExtender setConfirmLabel(CharSequence label) { mConfirmLabel = label; return this; }
      @Deprecated public CharSequence getConfirmLabel() { return mConfirmLabel; }
      @Deprecated public WearableExtender setCancelLabel(CharSequence label) { mCancelLabel = label; return this; }
      @Deprecated public CharSequence getCancelLabel() { return mCancelLabel; }
      public WearableExtender setHintLaunchesActivity(boolean hint) { return flag(FLAG_HINT_LAUNCHES_ACTIVITY, hint); }
      public boolean getHintLaunchesActivity() { return (mFlags & FLAG_HINT_LAUNCHES_ACTIVITY) != 0; }
      public WearableExtender setHintDisplayActionInline(boolean hint) { return flag(FLAG_HINT_DISPLAY_INLINE, hint); }
      public boolean getHintDisplayActionInline() { return (mFlags & FLAG_HINT_DISPLAY_INLINE) != 0; }
    }
  }

  // ================================================================ styles
  public abstract static class Style {
    protected Builder mBuilder;
    CharSequence mBigContentTitle, mSummaryText;
    boolean mSummaryTextSet;
    public Style() {}
    protected void internalSetBigContentTitle(CharSequence title) { mBigContentTitle = title; }
    protected void internalSetSummaryText(CharSequence cs) { mSummaryText = cs; mSummaryTextSet = true; }
    public void setBuilder(Builder builder) {
      if (mBuilder != builder) {
        mBuilder = builder;
        if (mBuilder != null) mBuilder.setStyle(this);
      }
    }
    protected void checkBuilder() {
      if (mBuilder == null) throw new IllegalArgumentException("Style requires a valid Builder object");
    }
    /** the system's standard template: not drawn on the page */
    protected RemoteViews getStandardView(int layoutId) {
      checkBuilder();
      return new RemoteViews(mBuilder.context() == null ? "android" : mBuilder.context().getPackageName(), layoutId);
    }
    /** writes the style's extras */
    void addExtras(Bundle extras) {
      if (mSummaryTextSet) extras.putCharSequence(EXTRA_SUMMARY_TEXT, mSummaryText);
      if (mBigContentTitle != null) extras.putCharSequence(EXTRA_TITLE_BIG, mBigContentTitle);
      extras.putString(EXTRA_TEMPLATE, templateOf(this));
    }
    void restoreFromExtras(Bundle extras) {
      if (extras.containsKey(EXTRA_SUMMARY_TEXT)) { mSummaryText = extras.getCharSequence(EXTRA_SUMMARY_TEXT); mSummaryTextSet = true; }
      if (extras.containsKey(EXTRA_TITLE_BIG)) mBigContentTitle = extras.getCharSequence(EXTRA_TITLE_BIG);
    }
    Notification buildStyled(Notification wip) {
      addExtras(wip.extras);
      return wip;
    }
    public Notification build() {
      checkBuilder();
      return mBuilder.build();
    }
  }

  public static class BigTextStyle extends Style {
    private CharSequence mBigText;
    public BigTextStyle() {}
    @Deprecated public BigTextStyle(Builder builder) { setBuilder(builder); }
    public BigTextStyle setBigContentTitle(CharSequence title) { internalSetBigContentTitle(title); return this; }
    public BigTextStyle setSummaryText(CharSequence cs) { internalSetSummaryText(cs); return this; }
    public BigTextStyle bigText(CharSequence cs) { mBigText = cs; return this; }
    @Override void addExtras(Bundle extras) { super.addExtras(extras); extras.putCharSequence(EXTRA_BIG_TEXT, mBigText); }
    @Override void restoreFromExtras(Bundle extras) { super.restoreFromExtras(extras); mBigText = extras.getCharSequence(EXTRA_BIG_TEXT); }
  }

  public static class BigPictureStyle extends Style {
    private Icon mPictureIcon, mBigLargeIcon;
    private boolean mBigLargeIconSet, mShowBigPictureWhenCollapsed;
    private CharSequence mPictureContentDescription;
    public BigPictureStyle() {}
    @Deprecated public BigPictureStyle(Builder builder) { setBuilder(builder); }
    public BigPictureStyle setBigContentTitle(CharSequence title) { internalSetBigContentTitle(title); return this; }
    public BigPictureStyle setSummaryText(CharSequence cs) { internalSetSummaryText(cs); return this; }
    public BigPictureStyle setContentDescription(CharSequence contentDescription) { mPictureContentDescription = contentDescription; return this; }
    public BigPictureStyle bigPicture(Bitmap b) { mPictureIcon = b == null ? null : Icon.createWithBitmap(b); return this; }
    public BigPictureStyle bigPicture(Icon icon) { mPictureIcon = icon; return this; }
    public BigPictureStyle showBigPictureWhenCollapsed(boolean show) { mShowBigPictureWhenCollapsed = show; return this; }
    public BigPictureStyle bigLargeIcon(Bitmap b) { return bigLargeIcon(b != null ? Icon.createWithBitmap(b) : null); }
    public BigPictureStyle bigLargeIcon(Icon icon) { mBigLargeIconSet = true; mBigLargeIcon = icon; return this; }
    @Override void addExtras(Bundle extras) {
      super.addExtras(extras);
      if (mBigLargeIconSet) extras.putParcelable(EXTRA_LARGE_ICON_BIG, mBigLargeIcon);
      if (mPictureContentDescription != null) extras.putCharSequence(EXTRA_PICTURE_CONTENT_DESCRIPTION, mPictureContentDescription);
      extras.putBoolean(EXTRA_SHOW_BIG_PICTURE_WHEN_COLLAPSED, mShowBigPictureWhenCollapsed);
      if (mPictureIcon != null && mPictureIcon.getType() == Icon.TYPE_BITMAP) {
        extras.putParcelable(EXTRA_PICTURE, mPictureIcon.getBitmap());
        extras.remove(EXTRA_PICTURE_ICON);
      } else {
        extras.putParcelable(EXTRA_PICTURE_ICON, mPictureIcon);
        extras.remove(EXTRA_PICTURE);
      }
    }
    @Override void restoreFromExtras(Bundle extras) {
      super.restoreFromExtras(extras);
      if (extras.containsKey(EXTRA_LARGE_ICON_BIG)) { mBigLargeIconSet = true; mBigLargeIcon = extras.getParcelable(EXTRA_LARGE_ICON_BIG); }
      mPictureContentDescription = extras.getCharSequence(EXTRA_PICTURE_CONTENT_DESCRIPTION);
      mShowBigPictureWhenCollapsed = extras.getBoolean(EXTRA_SHOW_BIG_PICTURE_WHEN_COLLAPSED);
      Bitmap b = extras.getParcelable(EXTRA_PICTURE);
      mPictureIcon = b != null ? Icon.createWithBitmap(b) : (Icon) extras.getParcelable(EXTRA_PICTURE_ICON);
    }
  }

  public static class InboxStyle extends Style {
    private final ArrayList<CharSequence> mTexts = new ArrayList<>();
    public InboxStyle() {}
    @Deprecated public InboxStyle(Builder builder) { setBuilder(builder); }
    public InboxStyle setBigContentTitle(CharSequence title) { internalSetBigContentTitle(title); return this; }
    public InboxStyle setSummaryText(CharSequence cs) { internalSetSummaryText(cs); return this; }
    public InboxStyle addLine(CharSequence cs) { mTexts.add(cs); return this; }
    @Override void addExtras(Bundle extras) { super.addExtras(extras); extras.putCharSequenceArray(EXTRA_TEXT_LINES, mTexts.toArray(new CharSequence[0])); }
    @Override void restoreFromExtras(Bundle extras) {
      super.restoreFromExtras(extras);
      mTexts.clear();
      CharSequence[] l = extras.getCharSequenceArray(EXTRA_TEXT_LINES);
      if (l != null) mTexts.addAll(Arrays.asList(l));
    }
  }

  public static class MediaStyle extends Style {
    private int[] mActionsToShowInCompact;
    private MediaSession.Token mToken;
    private CharSequence mDeviceName;
    private int mDeviceIcon;
    private PendingIntent mDeviceIntent;
    public MediaStyle() {}
    @Deprecated public MediaStyle(Builder builder) { setBuilder(builder); }
    public MediaStyle setShowActionsInCompactView(int... actions) { mActionsToShowInCompact = actions; return this; }
    public MediaStyle setMediaSession(MediaSession.Token token) { mToken = token; return this; }
    public MediaStyle setRemotePlaybackInfo(CharSequence deviceName, int iconResource, PendingIntent chipIntent) {
      mDeviceName = deviceName;
      mDeviceIcon = iconResource;
      mDeviceIntent = chipIntent;
      return this;
    }
    @Override void addExtras(Bundle extras) {
      super.addExtras(extras);
      if (mToken != null) extras.putParcelable(EXTRA_MEDIA_SESSION, mToken);
      if (mActionsToShowInCompact != null) extras.putIntArray(EXTRA_COMPACT_ACTIONS, mActionsToShowInCompact);
      if (mDeviceName != null) extras.putCharSequence(EXTRA_MEDIA_REMOTE_DEVICE, mDeviceName);
      if (mDeviceIcon > 0) extras.putInt(EXTRA_MEDIA_REMOTE_ICON, mDeviceIcon);
      if (mDeviceIntent != null) extras.putParcelable(EXTRA_MEDIA_REMOTE_INTENT, mDeviceIntent);
    }
    @Override void restoreFromExtras(Bundle extras) {
      super.restoreFromExtras(extras);
      mToken = extras.getParcelable(EXTRA_MEDIA_SESSION);
      mActionsToShowInCompact = extras.getIntArray(EXTRA_COMPACT_ACTIONS);
      mDeviceName = extras.getCharSequence(EXTRA_MEDIA_REMOTE_DEVICE);
      mDeviceIcon = extras.getInt(EXTRA_MEDIA_REMOTE_ICON);
      mDeviceIntent = extras.getParcelable(EXTRA_MEDIA_REMOTE_INTENT);
    }
  }

  public static class DecoratedCustomViewStyle extends Style {
    public DecoratedCustomViewStyle() {}
  }
  public static class DecoratedMediaCustomViewStyle extends MediaStyle {
    public DecoratedMediaCustomViewStyle() {}
  }

  public static class MessagingStyle extends Style {
    public static final int MAXIMUM_RETAINED_MESSAGES = 25;
    private Person mUser;
    private CharSequence mConversationTitle;
    private final ArrayList<Message> mMessages = new ArrayList<>(), mHistoricMessages = new ArrayList<>();
    private boolean mIsGroupConversation;
    @Deprecated public MessagingStyle(CharSequence userDisplayName) { this(new Person.Builder().setName(userDisplayName).build()); }
    public MessagingStyle(Person user) { mUser = user; }
    @Deprecated public CharSequence getUserDisplayName() { return mUser == null ? null : mUser.getName(); }
    public Person getUser() { return mUser; }
    public MessagingStyle setConversationTitle(CharSequence conversationTitle) { mConversationTitle = conversationTitle; return this; }
    public CharSequence getConversationTitle() { return mConversationTitle; }
    @Deprecated public MessagingStyle addMessage(CharSequence text, long timestamp, CharSequence sender) {
      return addMessage(text, timestamp, sender == null ? null : new Person.Builder().setName(sender).build());
    }
    public MessagingStyle addMessage(CharSequence text, long timestamp, Person sender) { return addMessage(new Message(text, timestamp, sender)); }
    public MessagingStyle addMessage(Message message) { return add(mMessages, message); }
    public MessagingStyle addHistoricMessage(Message message) { return add(mHistoricMessages, message); }
    private MessagingStyle add(ArrayList<Message> l, Message m) {
      l.add(m);
      if (l.size() > MAXIMUM_RETAINED_MESSAGES) l.remove(0);
      return this;
    }
    public List<Message> getMessages() { return mMessages; }
    public List<Message> getHistoricMessages() { return mHistoricMessages; }
    public MessagingStyle setGroupConversation(boolean isGroupConversation) { mIsGroupConversation = isGroupConversation; return this; }
    public boolean isGroupConversation() { return mIsGroupConversation; }
    @Override void addExtras(Bundle extras) {
      super.addExtras(extras);
      if (mUser != null) {
        extras.putCharSequence(EXTRA_SELF_DISPLAY_NAME, mUser.getName());
        extras.putParcelable(EXTRA_MESSAGING_PERSON, mUser);
      }
      if (mConversationTitle != null) extras.putCharSequence(EXTRA_CONVERSATION_TITLE, mConversationTitle);
      if (!mMessages.isEmpty()) extras.putParcelableArray(EXTRA_MESSAGES, Message.getBundleArrayForMessages(mMessages));
      if (!mHistoricMessages.isEmpty()) extras.putParcelableArray(EXTRA_HISTORIC_MESSAGES, Message.getBundleArrayForMessages(mHistoricMessages));
      extras.putBoolean(EXTRA_IS_GROUP_CONVERSATION, mIsGroupConversation);
    }
    @Override void restoreFromExtras(Bundle extras) {
      super.restoreFromExtras(extras);
      Person user = extras.getParcelable(EXTRA_MESSAGING_PERSON);
      mUser = user != null ? user : new Person.Builder().setName(extras.getCharSequence(EXTRA_SELF_DISPLAY_NAME)).build();
      mConversationTitle = extras.getCharSequence(EXTRA_CONVERSATION_TITLE);
      mMessages.clear();
      mMessages.addAll(Message.getMessagesFromBundleArray(extras.getParcelableArray(EXTRA_MESSAGES)));
      mHistoricMessages.clear();
      mHistoricMessages.addAll(Message.getMessagesFromBundleArray(extras.getParcelableArray(EXTRA_HISTORIC_MESSAGES)));
      mIsGroupConversation = extras.getBoolean(EXTRA_IS_GROUP_CONVERSATION);
    }

    public static final class Message {
      private final CharSequence mText;
      private final long mTimestamp;
      private final Person mSender;
      private final Bundle mExtras = new Bundle();
      private String mDataMimeType;
      private Uri mDataUri;
      @Deprecated public Message(CharSequence text, long timestamp, CharSequence sender) {
        this(text, timestamp, sender == null ? null : new Person.Builder().setName(sender).build());
      }
      public Message(CharSequence text, long timestamp, Person sender) {
        mText = text;
        mTimestamp = timestamp;
        mSender = sender;
      }
      public Message setData(String dataMimeType, Uri dataUri) { mDataMimeType = dataMimeType; mDataUri = dataUri; return this; }
      public CharSequence getText() { return mText; }
      public long getTimestamp() { return mTimestamp; }
      public Bundle getExtras() { return mExtras; }
      @Deprecated public CharSequence getSender() { return mSender == null ? null : mSender.getName(); }
      public Person getSenderPerson() { return mSender; }
      public String getDataMimeType() { return mDataMimeType; }
      public Uri getDataUri() { return mDataUri; }
      private Bundle toBundle() {
        Bundle b = new Bundle();
        if (mText != null) b.putCharSequence("text", mText);
        b.putLong("time", mTimestamp);
        if (mSender != null) {
          b.putCharSequence("sender", mSender.getName());
          b.putParcelable("sender_person", mSender);
        }
        if (mDataMimeType != null) b.putString("type", mDataMimeType);
        if (mDataUri != null) b.putParcelable("uri", mDataUri);
        if (!mExtras.isEmpty()) b.putBundle("extras", mExtras);
        return b;
      }
      static Bundle[] getBundleArrayForMessages(List<Message> messages) {
        Bundle[] bundles = new Bundle[messages.size()];
        for (int i = 0; i < bundles.length; i++) bundles[i] = messages.get(i).toBundle();
        return bundles;
      }
      /** messages from the bundles of EXTRA_MESSAGES (bundles without text and time are skipped) */
      public static List<Message> getMessagesFromBundleArray(Parcelable[] bundles) {
        if (bundles == null) return new ArrayList<>();
        ArrayList<Message> messages = new ArrayList<>(bundles.length);
        for (Parcelable p : bundles) {
          if (!(p instanceof Bundle)) continue;
          Bundle b = (Bundle) p;
          if (!b.containsKey("text") || !b.containsKey("time")) continue;
          Person sender = b.getParcelable("sender_person");
          if (sender == null && b.containsKey("sender")) sender = new Person.Builder().setName(b.getCharSequence("sender")).build();
          Message m = new Message(b.getCharSequence("text"), b.getLong("time"), sender);
          if (b.containsKey("type") && b.containsKey("uri")) m.setData(b.getString("type"), (Uri) b.getParcelable("uri"));
          Bundle extras = b.getBundle("extras");
          if (extras != null) m.getExtras().putAll(extras);
          messages.add(m);
        }
        return messages;
      }
    }
  }

  public static class CallStyle extends Style {
    static final int CALL_TYPE_UNKNOWN = 0, CALL_TYPE_INCOMING = 1, CALL_TYPE_ONGOING = 2, CALL_TYPE_SCREENING = 3;
    private int mCallType;
    private Person mPerson;
    private PendingIntent mAnswerIntent, mDeclineIntent, mHangUpIntent;
    private boolean mIsVideo;
    private Integer mAnswerButtonColor, mDeclineButtonColor;
    private Icon mVerificationIcon;
    private CharSequence mVerificationText;
    CallStyle() {}
    private CallStyle(int type, Person person, PendingIntent hangUp, PendingIntent decline, PendingIntent answer) {
      if (person == null || person.getName() == null || person.getName().length() == 0) {
        throw new IllegalArgumentException("person must have a non-empty a name");
      }
      mCallType = type;
      mPerson = person;
      mHangUpIntent = hangUp;
      mDeclineIntent = decline;
      mAnswerIntent = answer;
    }
    private static PendingIntent required(PendingIntent p, String what) {
      if (p == null) throw new NullPointerException(what + " is required");
      return p;
    }
    public static CallStyle forIncomingCall(Person person, PendingIntent declineIntent, PendingIntent answerIntent) {
      return new CallStyle(CALL_TYPE_INCOMING, person, null, required(declineIntent, "declineIntent"), required(answerIntent, "answerIntent"));
    }
    public static CallStyle forOngoingCall(Person person, PendingIntent hangUpIntent) {
      return new CallStyle(CALL_TYPE_ONGOING, person, required(hangUpIntent, "hangUpIntent"), null, null);
    }
    public static CallStyle forScreeningCall(Person person, PendingIntent hangUpIntent, PendingIntent answerIntent) {
      return new CallStyle(CALL_TYPE_SCREENING, person, required(hangUpIntent, "hangUpIntent"), null, required(answerIntent, "answerIntent"));
    }
    public CallStyle setIsVideo(boolean isVideo) { mIsVideo = isVideo; return this; }
    public CallStyle setVerificationIcon(Icon verificationIcon) { mVerificationIcon = verificationIcon; return this; }
    public CallStyle setVerificationText(CharSequence verificationText) { mVerificationText = verificationText; return this; }
    public CallStyle setAnswerButtonColorHint(int color) { mAnswerButtonColor = color; return this; }
    public CallStyle setDeclineButtonColorHint(int color) { mDeclineButtonColor = color; return this; }
    @Override void addExtras(Bundle extras) {
      super.addExtras(extras);
      extras.putInt(EXTRA_CALL_TYPE, mCallType);
      extras.putBoolean(EXTRA_CALL_IS_VIDEO, mIsVideo);
      extras.putParcelable(EXTRA_CALL_PERSON, mPerson);
      if (mVerificationIcon != null) extras.putParcelable(EXTRA_VERIFICATION_ICON, mVerificationIcon);
      if (mVerificationText != null) extras.putCharSequence(EXTRA_VERIFICATION_TEXT, mVerificationText);
      if (mAnswerIntent != null) extras.putParcelable(EXTRA_ANSWER_INTENT, mAnswerIntent);
      if (mDeclineIntent != null) extras.putParcelable(EXTRA_DECLINE_INTENT, mDeclineIntent);
      if (mHangUpIntent != null) extras.putParcelable(EXTRA_HANG_UP_INTENT, mHangUpIntent);
      if (mAnswerButtonColor != null) extras.putInt(EXTRA_ANSWER_COLOR, mAnswerButtonColor);
      if (mDeclineButtonColor != null) extras.putInt(EXTRA_DECLINE_COLOR, mDeclineButtonColor);
    }
    @Override void restoreFromExtras(Bundle extras) {
      super.restoreFromExtras(extras);
      mCallType = extras.getInt(EXTRA_CALL_TYPE);
      mIsVideo = extras.getBoolean(EXTRA_CALL_IS_VIDEO);
      mPerson = extras.getParcelable(EXTRA_CALL_PERSON);
      mVerificationIcon = extras.getParcelable(EXTRA_VERIFICATION_ICON);
      mVerificationText = extras.getCharSequence(EXTRA_VERIFICATION_TEXT);
      mAnswerIntent = extras.getParcelable(EXTRA_ANSWER_INTENT);
      mDeclineIntent = extras.getParcelable(EXTRA_DECLINE_INTENT);
      mHangUpIntent = extras.getParcelable(EXTRA_HANG_UP_INTENT);
      mAnswerButtonColor = extras.containsKey(EXTRA_ANSWER_COLOR) ? extras.getInt(EXTRA_ANSWER_COLOR) : null;
      mDeclineButtonColor = extras.containsKey(EXTRA_DECLINE_COLOR) ? extras.getInt(EXTRA_DECLINE_COLOR) : null;
    }
  }

  // ================================================================ extenders
  public interface Extender { Builder extend(Builder builder); }

  /** wearable options, kept in the extras (android.wearable.EXTENSIONS) as the platform does */
  public static final class WearableExtender implements Extender {
    public static final int UNSET_ACTION_INDEX = -1, SIZE_DEFAULT = 0, SIZE_XSMALL = 1, SIZE_SMALL = 2, SIZE_MEDIUM = 3, SIZE_LARGE = 4,
        SIZE_FULL_SCREEN = 5, SCREEN_TIMEOUT_SHORT = 0, SCREEN_TIMEOUT_LONG = -1;
    private static final String EXTRA = "android.wearable.EXTENSIONS";
    private static final int FLAG_CONTENT_INTENT_AVAILABLE_OFFLINE = 1, FLAG_HINT_HIDE_ICON = 1 << 1, FLAG_HINT_SHOW_BACKGROUND_ONLY = 1 << 2,
        FLAG_START_SCROLL_BOTTOM = 1 << 3, FLAG_HINT_AVOID_BACKGROUND_CLIPPING = 1 << 4, FLAG_BIG_PICTURE_AMBIENT = 1 << 5,
        FLAG_HINT_CONTENT_INTENT_LAUNCHES_ACTIVITY = 1 << 6;
    private ArrayList<Action> mActions = new ArrayList<>();
    private int mFlags = FLAG_CONTENT_INTENT_AVAILABLE_OFFLINE;
    private PendingIntent mDisplayIntent;
    private ArrayList<Notification> mPages = new ArrayList<>();
    private Bitmap mBackground;
    private int mContentIcon, mContentIconGravity = android.view.Gravity.END, mContentActionIndex = UNSET_ACTION_INDEX,
        mCustomSizePreset = SIZE_DEFAULT, mCustomContentHeight, mGravity = android.view.Gravity.BOTTOM, mHintScreenTimeout;
    private String mDismissalId, mBridgeTag;

    public WearableExtender() {}
    public WearableExtender(Notification notif) {
      Bundle w = notif.extras.getBundle(EXTRA);
      if (w == null) return;
      Parcelable[] actions = w.getParcelableArray("actions");
      if (actions != null) for (Parcelable p : actions) if (p instanceof Action) mActions.add((Action) p);
      mFlags = w.getInt("flags", FLAG_CONTENT_INTENT_AVAILABLE_OFFLINE);
      mDisplayIntent = w.getParcelable("displayIntent");
      Parcelable[] pages = w.getParcelableArray("pages");
      if (pages != null) for (Parcelable p : pages) if (p instanceof Notification) mPages.add((Notification) p);
      mBackground = w.getParcelable("background");
      mContentIcon = w.getInt("contentIcon");
      mContentIconGravity = w.getInt("contentIconGravity", android.view.Gravity.END);
      mContentActionIndex = w.getInt("contentActionIndex", UNSET_ACTION_INDEX);
      mCustomSizePreset = w.getInt("customSizePreset", SIZE_DEFAULT);
      mCustomContentHeight = w.getInt("customContentHeight");
      mGravity = w.getInt("gravity", android.view.Gravity.BOTTOM);
      mHintScreenTimeout = w.getInt("hintScreenTimeout");
      mDismissalId = w.getString("dismissalId");
      mBridgeTag = w.getString("bridgeTag");
    }
    @Override public Builder extend(Builder builder) {
      Bundle w = new Bundle();
      if (!mActions.isEmpty()) w.putParcelableArray("actions", mActions.toArray(new Action[0]));
      if (mFlags != FLAG_CONTENT_INTENT_AVAILABLE_OFFLINE) w.putInt("flags", mFlags);
      if (mDisplayIntent != null) w.putParcelable("displayIntent", mDisplayIntent);
      if (!mPages.isEmpty()) w.putParcelableArray("pages", mPages.toArray(new Notification[0]));
      if (mBackground != null) w.putParcelable("background", mBackground);
      if (mContentIcon != 0) w.putInt("contentIcon", mContentIcon);
      if (mContentIconGravity != android.view.Gravity.END) w.putInt("contentIconGravity", mContentIconGravity);
      if (mContentActionIndex != UNSET_ACTION_INDEX) w.putInt("contentActionIndex", mContentActionIndex);
      if (mCustomSizePreset != SIZE_DEFAULT) w.putInt("customSizePreset", mCustomSizePreset);
      if (mCustomContentHeight != 0) w.putInt("customContentHeight", mCustomContentHeight);
      if (mGravity != android.view.Gravity.BOTTOM) w.putInt("gravity", mGravity);
      if (mHintScreenTimeout != 0) w.putInt("hintScreenTimeout", mHintScreenTimeout);
      if (mDismissalId != null) w.putString("dismissalId", mDismissalId);
      if (mBridgeTag != null) w.putString("bridgeTag", mBridgeTag);
      builder.getExtras().putBundle(EXTRA, w);
      return builder;
    }
    @Override public WearableExtender clone() {
      WearableExtender e = new WearableExtender();
      e.mActions = new ArrayList<>(mActions); e.mFlags = mFlags; e.mDisplayIntent = mDisplayIntent; e.mPages = new ArrayList<>(mPages);
      e.mBackground = mBackground; e.mContentIcon = mContentIcon; e.mContentIconGravity = mContentIconGravity;
      e.mContentActionIndex = mContentActionIndex; e.mCustomSizePreset = mCustomSizePreset; e.mCustomContentHeight = mCustomContentHeight;
      e.mGravity = mGravity; e.mHintScreenTimeout = mHintScreenTimeout; e.mDismissalId = mDismissalId; e.mBridgeTag = mBridgeTag;
      return e;
    }
    private WearableExtender flag(int mask, boolean value) { if (value) mFlags |= mask; else mFlags &= ~mask; return this; }
    public WearableExtender addAction(Action action) { mActions.add(action); return this; }
    public WearableExtender addActions(List<Action> actions) { mActions.addAll(actions); return this; }
    public WearableExtender clearActions() { mActions.clear(); return this; }
    public List<Action> getActions() { return mActions; }
    @Deprecated public WearableExtender setDisplayIntent(PendingIntent intent) { mDisplayIntent = intent; return this; }
    @Deprecated public PendingIntent getDisplayIntent() { return mDisplayIntent; }
    @Deprecated public WearableExtender addPage(Notification page) { mPages.add(page); return this; }
    @Deprecated public WearableExtender addPages(List<Notification> pages) { mPages.addAll(pages); return this; }
    @Deprecated public WearableExtender clearPages() { mPages.clear(); return this; }
    @Deprecated public List<Notification> getPages() { return mPages; }
    @Deprecated public WearableExtender setBackground(Bitmap background) { mBackground = background; return this; }
    @Deprecated public Bitmap getBackground() { return mBackground; }
    @Deprecated public WearableExtender setContentIcon(int icon) { mContentIcon = icon; return this; }
    @Deprecated public int getContentIcon() { return mContentIcon; }
    @Deprecated public WearableExtender setContentIconGravity(int contentIconGravity) { mContentIconGravity = contentIconGravity; return this; }
    @Deprecated public int getContentIconGravity() { return mContentIconGravity; }
    public WearableExtender setContentAction(int actionIndex) { mContentActionIndex = actionIndex; return this; }
    public int getContentAction() { return mContentActionIndex; }
    @Deprecated public WearableExtender setGravity(int gravity) { mGravity = gravity; return this; }
    @Deprecated public int getGravity() { return mGravity; }
    @Deprecated public WearableExtender setCustomSizePreset(int sizePreset) { mCustomSizePreset = sizePreset; return this; }
    @Deprecated public int getCustomSizePreset() { return mCustomSizePreset; }
    @Deprecated public WearableExtender setCustomContentHeight(int height) { mCustomContentHeight = height; return this; }
    @Deprecated public int getCustomContentHeight() { return mCustomContentHeight; }
    public WearableExtender setStartScrollBottom(boolean startScrollBottom) { return flag(FLAG_START_SCROLL_BOTTOM, startScrollBottom); }
    public boolean getStartScrollBottom() { return (mFlags & FLAG_START_SCROLL_BOTTOM) != 0; }
    public WearableExtender setContentIntentAvailableOffline(boolean available) { return flag(FLAG_CONTENT_INTENT_AVAILABLE_OFFLINE, available); }
    public boolean getContentIntentAvailableOffline() { return (mFlags & FLAG_CONTENT_INTENT_AVAILABLE_OFFLINE) != 0; }
    @Deprecated public WearableExtender setHintHideIcon(boolean hint) { return flag(FLAG_HINT_HIDE_ICON, hint); }
    @Deprecated public boolean getHintHideIcon() { return (mFlags & FLAG_HINT_HIDE_ICON) != 0; }
    @Deprecated public WearableExtender setHintShowBackgroundOnly(boolean hint) { return flag(FLAG_HINT_SHOW_BACKGROUND_ONLY, hint); }
    @Deprecated public boolean getHintShowBackgroundOnly() { return (mFlags & FLAG_HINT_SHOW_BACKGROUND_ONLY) != 0; }
    @Deprecated public WearableExtender setHintAvoidBackgroundClipping(boolean hint) { return flag(FLAG_HINT_AVOID_BACKGROUND_CLIPPING, hint); }
    @Deprecated public boolean getHintAvoidBackgroundClipping() { return (mFlags & FLAG_HINT_AVOID_BACKGROUND_CLIPPING) != 0; }
    @Deprecated public WearableExtender setHintScreenTimeout(int timeout) { mHintScreenTimeout = timeout; return this; }
    @Deprecated public int getHintScreenTimeout() { return mHintScreenTimeout; }
    @Deprecated public WearableExtender setHintAmbientBigPicture(boolean hint) { return flag(FLAG_BIG_PICTURE_AMBIENT, hint); }
    @Deprecated public boolean getHintAmbientBigPicture() { return (mFlags & FLAG_BIG_PICTURE_AMBIENT) != 0; }
    public WearableExtender setHintContentIntentLaunchesActivity(boolean hint) { return flag(FLAG_HINT_CONTENT_INTENT_LAUNCHES_ACTIVITY, hint); }
    public boolean getHintContentIntentLaunchesActivity() { return (mFlags & FLAG_HINT_CONTENT_INTENT_LAUNCHES_ACTIVITY) != 0; }
    public WearableExtender setDismissalId(String dismissalId) { mDismissalId = dismissalId; return this; }
    public String getDismissalId() { return mDismissalId; }
    public WearableExtender setBridgeTag(String bridgeTag) { mBridgeTag = bridgeTag; return this; }
    public String getBridgeTag() { return mBridgeTag; }
  }

  /** car options, kept in the extras (android.car.EXTENSIONS) */
  public static final class CarExtender implements Extender {
    private static final String EXTRA = "android.car.EXTENSIONS";
    private Bitmap mLargeIcon;
    private UnreadConversation mUnreadConversation;
    private int mColor = COLOR_DEFAULT;
    public CarExtender() {}
    public CarExtender(Notification notif) {
      Bundle car = notif.extras.getBundle(EXTRA);
      if (car == null) return;
      mLargeIcon = car.getParcelable("large_icon");
      mColor = car.getInt("app_color", COLOR_DEFAULT);
      Bundle b = car.getBundle("car_conversation");
      mUnreadConversation = b == null ? null : UnreadConversation.fromBundle(b);
    }
    @Override public Notification.Builder extend(Notification.Builder builder) {
      Bundle car = new Bundle();
      if (mLargeIcon != null) car.putParcelable("large_icon", mLargeIcon);
      if (mColor != COLOR_DEFAULT) car.putInt("app_color", mColor);
      if (mUnreadConversation != null) car.putBundle("car_conversation", mUnreadConversation.toBundle());
      builder.getExtras().putBundle(EXTRA, car);
      return builder;
    }
    public CarExtender setColor(int color) { mColor = color; return this; }
    public int getColor() { return mColor; }
    public CarExtender setLargeIcon(Bitmap largeIcon) { mLargeIcon = largeIcon; return this; }
    public Bitmap getLargeIcon() { return mLargeIcon; }
    public CarExtender setUnreadConversation(UnreadConversation unreadConversation) { mUnreadConversation = unreadConversation; return this; }
    public UnreadConversation getUnreadConversation() { return mUnreadConversation; }

    public static class UnreadConversation {
      private final String[] mMessages;
      private final RemoteInput mRemoteInput;
      private final PendingIntent mReplyPendingIntent, mReadPendingIntent;
      private final String[] mParticipants;
      private final long mLatestTimestamp;
      UnreadConversation(String[] messages, RemoteInput remoteInput, PendingIntent replyPendingIntent, PendingIntent readPendingIntent,
          String[] participants, long latestTimestamp) {
        mMessages = messages; mRemoteInput = remoteInput; mReadPendingIntent = readPendingIntent; mReplyPendingIntent = replyPendingIntent;
        mParticipants = participants; mLatestTimestamp = latestTimestamp;
      }
      public String[] getMessages() { return mMessages; }
      public RemoteInput getRemoteInput() { return mRemoteInput; }
      public PendingIntent getReplyPendingIntent() { return mReplyPendingIntent; }
      public PendingIntent getReadPendingIntent() { return mReadPendingIntent; }
      public String[] getParticipants() { return mParticipants; }
      public String getParticipant() { return mParticipants.length > 0 ? mParticipants[0] : null; }
      public long getLatestTimestamp() { return mLatestTimestamp; }
      Bundle toBundle() {
        Bundle b = new Bundle();
        b.putStringArray("messages", mMessages);
        b.putParcelable("remote_input", mRemoteInput);
        b.putParcelable("on_reply", mReplyPendingIntent);
        b.putParcelable("on_read", mReadPendingIntent);
        b.putStringArray("participants", mParticipants);
        b.putLong("timestamp", mLatestTimestamp);
        return b;
      }
      static UnreadConversation fromBundle(Bundle b) {
        String[] participants = b.getStringArray("participants");
        if (participants == null || participants.length != 1) return null;
        return new UnreadConversation(b.getStringArray("messages"), (RemoteInput) b.getParcelable("remote_input"),
            (PendingIntent) b.getParcelable("on_reply"), (PendingIntent) b.getParcelable("on_read"), participants, b.getLong("timestamp"));
      }
    }

    public static class Builder {
      private final List<String> mMessages = new ArrayList<>();
      private final String mParticipant;
      private RemoteInput mRemoteInput;
      private PendingIntent mReadPendingIntent, mReplyPendingIntent;
      private long mLatestTimestamp;
      public Builder(String name) { mParticipant = name; }
      public Builder addMessage(String message) { mMessages.add(message); return this; }
      public Builder setReplyAction(PendingIntent pendingIntent, RemoteInput remoteInput) {
        mRemoteInput = remoteInput;
        mReplyPendingIntent = pendingIntent;
        return this;
      }
      public Builder setReadPendingIntent(PendingIntent pendingIntent) { mReadPendingIntent = pendingIntent; return this; }
      public Builder setLatestTimestamp(long timestamp) { mLatestTimestamp = timestamp; return this; }
      public UnreadConversation build() {
        return new UnreadConversation(mMessages.toArray(new String[0]), mRemoteInput, mReplyPendingIntent, mReadPendingIntent,
            new String[] {mParticipant}, mLatestTimestamp);
      }
    }
  }

  /** TV options, kept in the extras (android.tv.EXTENSIONS) */
  public static final class TvExtender implements Extender {
    private static final String EXTRA = "android.tv.EXTENSIONS";
    private static final int FLAG_AVAILABLE_ON_TV = 1;
    private int mFlags;
    private String mChannelId;
    private PendingIntent mContentIntent, mDeleteIntent;
    private boolean mSuppressShowOverApps;
    public TvExtender() { mFlags = FLAG_AVAILABLE_ON_TV; }
    public TvExtender(Notification notif) {
      Bundle tv = notif.extras.getBundle(EXTRA);
      if (tv == null) return;
      mFlags = tv.getInt("flags");
      mChannelId = tv.getString("channel_id");
      mSuppressShowOverApps = tv.getBoolean("suppressShowOverApps");
      mContentIntent = tv.getParcelable("content_intent");
      mDeleteIntent = tv.getParcelable("delete_intent");
    }
    @Override public Builder extend(Builder builder) {
      Bundle tv = new Bundle();
      tv.putInt("flags", mFlags);
      tv.putString("channel_id", mChannelId);
      tv.putBoolean("suppressShowOverApps", mSuppressShowOverApps);
      if (mContentIntent != null) tv.putParcelable("content_intent", mContentIntent);
      if (mDeleteIntent != null) tv.putParcelable("delete_intent", mDeleteIntent);
      builder.getExtras().putBundle(EXTRA, tv);
      return builder;
    }
    public boolean isAvailableOnTv() { return (mFlags & FLAG_AVAILABLE_ON_TV) != 0; }
    public TvExtender setChannelId(String channelId) { mChannelId = channelId; return this; }
    public String getChannelId() { return mChannelId; }
    public TvExtender setContentIntent(PendingIntent intent) { mContentIntent = intent; return this; }
    public PendingIntent getContentIntent() { return mContentIntent; }
    public TvExtender setDeleteIntent(PendingIntent intent) { mDeleteIntent = intent; return this; }
    public PendingIntent getDeleteIntent() { return mDeleteIntent; }
    public TvExtender setSuppressShowOverApps(boolean suppress) { mSuppressShowOverApps = suppress; return this; }
    public boolean isSuppressShowOverApps() { return mSuppressShowOverApps; }
  }

  // ================================================================ bubbles
  public static final class BubbleMetadata implements Parcelable {
    private static final int FLAG_AUTO_EXPAND_BUBBLE = 1, FLAG_SUPPRESS_NOTIFICATION = 2, FLAG_SUPPRESSABLE_BUBBLE = 4, FLAG_SUPPRESS_BUBBLE = 8;
    private final PendingIntent mPendingIntent, mDeleteIntent;
    private final Icon mIcon;
    private final int mDesiredHeight, mDesiredHeightResId;
    private final int mFlags;
    private final String mShortcutId;
    private BubbleMetadata(PendingIntent expandIntent, PendingIntent deleteIntent, Icon icon, int height, int heightResId, String shortcutId, int flags) {
      mPendingIntent = expandIntent; mDeleteIntent = deleteIntent; mIcon = icon; mDesiredHeight = height; mDesiredHeightResId = heightResId;
      mShortcutId = shortcutId; mFlags = flags;
    }
    public String getShortcutId() { return mShortcutId; }
    public PendingIntent getIntent() { return mPendingIntent; }
    public PendingIntent getDeleteIntent() { return mDeleteIntent; }
    public Icon getIcon() { return mIcon; }
    public int getDesiredHeight() { return mDesiredHeight; }
    public int getDesiredHeightResId() { return mDesiredHeightResId; }
    public boolean getAutoExpandBubble() { return (mFlags & FLAG_AUTO_EXPAND_BUBBLE) != 0; }
    public boolean isNotificationSuppressed() { return (mFlags & FLAG_SUPPRESS_NOTIFICATION) != 0; }
    public boolean isBubbleSuppressable() { return (mFlags & FLAG_SUPPRESSABLE_BUBBLE) != 0; }
    public boolean isBubbleSuppressed() { return (mFlags & FLAG_SUPPRESS_BUBBLE) != 0; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel out, int flags) {
      out.writeParcelable(mPendingIntent, flags); out.writeParcelable(mDeleteIntent, flags); out.writeParcelable(mIcon, flags);
      out.writeInt(mDesiredHeight); out.writeInt(mDesiredHeightResId); out.writeString(mShortcutId); out.writeInt(mFlags);
    }
    public static final Parcelable.Creator<BubbleMetadata> CREATOR = new Parcelable.Creator<BubbleMetadata>() {
      @Override public BubbleMetadata createFromParcel(Parcel in) {
        ClassLoader cl = BubbleMetadata.class.getClassLoader();
        return new BubbleMetadata((PendingIntent) in.readParcelable(cl), (PendingIntent) in.readParcelable(cl), (Icon) in.readParcelable(cl),
            in.readInt(), in.readInt(), in.readString(), in.readInt());
      }
      @Override public BubbleMetadata[] newArray(int size) { return new BubbleMetadata[size]; }
    };

    public static final class Builder {
      private PendingIntent mPendingIntent, mDeleteIntent;
      private Icon mIcon;
      private int mDesiredHeight, mDesiredHeightResId, mFlags;
      private String mShortcutId;
      @Deprecated public Builder() {}
      public Builder(String shortcutId) {
        if (shortcutId == null || shortcutId.isEmpty()) throw new NullPointerException("Bubble requires a non-null shortcut id");
        mShortcutId = shortcutId;
      }
      public Builder(PendingIntent intent, Icon icon) {
        if (intent == null) throw new NullPointerException("Bubble requires non-null pending intent");
        if (icon == null) throw new NullPointerException("Bubbles require non-null icon");
        mPendingIntent = intent;
        mIcon = icon;
      }
      public Builder setIntent(PendingIntent intent) { mPendingIntent = intent; return this; }
      public Builder setIcon(Icon icon) { mIcon = icon; return this; }
      public Builder setDesiredHeight(int height) { mDesiredHeight = Math.max(height, 0); mDesiredHeightResId = 0; return this; }
      public Builder setDesiredHeightResId(int heightResId) { mDesiredHeightResId = heightResId; mDesiredHeight = 0; return this; }
      private Builder flag(int mask, boolean v) { if (v) mFlags |= mask; else mFlags &= ~mask; return this; }
      public Builder setAutoExpandBubble(boolean shouldExpand) { return flag(FLAG_AUTO_EXPAND_BUBBLE, shouldExpand); }
      public Builder setSuppressNotification(boolean shouldSuppressNotif) { return flag(FLAG_SUPPRESS_NOTIFICATION, shouldSuppressNotif); }
      public Builder setSuppressableBubble(boolean suppressBubble) { return flag(FLAG_SUPPRESSABLE_BUBBLE, suppressBubble); }
      public Builder setDeleteIntent(PendingIntent deleteIntent) { mDeleteIntent = deleteIntent; return this; }
      public BubbleMetadata build() {
        if (mShortcutId == null && mPendingIntent == null) throw new NullPointerException("Must supply pending intent or shortcut to bubble");
        if (mShortcutId == null && mIcon == null) throw new NullPointerException("Must supply an icon or shortcut for the bubble");
        return new BubbleMetadata(mPendingIntent, mDeleteIntent, mIcon, mDesiredHeight, mDesiredHeightResId, mShortcutId, mFlags);
      }
    }
  }

}

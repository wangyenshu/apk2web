package android.app.usage;

import android.content.res.Configuration;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.PersistableBundle;
import java.util.ArrayList;
import java.util.List;

/**
 * android.app.usage.UsageEvents: a list of events read in order (getNextEvent copies the next one out). Parceled as
 * the count and each event's fields.
 */
public final class UsageEvents implements Parcelable {
  /** (hidden) what an instant app's package and class names read as */
  public static final String INSTANT_APP_PACKAGE_NAME = "android.instant_app";
  public static final String INSTANT_APP_CLASS_NAME = "android.instant_class";
  private final List<Event> events;
  private int index;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UsageEvents(a2w.Hidden hidden) { this(new ArrayList<Event>()); }

  /** (hidden API) no events */
  public UsageEvents() { this(new ArrayList<Event>()); }

  /** (hidden API) these events, in order */
  public UsageEvents(List<Event> events) { this.events = events; }

  public boolean hasNextEvent() { return index < events.size(); }

  public boolean getNextEvent(Event eventOut) {
    if (eventOut == null) throw new IllegalArgumentException("Given eventOut must not be null");
    if (index >= events.size()) return false;
    eventOut.copyFrom(events.get(index++));
    return true;
  }

  @Override public int describeContents() { return 0; }

  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(events.size() - index);
    for (int i = index; i < events.size(); i++) {
      Event e = events.get(i);
      dest.writeString(e.mPackage);
      dest.writeString(e.mClass);
      dest.writeLong(e.mTimeStamp);
      dest.writeInt(e.mEventType);
      dest.writeString(e.mShortcutId);
      dest.writeInt(e.mBucketAndReason);
      dest.writeInt(e.mInstanceId);
      dest.writeTypedObject(e.mConfiguration, flags);
      dest.writeTypedObject(e.mExtras, flags);
    }
  }

  public static final Creator<UsageEvents> CREATOR = new Creator<UsageEvents>() {
    @Override public UsageEvents createFromParcel(Parcel in) {
      int n = in.readInt();
      ArrayList<Event> l = new ArrayList<>(n);
      for (int i = 0; i < n; i++) {
        Event e = new Event();
        e.mPackage = in.readString();
        e.mClass = in.readString();
        e.mTimeStamp = in.readLong();
        e.mEventType = in.readInt();
        e.mShortcutId = in.readString();
        e.mBucketAndReason = in.readInt();
        e.mInstanceId = in.readInt();
        e.mConfiguration = in.readTypedObject(Configuration.CREATOR);
        e.mExtras = in.readTypedObject(PersistableBundle.CREATOR);
        l.add(e);
      }
      return new UsageEvents(l);
    }
    @Override public UsageEvents[] newArray(int size) { return new UsageEvents[size]; }
  };

  /** an event: what happened to which component of which package, and when */
  public static final class Event {
    public static final int NONE = 0;
    public static final int MOVE_TO_FOREGROUND = 1;
    public static final int ACTIVITY_RESUMED = MOVE_TO_FOREGROUND;
    public static final int MOVE_TO_BACKGROUND = 2;
    public static final int ACTIVITY_PAUSED = MOVE_TO_BACKGROUND;
    public static final int END_OF_DAY = 3;
    public static final int CONTINUE_PREVIOUS_DAY = 4;
    public static final int CONFIGURATION_CHANGE = 5;
    public static final int SYSTEM_INTERACTION = 6;
    public static final int USER_INTERACTION = 7;
    public static final int SHORTCUT_INVOCATION = 8;
    public static final int CHOOSER_ACTION = 9;
    public static final int NOTIFICATION_SEEN = 10;
    public static final int STANDBY_BUCKET_CHANGED = 11;
    public static final int NOTIFICATION_INTERRUPTION = 12;
    public static final int SLICE_PINNED_PRIV = 13;
    public static final int SLICE_PINNED = 14;
    public static final int SCREEN_INTERACTIVE = 15;
    public static final int SCREEN_NON_INTERACTIVE = 16;
    public static final int KEYGUARD_SHOWN = 17;
    public static final int KEYGUARD_HIDDEN = 18;
    public static final int FOREGROUND_SERVICE_START = 19;
    public static final int FOREGROUND_SERVICE_STOP = 20;
    public static final int CONTINUING_FOREGROUND_SERVICE = 21;
    public static final int ROLLOVER_FOREGROUND_SERVICE = 22;
    public static final int ACTIVITY_STOPPED = 23;
    public static final int ACTIVITY_DESTROYED = 24;
    public static final int FLUSH_TO_DISK = 25;
    public static final int DEVICE_SHUTDOWN = 26;
    public static final int DEVICE_STARTUP = 27;
    public static final int USER_UNLOCKED = 28;
    public static final int USER_STOPPED = 29;
    public static final int LOCUS_ID_SET = 30;
    public static final int APP_COMPONENT_USED = 31;
    public static final int MAX_EVENT_TYPE = 31;
    public static final int FLAG_IS_PACKAGE_INSTANT_APP = 1 << 0;
    /** (hidden) the event types' annotation */
    public @interface EventType {}

    /** (hidden fields, as AOSP names them) */
    public String mPackage, mClass, mShortcutId;
    public long mTimeStamp;
    public int mEventType, mBucketAndReason, mInstanceId, mFlags;
    public Configuration mConfiguration;
    public PersistableBundle mExtras;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Event(a2w.Hidden hidden) { }

    public Event() { }

    /** (hidden API) an event of a component */
    public Event(int type, long timeStamp) {
      mEventType = type;
      mTimeStamp = timeStamp;
    }

    void copyFrom(Event o) {
      mPackage = o.mPackage;
      mClass = o.mClass;
      mShortcutId = o.mShortcutId;
      mTimeStamp = o.mTimeStamp;
      mEventType = o.mEventType;
      mBucketAndReason = o.mBucketAndReason;
      mInstanceId = o.mInstanceId;
      mFlags = o.mFlags;
      mConfiguration = o.mConfiguration;
      mExtras = o.mExtras;
    }

    public String getPackageName() { return mPackage; }

    public String getClassName() { return mClass; }

    public long getTimeStamp() { return mTimeStamp; }

    public int getEventType() { return mEventType; }

    public Configuration getConfiguration() { return mConfiguration; }

    public String getShortcutId() { return mShortcutId; }

    public int getAppStandbyBucket() { return (mBucketAndReason & 0xFFFF0000) >>> 16; }

    public PersistableBundle getExtras() { return mExtras == null ? PersistableBundle.EMPTY : mExtras; }

    /** (hidden API) the activity instance, for pairing events */
    public int getInstanceId() { return mInstanceId; }
  }
}

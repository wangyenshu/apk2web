package android.service.notification;

import android.app.Notification;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserHandle;

/** A posted notification with its package, id, tag and post time (NotificationManager.getActiveNotifications). */
public class StatusBarNotification implements Parcelable, Cloneable {
  private final String mPkg, mOpPkg, mTag, mKey, mGroupKey;
  private final int mId, mUid, mInitialPid;
  private final Notification mNotification;
  private final UserHandle mUser;
  private final long mPostTime;
  private String mOverrideGroupKey;

  @Deprecated public StatusBarNotification(String pkg, String opPkg, int id, String tag, int uid, int initialPid, int score, Notification notification,
      UserHandle user, long postTime) {
    this(pkg, opPkg, id, tag, uid, initialPid, notification, user, null, postTime);
  }
  /** not part of the API */
  public StatusBarNotification(String pkg, String opPkg, int id, String tag, int uid, int initialPid, Notification notification, UserHandle user,
      String overrideGroupKey, long postTime) {
    if (pkg == null) throw new NullPointerException();
    if (notification == null) throw new NullPointerException();
    mPkg = pkg; mOpPkg = opPkg; mId = id; mTag = tag; mUid = uid; mInitialPid = initialPid; mNotification = notification;
    mUser = user; mPostTime = postTime; mOverrideGroupKey = overrideGroupKey;
    int userId = user == null ? 0 : user.getIdentifier();
    mKey = userId + "|" + pkg + "|" + id + "|" + tag + "|" + uid;
    mGroupKey = groupKey();
  }
  public StatusBarNotification(Parcel in) {
    mPkg = in.readString(); mOpPkg = in.readString(); mId = in.readInt(); mTag = in.readString(); mUid = in.readInt(); mInitialPid = in.readInt();
    mNotification = new Notification(in);
    mUser = UserHandle.getUserHandleForUid(mUid);
    mOverrideGroupKey = in.readString();
    mPostTime = in.readLong();
    mKey = (mUser == null ? 0 : mUser.getIdentifier()) + "|" + mPkg + "|" + mId + "|" + mTag + "|" + mUid;
    mGroupKey = groupKey();
  }
  private String groupKey() {
    if (mOverrideGroupKey != null) return (mUser == null ? 0 : mUser.getIdentifier()) + "|" + mPkg + "|g:" + mOverrideGroupKey;
    String group = mNotification.getGroup(), sortKey = mNotification.getSortKey();
    if (group == null && sortKey == null) return mKey;
    return (mUser == null ? 0 : mUser.getIdentifier()) + "|" + mPkg + "|" + (group == null ? "c:" + mNotification.getChannelId() : "g:" + group);
  }
  public String getPackageName() { return mPkg; }
  public String getOpPkg() { return mOpPkg; }
  public int getId() { return mId; }
  public String getTag() { return mTag; }
  public int getUid() { return mUid; }
  public Notification getNotification() { return mNotification; }
  @Deprecated public int getUserId() { return mUser == null ? 0 : mUser.getIdentifier(); }
  public UserHandle getUser() { return mUser; }
  public long getPostTime() { return mPostTime; }
  public String getKey() { return mKey; }
  public String getGroupKey() { return mGroupKey; }
  public boolean isGroup() { return mOverrideGroupKey != null || mNotification.getGroup() != null || mNotification.getSortKey() != null; }
  public boolean isAppGroup() { return mNotification.getGroup() != null || mNotification.getSortKey() != null; }
  public boolean isOngoing() { return (mNotification.flags & Notification.FLAG_ONGOING_EVENT) != 0; }
  public boolean isClearable() {
    return (mNotification.flags & Notification.FLAG_ONGOING_EVENT) == 0 && (mNotification.flags & Notification.FLAG_NO_CLEAR) == 0;
  }
  public String getOverrideGroupKey() { return mOverrideGroupKey; }
  public void setOverrideGroupKey(String overrideGroupKey) { mOverrideGroupKey = overrideGroupKey; }
  @Override public StatusBarNotification clone() {
    return new StatusBarNotification(mPkg, mOpPkg, mId, mTag, mUid, mInitialPid, mNotification.clone(), mUser, mOverrideGroupKey, mPostTime);
  }
  @Override public String toString() {
    return String.format("StatusBarNotification(pkg=%s user=%s id=%d tag=%s key=%s: %s)", mPkg, mUser, mId, mTag, mKey, mNotification);
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel out, int flags) {
    out.writeString(mPkg); out.writeString(mOpPkg); out.writeInt(mId); out.writeString(mTag); out.writeInt(mUid); out.writeInt(mInitialPid);
    mNotification.writeToParcel(out, flags);
    out.writeString(mOverrideGroupKey);
    out.writeLong(mPostTime);
  }
  public static final Parcelable.Creator<StatusBarNotification> CREATOR = new Parcelable.Creator<StatusBarNotification>() {
    @Override public StatusBarNotification createFromParcel(Parcel in) { return new StatusBarNotification(in); }
    @Override public StatusBarNotification[] newArray(int size) { return new StatusBarNotification[size]; }
  };
}

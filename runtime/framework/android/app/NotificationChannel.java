package android.app;

import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.VibrationEffect;
import java.util.Arrays;
import java.util.Objects;

/** A notification channel (API 26): the app's settings; there is no user to change them on the page. */
public final class NotificationChannel implements Parcelable {
  public static final String DEFAULT_CHANNEL_ID = "miscellaneous", EDIT_CONVERSATION = "conversation", EDIT_IMPORTANCE = "importance",
      EDIT_LAUNCHER = "launcher", EDIT_LOCKED_DEVICE = "locked", EDIT_SOUND = "sound", EDIT_VIBRATION = "vibration", EDIT_ZEN = "zen";
  private static final int MAX_TEXT_LENGTH = 1000;
  private final String mId;
  private String mName, mDesc, mGroup, mParentId, mConversationId;
  private int mImportance, mLockscreenVisibility = -1000, mLightColor;
  private boolean mBypassDnd, mLights, mVibrationEnabled, mShowBadge = true, mBlockable, mAllowBubbles, mImportantConversation, mDemoted;
  private Uri mSound = android.provider.Settings.System.DEFAULT_NOTIFICATION_URI;
  private AudioAttributes mAudioAttributes = Notification.AUDIO_ATTRIBUTES_DEFAULT;
  private long[] mVibration;
  private VibrationEffect mVibrationEffect;

  public NotificationChannel(String id, CharSequence name, int importance) {
    mId = id == null ? null : id.length() > MAX_TEXT_LENGTH ? id.substring(0, MAX_TEXT_LENGTH) : id;
    mName = name == null ? null : name.toString();
    mImportance = importance;
  }
  private static String trim(CharSequence s) {
    if (s == null) return null;
    String t = s.toString();
    return t.length() > MAX_TEXT_LENGTH ? t.substring(0, MAX_TEXT_LENGTH) : t;
  }
  public String getId() { return mId; }
  public CharSequence getName() { return mName; }
  public void setName(CharSequence name) { mName = trim(name); }
  public String getDescription() { return mDesc; }
  public void setDescription(String description) { mDesc = trim(description); }
  public String getGroup() { return mGroup; }
  public void setGroup(String groupId) { mGroup = groupId; }
  public int getImportance() { return mImportance; }
  public void setImportance(int importance) { mImportance = importance; }
  public boolean canBypassDnd() { return mBypassDnd; }
  public void setBypassDnd(boolean bypassDnd) { mBypassDnd = bypassDnd; }
  public int getLockscreenVisibility() { return mLockscreenVisibility; }
  public void setLockscreenVisibility(int lockscreenVisibility) { mLockscreenVisibility = lockscreenVisibility; }
  public boolean canShowBadge() { return mShowBadge; }
  public void setShowBadge(boolean showBadge) { mShowBadge = showBadge; }
  public Uri getSound() { return mSound; }
  public AudioAttributes getAudioAttributes() { return mAudioAttributes; }
  public void setSound(Uri sound, AudioAttributes audioAttributes) { mSound = sound; mAudioAttributes = audioAttributes; }
  public boolean shouldShowLights() { return mLights; }
  public void enableLights(boolean lights) { mLights = lights; }
  public int getLightColor() { return mLightColor; }
  public void setLightColor(int argb) { mLightColor = argb; }
  public boolean shouldVibrate() { return mVibrationEnabled; }
  public void enableVibration(boolean vibration) { mVibrationEnabled = vibration; }
  public long[] getVibrationPattern() { return mVibration; }
  /** a pattern turns vibration on (when it has a duration) */
  public void setVibrationPattern(long[] vibrationPattern) {
    mVibrationEnabled = vibrationPattern != null && vibrationPattern.length > 0;
    mVibration = vibrationPattern;
    mVibrationEffect = null;
  }
  public VibrationEffect getVibrationEffect() { return mVibrationEffect; }
  public void setVibrationEffect(VibrationEffect effect) {
    mVibrationEnabled = effect != null;
    mVibrationEffect = effect;
  }
  public boolean isBlockable() { return mBlockable; }
  public void setBlockable(boolean blockable) { mBlockable = blockable; }
  public boolean canBubble() { return mAllowBubbles; }
  public void setAllowBubbles(boolean allowBubbles) { mAllowBubbles = allowBubbles; }
  public void setConversationId(String parentChannelId, String conversationId) { mParentId = parentChannelId; mConversationId = conversationId; }
  public String getParentChannelId() { return mParentId; }
  public String getConversationId() { return mConversationId; }
  public boolean isConversation() { return mParentId != null && !mParentId.isEmpty(); }
  public boolean isImportantConversation() { return mImportantConversation; }
  public boolean isDemoted() { return mDemoted; }
  /** the user has changed nothing on the page */
  public boolean hasUserSetImportance() { return false; }
  public boolean hasUserSetSound() { return false; }

  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof NotificationChannel)) return false;
    NotificationChannel t = (NotificationChannel) o;
    return mImportance == t.mImportance && mBypassDnd == t.mBypassDnd && mLockscreenVisibility == t.mLockscreenVisibility && mLights == t.mLights
        && mLightColor == t.mLightColor && mVibrationEnabled == t.mVibrationEnabled && mShowBadge == t.mShowBadge && mBlockable == t.mBlockable
        && mAllowBubbles == t.mAllowBubbles && Objects.equals(mId, t.mId) && Objects.equals(mName, t.mName) && Objects.equals(mDesc, t.mDesc)
        && Objects.equals(mSound, t.mSound) && Arrays.equals(mVibration, t.mVibration) && Objects.equals(mVibrationEffect, t.mVibrationEffect)
        && Objects.equals(mGroup, t.mGroup) && Objects.equals(mAudioAttributes, t.mAudioAttributes) && Objects.equals(mParentId, t.mParentId)
        && Objects.equals(mConversationId, t.mConversationId);
  }
  @Override public int hashCode() {
    return 31 * Objects.hash(mId, mName, mDesc, mImportance, mBypassDnd, mLockscreenVisibility, mSound, mLights, mLightColor, mVibrationEnabled,
        mShowBadge, mGroup, mAudioAttributes, mBlockable, mAllowBubbles, mParentId, mConversationId) + Arrays.hashCode(mVibration);
  }
  @Override public String toString() {
    return "NotificationChannel{mId='" + mId + "', mName=" + mName + ", mDescription=" + (mDesc != null ? "hasDescription " : "") + ", mImportance="
        + mImportance + ", mBypassDnd=" + mBypassDnd + ", mLockscreenVisibility=" + mLockscreenVisibility + ", mSound=" + mSound + ", mLights=" + mLights
        + ", mLightColor=" + mLightColor + ", mVibrationPattern=" + Arrays.toString(mVibration) + ", mVibrationEffect=" + mVibrationEffect
        + ", mShowBadge=" + mShowBadge + ", mGroup='" + mGroup + "', mAudioAttributes=" + mAudioAttributes + ", mBlockableSystem=" + mBlockable
        + ", mAllowBubbles=" + mAllowBubbles + ", mParentId=" + mParentId + ", mConversationId=" + mConversationId + "}";
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(mId); dest.writeString(mName); dest.writeString(mDesc); dest.writeString(mGroup); dest.writeString(mParentId);
    dest.writeString(mConversationId); dest.writeInt(mImportance); dest.writeInt(mLockscreenVisibility); dest.writeInt(mLightColor);
    dest.writeInt((mBypassDnd ? 1 : 0) | (mLights ? 2 : 0) | (mVibrationEnabled ? 4 : 0) | (mShowBadge ? 8 : 0) | (mBlockable ? 16 : 0)
        | (mAllowBubbles ? 32 : 0) | (mImportantConversation ? 64 : 0) | (mDemoted ? 128 : 0));
    dest.writeParcelable(mSound, flags); dest.writeParcelable(mAudioAttributes, flags); dest.writeLongArray(mVibration);
    dest.writeParcelable(mVibrationEffect, flags);
  }
  public static final Parcelable.Creator<NotificationChannel> CREATOR = new Parcelable.Creator<NotificationChannel>() {
    @Override public NotificationChannel createFromParcel(Parcel in) {
      ClassLoader cl = NotificationChannel.class.getClassLoader();
      String id = in.readString(), name = in.readString();
      NotificationChannel c = new NotificationChannel(id, name, 0);
      c.mDesc = in.readString(); c.mGroup = in.readString(); c.mParentId = in.readString(); c.mConversationId = in.readString();
      c.mImportance = in.readInt(); c.mLockscreenVisibility = in.readInt(); c.mLightColor = in.readInt();
      int f = in.readInt();
      c.mBypassDnd = (f & 1) != 0; c.mLights = (f & 2) != 0; c.mVibrationEnabled = (f & 4) != 0; c.mShowBadge = (f & 8) != 0;
      c.mBlockable = (f & 16) != 0; c.mAllowBubbles = (f & 32) != 0; c.mImportantConversation = (f & 64) != 0; c.mDemoted = (f & 128) != 0;
      c.mSound = in.readParcelable(cl); c.mAudioAttributes = in.readParcelable(cl); c.mVibration = in.createLongArray();
      c.mVibrationEffect = in.readParcelable(cl);
      return c;
    }
    @Override public NotificationChannel[] newArray(int size) { return new NotificationChannel[size]; }
  };
}

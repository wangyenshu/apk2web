package android.app;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A group of notification channels (API 26). */
public final class NotificationChannelGroup implements Parcelable {
  private static final int MAX_TEXT_LENGTH = 1000;
  private final String mId;
  private CharSequence mName;
  private String mDescription;
  private boolean mBlocked;
  private List<NotificationChannel> mChannels = new ArrayList<>();

  public NotificationChannelGroup(String id, CharSequence name) {
    mId = id == null ? null : id.length() > MAX_TEXT_LENGTH ? id.substring(0, MAX_TEXT_LENGTH) : id;
    mName = name == null ? null : name.length() > MAX_TEXT_LENGTH ? name.subSequence(0, MAX_TEXT_LENGTH) : name;
  }
  public String getId() { return mId; }
  public CharSequence getName() { return mName; }
  public String getDescription() { return mDescription; }
  public void setDescription(String description) {
    mDescription = description == null ? null : description.length() > MAX_TEXT_LENGTH ? description.substring(0, MAX_TEXT_LENGTH) : description;
  }
  /** the channels of the group, as NotificationManager returns them */
  public List<NotificationChannel> getChannels() { return mChannels; }
  public boolean isBlocked() { return mBlocked; }
  void setChannels(List<NotificationChannel> channels) { mChannels = channels; }

  @Override public NotificationChannelGroup clone() {
    NotificationChannelGroup g = new NotificationChannelGroup(mId, mName);
    g.mDescription = mDescription;
    g.mBlocked = mBlocked;
    g.mChannels = new ArrayList<>(mChannels);
    return g;
  }
  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof NotificationChannelGroup)) return false;
    NotificationChannelGroup t = (NotificationChannelGroup) o;
    return mBlocked == t.mBlocked && Objects.equals(mId, t.mId) && Objects.equals(String.valueOf(mName), String.valueOf(t.mName))
        && Objects.equals(mDescription, t.mDescription) && Objects.equals(mChannels, t.mChannels);
  }
  @Override public int hashCode() { return Objects.hash(mId, String.valueOf(mName), mDescription, mBlocked, mChannels); }
  @Override public String toString() {
    return "NotificationChannelGroup{mId='" + mId + "', mName=" + mName + ", mDescription=" + (mDescription != null ? "hasDescription " : "")
        + ", mBlocked=" + mBlocked + ", mChannels=" + mChannels + "}";
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(mId);
    android.text.TextUtils.writeToParcel(mName, dest, 0);
    dest.writeString(mDescription);
    dest.writeInt(mBlocked ? 1 : 0);
    dest.writeTypedList(mChannels);
  }
  public static final Parcelable.Creator<NotificationChannelGroup> CREATOR = new Parcelable.Creator<NotificationChannelGroup>() {
    @Override public NotificationChannelGroup createFromParcel(Parcel in) {
      NotificationChannelGroup g = new NotificationChannelGroup(in.readString(), android.text.TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in));
      g.mDescription = in.readString();
      g.mBlocked = in.readInt() != 0;
      g.mChannels = in.createTypedArrayList(NotificationChannel.CREATOR);
      return g;
    }
    @Override public NotificationChannelGroup[] newArray(int size) { return new NotificationChannelGroup[size]; }
  };
}

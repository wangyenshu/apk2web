package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserHandle;

/**
 * @hide A user of the device (AOSP's UserInfo, as far as the framework here reads it): the device has the one, the owner
 * (user 0, a full system user, admin and primary).
 */
public class UserInfo implements Parcelable {
  public static final int FLAG_PRIMARY = 0x00000001, FLAG_ADMIN = 0x00000002, FLAG_GUEST = 0x00000004, FLAG_RESTRICTED = 0x00000008,
      FLAG_INITIALIZED = 0x00000010, FLAG_MANAGED_PROFILE = 0x00000020, FLAG_DISABLED = 0x00000040, FLAG_QUIET_MODE = 0x00000080,
      FLAG_EPHEMERAL = 0x00000100, FLAG_DEMO = 0x00000200, FLAG_FULL = 0x00000400, FLAG_SYSTEM = 0x00000800, FLAG_PROFILE = 0x00001000,
      FLAG_EPHEMERAL_ON_CREATE = 0x00002000, FLAG_MAIN = 0x00004000, FLAG_FOR_TESTING = 0x00008000;
  public static final int NO_PROFILE_GROUP_ID = -10000;   // UserHandle.USER_NULL

  public int id;
  public int serialNumber;
  public String name;
  public String iconPath;
  public int flags;
  public long creationTime;
  public long lastLoggedInTime;
  public String lastLoggedInFingerprint;
  public int profileGroupId = NO_PROFILE_GROUP_ID;
  public int restrictedProfileParentId = NO_PROFILE_GROUP_ID;
  public int profileBadge;
  public String userType;
  public boolean partial;
  public boolean guestToRemove;
  public boolean preCreated;
  public boolean convertedFromPreCreated;

  public UserInfo(int id, String name, int flags) { this(id, name, null, flags); }
  public UserInfo(int id, String name, String iconPath, int flags) {
    this.id = id;
    this.name = name;
    this.iconPath = iconPath;
    this.flags = flags;
    this.userType = (flags & FLAG_GUEST) != 0 ? "android.os.usertype.full.GUEST"
        : (flags & FLAG_MANAGED_PROFILE) != 0 ? "android.os.usertype.profile.MANAGED"
        : (flags & FLAG_SYSTEM) != 0 && (flags & FLAG_FULL) == 0 ? "android.os.usertype.system.HEADLESS"
        : (flags & FLAG_SYSTEM) != 0 ? "android.os.usertype.full.SYSTEM" : "android.os.usertype.full.SECONDARY";
  }
  public UserInfo() {}
  public UserInfo(UserInfo orig) {
    id = orig.id; serialNumber = orig.serialNumber; name = orig.name; iconPath = orig.iconPath; flags = orig.flags;
    creationTime = orig.creationTime; lastLoggedInTime = orig.lastLoggedInTime; lastLoggedInFingerprint = orig.lastLoggedInFingerprint;
    profileGroupId = orig.profileGroupId; restrictedProfileParentId = orig.restrictedProfileParentId; profileBadge = orig.profileBadge;
    userType = orig.userType; partial = orig.partial; guestToRemove = orig.guestToRemove; preCreated = orig.preCreated;
    convertedFromPreCreated = orig.convertedFromPreCreated;
  }

  /** the device's owner */
  public static UserInfo owner() {
    UserInfo u = new UserInfo(0, "Owner", FLAG_PRIMARY | FLAG_ADMIN | FLAG_INITIALIZED | FLAG_FULL | FLAG_SYSTEM | FLAG_MAIN);
    u.profileGroupId = 0;
    return u;
  }

  public boolean isPrimary() { return (flags & FLAG_PRIMARY) == FLAG_PRIMARY; }
  public boolean isAdmin() { return (flags & FLAG_ADMIN) == FLAG_ADMIN; }
  public boolean isGuest() { return (flags & FLAG_GUEST) == FLAG_GUEST; }
  public boolean isRestricted() { return (flags & FLAG_RESTRICTED) == FLAG_RESTRICTED; }
  public boolean isProfile() { return (flags & FLAG_PROFILE) != 0 || (flags & FLAG_MANAGED_PROFILE) != 0; }
  public boolean isManagedProfile() { return (flags & FLAG_MANAGED_PROFILE) == FLAG_MANAGED_PROFILE; }
  public boolean isEnabled() { return (flags & FLAG_DISABLED) != FLAG_DISABLED; }
  public boolean isQuietModeEnabled() { return (flags & FLAG_QUIET_MODE) == FLAG_QUIET_MODE; }
  public boolean isEphemeral() { return (flags & FLAG_EPHEMERAL) == FLAG_EPHEMERAL; }
  public boolean isInitialized() { return (flags & FLAG_INITIALIZED) == FLAG_INITIALIZED; }
  public boolean isDemo() { return (flags & FLAG_DEMO) == FLAG_DEMO; }
  public boolean isFull() { return (flags & FLAG_FULL) == FLAG_FULL; }
  public boolean isMain() { return (flags & FLAG_MAIN) == FLAG_MAIN; }
  public boolean isSystemOnly() { return id == UserHandle.USER_SYSTEM && (flags & FLAG_FULL) == 0; }
  public boolean supportsSwitchTo() { return !isProfile() && !partial && !preCreated; }
  public boolean canHaveProfile() { return !isProfile() && !isGuest() && !isRestricted(); }
  public UserHandle getUserHandle() { return UserHandle.of(id); }

  @Override public String toString() { return "UserInfo{" + id + ":" + name + ":" + Integer.toHexString(flags) + "}"; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    dest.writeInt(id); dest.writeString(name); dest.writeString(iconPath); dest.writeInt(flags); dest.writeString(userType);
    dest.writeInt(serialNumber); dest.writeLong(creationTime); dest.writeLong(lastLoggedInTime); dest.writeString(lastLoggedInFingerprint);
    dest.writeInt(profileGroupId); dest.writeInt(restrictedProfileParentId); dest.writeInt(profileBadge);
    dest.writeBoolean(partial); dest.writeBoolean(preCreated); dest.writeBoolean(convertedFromPreCreated); dest.writeBoolean(guestToRemove);
  }
  private UserInfo(Parcel source) {
    id = source.readInt(); name = source.readString(); iconPath = source.readString(); flags = source.readInt(); userType = source.readString();
    serialNumber = source.readInt(); creationTime = source.readLong(); lastLoggedInTime = source.readLong(); lastLoggedInFingerprint = source.readString();
    profileGroupId = source.readInt(); restrictedProfileParentId = source.readInt(); profileBadge = source.readInt();
    partial = source.readBoolean(); preCreated = source.readBoolean(); convertedFromPreCreated = source.readBoolean(); guestToRemove = source.readBoolean();
  }
  public static final Creator<UserInfo> CREATOR = new Creator<UserInfo>() {
    public UserInfo createFromParcel(Parcel source) { return new UserInfo(source); }
    public UserInfo[] newArray(int size) { return new UserInfo[size]; }
  };
}

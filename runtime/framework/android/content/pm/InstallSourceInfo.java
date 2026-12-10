package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** Who installed a package: for a converted app, the store it came from. */
public final class InstallSourceInfo implements Parcelable {
  public static final String ACTION_SESSION_COMMITTED = "android.content.pm.action.SESSION_COMMITTED";
  public static final String ACTION_SESSION_DETAILS = "android.content.pm.action.SESSION_DETAILS";
  public static final String ACTION_SESSION_UPDATED = "android.content.pm.action.SESSION_UPDATED";
  public static final String EXTRA_INSTALL_CONSTRAINTS = "android.content.pm.extra.INSTALL_CONSTRAINTS";
  public static final String EXTRA_INSTALL_CONSTRAINTS_RESULT = "android.content.pm.extra.INSTALL_CONSTRAINTS_RESULT";
  public static final String EXTRA_OTHER_PACKAGE_NAME = "android.content.pm.extra.OTHER_PACKAGE_NAME";
  public static final String EXTRA_PACKAGE_NAME = "android.content.pm.extra.PACKAGE_NAME";
  public static final String EXTRA_PRE_APPROVAL = "android.content.pm.extra.PRE_APPROVAL";
  public static final String EXTRA_SESSION = "android.content.pm.extra.SESSION";
  public static final String EXTRA_SESSION_ID = "android.content.pm.extra.SESSION_ID";
  public static final String EXTRA_STATUS = "android.content.pm.extra.STATUS";
  public static final String EXTRA_STATUS_MESSAGE = "android.content.pm.extra.STATUS_MESSAGE";
  public static final String EXTRA_STORAGE_PATH = "android.content.pm.extra.STORAGE_PATH";
  public static final String EXTRA_UNARCHIVE_ALL_USERS = "android.content.pm.extra.UNARCHIVE_ALL_USERS";
  public static final String EXTRA_UNARCHIVE_ID = "android.content.pm.extra.UNARCHIVE_ID";
  public static final String EXTRA_UNARCHIVE_PACKAGE_NAME = "android.content.pm.extra.UNARCHIVE_PACKAGE_NAME";
  public static final String EXTRA_UNARCHIVE_STATUS = "android.content.pm.extra.UNARCHIVE_STATUS";
  static final int PACKAGE_SOURCE_DOWNLOADED_FILE = 4;
  static final int PACKAGE_SOURCE_LOCAL_FILE = 3;
  static final int PACKAGE_SOURCE_OTHER = 1;
  static final int PACKAGE_SOURCE_STORE = 2;
  static final int PACKAGE_SOURCE_UNSPECIFIED = 0;
  static final int STATUS_FAILURE = 1;
  static final int STATUS_FAILURE_ABORTED = 3;
  static final int STATUS_FAILURE_BLOCKED = 2;
  static final int STATUS_FAILURE_CONFLICT = 5;
  static final int STATUS_FAILURE_INCOMPATIBLE = 7;
  static final int STATUS_FAILURE_INVALID = 4;
  static final int STATUS_FAILURE_STORAGE = 6;
  static final int STATUS_FAILURE_TIMEOUT = 8;
  static final int STATUS_PENDING_USER_ACTION = -1;
  static final int STATUS_SUCCESS = 0;
  static final int UNARCHIVAL_ERROR_INSTALLER_DISABLED = 4;
  static final int UNARCHIVAL_ERROR_INSTALLER_UNINSTALLED = 5;
  static final int UNARCHIVAL_ERROR_INSUFFICIENT_STORAGE = 2;
  static final int UNARCHIVAL_ERROR_NO_CONNECTIVITY = 3;
  static final int UNARCHIVAL_ERROR_USER_ACTION_NEEDED = 1;
  static final int UNARCHIVAL_GENERIC_ERROR = 100;
  static final int UNARCHIVAL_OK = 0;
  private final String mInitiating, mOriginating, mInstalling, mUpdateOwner;
  private final int mPackageSource;
  InstallSourceInfo(String initiating, String originating, String installing, String updateOwner, int packageSource) {
    mInitiating = initiating; mOriginating = originating; mInstalling = installing; mUpdateOwner = updateOwner; mPackageSource = packageSource;
  }
  /** the store as installer and initiator */
  InstallSourceInfo(a2w.Hidden h) { this("com.android.vending", null, "com.android.vending", "com.android.vending", 2 /* PACKAGE_SOURCE_STORE */); }
  public String getInitiatingPackageName() { return mInitiating; }
  public SigningInfo getInitiatingPackageSigningInfo() { return null; }
  public String getOriginatingPackageName() { return mOriginating; }
  public String getInstallingPackageName() { return mInstalling; }
  public String getUpdateOwnerPackageName() { return mUpdateOwner; }
  public int getPackageSource() { return mPackageSource; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(mInitiating); dest.writeString(mOriginating); dest.writeString(mInstalling); dest.writeString(mUpdateOwner);
    dest.writeInt(mPackageSource);
  }
  public static final android.os.Parcelable.Creator<InstallSourceInfo> CREATOR = new android.os.Parcelable.Creator<InstallSourceInfo>() {
    @Override public InstallSourceInfo createFromParcel(Parcel in) { return new InstallSourceInfo(in.readString(), in.readString(), in.readString(), in.readString(), in.readInt()); }
    @Override public InstallSourceInfo[] newArray(int size) { return new InstallSourceInfo[size]; }
  };
}

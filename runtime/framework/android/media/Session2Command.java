// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;

/** A command a MediaSession2 and MediaController2 send each other: a predefined code, or a custom action with extras. */
public final class Session2Command implements Parcelable {
  public static final int COMMAND_CODE_CUSTOM = 0;

  public static final Parcelable.Creator<Session2Command> CREATOR = new Parcelable.Creator<Session2Command>() {
    @Override public Session2Command createFromParcel(Parcel in) { return new Session2Command(in); }
    @Override public Session2Command[] newArray(int size) { return new Session2Command[size]; }
  };

  private final int mCommandCode;
  private final String mCustomAction;
  private final Bundle mCustomExtras;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Session2Command(a2w.Hidden hidden) { this(COMMAND_CODE_CUSTOM, "", null); }
  private Session2Command(int code, String action, Bundle extras) { mCommandCode = code; mCustomAction = action; mCustomExtras = extras; }

  public Session2Command(int commandCode) {
    if (commandCode == COMMAND_CODE_CUSTOM) throw new IllegalArgumentException("commandCode shouldn't be COMMAND_CODE_CUSTOM");
    mCommandCode = commandCode;
    mCustomAction = null;
    mCustomExtras = null;
  }
  public Session2Command(String action, Bundle extras) {
    if (action == null) throw new IllegalArgumentException("action shouldn't be null");
    mCommandCode = COMMAND_CODE_CUSTOM;
    mCustomAction = action;
    mCustomExtras = extras;
  }
  Session2Command(Parcel in) {
    mCommandCode = in.readInt();
    mCustomAction = in.readString();
    mCustomExtras = in.readBundle();
  }

  public int getCommandCode() { return mCommandCode; }
  public String getCustomAction() { return mCustomAction; }
  public Bundle getCustomExtras() { return mCustomExtras; }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    if (dest == null) throw new IllegalArgumentException("parcel shouldn't be null");
    dest.writeInt(mCommandCode);
    dest.writeString(mCustomAction);
    dest.writeBundle(mCustomExtras);
  }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof Session2Command)) return false;
    Session2Command other = (Session2Command) obj;
    return mCommandCode == other.mCommandCode && TextUtils.equals(mCustomAction, other.mCustomAction);
  }
  @Override public int hashCode() { return ((mCustomAction != null) ? mCustomAction.hashCode() : 0) * 31 + mCommandCode; }

  /** The result of a command: its code and data. */
  public static final class Result {
    public static final int RESULT_ERROR_UNKNOWN_ERROR = -1;
    public static final int RESULT_INFO_SKIPPED = 1;
    public static final int RESULT_SUCCESS = 0;
    private final int mResultCode;
    private final Bundle mResultData;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Result(a2w.Hidden hidden) { this(RESULT_SUCCESS, null); }
    public Result(int resultCode, Bundle resultData) { mResultCode = resultCode; mResultData = resultData; }
    public int getResultCode() { return mResultCode; }
    public Bundle getResultData() { return mResultData; }
  }
}

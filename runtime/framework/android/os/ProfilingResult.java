// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

public final class ProfilingResult implements Parcelable {
  public static final int ERROR_FAILED_EXECUTING = 4;
  public static final int ERROR_FAILED_INVALID_REQUEST = 7;
  public static final int ERROR_FAILED_NO_DISK_SPACE = 6;
  public static final int ERROR_FAILED_POST_PROCESSING = 5;
  public static final int ERROR_FAILED_PROFILING_IN_PROGRESS = 3;
  public static final int ERROR_FAILED_RATE_LIMIT_PROCESS = 2;
  public static final int ERROR_FAILED_RATE_LIMIT_SYSTEM = 1;
  public static final int ERROR_NONE = 0;
  public static final int ERROR_UNKNOWN = 8;
  private final int mErrorCode;
  private final String mResultFilePath, mTag, mErrorMessage;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ProfilingResult(a2w.Hidden hidden) { this(ERROR_UNKNOWN, null, null, null); }
  /** (hidden API) */
  public ProfilingResult(int errorCode, String resultFilePath, String tag, String errorMessage) {
    mErrorCode = errorCode;
    mResultFilePath = resultFilePath;
    mTag = tag;
    mErrorMessage = errorMessage;
  }
  public int getErrorCode() { return mErrorCode; }
  public String getResultFilePath() { return mResultFilePath; }
  public String getTag() { return mTag; }
  public String getErrorMessage() { return mErrorMessage; }
  public int describeContents() { return 0; }
  public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(mErrorCode);
    dest.writeString(mResultFilePath);
    dest.writeString(mTag);
    dest.writeString(mErrorMessage);
  }
  public static final Parcelable.Creator<ProfilingResult> CREATOR = new Parcelable.Creator<ProfilingResult>() {
    public ProfilingResult createFromParcel(Parcel in) { return new ProfilingResult(in.readInt(), in.readString(), in.readString(), in.readString()); }
    public ProfilingResult[] newArray(int size) { return new ProfilingResult[size]; }
  };
}

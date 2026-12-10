package android.os;

/** A result callback that crosses parcels within the app (a copy from a parcel sends to the original). */
public class ResultReceiver implements Parcelable {
  final Handler h;
  private final ResultReceiver mOriginal;
  public ResultReceiver(Handler h) { this.h = h; mOriginal = null; }
  private ResultReceiver(ResultReceiver original) { h = null; mOriginal = original; }
  public void send(int code, Bundle data) {
    if (mOriginal != null) { mOriginal.send(code, data); return; }
    if (h != null) h.post(() -> onReceiveResult(code, data)); else onReceiveResult(code, data);
  }
  protected void onReceiveResult(int code, Bundle data) {}
  public int describeContents() { return 0; }
  private static final class Token extends Binder { final ResultReceiver r; Token(ResultReceiver r) { this.r = r; } }
  public void writeToParcel(Parcel p, int f) { p.writeStrongBinder(new Token(mOriginal != null ? mOriginal : this)); }
  public static final Parcelable.Creator<ResultReceiver> CREATOR = new Parcelable.Creator<ResultReceiver>() {
    public ResultReceiver createFromParcel(Parcel in) {
      IBinder b = in.readStrongBinder();
      return new ResultReceiver(b instanceof Token ? ((Token) b).r : null);
    }
    public ResultReceiver[] newArray(int size) { return new ResultReceiver[size]; }
  };
}

package android.view;
public abstract class InputEvent implements android.os.Parcelable {
  InputEvent() {}
  /** (runtime) the page delivered it: InputManager.verifyInputEvent vouches for it */
  boolean mFromPage;
  public void a2w$fromPage() { mFromPage = true; }
  public boolean a2w$isFromPage() { return mFromPage; }
  public abstract int getDeviceId();
  public abstract int getSource();
  public void setSource(int source) {}
  public final InputDevice getDevice() { return InputDevice.getDevice(getDeviceId()); }
  public boolean isFromSource(int source) { return (getSource() & source) == source; }
  public abstract long getEventTime();
  public int describeContents() { return 0; }
  public void writeToParcel(android.os.Parcel p, int f) {}
  /** a KeyEvent or a MotionEvent, by the token written first */
  public static final Creator<InputEvent> CREATOR = new Creator<InputEvent>() {
    @Override public InputEvent createFromParcel(android.os.Parcel in) {
      int token = in.readInt();
      if (token == 2) return KeyEvent.CREATOR.createFromParcel(in);
      if (token == 1) return MotionEvent.CREATOR.createFromParcel(in);
      throw new IllegalStateException("Unexpected input event type token in parcel.");
    }
    @Override public InputEvent[] newArray(int size) { return new InputEvent[size]; }
  };
}

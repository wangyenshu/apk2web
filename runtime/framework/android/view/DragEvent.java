// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

import android.content.ClipData;
import android.content.ClipDescription;
import android.os.Parcel;
import android.os.Parcelable;

/**
 * An event of an in-app drag and drop (a2w.DragDrop makes them): what each action carries follows Android's table:
 * the description and local state on every action but the end (which has the local state and the result), the
 * clip data on a drop, coordinates on start, location and drop.
 */
public class DragEvent implements Parcelable {
  public static final int ACTION_DRAG_ENDED = 4;
  public static final int ACTION_DRAG_ENTERED = 5;
  public static final int ACTION_DRAG_EXITED = 6;
  public static final int ACTION_DRAG_LOCATION = 2;
  public static final int ACTION_DRAG_STARTED = 1;
  public static final int ACTION_DROP = 3;

  private int mAction;
  private float mX, mY;
  private ClipDescription mClipDescription;
  private ClipData mClipData;
  private Object mLocalState;
  private boolean mDragResult;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DragEvent(a2w.Hidden hidden) { }

  /** (runtime) an event of the given action */
  public DragEvent(a2w.Hidden hidden, int action, float x, float y, ClipDescription description, ClipData data, Object localState, boolean result) {
    mAction = action;
    mX = x;
    mY = y;
    mClipDescription = description;
    mClipData = data;
    mLocalState = localState;
    mDragResult = result;
  }

  public int getAction() { return mAction; }
  public float getX() { return mX; }
  public float getY() { return mY; }
  public ClipData getClipData() { return mClipData; }
  public ClipDescription getClipDescription() { return mClipDescription; }
  public Object getLocalState() { return mLocalState; }
  public boolean getResult() { return mDragResult; }

  @Override public String toString() {
    return "DragEvent{" + Integer.toHexString(System.identityHashCode(this)) + " action=" + mAction + " @ (" + mX + ", " + mY
        + ") desc=" + mClipDescription + " data=" + mClipData + " local=" + mLocalState + " result=" + mDragResult + "}";
  }

  public int describeContents() { return 0; }

  /** the local state stays in the process: it isn't written */
  public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(mAction);
    dest.writeFloat(mX);
    dest.writeFloat(mY);
    dest.writeInt(mDragResult ? 1 : 0);
    if (mClipData != null) { dest.writeInt(1); mClipData.writeToParcel(dest, flags); } else dest.writeInt(0);
    if (mClipDescription != null) { dest.writeInt(1); mClipDescription.writeToParcel(dest, flags); } else dest.writeInt(0);
  }

  public static final Parcelable.Creator<DragEvent> CREATOR = new Parcelable.Creator<DragEvent>() {
    public DragEvent createFromParcel(Parcel in) {
      DragEvent e = new DragEvent((a2w.Hidden) null);
      e.mAction = in.readInt();
      e.mX = in.readFloat();
      e.mY = in.readFloat();
      e.mDragResult = in.readInt() != 0;
      if (in.readInt() != 0) e.mClipData = ClipData.CREATOR.createFromParcel(in);
      if (in.readInt() != 0) e.mClipDescription = ClipDescription.CREATOR.createFromParcel(in);
      return e;
    }
    public DragEvent[] newArray(int size) { return new DragEvent[size]; }
  };
}

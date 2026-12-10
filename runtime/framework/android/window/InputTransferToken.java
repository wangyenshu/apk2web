// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in, as AOSP's InputTransferToken
// (platform/frameworks/base@cc8bb19595c6 core/java/android/window/InputTransferToken.java, Apache License 2.0) with
// its native object's token (a binder) kept in Java.
package android.window;

import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;

/**
 * A token that can be used to request focus on or to transfer touch gesture to a
 * {@link android.view.SurfaceControlViewHost} or {@link android.view.SurfaceControl} that has an input channel.
 */
public final class InputTransferToken implements Parcelable {
  private final IBinder mToken;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public InputTransferToken(a2w.Hidden hidden) { this(new Binder()); }
  /** (hidden) a token for the binder */
  public InputTransferToken(IBinder token) { mToken = java.util.Objects.requireNonNull(token); }
  /** (hidden) a new token */
  public InputTransferToken() { this(new Binder()); }

  /** (hidden) the token's binder */
  public IBinder getToken() { return mToken; }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeStrongBinder(mToken); }

  public static final Creator<InputTransferToken> CREATOR = new Creator<InputTransferToken>() {
    @Override public InputTransferToken createFromParcel(Parcel in) { return new InputTransferToken(in.readStrongBinder()); }
    @Override public InputTransferToken[] newArray(int size) { return new InputTransferToken[size]; }
  };

  @Override public int hashCode() { return java.util.Objects.hash(mToken); }
  @Override public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null || getClass() != obj.getClass()) return false;
    return mToken == ((InputTransferToken) obj).mToken;
  }
}

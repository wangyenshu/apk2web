// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in (as Connectivity's CaptivePortal):
// the app that signs in to a captive portal reports the outcome; with no connectivity service on the page to act on
// it, the report goes nowhere.
package android.net;

import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;

/** A class allowing apps handling the ACTION_CAPTIVE_PORTAL_SIGN_IN activity to indicate to the system different outcomes of captive portal sign in. */
public class CaptivePortal implements Parcelable {
  /** @hide */
  public static final int APP_RETURN_DISMISSED = 0;
  /** @hide */
  public static final int APP_RETURN_UNWANTED = 1;
  /** @hide */
  public static final int APP_RETURN_WANTED_AS_IS = 2;
  private final IBinder mBinder;
  private int mLastReturn = -1;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CaptivePortal(a2w.Hidden hidden) { mBinder = null; }
  /** @hide */
  public CaptivePortal(IBinder binder) { mBinder = binder; }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel out, int flags) { out.writeStrongBinder(mBinder); }

  public static final Parcelable.Creator<CaptivePortal> CREATOR = new Parcelable.Creator<CaptivePortal>() {
    @Override public CaptivePortal createFromParcel(Parcel in) { return new CaptivePortal(in.readStrongBinder()); }
    @Override public CaptivePortal[] newArray(int size) { return new CaptivePortal[size]; }
  };

  /** Indicate to the system that the captive portal has been dismissed. */
  public void reportCaptivePortalDismissed() { mLastReturn = APP_RETURN_DISMISSED; }
  /** Indicate to the system that the user does not want to pursue signing in to the captive portal. */
  public void ignoreNetwork() { mLastReturn = APP_RETURN_UNWANTED; }
  /** @hide Indicate to the system the user wants to use this network as is. */
  public void useNetwork() { mLastReturn = APP_RETURN_WANTED_AS_IS; }
  /** @hide the outcome reported last (-1: none) */
  public int a2w$lastReturn() { return mLastReturn; }
}

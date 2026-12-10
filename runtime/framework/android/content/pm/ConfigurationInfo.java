package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** The device configuration an app asks for (&lt;uses-configuration&gt;, &lt;uses-feature glEsVersion&gt;). */
public class ConfigurationInfo implements Parcelable {
  public static final int GL_ES_VERSION_UNDEFINED = 0;
  public static final int INPUT_FEATURE_FIVE_WAY_NAV = 2;
  public static final int INPUT_FEATURE_HARD_KEYBOARD = 1;
  public int reqTouchScreen = android.content.res.Configuration.TOUCHSCREEN_FINGER, reqKeyboardType, reqNavigation, reqInputFeatures,
      reqGlEsVersion = 0x30000;
  public ConfigurationInfo() {}
  public ConfigurationInfo(ConfigurationInfo orig) {
    reqTouchScreen = orig.reqTouchScreen; reqKeyboardType = orig.reqKeyboardType; reqNavigation = orig.reqNavigation;
    reqInputFeatures = orig.reqInputFeatures; reqGlEsVersion = orig.reqGlEsVersion;
  }
  private ConfigurationInfo(Parcel in) {
    reqTouchScreen = in.readInt(); reqKeyboardType = in.readInt(); reqNavigation = in.readInt(); reqInputFeatures = in.readInt();
    reqGlEsVersion = in.readInt();
  }
  public String getGlEsVersion() { return ((reqGlEsVersion & 0xffff0000) >> 16) + "." + (reqGlEsVersion & 0x0000ffff); }
  @Override public String toString() {
    return "ConfigurationInfo{" + Integer.toHexString(System.identityHashCode(this)) + " touchscreen = " + reqTouchScreen + " inputMethod = "
        + reqKeyboardType + " navigation = " + reqNavigation + " reqInputFeatures = " + reqInputFeatures + " reqGlEsVersion = 0x"
        + Integer.toHexString(reqGlEsVersion) + "}";
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(reqTouchScreen); dest.writeInt(reqKeyboardType); dest.writeInt(reqNavigation); dest.writeInt(reqInputFeatures);
    dest.writeInt(reqGlEsVersion);
  }
  public static final android.os.Parcelable.Creator<ConfigurationInfo> CREATOR = new android.os.Parcelable.Creator<ConfigurationInfo>() {
    @Override public ConfigurationInfo createFromParcel(Parcel in) { return new ConfigurationInfo(in); }
    @Override public ConfigurationInfo[] newArray(int size) { return new ConfigurationInfo[size]; }
  };
}

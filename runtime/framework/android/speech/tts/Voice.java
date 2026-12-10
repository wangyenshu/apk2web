package android.speech.tts;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** A text-to-speech voice: a name, a locale, its quality and latency, and features. */
public class Voice implements Parcelable {
  public static final int QUALITY_VERY_LOW = 100, QUALITY_LOW = 200, QUALITY_NORMAL = 300, QUALITY_HIGH = 400, QUALITY_VERY_HIGH = 500;
  public static final int LATENCY_VERY_LOW = 100, LATENCY_LOW = 200, LATENCY_NORMAL = 300, LATENCY_HIGH = 400, LATENCY_VERY_HIGH = 500;
  private final String mName;
  private final Locale mLocale;
  private final int mQuality, mLatency;
  private final boolean mRequiresNetworkConnection;
  private final Set<String> mFeatures;

  public Voice(String name, Locale locale, int quality, int latency, boolean requiresNetworkConnection, Set<String> features) {
    mName = name;
    mLocale = locale;
    mQuality = quality;
    mLatency = latency;
    mRequiresNetworkConnection = requiresNetworkConnection;
    mFeatures = features != null ? features : new HashSet<>();
  }
  public String getName() { return mName; }
  public Locale getLocale() { return mLocale; }
  public int getQuality() { return mQuality; }
  public int getLatency() { return mLatency; }
  public boolean isNetworkConnectionRequired() { return mRequiresNetworkConnection; }
  public Set<String> getFeatures() { return mFeatures; }

  @Override public String toString() {
    return "Voice[Name: " + mName + ", locale: " + mLocale + ", quality: " + mQuality + ", latency: " + mLatency + ", requiresNetwork: "
        + mRequiresNetworkConnection + ", features: " + mFeatures + "]";
  }
  @Override public int hashCode() { return Objects.hash(mFeatures, mLatency, mLocale, mName, mQuality, mRequiresNetworkConnection); }
  @Override public boolean equals(Object obj) {
    if (this == obj) return true;
    if (!(obj instanceof Voice)) return false;
    Voice o = (Voice) obj;
    return Objects.equals(mName, o.mName) && Objects.equals(mLocale, o.mLocale) && mQuality == o.mQuality && mLatency == o.mLatency
        && mRequiresNetworkConnection == o.mRequiresNetworkConnection && Objects.equals(mFeatures, o.mFeatures);
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(mName);
    dest.writeString(mLocale.getLanguage());
    dest.writeString(mLocale.getCountry());
    dest.writeString(mLocale.getVariant());
    dest.writeInt(mQuality);
    dest.writeInt(mLatency);
    dest.writeByte((byte) (mRequiresNetworkConnection ? 1 : 0));
    dest.writeStringList(new java.util.ArrayList<>(mFeatures));
  }
  public static final Parcelable.Creator<Voice> CREATOR = new Parcelable.Creator<Voice>() {
    @Override public Voice createFromParcel(Parcel in) {
      String name = in.readString();
      Locale locale = new Locale(in.readString(), in.readString(), in.readString());
      int quality = in.readInt(), latency = in.readInt();
      boolean network = in.readByte() == 1;
      java.util.ArrayList<String> features = new java.util.ArrayList<>();
      in.readStringList(features);
      return new Voice(name, locale, quality, latency, network, new HashSet<>(features));
    }
    @Override public Voice[] newArray(int size) { return new Voice[size]; }
  };
}

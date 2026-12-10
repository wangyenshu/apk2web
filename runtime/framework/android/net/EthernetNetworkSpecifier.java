// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in (as Connectivity's).
package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import java.util.Objects;

/** A NetworkSpecifier used to identify ethernet interfaces. */
public final class EthernetNetworkSpecifier extends NetworkSpecifier implements Parcelable {
  private final String mInterfaceName;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EthernetNetworkSpecifier(a2w.Hidden hidden) { super(); mInterfaceName = null; }
  public EthernetNetworkSpecifier(String interfaceName) {
    super();
    if (TextUtils.isEmpty(interfaceName)) throw new IllegalArgumentException();
    mInterfaceName = interfaceName;
  }

  /** Get the name of the ethernet interface. */
  public String getInterfaceName() { return mInterfaceName; }
  public boolean canBeSatisfiedBy(NetworkSpecifier other) { return equals(other); }
  @Override public boolean equals(Object o) {
    if (!(o instanceof EthernetNetworkSpecifier)) return false;
    return TextUtils.equals(mInterfaceName, ((EthernetNetworkSpecifier) o).mInterfaceName);
  }
  @Override public int hashCode() { return Objects.hashCode(mInterfaceName); }
  @Override public String toString() { return "EthernetNetworkSpecifier (" + mInterfaceName + ")"; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeString(mInterfaceName); }
  public static final Parcelable.Creator<EthernetNetworkSpecifier> CREATOR = new Parcelable.Creator<EthernetNetworkSpecifier>() {
    public EthernetNetworkSpecifier createFromParcel(Parcel in) { return new EthernetNetworkSpecifier(in.readString()); }
    public EthernetNetworkSpecifier[] newArray(int size) { return new EthernetNetworkSpecifier[size]; }
  };
}

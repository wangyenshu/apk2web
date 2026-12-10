// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.Log;
import java.util.List;
import java.util.Objects;

/**
 * A token of a MediaSession2 (the session itself, in this process) or of a MediaSession2Service (its component). A
 * parceled session token names the session by a handle this process keeps.
 */
public final class Session2Token implements Parcelable {
  private static final String TAG = "Session2Token";
  public static final int TYPE_SESSION = 0;
  public static final int TYPE_SESSION_SERVICE = 1;

  public static final Parcelable.Creator<Session2Token> CREATOR = new Parcelable.Creator<Session2Token>() {
    @Override public Session2Token createFromParcel(Parcel p) { return new Session2Token(p); }
    @Override public Session2Token[] newArray(int size) { return new Session2Token[size]; }
  };

  private final int mUid;
  private final int mType;
  private final String mPackageName;
  private final String mServiceName;
  /** the session (TYPE_SESSION) */
  final MediaSession2 mSession;
  private final ComponentName mComponentName;
  private final Bundle mExtras;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Session2Token(a2w.Hidden hidden) { this(0, TYPE_SESSION, "", null, null); }

  public Session2Token(Context context, ComponentName serviceComponent) {
    if (context == null) throw new IllegalArgumentException("context shouldn't be null");
    if (serviceComponent == null) throw new IllegalArgumentException("serviceComponent shouldn't be null");
    final PackageManager manager = context.getPackageManager();
    final int uid = getUid(manager, serviceComponent.getPackageName());
    if (!isInterfaceDeclared(manager, MediaSession2Service.SERVICE_INTERFACE, serviceComponent)) {
      Log.w(TAG, serviceComponent + " doesn't implement MediaSession2Service.");
    }
    mComponentName = serviceComponent;
    mPackageName = serviceComponent.getPackageName();
    mServiceName = serviceComponent.getClassName();
    mUid = uid;
    mType = TYPE_SESSION_SERVICE;
    mSession = null;
    mExtras = Bundle.EMPTY;
  }

  Session2Token(int uid, int type, String packageName, MediaSession2 session, Bundle tokenExtras) {
    mUid = uid;
    mType = type;
    mPackageName = packageName;
    mServiceName = null;
    mComponentName = null;
    mSession = session;
    mExtras = tokenExtras;
  }

  Session2Token(Parcel in) {
    mUid = in.readInt();
    mType = in.readInt();
    mPackageName = in.readString();
    mServiceName = in.readString();
    mSession = MediaSession2.a2w$byHandle(in.readInt());
    mComponentName = in.readInt() != 0 ? ComponentName.CREATOR.createFromParcel(in) : null;
    Bundle extras = in.readBundle();
    mExtras = extras == null ? Bundle.EMPTY : extras;
  }

  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(mUid);
    dest.writeInt(mType);
    dest.writeString(mPackageName);
    dest.writeString(mServiceName);
    dest.writeInt(mSession == null ? 0 : mSession.a2w$handle());
    dest.writeInt(mComponentName != null ? 1 : 0);
    if (mComponentName != null) mComponentName.writeToParcel(dest, flags);
    dest.writeBundle(mExtras);
  }
  @Override public int describeContents() { return 0; }

  @Override public int hashCode() { return Objects.hash(mType, mUid, mPackageName, mServiceName, mSession); }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof Session2Token)) return false;
    Session2Token other = (Session2Token) obj;
    return mUid == other.mUid && TextUtils.equals(mPackageName, other.mPackageName) && TextUtils.equals(mServiceName, other.mServiceName)
        && mType == other.mType && Objects.equals(mSession, other.mSession);
  }
  @Override public String toString() {
    return "Session2Token {pkg=" + mPackageName + " type=" + mType + " service=" + mServiceName + " Session2Link=" + mSession + "}";
  }

  public int getUid() { return mUid; }
  public String getPackageName() { return mPackageName; }
  public String getServiceName() { return mServiceName; }
  public int getType() { return mType; }
  public Bundle getExtras() { return mExtras == null ? Bundle.EMPTY : mExtras; }
  ComponentName getComponentName() { return mComponentName; }

  private static boolean isInterfaceDeclared(PackageManager manager, String serviceInterface, ComponentName serviceComponent) {
    Intent serviceIntent = new Intent(serviceInterface);
    serviceIntent.setPackage(serviceComponent.getPackageName());
    List<ResolveInfo> list = manager.queryIntentServices(serviceIntent, PackageManager.GET_META_DATA);
    if (list != null) {
      for (ResolveInfo resolveInfo : list) {
        if (resolveInfo == null || resolveInfo.serviceInfo == null) continue;
        if (TextUtils.equals(resolveInfo.serviceInfo.name, serviceComponent.getClassName())) return true;
      }
    }
    return false;
  }
  private static int getUid(PackageManager manager, String packageName) {
    try {
      return manager.getApplicationInfo(packageName, 0).uid;
    } catch (PackageManager.NameNotFoundException e) {
      throw new IllegalArgumentException("Cannot find package " + packageName);
    }
  }
}

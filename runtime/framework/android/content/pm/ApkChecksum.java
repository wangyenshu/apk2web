package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A checksum of one APK of a package, with who vouched for it. */
public final class ApkChecksum implements Parcelable {
  private final String mSplitName, mInstallerPackageName;
  private final Checksum mChecksum;
  private final byte[] mInstallerCertificate;
  /** (for a2w.PackageInstallerService) */
  public static ApkChecksum a2w$of(String splitName, Checksum checksum, String installerPackageName, byte[] installerCertificate) {
    return new ApkChecksum(splitName, checksum, installerPackageName, installerCertificate);
  }
  ApkChecksum(String splitName, Checksum checksum, String installerPackageName, byte[] installerCertificate) {
    mSplitName = splitName; mChecksum = checksum; mInstallerPackageName = installerPackageName; mInstallerCertificate = installerCertificate;
  }
  public int getType() { return mChecksum.getType(); }
  public byte[] getValue() { return mChecksum.getValue(); }
  public String getSplitName() { return mSplitName; }
  public String getInstallerPackageName() { return mInstallerPackageName; }
  public a2w.jdk.security.cert.Certificate getInstallerCertificate() throws a2w.jdk.security.cert.CertificateException {
    if (mInstallerCertificate == null) return null;
    return a2w.jdk.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(mInstallerCertificate));
  }
  @Override public String toString() {
    return "ApkChecksum { splitName = " + mSplitName + ", checksum = " + mChecksum.getType() + ", installerPackageName = " + mInstallerPackageName + " }";
  }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(mSplitName); dest.writeInt(mChecksum.getType()); dest.writeByteArray(mChecksum.getValue());
    dest.writeString(mInstallerPackageName); dest.writeByteArray(mInstallerCertificate);
  }
  @Override public int describeContents() { return 0; }
  public static final android.os.Parcelable.Creator<ApkChecksum> CREATOR = new android.os.Parcelable.Creator<ApkChecksum>() {
    @Override public ApkChecksum createFromParcel(Parcel in) { return new ApkChecksum(in.readString(), new Checksum(in.readInt(), in.createByteArray()), in.readString(), in.createByteArray()); }
    @Override public ApkChecksum[] newArray(int size) { return new ApkChecksum[size]; }
  };
}

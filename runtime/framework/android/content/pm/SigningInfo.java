package android.content.pm;

import a2w.jdk.security.PublicKey;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

/** The certificates that signed a package, and their history. */
public final class SigningInfo implements Parcelable {
  public static final int VERSION_JAR = 1, VERSION_SIGNING_BLOCK_V2 = 2, VERSION_SIGNING_BLOCK_V3 = 3, VERSION_SIGNING_BLOCK_V4 = 4;

  private final int mSchemeVersion;
  private final Signature[] mSigners, mPastSigners;
  private final Collection<PublicKey> mPublicKeys;
  public SigningInfo() { this(VERSION_SIGNING_BLOCK_V2, null, null, null); }
  public SigningInfo(int schemeVersion, Collection<Signature> apkContentsSigners, Collection<PublicKey> publicKeys,
      Collection<Signature> signingCertificateHistory) {
    mSchemeVersion = schemeVersion;
    mSigners = apkContentsSigners == null ? new Signature[0] : apkContentsSigners.toArray(new Signature[0]);
    mPastSigners = signingCertificateHistory == null ? null : signingCertificateHistory.toArray(new Signature[0]);
    mPublicKeys = publicKeys == null ? Collections.emptyList() : new ArrayList<>(publicKeys);
  }
  public SigningInfo(SigningInfo orig) {
    mSchemeVersion = orig.mSchemeVersion; mSigners = orig.mSigners.clone(); mPastSigners = orig.mPastSigners == null ? null : orig.mPastSigners.clone();
    mPublicKeys = orig.mPublicKeys;
  }
  private SigningInfo(Parcel in) {
    mSchemeVersion = in.readInt();
    mSigners = in.createTypedArray(Signature.CREATOR);
    mPastSigners = in.readInt() != 0 ? in.createTypedArray(Signature.CREATOR) : null;
    mPublicKeys = Collections.emptyList();
  }
  public boolean hasMultipleSigners() { return mSigners.length > 1; }
  public boolean hasPastSigningCertificates() { return mPastSigners != null && mPastSigners.length > 1; }
  /** the current signer's lineage, oldest first; only for a single signer */
  public Signature[] getSigningCertificateHistory() {
    if (hasMultipleSigners()) return null;
    return mPastSigners != null && mPastSigners.length > 0 ? mPastSigners.clone() : mSigners.clone();
  }
  public Signature[] getApkContentsSigners() { return mSigners.clone(); }
  public int getSchemeVersion() { return mSchemeVersion; }
  public Collection<PublicKey> getPublicKeys() { return mPublicKeys; }
  public boolean signersMatchExactly(SigningInfo other) {
    return other != null && new java.util.HashSet<>(Arrays.asList(mSigners)).equals(new java.util.HashSet<>(Arrays.asList(other.mSigners)));
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    dest.writeInt(mSchemeVersion);
    dest.writeTypedArray(mSigners, parcelableFlags);
    if (mPastSigners != null) { dest.writeInt(1); dest.writeTypedArray(mPastSigners, parcelableFlags); } else dest.writeInt(0);
  }
  public static final android.os.Parcelable.Creator<SigningInfo> CREATOR = new android.os.Parcelable.Creator<SigningInfo>() {
    @Override public SigningInfo createFromParcel(Parcel in) { return new SigningInfo(in); }
    @Override public SigningInfo[] newArray(int size) { return new SigningInfo[size]; }
  };
}

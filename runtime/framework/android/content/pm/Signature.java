package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A signing certificate of a package, as its DER bytes. */
public class Signature implements Parcelable {
  final String hex;
  public Signature(String text) {
    if (text == null || (text.length() & 1) != 0) throw new IllegalArgumentException("text size " + (text == null ? 0 : text.length()) + " is not even");
    for (int i = 0; i < text.length(); i++) {
      if (Character.digit(text.charAt(i), 16) < 0) throw new IllegalArgumentException("Invalid character in hex: " + text.charAt(i));
    }
    hex = text.toLowerCase(java.util.Locale.ROOT);
  }
  public Signature(byte[] b) {
    StringBuilder s = new StringBuilder(b.length * 2);
    for (byte x : b) s.append(Character.forDigit((x >> 4) & 0xf, 16)).append(Character.forDigit(x & 0xf, 16));
    hex = s.toString();
  }
  public char[] toChars() { return hex.toCharArray(); }
  /** the hex characters into {@code existingArray} when it is large enough; the length written goes to {@code outLen[0]} */
  public char[] toChars(char[] existingArray, int[] outLen) {
    char[] text = existingArray != null && existingArray.length >= hex.length() ? existingArray : new char[hex.length()];
    hex.getChars(0, hex.length(), text, 0);
    if (outLen != null) outLen[0] = hex.length();
    return text;
  }
  public String toCharsString() { return hex; }
  public byte[] toByteArray() {
    byte[] b = new byte[hex.length() / 2];
    for (int i = 0; i < b.length; i++) b[i] = (byte) ((Character.digit(hex.charAt(2 * i), 16) << 4) | Character.digit(hex.charAt(2 * i + 1), 16));
    return b;
  }
  @Override public int hashCode() { return hex.hashCode(); }
  @Override public boolean equals(Object o) { return o instanceof Signature && ((Signature) o).hex.equals(hex); }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) { dest.writeByteArray(toByteArray()); }
  public static final Parcelable.Creator<Signature> CREATOR = new Parcelable.Creator<Signature>() {
    @Override public Signature createFromParcel(Parcel source) { return new Signature(source.createByteArray()); }
    @Override public Signature[] newArray(int size) { return new Signature[size]; }
  };
}

package android.text;

public interface ParcelableSpan extends android.os.Parcelable {
  int getSpanTypeId();
  /** (hidden in AOSP) the platform's own id for the span's type */
  default int getSpanTypeIdInternal() { return getSpanTypeId(); }
  /** (hidden in AOSP) */
  default void writeToParcelInternal(android.os.Parcel dest, int flags) { writeToParcel(dest, flags); }
}

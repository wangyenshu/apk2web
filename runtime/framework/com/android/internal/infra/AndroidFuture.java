package com.android.internal.infra;

import android.os.Parcel;
import android.os.Parcelable;

/**
 * (hidden) A CompletableFuture that crosses binder calls (AOSP's AndroidFuture). The runtime's binder calls stay in the
 * process, so the future itself reaches the other side and completing it there completes it here; a parcel carries
 * only a completed future's outcome.
 */
public class AndroidFuture<T> extends a2w.jdk.util.concurrent.CompletableFuture<T> implements Parcelable {
  public AndroidFuture() {}

  /** a future completed with the value */
  public static <U> AndroidFuture<U> completedFuture(U value) {
    AndroidFuture<U> f = new AndroidFuture<>();
    f.complete(value);
    return f;
  }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    boolean done = isDone();
    dest.writeBoolean(done);
    if (!done) return;
    try {
      dest.writeBoolean(true);
      dest.writeValue(getNow(null));
    } catch (RuntimeException e) {
      dest.writeBoolean(false);
      dest.writeString(e.toString());
    }
  }
  @SuppressWarnings({"rawtypes", "unchecked"})
  public static final Parcelable.Creator<AndroidFuture> CREATOR = new Parcelable.Creator<AndroidFuture>() {
    @Override public AndroidFuture createFromParcel(Parcel in) {
      AndroidFuture f = new AndroidFuture();
      if (in.readBoolean()) {
        if (in.readBoolean()) f.complete(in.readValue(AndroidFuture.class.getClassLoader()));
        else f.completeExceptionally(new RuntimeException(in.readString()));
      }
      return f;
    }
    @Override public AndroidFuture[] newArray(int size) { return new AndroidFuture[size]; }
  };
}

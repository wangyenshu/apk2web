package com.a2w.jnitest;

import android.app.slice.Slice;
import android.app.slice.SliceProvider;
import android.app.slice.SliceSpec;
import android.content.Intent;
import android.net.Uri;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;

/** A slice provider: "hello" is a slice with a title and a count; it records its pins. */
@SuppressWarnings("deprecation")
public class TestSliceProvider extends SliceProvider {
  static final String AUTHORITY = "com.a2w.jnitest.slices";
  static final Uri HELLO = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("hello").build();

  @Override public boolean onCreate() { return true; }
  @Override public Slice onBindSlice(Uri sliceUri, Set<SliceSpec> supportedSpecs) {
    SliceSpec spec = supportedSpecs.isEmpty() ? null : supportedSpecs.iterator().next();
    return new Slice.Builder(sliceUri, spec).addText("Hello", null, Collections.singletonList(Slice.HINT_TITLE))
        .addInt(3, Slice.SUBTYPE_VALUE, Collections.emptyList()).addHints(Collections.singletonList(Slice.HINT_LIST)).build();
  }
  @Override public void onSlicePinned(Uri sliceUri) { TestNotificationListener.add("slice:pinned:" + sliceUri.getPath()); }
  @Override public void onSliceUnpinned(Uri sliceUri) { TestNotificationListener.add("slice:unpinned:" + sliceUri.getPath()); }
  @Override public Uri onMapIntentToUri(Intent intent) { return HELLO; }
  @Override public Collection<Uri> onGetSliceDescendants(Uri uri) {
    return Arrays.asList(HELLO, HELLO.buildUpon().appendPath("child").build());
  }
}

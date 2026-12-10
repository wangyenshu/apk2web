package com.a2w.jnitest;

import android.app.PendingIntent;
import android.app.slice.Slice;
import android.app.slice.SliceItem;
import android.app.slice.SliceManager;
import android.app.slice.SliceMetrics;
import android.app.slice.SliceSpec;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Parcel;
import android.os.Process;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Slices: binding the app's provider, pins and their specs, intents mapped to slices, descendants, permissions, builders. */
@SuppressWarnings("deprecation")
final class SliceChecks {
  private SliceChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "slices", e);
        b.append(' ').append(e);
        pass = false;
      } finally {
        DONE.countDown();
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Slices: binding, pins and specs, intents, descendants, permissions and prompt, builders", ok, b.toString()));
    }).start();
  }

  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    SliceManager sm = t.getSystemService(SliceManager.class);
    Uri uri = TestSliceProvider.HELLO;
    SliceSpec list = new SliceSpec("androidx.slice.LIST", 2);
    Set<SliceSpec> specs = Collections.singleton(list);
    Slice slice = sm.bindSlice(uri, specs);
    List<SliceItem> items = slice == null ? Collections.emptyList() : slice.getItems();
    boolean bound = slice != null && uri.equals(slice.getUri()) && items.size() == 2 && SliceItem.FORMAT_TEXT.equals(items.get(0).getFormat())
        && "Hello".contentEquals(items.get(0).getText()) && items.get(0).hasHint(Slice.HINT_TITLE) && items.get(1).getInt() == 3
        && Slice.SUBTYPE_VALUE.equals(items.get(1).getSubType()) && slice.getHints().contains(Slice.HINT_LIST) && list.equals(slice.getSpec());
    Parcel p = Parcel.obtain();
    slice.writeToParcel(p, 0);
    p.setDataPosition(0);
    Slice back = Slice.CREATOR.createFromParcel(p);
    p.recycle();
    bound &= back.getItems().size() == 2 && "Hello".contentEquals(back.getItems().get(0).getText());
    b.append("bind:").append(bound);

    // pins: the provider hears the first pin and the last unpin; the specs are the pins'
    sm.pinSlice(uri, specs);
    boolean pinned = ("slice:pinned:/hello").equals(TestNotificationListener.await("slice:pinned:", 3000))
        && sm.getPinnedSlices().contains(uri) && sm.getPinnedSpecs(uri).equals(specs);
    sm.unpinSlice(uri);
    pinned &= ("slice:unpinned:/hello").equals(TestNotificationListener.await("slice:unpinned:", 3000)) && sm.getPinnedSlices().isEmpty();
    boolean notPinned = false;
    try { sm.getPinnedSpecs(uri); } catch (IllegalStateException e) { notPinned = true; }
    b.append(" pin:").append(pinned).append(notPinned);

    // intents and descendants
    Intent intent = new Intent("com.a2w.jnitest.SLICE").setPackage(t.getPackageName());
    Uri mapped = sm.mapIntentToUri(intent);
    Slice byIntent = sm.bindSlice(intent, specs);
    Collection<Uri> kids = sm.getSliceDescendants(uri);
    boolean mappedOk = uri.equals(mapped) && byIntent != null && uri.equals(byIntent.getUri()) && kids.size() == 2;
    b.append(" intent:").append(mappedOk);

    // permissions: the provider's own app may; it grants and revokes others
    boolean perms = sm.checkSlicePermission(uri, Process.myPid(), Process.myUid()) == PackageManager.PERMISSION_GRANTED;
    sm.grantSlicePermission("com.example.other", uri);
    sm.revokeSlicePermission("com.example.other", uri);
    b.append(" perms:").append(perms);

    // builders, metrics
    PendingIntent pi = PendingIntent.getActivity(t, 0, new Intent(t, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    Slice action = new Slice.Builder(uri.buildUpon().appendPath("action").build(), null).addText("Go", null, Collections.emptyList()).build();
    Slice built = new Slice.Builder(uri, list).addLong(42L, null, Collections.singletonList(Slice.HINT_LAST_UPDATED))
        .addSubSlice(action, null).addAction(pi, action, Slice.SUBTYPE_TOGGLE).addHints(Collections.singletonList(Slice.HINT_HORIZONTAL))
        .setCallerNeeded(true).build();
    boolean builders = built.getItems().size() == 3 && built.getItems().get(0).getLong() == 42L
        && SliceItem.FORMAT_SLICE.equals(built.getItems().get(1).getFormat()) && SliceItem.FORMAT_ACTION.equals(built.getItems().get(2).getFormat())
        && built.getItems().get(2).getAction() == pi && built.isCallerNeeded() && built.getItems().get(1).getSlice().getItems().size() == 1;
    SliceMetrics metrics = new SliceMetrics(t, uri);
    metrics.logVisible();
    metrics.logTouch(0, action.getUri());
    metrics.logHidden();
    b.append(" builders:").append(builders);

    // SystemUI's permission prompt: "from any app" gives full slice access
    AppWidgetChecks.DONE.await(200, java.util.concurrent.TimeUnit.SECONDS);   // after its dialogs
    // (the grant is seen as the slice's change notification: every app's URI permissions are granted here)
    final java.util.concurrent.atomic.AtomicInteger changes = new java.util.concurrent.atomic.AtomicInteger();
    android.database.ContentObserver obs = new android.database.ContentObserver(null) {
      @Override public void onChange(boolean self) { changes.incrementAndGet(); }
    };
    t.getContentResolver().registerContentObserver(uri, false, obs);
    Thread.sleep(300);   // (earlier grants' notifications)
    final int before = changes.get();
    final Intent req = new Intent("android.intent.action.REQUEST_SLICE_PERMISSION")
        .setComponent(android.content.ComponentName.unflattenFromString("com.android.systemui/com.android.systemui.SlicePermissionActivity"))
        .putExtra("slice_uri", uri).putExtra("pkg", t.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    AccessibilityServiceChecks.onMain(() -> t.startActivity(req));
    boolean checked = AccessibilityServiceChecks.click("from any app");
    boolean allowed = AppWidgetChecks.clickExact("Allow");
    boolean after = false;
    for (int i = 0; i < 30 && !after; i++) { Thread.sleep(100); after = changes.get() > before; }
    t.getContentResolver().unregisterContentObserver(obs);
    boolean prompt = checked && allowed && after;
    b.append(" prompt:").append(checked).append(allowed).append(after);
    return bound && pinned && notPinned && mappedOk && perms && builders && prompt;
  }
}

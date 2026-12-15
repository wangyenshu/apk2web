package com.a2w.jnitest;

import android.app.sdksandbox.AppOwnedSdkSandboxInterface;
import android.app.sdksandbox.LoadSdkException;
import android.app.sdksandbox.RequestSurfacePackageException;
import android.app.sdksandbox.SandboxedSdk;
import android.app.sdksandbox.SdkSandboxManager;
import android.media.tv.AdRequest;
import android.media.tv.BroadcastInfoRequest;
import android.media.tv.BroadcastInfoResponse;
import android.media.tv.TableResponse;
import android.media.tv.TsRequest;
import android.media.tv.TvContentRating;
import android.media.tv.TvContract;
import android.media.tv.TvRecordingInfo;
import android.media.tv.TvView;
import android.media.tv.interactive.AppLinkInfo;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.OutcomeReceiver;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.Log;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** TV input framework data classes and views on a device without TV inputs; the SDK sandbox with no sandbox process. */
final class TvSandboxChecks {
  static final String TITLE = "TV input data classes and the SDK sandbox: broadcast info parcels, TvView, disabled sandbox";

  static <T extends Parcelable> T roundTrip(T in, Parcelable.Creator<T> creator) {
    Parcel p = Parcel.obtain();
    in.writeToParcel(p, 0);
    p.setDataPosition(0);
    T out = creator.createFromParcel(p);
    p.recycle();
    return out;
  }

  static void run(MainActivity t) { new Thread(() -> checks(t)).start(); }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      // broadcast info: requests and responses parcel as their subclass
      BroadcastInfoRequest req = roundTrip(new TsRequest(7, BroadcastInfoRequest.REQUEST_OPTION_REPEAT, 0x31), BroadcastInfoRequest.CREATOR);
      BroadcastInfoResponse res = roundTrip(new TableResponse(7, 1, BroadcastInfoResponse.RESPONSE_RESULT_OK,
          Uri.parse("content://t/1"), 2, 3), BroadcastInfoResponse.CREATOR);
      AdRequest ad = roundTrip(new AdRequest(3, AdRequest.REQUEST_TYPE_START, null, 100, 200, 0, "video/mp4", null), AdRequest.CREATOR);
      TvRecordingInfo rec = roundTrip(new TvRecordingInfo("r1", 0, 60000, TvRecordingInfo.SUNDAY, "news",
          "desc", 1000, 5000, Uri.parse("content://android.media.tv/channel/4"), Uri.parse("content://p/1"),
          Collections.<TvContentRating>emptyList(), Uri.parse("content://rec/1"), 1, 2), TvRecordingInfo.CREATOR);
      AppLinkInfo link = roundTrip(new AppLinkInfo("com.x", "com.x.Main", "https://x.example/a"), AppLinkInfo.CREATOR);
      boolean tv = req instanceof TsRequest && ((TsRequest) req).getTsPid() == 0x31 && req.getRequestId() == 7
          && res instanceof TableResponse && ((TableResponse) res).getVersion() == 2
          && ad.getId() == 3 && ad.getRequestType() == AdRequest.REQUEST_TYPE_START && "video/mp4".equals(ad.getMediaFileType())
          && "r1".equals(rec.getRecordingId()) && "news".equals(rec.getName())
          && "com.x".equals(link.getComponentName().getPackageName())
          && "content://android.media.tv/channel".equals(TvContract.Channels.CONTENT_URI.toString())
          && TvContract.buildChannelUri(5).toString().equals("content://android.media.tv/channel/5")
          && TvContract.isChannelUri(TvContract.buildChannelUri(5))
          && TvContentRating.UNRATED.equals(TvContentRating.unflattenFromString(TvContentRating.UNRATED.flattenToString()));
      b.append(tv ? " tv" : " tv?" + req + "|" + res);

      // a TvView without TV inputs: it is a view, and tuning goes nowhere
      CountDownLatch made = new CountDownLatch(1);
      boolean[] view = new boolean[1];
      t.runOnUiThread(() -> {
        TvView v = new TvView(t);
        v.tune("com.x/.Input", TvContract.buildChannelUri(1));
        view[0] = v.getContext() == t && v.getChildCount() >= 0;
        made.countDown();
      });
      made.await(5, TimeUnit.SECONDS);
      b.append(view[0] ? " view" : " view?");

      // the SDK sandbox: disabled, so SDKs do not load and the app's own interfaces are kept
      SdkSandboxManager sm = t.getSystemService(SdkSandboxManager.class);
      CountDownLatch loaded = new CountDownLatch(1);
      int[] code = {-1};
      sm.loadSdk("com.example.sdk", new Bundle(), Runnable::run, new OutcomeReceiver<SandboxedSdk, LoadSdkException>() {
        @Override public void onResult(SandboxedSdk s) { loaded.countDown(); }
        @Override public void onError(LoadSdkException e) { code[0] = e.getLoadSdkErrorCode(); loaded.countDown(); }
      });
      loaded.await(5, TimeUnit.SECONDS);
      Binder iface = new Binder();
      sm.registerAppOwnedSdkSandboxInterface(new AppOwnedSdkSandboxInterface("own", 1, iface));
      boolean dupRefused = false;
      try { sm.registerAppOwnedSdkSandboxInterface(new AppOwnedSdkSandboxInterface("own", 2, new Binder())); }
      catch (IllegalStateException e) { dupRefused = true; }
      boolean owned = sm.getAppOwnedSdkSandboxInterfaces().size() == 1 && sm.getAppOwnedSdkSandboxInterfaces().get(0).getInterface() == iface;
      sm.unregisterAppOwnedSdkSandboxInterface("own");
      CountDownLatch surf = new CountDownLatch(1);
      int[] surfCode = {-1};
      Bundle sp = new Bundle();
      sp.putInt(SdkSandboxManager.EXTRA_WIDTH_IN_PIXELS, 100);
      sp.putInt(SdkSandboxManager.EXTRA_HEIGHT_IN_PIXELS, 100);
      sp.putInt(SdkSandboxManager.EXTRA_DISPLAY_ID, 0);
      sp.putBinder(SdkSandboxManager.EXTRA_HOST_TOKEN, new Binder());
      sm.requestSurfacePackage("com.example.sdk", sp, Runnable::run, new OutcomeReceiver<Bundle, RequestSurfacePackageException>() {
        @Override public void onResult(Bundle r) { surf.countDown(); }
        @Override public void onError(RequestSurfacePackageException e) { surfCode[0] = e.getRequestSurfacePackageErrorCode(); surf.countDown(); }
      });
      surf.await(5, TimeUnit.SECONDS);
      SandboxedSdk sdk = roundTrip(new SandboxedSdk(iface), SandboxedSdk.CREATOR);
      boolean sandbox = SdkSandboxManager.getSdkSandboxState() == SdkSandboxManager.SDK_SANDBOX_STATE_DISABLED
          && code[0] == SdkSandboxManager.LOAD_SDK_SDK_SANDBOX_DISABLED && dupRefused && owned
          && sm.getAppOwnedSdkSandboxInterfaces().isEmpty() && sm.getSandboxedSdks().isEmpty()
          && surfCode[0] == SdkSandboxManager.REQUEST_SURFACE_PACKAGE_SDK_NOT_LOADED && sdk.getInterface() == iface;
      b.append(sandbox ? " sandbox" : " sandbox?" + code[0] + "|" + surfCode[0] + "|" + dupRefused + owned);
      t.check(TITLE, tv && view[0] && sandbox, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "tv sandbox", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}

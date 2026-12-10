package com.a2w.jnitest;

import android.content.LocusId;
import android.icu.util.ULocale;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.view.View;
import android.view.contentcapture.ContentCaptureContext;
import android.view.contentcapture.ContentCaptureManager;
import android.view.contentcapture.DataRemovalRequest;
import android.view.contentcapture.DataShareRequest;
import android.view.translation.TranslationContext;
import android.view.translation.TranslationManager;
import android.view.translation.TranslationRequest;
import android.view.translation.TranslationRequestValue;
import android.view.translation.TranslationResponse;
import android.view.translation.TranslationResponseValue;
import android.view.translation.TranslationSpec;
import android.view.translation.Translator;
import android.view.translation.UiTranslationManager;
import android.view.translation.UiTranslationStateCallback;
import android.view.translation.ViewTranslationRequest;
import java.util.Collections;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Content capture and translation on a device without their services: the data classes, managers that find none. */
final class CaptureTranslationChecks {
  private CaptureTranslationChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "capture translation", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Content capture and translation: data classes, no capture service, no translators", ok, b.toString()));
    }).start();
  }

  static <T extends Parcelable> T copy(T in, Parcelable.Creator<T> c) {
    Parcel p = Parcel.obtain();
    in.writeToParcel(p, 0);
    p.setDataPosition(0);
    T out = c.createFromParcel(p);
    p.recycle();
    return out;
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    // ---- content capture
    boolean noManager = t.getSystemService(ContentCaptureManager.class) == null && new View(t).getContentCaptureSession() == null;
    ContentCaptureContext loc = ContentCaptureContext.forLocusId("chat-7");
    Bundle extras = new Bundle();
    extras.putString("k", "v");
    ContentCaptureContext ctx = new ContentCaptureContext.Builder(new LocusId("chat-8")).setExtras(extras).build();
    ContentCaptureContext back = copy(ctx, ContentCaptureContext.CREATOR);
    boolean context = "chat-7".equals(loc.getLocusId().getId()) && "chat-8".equals(back.getLocusId().getId())
        && "v".equals(back.getExtras().getString("k")) && loc.toString().contains("LocusId");   // (ids print sanitized)
    DataRemovalRequest removal = new DataRemovalRequest.Builder().addLocusId(new LocusId("chat"), DataRemovalRequest.FLAG_IS_PREFIX).build();
    DataRemovalRequest removal2 = copy(removal, DataRemovalRequest.CREATOR);
    boolean remove = !removal.isForEverything() && removal2.getLocusIdRequests().size() == 1
        && "chat".equals(removal2.getLocusIdRequests().get(0).getLocusId().getId())
        && removal2.getLocusIdRequests().get(0).getFlags() == DataRemovalRequest.FLAG_IS_PREFIX
        && new DataRemovalRequest.Builder().forEverything().build().isForEverything() && removal.getPackageName() != null;
    boolean forbidden = false;
    try { new DataRemovalRequest.Builder().forEverything().addLocusId(new LocusId("x"), 0); } catch (IllegalStateException e) { forbidden = true; }
    DataShareRequest share = new DataShareRequest(new LocusId("doc"), "text/plain");
    DataShareRequest share2 = copy(share, DataShareRequest.CREATOR);
    boolean shareOk = "text/plain".equals(share2.getMimeType()) && "doc".equals(share2.getLocusId().getId()) && share.equals(share2)
        && share.hashCode() == share2.hashCode() && share.toString().contains("text/plain");
    b.append(" capture:").append(noManager).append(context).append(remove).append(forbidden).append(shareOk);

    // ---- translation: no service, so no capabilities and no translators
    TranslationManager tm = t.getSystemService(TranslationManager.class);
    boolean none = tm != null && tm.getOnDeviceTranslationCapabilities(TranslationSpec.DATA_FORMAT_TEXT, TranslationSpec.DATA_FORMAT_TEXT).isEmpty()
        && tm.getOnDeviceTranslationSettingsActivityIntent() == null;
    TranslationContext tc = new TranslationContext.Builder(new TranslationSpec(ULocale.ENGLISH, TranslationSpec.DATA_FORMAT_TEXT),
        new TranslationSpec(ULocale.FRENCH, TranslationSpec.DATA_FORMAT_TEXT)).build();
    final BlockingQueue<Object> q = new LinkedBlockingQueue<>();
    tm.createOnDeviceTranslator(tc, AccessibilityServiceChecks.MAIN_EXECUTOR, (Translator tr) -> q.add(tr == null ? "null" : tr));
    boolean noTranslator = "null".equals(q.poll(5, TimeUnit.SECONDS));
    TranslationContext tc2 = copy(tc, TranslationContext.CREATOR);
    boolean contextData = ULocale.FRENCH.equals(tc2.getTargetSpec().getLocale()) && tc2.getSourceSpec().getDataFormat() == TranslationSpec.DATA_FORMAT_TEXT;
    b.append(" translation:").append(none).append(noTranslator).append(contextData);

    // ---- requests and responses
    TranslationRequest req = new TranslationRequest.Builder()
        .setTranslationRequestValues(Collections.singletonList(TranslationRequestValue.forText("hello"))).build();
    TranslationRequest req2 = copy(req, TranslationRequest.CREATOR);
    View v = new View(t);
    ViewTranslationRequest vreq = new ViewTranslationRequest.Builder(v.getAutofillId())
        .setValue(ViewTranslationRequest.ID_TEXT, TranslationRequestValue.forText("label")).build();
    boolean requests = "hello".contentEquals(req2.getTranslationRequestValues().get(0).getText()) && req2.getViewTranslationRequests().isEmpty()
        && "label".contentEquals(vreq.getValue(ViewTranslationRequest.ID_TEXT).getText()) && vreq.getKeys().contains(ViewTranslationRequest.ID_TEXT)
        && v.getAutofillId().equals(vreq.getAutofillId());
    TranslationResponse resp = new TranslationResponse.Builder(TranslationResponse.TRANSLATION_STATUS_SUCCESS)
        .setTranslationResponseValue(0, new TranslationResponseValue.Builder(TranslationResponseValue.STATUS_SUCCESS).setText("bonjour").build())
        .setFinalResponse(true).build();
    TranslationResponse resp2 = copy(resp, TranslationResponse.CREATOR);
    boolean responses = resp2.getTranslationStatus() == TranslationResponse.TRANSLATION_STATUS_SUCCESS && resp2.isFinalResponse()
        && "bonjour".contentEquals(resp2.getTranslationResponseValues().get(0).getText());
    UiTranslationManager ui = t.getSystemService(UiTranslationManager.class);
    UiTranslationStateCallback cb = new UiTranslationStateCallback() {
      @Override public void onStarted(ULocale source, ULocale target) {}
      @Override public void onPaused() {}
      @Override public void onResumed(ULocale source, ULocale target) {}
      @Override public void onFinished() {}
    };
    ui.registerUiTranslationStateCallback(AccessibilityServiceChecks.MAIN_EXECUTOR, cb);
    ui.unregisterUiTranslationStateCallback(cb);
    b.append(" data:").append(requests).append(responses);
    return noManager && context && remove && forbidden && shareOk && none && noTranslator && contextData && requests && responses;
  }
}

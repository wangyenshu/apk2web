package com.a2w.jnitest;

import android.adservices.AdServicesState;
import android.adservices.adid.AdId;
import android.adservices.adid.AdIdManager;
import android.adservices.adselection.DecisionLogic;
import android.adservices.appsetid.AppSetId;
import android.adservices.common.AdSelectionSignals;
import android.adservices.common.AdTechIdentifier;
import android.adservices.measurement.MeasurementManager;
import android.adservices.measurement.WebSourceParams;
import android.adservices.measurement.WebSourceRegistrationRequest;
import android.adservices.ondevicepersonalization.OnDevicePersonalizationException;
import android.adservices.ondevicepersonalization.OnDevicePersonalizationManager;
import android.adservices.ondevicepersonalization.RequestLogRecord;
import android.adservices.topics.GetTopicsRequest;
import android.adservices.topics.GetTopicsResponse;
import android.adservices.topics.TopicsManager;
import android.content.ComponentName;
import android.content.ContentValues;
import android.net.Uri;
import android.os.OutcomeReceiver;
import android.os.Parcel;
import android.os.PersistableBundle;
import android.util.Log;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** AdServices and on-device personalization on a device without their services: data classes, failing requests. */
final class AdServicesChecks {
  static final String TITLE = "AdServices and on-device personalization: data classes, requests without the service";

  static <R> Throwable fails(java.util.function.Consumer<OutcomeReceiver<R, Exception>> call) throws InterruptedException {
    CountDownLatch done = new CountDownLatch(1);
    Throwable[] err = new Throwable[1];
    call.accept(new OutcomeReceiver<R, Exception>() {
      @Override public void onResult(R r) { done.countDown(); }
      @Override public void onError(Exception e) { err[0] = e; done.countDown(); }
    });
    done.await(5, TimeUnit.SECONDS);
    return err[0];
  }

  static void run(MainActivity t) { new Thread(() -> checks(t)).start(); }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      AdTechIdentifier buyer = AdTechIdentifier.fromString("buyer.example");
      AdSelectionSignals sig = AdSelectionSignals.fromString("{\"a\":1}");
      AppSetId set = new AppSetId("4d2a", AppSetId.SCOPE_APP);
      GetTopicsRequest tr = new GetTopicsRequest.Builder().setAdsSdkName("sdk").setShouldRecordObservation(false).build();
      WebSourceRegistrationRequest web = new WebSourceRegistrationRequest.Builder(
          Collections.singletonList(new WebSourceParams.Builder(Uri.parse("https://r.example")).build()),
          Uri.parse("https://top.example")).build();
      ContentValues row = new ContentValues();
      row.put("k", "v");
      RequestLogRecord log = new RequestLogRecord.Builder().addRow(row).build();
      Parcel p = Parcel.obtain();
      log.writeToParcel(p, 0);
      p.setDataPosition(0);
      RequestLogRecord log2 = RequestLogRecord.CREATOR.createFromParcel(p);
      p.recycle();
      boolean data = "buyer.example".equals(buyer.toString()) && buyer.equals(AdTechIdentifier.fromString("buyer.example"))
          && buyer.hashCode() == AdTechIdentifier.fromString("buyer.example").hashCode()
          && "{\"a\":1}".equals(sig.toString()) && "4d2a".equals(set.getId()) && set.getScope() == AppSetId.SCOPE_APP
          && "sdk".equals(tr.getAdsSdkName()) && !tr.shouldRecordObservation()
          && "https://top.example".equals(web.getTopOriginUri().toString()) && web.getSourceParams().size() == 1
          && "js".equals(new DecisionLogic("js").getLogic())
          && log2.equals(log) && "v".equals(log2.getRows().get(0).getAsString("k"));
      b.append(data ? " data" : " data?" + log2.getRows());

      // the services: not found
      Throwable ad = fails((OutcomeReceiver<AdId, Exception> r) -> AdIdManager.get(t).getAdId(Runnable::run, r));
      Throwable topics = fails((OutcomeReceiver<GetTopicsResponse, Exception> r) -> TopicsManager.get(t).getTopics(tr, Runnable::run, r));
      Throwable meas = fails((OutcomeReceiver<Integer, Exception> r) -> MeasurementManager.get(t).getMeasurementApiStatus(Runnable::run, r));
      OnDevicePersonalizationManager odp = t.getSystemService(OnDevicePersonalizationManager.class);
      Throwable exec = fails((OutcomeReceiver<OnDevicePersonalizationManager.ExecuteResult, Exception> r) ->
          odp.execute(new ComponentName(t, "com.x.Service"), PersistableBundle.EMPTY, Runnable::run, r));
      boolean services = ad instanceof IllegalStateException && topics instanceof IllegalStateException
          && meas instanceof IllegalStateException && t.getSystemService(AdIdManager.class) != null
          && exec instanceof OnDevicePersonalizationException
          && ((OnDevicePersonalizationException) exec).getErrorCode() == OnDevicePersonalizationException.ERROR_PERSONALIZATION_DISABLED
          && AdServicesState.isAdServicesStateEnabled();   // AOSP's constant answer
      b.append(services ? " services" : " services?" + ad + "|" + topics + "|" + meas + "|" + exec);
      t.check(TITLE, data && services, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "adservices", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}

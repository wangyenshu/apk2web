package com.a2w.jnitest;

import android.app.PendingIntent;
import android.content.Intent;
import android.service.controls.Control;
import android.service.controls.ControlsProviderService;
import android.service.controls.DeviceTypes;
import android.service.controls.actions.BooleanAction;
import android.service.controls.actions.ControlAction;
import android.service.controls.actions.FloatAction;
import android.service.controls.templates.ControlButton;
import android.service.controls.templates.RangeTemplate;
import android.service.controls.templates.ToggleTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Consumer;

/** A device controls provider: a porch light (toggle), a dimmer (range) and a front lock (toggle behind a PIN). */
public class TestControlsProvider extends ControlsProviderService {
  static boolean light, locked = true;
  static float level = 40;
  /** the live subscribers (createPublisherFor) */
  static final List<Flow.Subscriber<? super Control>> live = new ArrayList<>();

  static PendingIntent appIntent(android.content.Context c) {
    return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
  }

  static Control stateless(android.content.Context c, String id) {
    switch (id) {
      case "light": return new Control.StatelessBuilder("light", appIntent(c)).setTitle("Porch light").setSubtitle("Outside")
          .setStructure("Home").setZone("Porch").setDeviceType(DeviceTypes.TYPE_LIGHT).build();
      case "dimmer": return new Control.StatelessBuilder("dimmer", appIntent(c)).setTitle("Dimmer").setSubtitle("Hall")
          .setStructure("Home").setDeviceType(DeviceTypes.TYPE_LIGHT).build();
      default: return new Control.StatelessBuilder("lock", appIntent(c)).setTitle("Front lock").setSubtitle("Door")
          .setStructure("Home").setDeviceType(DeviceTypes.TYPE_LOCK).build();
    }
  }

  Control stateful(String id) {
    switch (id) {
      case "light": return new Control.StatefulBuilder("light", appIntent(this)).setTitle("Porch light").setSubtitle("Outside")
          .setStructure("Home").setDeviceType(DeviceTypes.TYPE_LIGHT).setStatus(Control.STATUS_OK)
          .setControlTemplate(new ToggleTemplate("light.toggle", new ControlButton(light, "Toggle the light"))).build();
      case "dimmer": return new Control.StatefulBuilder("dimmer", appIntent(this)).setTitle("Dimmer").setSubtitle("Hall")
          .setStructure("Home").setDeviceType(DeviceTypes.TYPE_LIGHT).setStatus(Control.STATUS_OK)
          .setControlTemplate(new RangeTemplate("dimmer.range", 0, 100, level, 10, "%.0f%%")).build();
      default: return new Control.StatefulBuilder("lock", appIntent(this)).setTitle("Front lock").setSubtitle("Door")
          .setStructure("Home").setDeviceType(DeviceTypes.TYPE_LOCK).setStatus(Control.STATUS_OK).setStatusText(locked ? "Locked" : "Unlocked")
          .setControlTemplate(new ToggleTemplate("lock.toggle", new ControlButton(locked, "Lock"))).build();
    }
  }

  /** a publisher of these controls: as many as requested, then complete (unless it stays live for updates) */
  static Flow.Publisher<Control> publisher(final List<Control> items, final boolean stayLive) {
    return subscriber -> {
      final int[] next = {0};
      final boolean[] cancelled = {false};
      subscriber.onSubscribe(new Flow.Subscription() {
        @Override public void request(long n) {
          while (n-- > 0 && next[0] < items.size() && !cancelled[0]) subscriber.onNext(items.get(next[0]++));
          if (next[0] == items.size() && !stayLive && !cancelled[0]) { cancelled[0] = true; subscriber.onComplete(); }
        }
        @Override public void cancel() {
          cancelled[0] = true;
          synchronized (live) { live.remove(subscriber); }
          TestNotificationListener.add("controls:cancel");
        }
      });
      if (stayLive) synchronized (live) { live.add(subscriber); }
    };
  }

  @Override public Flow.Publisher<Control> createPublisherForAllAvailable() {
    TestNotificationListener.add("controls:load");
    List<Control> all = new ArrayList<>();
    for (String id : new String[] {"light", "dimmer", "lock"}) all.add(stateless(this, id));
    return publisher(all, false);
  }

  @Override public Flow.Publisher<Control> createPublisherForSuggested() {
    List<Control> s = new ArrayList<>();
    s.add(stateless(this, "light"));
    return publisher(s, false);
  }

  @Override public Flow.Publisher<Control> createPublisherFor(List<String> controlIds) {
    TestNotificationListener.add("controls:subscribe:" + String.join(",", controlIds));
    List<Control> l = new ArrayList<>();
    for (String id : controlIds) l.add(stateful(id));
    return publisher(l, true);
  }

  @Override public void performControlAction(String controlId, ControlAction action, Consumer<Integer> consumer) {
    String challenge = action.getChallengeValue();
    if ("lock".equals(controlId) && !"1234".equals(challenge)) {
      TestNotificationListener.add("controls:challenge:" + controlId);
      consumer.accept(ControlAction.RESPONSE_CHALLENGE_PIN);
      return;
    }
    if (action instanceof BooleanAction) {
      boolean v = ((BooleanAction) action).getNewState();
      if ("light".equals(controlId)) light = v;
      else locked = v;
      TestNotificationListener.add("controls:action:" + controlId + ":" + v + (challenge != null ? ":" + challenge : ""));
    } else if (action instanceof FloatAction) {
      level = ((FloatAction) action).getNewValue();
      TestNotificationListener.add("controls:action:" + controlId + ":" + level);
    }
    consumer.accept(ControlAction.RESPONSE_OK);
    Control updated = stateful(controlId);
    List<Flow.Subscriber<? super Control>> subs;
    synchronized (live) { subs = new ArrayList<>(live); }
    for (Flow.Subscriber<? super Control> s : subs) s.onNext(updated);
  }
}

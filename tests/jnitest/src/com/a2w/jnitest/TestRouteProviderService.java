package com.a2w.jnitest;

import android.media.MediaRoute2Info;
import android.media.MediaRoute2ProviderService;
import android.media.RouteDiscoveryPreference;
import android.media.RoutingSessionInfo;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** A route provider with two speakers: sessions on them, their volumes, transfers between them. */
public class TestRouteProviderService extends MediaRoute2ProviderService {
  static final String FEATURE = "com.a2w.jnitest.ROUTE";
  static volatile RouteDiscoveryPreference lastPreference;
  static volatile int lastSessionVolume = -1;
  static final ArrayList<String> events = new ArrayList<>();
  private final HashMap<String, Integer> mVolumes = new HashMap<>();
  private int mNextSession = 1;

  static MediaRoute2Info route(String id, String name, int volume) {
    return new MediaRoute2Info.Builder(id, name).addFeature(FEATURE).setType(MediaRoute2Info.TYPE_REMOTE_SPEAKER)
        .setVolumeHandling(MediaRoute2Info.PLAYBACK_VOLUME_VARIABLE).setVolumeMax(10).setVolume(volume).build();
  }
  private void publish() {
    List<MediaRoute2Info> l = new ArrayList<>();
    l.add(route("kitchen", "Kitchen speaker", mVolumes.getOrDefault("kitchen", 5)));
    l.add(route("hall", "Hall speaker", mVolumes.getOrDefault("hall", 5)));
    notifyRoutes(l);
  }
  @Override public void onDiscoveryPreferenceChanged(RouteDiscoveryPreference preference) {
    lastPreference = preference;
    synchronized (events) { events.add("discovery"); }
    publish();
  }
  @Override public void onCreateSession(long requestId, String packageName, String routeId, Bundle sessionHints) {
    synchronized (events) { events.add("create:" + routeId); }
    String id = "session" + mNextSession++;
    notifySessionCreated(requestId, new RoutingSessionInfo.Builder(id, packageName).addSelectedRoute(routeId).addTransferableRoute(routeId.equals("kitchen") ? "hall" : "kitchen")
        .setVolumeHandling(MediaRoute2Info.PLAYBACK_VOLUME_VARIABLE).setVolumeMax(10).setVolume(4).build());
  }
  @Override public void onReleaseSession(long requestId, String sessionId) {
    synchronized (events) { events.add("release:" + sessionId); }
    notifySessionReleased(sessionId);
  }
  @Override public void onSelectRoute(long requestId, String sessionId, String routeId) { }
  @Override public void onDeselectRoute(long requestId, String sessionId, String routeId) { }
  @Override public void onTransferToRoute(long requestId, String sessionId, String routeId) {
    synchronized (events) { events.add("transfer:" + routeId); }
    RoutingSessionInfo s = getSessionInfo(sessionId);
    if (s == null) return;
    notifySessionUpdated(new RoutingSessionInfo.Builder(s).clearSelectedRoutes().addSelectedRoute(routeId).clearTransferableRoutes()
        .addTransferableRoute(routeId.equals("kitchen") ? "hall" : "kitchen").build());
  }
  @Override public void onSetRouteVolume(long requestId, String routeId, int volume) { mVolumes.put(routeId, volume); publish(); }
  @Override public void onSetSessionVolume(long requestId, String sessionId, int volume) {
    lastSessionVolume = volume;
    RoutingSessionInfo s = getSessionInfo(sessionId);
    if (s != null) notifySessionUpdated(new RoutingSessionInfo.Builder(s).setVolume(volume).build());
  }
}

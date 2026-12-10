package com.a2w.jnitest;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.hardware.display.HdrConversionMode;
import android.media.AudioManager;
import android.media.MediaCommunicationManager;
import android.media.MediaController2;
import android.media.MediaMetadataEditor;
import android.media.MediaMetadataRetriever;
import android.media.MediaRoute2Info;
import android.media.MediaRouter;
import android.media.MediaRouter2;
import android.media.MediaSession2;
import android.media.RemoteControlClient;
import android.media.RouteDiscoveryPreference;
import android.media.Session2Command;
import android.media.Session2CommandGroup;
import android.media.Session2Token;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

/** MediaRouter's routes, MediaRouter2 with a route provider of the app, MediaSession2 and MediaController2, remote control. */
final class RoutingChecks {
  private RoutingChecks() {}

  static final String TITLE = "media routing: MediaRouter, MediaRouter2 and a route provider, MediaSession2, RemoteControlClient, displays";

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok = true;
    try { ok &= router(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "routing", e); b.append(" router=").append(e); ok = false; }
    try { ok &= displays(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "routing", e); b.append(" displays=").append(e); ok = false; }
    final boolean first = ok;
    // the rest waits on the main thread's callbacks: off it
    new Thread(() -> {
      boolean r = first;
      try { r &= router2(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "routing", e); b.append(" router2=").append(e); r = false; }
      try { r &= sessions(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "routing", e); b.append(" session2=").append(e); r = false; }
      try { r &= remote(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "routing", e); b.append(" remote=").append(e); r = false; }
      final boolean pass = r;
      new Handler(Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }, "routing").start();
  }

  static boolean waitFor(java.util.function.BooleanSupplier c, long ms) throws InterruptedException {
    long until = System.currentTimeMillis() + ms;
    while (!c.getAsBoolean()) {
      if (System.currentTimeMillis() > until) return false;
      Thread.sleep(20);
    }
    return true;
  }

  /** MediaRouter (on the main thread): the system category and default route, user routes in a groupable category */
  static boolean router(MainActivity t, StringBuilder b) {
    MediaRouter mr = (MediaRouter) t.getSystemService(android.content.Context.MEDIA_ROUTER_SERVICE);
    MediaRouter.RouteInfo def = mr.getDefaultRoute();
    AudioManager am = t.getSystemService(AudioManager.class);
    boolean system = "Phone".contentEquals(def.getName()) && mr.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO) == def
        && def.getPlaybackType() == MediaRouter.RouteInfo.PLAYBACK_TYPE_LOCAL && def.getVolume() == am.getStreamVolume(AudioManager.STREAM_MUSIC)
        && def.getVolumeMax() == am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) && mr.getCategoryCount() >= 1
        && "System".contentEquals(mr.getCategoryAt(0).getName()) && def.getCategory() == mr.getCategoryAt(0)
        && def.getDeviceType() == MediaRouter.RouteInfo.DEVICE_TYPE_UNKNOWN && def.getPresentationDisplay() == null;
    final List<String> events = new ArrayList<>();
    MediaRouter.Callback cb = new MediaRouter.SimpleCallback() {
      @Override public void onRouteAdded(MediaRouter r, MediaRouter.RouteInfo info) { events.add("added:" + info.getName()); }
      @Override public void onRouteSelected(MediaRouter r, int type, MediaRouter.RouteInfo info) { events.add("selected:" + info.getName()); }
      @Override public void onRouteUnselected(MediaRouter r, int type, MediaRouter.RouteInfo info) { events.add("unselected:" + info.getName()); }
      @Override public void onRouteRemoved(MediaRouter r, MediaRouter.RouteInfo info) { events.add("removed:" + info.getName()); }
      @Override public void onRouteGrouped(MediaRouter r, MediaRouter.RouteInfo info, MediaRouter.RouteGroup g, int index) { events.add("grouped:" + info.getName()); }
      @Override public void onRouteVolumeChanged(MediaRouter r, MediaRouter.RouteInfo info) { events.add("volume:" + info.getName()); }
      @Override public void onRouteUngrouped(MediaRouter r, MediaRouter.RouteInfo info, MediaRouter.RouteGroup g) { events.add("ungrouped:" + info.getName()); }
    };
    mr.addCallback(MediaRouter.ROUTE_TYPE_USER | MediaRouter.ROUTE_TYPE_LIVE_AUDIO, cb, MediaRouter.CALLBACK_FLAG_UNFILTERED_EVENTS);
    MediaRouter.RouteCategory cat = mr.createRouteCategory("Speakers", true);
    MediaRouter.UserRouteInfo user = mr.createUserRoute(cat);
    user.setName("Garden");
    user.setPlaybackType(MediaRouter.RouteInfo.PLAYBACK_TYPE_REMOTE);
    user.setVolumeHandling(MediaRouter.RouteInfo.PLAYBACK_VOLUME_VARIABLE);
    user.setVolumeMax(20);
    final int[] volumeSet = {-1};
    user.setVolumeCallback(new MediaRouter.VolumeCallback() {
      @Override public void onVolumeUpdateRequest(MediaRouter.RouteInfo info, int direction) { }
      @Override public void onVolumeSetRequest(MediaRouter.RouteInfo info, int volume) { volumeSet[0] = volume; }
    });
    mr.addUserRoute(user);
    MediaRouter.RouteGroup group = user.getGroup();
    mr.selectRoute(MediaRouter.ROUTE_TYPE_USER, group != null ? group : user);
    user.requestSetVolume(7);
    boolean users = group != null && group.getRouteCount() == 1 && group.getRouteAt(0) == user && user.getCategory() == cat
        && cat.isGroupable() && cat.getRoutes(null).size() >= 1 && volumeSet[0] == 7 && mr.getSelectedRoute(MediaRouter.ROUTE_TYPE_USER) == group
        && user.getVolumeMax() == 20;
    mr.selectRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO, def);
    // (a grouped route leaves its group; the group, a route of the router, is what goes)
    if (group != null) group.removeRoute(user);
    mr.addUserRoute(user);
    mr.clearUserRoutes();
    mr.removeCallback(cb);
    // (the user route leaves its group, and the empty group is removed)
    boolean ev = events.contains("grouped:Garden") && events.contains("ungrouped:Garden") && events.contains("selected:Phone")
        && events.contains("selected:Garden") && events.contains("unselected:Garden");
    boolean removedGroup = false;
    for (String e : events) removedGroup |= e.startsWith("removed:");
    ev &= removedGroup;
    boolean ok = system && users && ev;
    b.append(" router=").append(ok);
    if (!ok) b.append(" (").append(system).append(def.getName()).append(users).append(volumeSet[0]).append(events).append(')');
    return ok;
  }

  static boolean displays(MainActivity t, StringBuilder b) {
    DisplayManager dm = t.getSystemService(DisplayManager.class);
    DisplayManager.DisplayListener l = new DisplayManager.DisplayListener() {
      public void onDisplayAdded(int id) { }
      public void onDisplayChanged(int id) { }
      public void onDisplayRemoved(int id) { }
    };
    dm.registerDisplayListener(l, null);
    dm.unregisterDisplayListener(l);
    boolean ok = dm.getDisplays().length == 1 && dm.getDisplay(0) != null && dm.getDisplay(0).getDisplayId() == 0 && dm.getDisplay(5) == null
        && dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).length == 0
        && dm.getHdrConversionMode().getConversionMode() == HdrConversionMode.HDR_CONVERSION_PASSTHROUGH;
    b.append(" displays=").append(ok);
    return ok;
  }

  /** MediaRouter2: the system route and controller, the app's provider's routes, a transfer to one of them and back */
  static boolean router2(MainActivity t, StringBuilder b) throws Exception {
    MediaRouter2 router = MediaRouter2.getInstance(t);
    Executor main = t.getMainExecutor();
    // (no routes before a route callback asks for features)
    List<MediaRoute2Info> initial = router.getRoutes();
    MediaRouter2.RoutingController system = router.getSystemController();
    boolean sys = initial.isEmpty() && system.getSelectedRoutes().size() == 1 && system.getSelectedRoutes().get(0).isSystemRoute()
        && system.getSelectedRoutes().get(0).getType() == MediaRoute2Info.TYPE_BUILTIN_SPEAKER
        && "Phone".contentEquals(system.getSelectedRoutes().get(0).getName()) && system.getRoutingSessionInfo().getSelectedRoutes().size() == 1;
    final List<MediaRoute2Info> found = Collections.synchronizedList(new ArrayList<>());
    MediaRouter2.RouteCallback rc = new MediaRouter2.RouteCallback() {
      @Override public void onRoutesUpdated(List<MediaRoute2Info> routes) { found.clear(); found.addAll(routes); }
    };
    final MediaRouter2.RoutingController[] transferred = new MediaRouter2.RoutingController[1];
    final int[] stops = {0};
    MediaRouter2.TransferCallback tc = new MediaRouter2.TransferCallback() {
      @Override public void onTransfer(MediaRouter2.RoutingController oldController, MediaRouter2.RoutingController newController) { transferred[0] = newController; }
      @Override public void onStop(MediaRouter2.RoutingController controller) { stops[0]++; }
    };
    new Handler(Looper.getMainLooper()).post(() -> {
      router.registerRouteCallback(main, rc, new RouteDiscoveryPreference.Builder(Collections.singletonList(TestRouteProviderService.FEATURE), true).build());
      router.registerTransferCallback(main, tc);
    });
    boolean routes = waitFor(() -> {
      synchronized (found) { for (MediaRoute2Info r : found) if ("Kitchen speaker".contentEquals(r.getName())) return true; }
      return false;
    }, 5000);
    MediaRoute2Info kitchen = null;
    synchronized (found) { for (MediaRoute2Info r : found) if ("Kitchen speaker".contentEquals(r.getName())) kitchen = r; }
    boolean transfer = false, volume = false, released = false;
    if (kitchen != null) {
      final MediaRoute2Info k = kitchen;
      new Handler(Looper.getMainLooper()).post(() -> router.transferTo(k));
      transfer = waitFor(() -> transferred[0] != null, 5000) && transferred[0].getSelectedRoutes().size() == 1
          && "Kitchen speaker".contentEquals(transferred[0].getSelectedRoutes().get(0).getName()) && router.getControllers().size() == 2
          && transferred[0].getVolumeMax() == 10;
      if (transferred[0] != null) {
        MediaRouter2.RoutingController c = transferred[0];
        new Handler(Looper.getMainLooper()).post(() -> c.setVolume(8));
        volume = waitFor(() -> TestRouteProviderService.lastSessionVolume == 8, 3000);
        new Handler(Looper.getMainLooper()).post(c::release);
        released = waitFor(() -> stops[0] >= 1 && c.isReleased(), 3000);
      }
    }
    boolean proxy = false;
    try { MediaRouter2.getInstance(t, "com.example.other", main, () -> { }); } catch (SecurityException e) { proxy = true; }
    new Handler(Looper.getMainLooper()).post(() -> { router.unregisterRouteCallback(rc); router.unregisterTransferCallback(tc); });
    boolean ok = sys && routes && transfer && volume && released && proxy;
    b.append(" router2=").append(ok);
    if (!ok) b.append(" (").append(sys).append(initial).append(routes).append(found.size()).append(transfer).append(volume).append(released).append(proxy)
        .append(TestRouteProviderService.events).append(')');
    return ok;
  }

  /** MediaSession2 and MediaController2: connecting, commands both ways and their results, a session service's session */
  static boolean sessions(MainActivity t, StringBuilder b) throws Exception {
    Executor main = t.getMainExecutor();
    final List<String> log = Collections.synchronizedList(new ArrayList<>());
    final MediaSession2.ControllerInfo[] connected = new MediaSession2.ControllerInfo[1];
    MediaSession2 session = new MediaSession2.Builder(t).setId("checks").setSessionCallback(main, new MediaSession2.SessionCallback() {
      @Override public Session2CommandGroup onConnect(MediaSession2 s, MediaSession2.ControllerInfo c) {
        connected[0] = c;
        return new Session2CommandGroup.Builder().addCommand(new Session2Command("ping", null)).build();
      }
      @Override public Session2Command.Result onSessionCommand(MediaSession2 s, MediaSession2.ControllerInfo c, Session2Command command, Bundle args) {
        Bundle r = new Bundle();
        r.putString("reply", "pong:" + command.getCustomAction());
        return new Session2Command.Result(Session2Command.Result.RESULT_SUCCESS, r);
      }
      @Override public void onCommandResult(MediaSession2 s, MediaSession2.ControllerInfo c, Object token, Session2Command command, Session2Command.Result result) {
        log.add("session-result:" + result.getResultCode() + ":" + (result.getResultData() == null ? null : result.getResultData().getString("echo")));
      }
      @Override public void onDisconnected(MediaSession2 s, MediaSession2.ControllerInfo c) { log.add("session-disconnected"); }
    }).build();
    boolean dup = false;
    try { new MediaSession2.Builder(t).setId("checks").build(); } catch (IllegalStateException e) { dup = true; }
    boolean tokens = t.getSystemService(MediaCommunicationManager.class).getSession2Tokens().contains(session.getToken())
        && t.getSystemService(MediaCommunicationManager.class).getVersion() >= 1;
    MediaController2 controller = new MediaController2.Builder(t, session.getToken()).setConnectionHints(new Bundle()).setControllerCallback(main, new MediaController2.ControllerCallback() {
      @Override public void onConnected(MediaController2 c, Session2CommandGroup allowed) { log.add("connected:" + allowed.hasCommand(new Session2Command("ping", null))); }
      @Override public void onDisconnected(MediaController2 c) { log.add("disconnected"); }
      @Override public void onPlaybackActiveChanged(MediaController2 c, boolean active) { log.add("active:" + active); }
      @Override public Session2Command.Result onSessionCommand(MediaController2 c, Session2Command command, Bundle args) {
        Bundle r = new Bundle();
        r.putString("echo", command.getCustomAction());
        return new Session2Command.Result(Session2Command.Result.RESULT_SUCCESS, r);
      }
      @Override public void onCommandResult(MediaController2 c, Object token, Session2Command command, Session2Command.Result result) {
        log.add("result:" + result.getResultData().getString("reply"));
      }
    }).build();
    boolean connect = waitFor(() -> log.contains("connected:true"), 3000) && controller.getConnectedToken() != null
        && session.getConnectedControllers().size() == 1 && connected[0] != null && connected[0].getUid() == android.os.Process.myUid()
        && t.getPackageName().equals(connected[0].getPackageName());
    controller.sendSessionCommand(new Session2Command("ping", null), null);
    session.setPlaybackActive(true);
    session.sendSessionCommand(connected[0], new Session2Command("hello", null), null);
    boolean commands = waitFor(() -> log.contains("result:pong:ping") && log.contains("active:true") && log.contains("session-result:0:hello"), 3000)
        && controller.isPlaybackActive();
    session.close();
    boolean closed = waitFor(() -> log.contains("disconnected"), 3000) && !t.getSystemService(MediaCommunicationManager.class).getSession2Tokens().contains(session.getToken());

    // the parcels and the command groups
    Parcel p = Parcel.obtain();
    Session2Command cmd = new Session2Command("act", new Bundle());
    cmd.writeToParcel(p, 0);
    p.setDataPosition(0);
    Session2Command back = Session2Command.CREATOR.createFromParcel(p);
    p.recycle();
    Session2CommandGroup g = new Session2CommandGroup.Builder().addCommand(new Session2Command(5)).addCommand(cmd).removeCommand(cmd).build();
    boolean badCustom = false;
    try { new Session2Command(Session2Command.COMMAND_CODE_CUSTOM); } catch (IllegalArgumentException e) { badCustom = true; }
    boolean values = back.equals(cmd) && "act".equals(back.getCustomAction()) && g.hasCommand(5) && !g.hasCommand(cmd) && badCustom;

    // a session service: the controller binds and connects to its session
    Session2Token serviceToken = new Session2Token(t, new ComponentName(t, TestSession2Service.class));
    final boolean[] svcConnected = {false};
    MediaController2 sc = new MediaController2.Builder(t, serviceToken).setControllerCallback(main, new MediaController2.ControllerCallback() {
      @Override public void onConnected(MediaController2 c, Session2CommandGroup allowed) { svcConnected[0] = allowed.hasCommand(new Session2Command("ping", null)); }
    }).build();
    boolean service = serviceToken.getType() == Session2Token.TYPE_SESSION_SERVICE && TestSession2Service.class.getName().equals(serviceToken.getServiceName())
        && waitFor(() -> svcConnected[0], 3000) && sc.getConnectedToken() != null && sc.getConnectedToken().getType() == Session2Token.TYPE_SESSION;
    sc.close();
    if (TestSession2Service.session != null) TestSession2Service.session.close();
    boolean ok = dup && tokens && connect && commands && closed && values && service;
    b.append(" session2=").append(ok);
    if (!ok) b.append(" (").append(dup).append(tokens).append(connect).append(commands).append(closed).append(values).append(service).append(log).append(')');
    return ok;
  }

  /** RemoteControlClient with the media session it gets; MediaMetadataEditor's keys and values */
  static boolean remote(MainActivity t, StringBuilder b) {
    Intent mediaButton = new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(t.getPackageName());
    PendingIntent pi = PendingIntent.getBroadcast(t, 0, mediaButton, PendingIntent.FLAG_IMMUTABLE);
    RemoteControlClient rcc = new RemoteControlClient(pi);
    AudioManager am = t.getSystemService(AudioManager.class);
    final boolean[] ran = {false};
    new Handler(Looper.getMainLooper()).post(() -> {
      am.registerRemoteControlClient(rcc);
      ran[0] = true;
    });
    try { waitFor(() -> ran[0], 2000); } catch (InterruptedException e) { }
    RemoteControlClient.MetadataEditor ed = rcc.editMetadata(true);
    ed.putString(MediaMetadataRetriever.METADATA_KEY_TITLE, "Song").putLong(MediaMetadataRetriever.METADATA_KEY_DURATION, 120000);
    ed.addEditableKey(MediaMetadataEditor.RATING_KEY_BY_USER);
    boolean editor = "Song".equals(ed.getString(MediaMetadataRetriever.METADATA_KEY_TITLE, null)) && ed.getLong(MediaMetadataRetriever.METADATA_KEY_DURATION, 0) == 120000
        && ed.getEditableKeys() != null && ed.getEditableKeys().length == 1;
    ed.apply();
    rcc.setPlaybackState(RemoteControlClient.PLAYSTATE_PLAYING, 1000, 1.0f);
    rcc.setTransportControlFlags(RemoteControlClient.FLAG_KEY_MEDIA_PLAY_PAUSE | RemoteControlClient.FLAG_KEY_MEDIA_NEXT);
    new Handler(Looper.getMainLooper()).post(() -> am.unregisterRemoteControlClient(rcc));
    boolean ok = editor;
    b.append(" remote=").append(ok);
    return ok;
  }
}

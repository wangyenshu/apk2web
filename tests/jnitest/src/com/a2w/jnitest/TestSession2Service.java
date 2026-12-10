package com.a2w.jnitest;

import android.app.Notification;
import android.media.MediaSession2;
import android.media.MediaSession2Service;
import android.media.Session2Command;
import android.media.Session2CommandGroup;

/** A session service: controllers binding to it get its one session, which allows a "ping" command. */
public class TestSession2Service extends MediaSession2Service {
  static volatile MediaSession2 session;
  @Override public MediaSession2 onGetSession(MediaSession2.ControllerInfo controllerInfo) {
    if (session == null || session.getToken() == null) {
      session = new MediaSession2.Builder(this).setId("service-session").setSessionCallback(getMainExecutor(), new MediaSession2.SessionCallback() {
        @Override public Session2CommandGroup onConnect(MediaSession2 s, MediaSession2.ControllerInfo c) {
          return new Session2CommandGroup.Builder().addCommand(new Session2Command("ping", null)).build();
        }
      }).build();
    }
    return session;
  }
  @Override public MediaNotification onUpdateNotification(MediaSession2 s) {
    return new MediaNotification(77, new Notification.Builder(this, "media").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Playing").build());
  }
}

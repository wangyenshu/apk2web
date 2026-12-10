package com.a2w.jnitest;

/** Media sessions: a session and its controllers in one process, transport controls, media buttons, MediaBrowser. */
final class SessionChecks {
  private SessionChecks() {}

  static void run(final MainActivity t) {
    try {
      final StringBuilder log = new StringBuilder();
      final android.media.session.MediaSession session = new android.media.session.MediaSession(t, "check");
      session.setCallback(new android.media.session.MediaSession.Callback() {
        @Override public void onPlay() { log.append("play;"); }
        @Override public void onPause() { log.append("pause;"); }
        @Override public void onSeekTo(long pos) { log.append("seek").append(pos).append(';'); }
        @Override public void onCustomAction(String action, android.os.Bundle extras) { log.append(action).append(';'); }
        @Override public void onSkipToQueueItem(long id) { log.append("item").append(id).append(';'); }
      });
      session.setActive(true);
      session.setMetadata(new android.media.MediaMetadata.Builder().putString(android.media.MediaMetadata.METADATA_KEY_TITLE, "Song")
          .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "Band").putLong(android.media.MediaMetadata.METADATA_KEY_DURATION, 200000).build());
      session.setPlaybackState(new android.media.session.PlaybackState.Builder()
          .setActions(android.media.session.PlaybackState.ACTION_PLAY | android.media.session.PlaybackState.ACTION_PAUSE | android.media.session.PlaybackState.ACTION_SEEK_TO)
          .setState(android.media.session.PlaybackState.STATE_PAUSED, 5000, 1f).build());
      java.util.List<android.media.session.MediaSession.QueueItem> queue = new java.util.ArrayList<>();
      queue.add(new android.media.session.MediaSession.QueueItem(new android.media.MediaDescription.Builder().setMediaId("a").setTitle("A").build(), 7));
      session.setQueue(queue);
      final android.media.session.MediaController c = new android.media.session.MediaController(t, session.getSessionToken());
      final StringBuilder events = new StringBuilder();
      c.registerCallback(new android.media.session.MediaController.Callback() {
        @Override public void onPlaybackStateChanged(android.media.session.PlaybackState state) { events.append("state").append(state.getState()).append(';'); }
        @Override public void onSessionEvent(String event, android.os.Bundle extras) { events.append(event).append(';'); }
        @Override public void onSessionDestroyed() { events.append("destroyed;"); }
      }, new android.os.Handler());
      final String read = c.getMetadata().getString(android.media.MediaMetadata.METADATA_KEY_TITLE) + " " + c.getPlaybackState().getState() + " "
          + c.getQueue().size() + " " + c.getPackageName().equals(t.getPackageName()) + " " + c.getPlaybackInfo().getPlaybackType()
          + " " + session.getController().getSessionToken().equals(c.getSessionToken());
      c.getTransportControls().play();
      c.getTransportControls().seekTo(1234);
      c.getTransportControls().sendCustomAction("like", null);
      c.getTransportControls().skipToQueueItem(7);
      c.dispatchMediaButtonEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE));
      session.sendSessionEvent("hello", null);
      session.setPlaybackState(new android.media.session.PlaybackState.Builder().setActions(android.media.session.PlaybackState.ACTION_PAUSE)
          .setState(android.media.session.PlaybackState.STATE_PLAYING, 0, 1f).build());
      boolean denied = false;
      try {
        ((android.media.session.MediaSessionManager) t.getSystemService(android.content.Context.MEDIA_SESSION_SERVICE)).getActiveSessions(null);
      } catch (SecurityException e) { denied = true; }
      final boolean deniedF = denied;
      final StringBuilder browse = new StringBuilder();
      final android.media.browse.MediaBrowser[] browser = new android.media.browse.MediaBrowser[1];
      android.os.Bundle hints = new android.os.Bundle();
      hints.putString("hint", "h");
      browser[0] = new android.media.browse.MediaBrowser(t, new android.content.ComponentName(t, TestBrowserService.class),
          new android.media.browse.MediaBrowser.ConnectionCallback() {
            @Override public void onConnected() {
              browse.append("connected:").append(browser[0].getRoot()).append(':').append(browser[0].getExtras().getString("hint"))
                  .append(':').append(browser[0].getSessionToken() != null).append(';');
              browser[0].subscribe(browser[0].getRoot(), new android.media.browse.MediaBrowser.SubscriptionCallback() {
                @Override public void onChildrenLoaded(String parentId, java.util.List<android.media.browse.MediaBrowser.MediaItem> children) {
                  browse.append(parentId).append('=').append(children.size()).append(':').append(children.get(1).getMediaId())
                      .append(':').append(children.get(0).isPlayable()).append(';');
                }
              });
            }
            @Override public void onConnectionFailed() { browse.append("failed;"); }
          }, hints);
      browser[0].connect();
      new android.os.Handler().postDelayed(() -> {
        session.release();
        new android.os.Handler().postDelayed(() -> {
          browser[0].disconnect();
          boolean ok = read.equals("Song 2 1 true 1 true") && log.toString().equals("play;seek1234;like;item7;pause;")
              && events.toString().contains("hello;") && events.toString().contains("state3;") && events.toString().endsWith("destroyed;") && deniedF
              && browse.toString().equals("connected:root:h:true;root=2:song2:true;");
          t.check("MediaSession and MediaController (one process), transport controls, media buttons, events, queue; MediaBrowser to the app's MediaBrowserService",
              ok, read + " | " + log + " | " + events + " | " + deniedF + " | " + browse);
        }, 200);
      }, 500);
    } catch (Throwable e) { t.check("MediaSession", false, String.valueOf(e)); android.util.Log.e("JNITEST", "session", e); }
  }
}

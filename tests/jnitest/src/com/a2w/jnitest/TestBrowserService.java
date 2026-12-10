package com.a2w.jnitest;

/** A MediaBrowserService with a session and two playable items under its root. */
public class TestBrowserService extends android.service.media.MediaBrowserService {
  private android.media.session.MediaSession session;

  @Override public void onCreate() {
    super.onCreate();
    session = new android.media.session.MediaSession(this, "browser");
    setSessionToken(session.getSessionToken());
  }

  @Override public void onDestroy() {
    session.release();
    super.onDestroy();
  }

  @Override public BrowserRoot onGetRoot(String clientPackageName, int clientUid, android.os.Bundle rootHints) {
    android.os.Bundle extras = new android.os.Bundle();
    extras.putString("hint", rootHints == null ? null : rootHints.getString("hint"));
    return new BrowserRoot("root", extras);
  }

  @Override public void onLoadChildren(String parentId, Result<java.util.List<android.media.browse.MediaBrowser.MediaItem>> result) {
    java.util.List<android.media.browse.MediaBrowser.MediaItem> items = new java.util.ArrayList<>();
    for (String id : new String[] {"song1", "song2"}) {
      android.media.MediaDescription d = new android.media.MediaDescription.Builder().setMediaId(id).setTitle("Title " + id).build();
      items.add(new android.media.browse.MediaBrowser.MediaItem(d, android.media.browse.MediaBrowser.MediaItem.FLAG_PLAYABLE));
    }
    result.sendResult(items);
  }
}

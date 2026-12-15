package com.a2w.jnitest;

import android.media.tv.TvInputService;

/** A TV input service for TvInputInfo.Builder (it makes no sessions: the page has no tuner) */
public final class TestTvInputService extends TvInputService {
  @Override public Session onCreateSession(String inputId) { return null; }
}

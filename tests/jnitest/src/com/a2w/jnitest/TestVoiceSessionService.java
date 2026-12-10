package com.a2w.jnitest;

import android.os.Bundle;
import android.service.voice.VoiceInteractionSession;
import android.service.voice.VoiceInteractionSessionService;

/** The voice checks' session service: a TestVoiceSession per session. */
public class TestVoiceSessionService extends VoiceInteractionSessionService {
  @Override public VoiceInteractionSession onNewSession(Bundle args) { return new TestVoiceSession(this); }
}

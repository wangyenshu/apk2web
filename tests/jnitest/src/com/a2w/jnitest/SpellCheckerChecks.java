package com.a2w.jnitest;

import android.app.Instrumentation;
import android.content.ComponentName;
import android.os.Parcel;
import android.view.textservice.SentenceSuggestionsInfo;
import android.view.textservice.SpellCheckerInfo;
import android.view.textservice.SpellCheckerSession;
import android.view.textservice.SpellCheckerSubtype;
import android.view.textservice.SuggestionsInfo;
import android.view.textservice.TextInfo;
import android.view.textservice.TextServicesManager;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Spell checkers: the app's checker and its subtypes, selected through the setting, sessions with word and sentence suggestions. */
final class SpellCheckerChecks {
  private SpellCheckerChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "spell checker", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Spell checkers: the app's checker, the setting, sessions, word and sentence suggestions", ok, b.toString()));
    }).start();
  }

  static <T extends android.os.Parcelable> T roundTrip(T in, android.os.Parcelable.Creator<T> creator) {
    Parcel p = Parcel.obtain();
    try {
      in.writeToParcel(p, 0);
      p.setDataPosition(0);
      return creator.createFromParcel(p);
    } finally {
      p.recycle();
    }
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    TextServicesManager tsm = t.getSystemService(TextServicesManager.class);
    ComponentName cn = new ComponentName(t, TestSpellChecker.class);
    List<SpellCheckerInfo> enabled = tsm.getEnabledSpellCheckerInfos();
    SpellCheckerInfo info = enabled.isEmpty() ? null : enabled.get(0);
    boolean infoOk = enabled.size() == 1 && cn.equals(info.getComponent()) && info.getSubtypeCount() == 2
        && "en_US".equals(info.getSubtypeAt(0).getLocale()) && "apk2web JNI test".contentEquals(info.loadLabel(t.getPackageManager()))
        && tsm.isSpellCheckerEnabled();
    SpellCheckerInfo info2 = roundTrip(info, SpellCheckerInfo.CREATOR);
    infoOk &= info2.getId().equals(info.getId()) && info2.getSubtypeCount() == 2;
    // none chosen yet: no checker, no session
    boolean none = tsm.getCurrentSpellCheckerInfo() == null && tsm.newSpellCheckerSession(null, Locale.US, new SpellCheckerSession.SpellCheckerSessionListener() {
      @Override public void onGetSuggestions(SuggestionsInfo[] results) { }
      @Override public void onGetSentenceSuggestions(SentenceSuggestionsInfo[] results) { }
    }, false) == null;
    b.append("info:").append(infoOk).append(none).append(enabled.size());
    if (info != null) b.append('/').append(info.getComponent()).append('/').append(info.getSubtypeCount()).append('/').append(info.loadLabel(t.getPackageManager()))
        .append('/').append(info.getSubtypeCount() > 0 ? info.getSubtypeAt(0).getLocale() : null);

    // the user's choice (the setting), then a session
    String out = DisplayChecks.shell(new Instrumentation().getUiAutomation(), "settings put secure selected_spell_checker " + cn.flattenToShortString());
    SpellCheckerInfo current = tsm.getCurrentSpellCheckerInfo();
    boolean chosen = current != null && cn.equals(current.getComponent());
    b.append(" chosen:").append(chosen).append(out);

    CountDownLatch words = new CountDownLatch(1), sentences = new CountDownLatch(1);
    SuggestionsInfo[][] wordResults = new SuggestionsInfo[1][];
    SentenceSuggestionsInfo[][] sentenceResults = new SentenceSuggestionsInfo[1][];
    SpellCheckerSession.SpellCheckerSessionListener listener = new SpellCheckerSession.SpellCheckerSessionListener() {
      @Override public void onGetSuggestions(SuggestionsInfo[] results) { wordResults[0] = results; words.countDown(); }
      @Override public void onGetSentenceSuggestions(SentenceSuggestionsInfo[] results) { sentenceResults[0] = results; sentences.countDown(); }
    };
    SpellCheckerSession session = tsm.newSpellCheckerSession(new SpellCheckerSession.SpellCheckerSessionParams.Builder().setLocale(Locale.US)
        .setSupportedAttributes(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO | SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY
            | SuggestionsInfo.RESULT_ATTR_HAS_RECOMMENDED_SUGGESTIONS).build(), Runnable::run, listener);
    boolean sessionOk = session != null && cn.equals(session.getSpellChecker().getComponent());
    if (session != null) {
      session.getSuggestions(new TextInfo[] {new TextInfo("teh", 0, 3, 7, 11), new TextInfo("cat")}, 2, false);
      boolean got = words.await(3, TimeUnit.SECONDS);
      SuggestionsInfo[] r = wordResults[0];
      sessionOk &= got && r.length == 2 && (r[0].getSuggestionsAttributes() & SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO) != 0
          && r[0].getSuggestionsCount() == 2 && "the".equals(r[0].getSuggestionAt(0)) && r[0].getCookie() == 7 && r[0].getSequence() == 11
          && (r[1].getSuggestionsAttributes() & SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY) != 0;
      session.getSentenceSuggestions(new TextInfo[] {new TextInfo("I saw teh cat")}, 3);
      boolean gotS = sentences.await(3, TimeUnit.SECONDS);
      SentenceSuggestionsInfo[] s = sentenceResults[0];
      int typo = -1;
      if (s != null && s.length == 1) {
        for (int i = 0; i < s[0].getSuggestionsCount(); i++) {
          if ((s[0].getSuggestionsInfoAt(i).getSuggestionsAttributes() & SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO) != 0) typo = i;
        }
      }
      sessionOk &= gotS && typo >= 0 && s[0].getOffsetAt(typo) == 6 && s[0].getLengthAt(typo) == 3
          && "en_US".equals(TestSpellChecker.lastLocale);
      session.close();
    }
    b.append(" session:").append(sessionOk);

    // the data classes and their parcels
    SuggestionsInfo si = new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO, new String[] {"a", "b"}, 1, 2);
    SuggestionsInfo si2 = roundTrip(si, SuggestionsInfo.CREATOR);
    TextInfo ti = roundTrip(new TextInfo("hello world", 6, 11, 3, 4), TextInfo.CREATOR);
    boolean data = si2.getSuggestionsCount() == 2 && "b".equals(si2.getSuggestionAt(1)) && si2.getCookie() == 1
        && "world".equals(ti.getText()) && ti.getCookie() == 3 && ti.getSequence() == 4
        && roundTrip(info.getSubtypeAt(1), SpellCheckerSubtype.CREATOR).equals(info.getSubtypeAt(1));
    b.append(" data:").append(data);
    DisplayChecks.shell(new Instrumentation().getUiAutomation(), "settings delete secure selected_spell_checker");
    return infoOk && none && chosen && sessionOk && data;
  }
}

package com.a2w.jnitest;

import android.service.textservice.SpellCheckerService;
import android.view.textservice.SuggestionsInfo;
import android.view.textservice.TextInfo;

/** A spell checker that knows one typo ("teh"): its sessions suggest "the" and "ten" for it. */
public class TestSpellChecker extends SpellCheckerService {
  static volatile String lastLocale;
  @Override public Session createSession() {
    return new Session() {
      @Override public void onCreate() { lastLocale = getLocale(); }
      @Override public SuggestionsInfo onGetSuggestions(TextInfo textInfo, int suggestionsLimit) {
        String w = textInfo.getText();
        if ("teh".equals(w)) {
          String[] all = {"the", "ten", "tech"};
          String[] s = java.util.Arrays.copyOf(all, Math.min(all.length, suggestionsLimit));
          return new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO | SuggestionsInfo.RESULT_ATTR_HAS_RECOMMENDED_SUGGESTIONS, s,
              textInfo.getCookie(), textInfo.getSequence());
        }
        return new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY, new String[0], textInfo.getCookie(), textInfo.getSequence());
      }
    };
  }
}

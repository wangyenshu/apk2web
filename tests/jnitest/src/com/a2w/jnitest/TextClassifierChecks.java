package com.a2w.jnitest;

import android.app.Person;
import android.os.LocaleList;
import android.os.Parcel;
import android.text.SpannableString;
import android.view.textclassifier.ConversationAction;
import android.view.textclassifier.ConversationActions;
import android.view.textclassifier.TextClassification;
import android.view.textclassifier.TextClassificationContext;
import android.view.textclassifier.TextClassificationManager;
import android.view.textclassifier.TextClassifier;
import android.view.textclassifier.TextClassifierEvent;
import android.view.textclassifier.TextLanguage;
import android.view.textclassifier.TextLinks;
import android.view.textclassifier.TextSelection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** TextClassificationManager's classifier: links, selections, classifications with actions, languages, conversation actions, sessions, parcels. */
final class TextClassifierChecks {
  private TextClassifierChecks() {}

  static final String TITLE = "text classifier: generateLinks and TextLinks.apply, suggestSelection, classifyText actions, detectLanguage, conversation actions, sessions, events and parcels";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok = true;
      try { ok &= classify(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "textclassifier", e); b.append(" classify=").append(e); ok = false; }
      try { ok &= sessions(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "textclassifier", e); b.append(" sessions=").append(e); ok = false; }
      try { ok &= parcels(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "textclassifier", e); b.append(" parcels=").append(e); ok = false; }
      final boolean pass = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }).start();
  }

  static final String TEXT = "Call 555-123-4567 or mail ann@example.com, see https://example.com/docs today.";

  static boolean classify(MainActivity t, StringBuilder b) {
    TextClassificationManager tcm = t.getSystemService(TextClassificationManager.class);
    TextClassifier tc = tcm.getTextClassifier();
    TextLinks links = tc.generateLinks(new TextLinks.Request.Builder(TEXT).build());
    List<String> types = new ArrayList<>();
    for (TextLinks.TextLink l : links.getLinks()) types.add(l.getEntity(0) + "@" + TEXT.substring(l.getStart(), l.getEnd()));
    boolean linksOk = tc != TextClassifier.NO_OP && types.equals(Arrays.asList("phone@555-123-4567", "email@ann@example.com", "url@https://example.com/docs"));
    SpannableString s = new SpannableString(TEXT);
    int status = links.apply(s, TextLinks.APPLY_STRATEGY_IGNORE, null);
    boolean applied = status == TextLinks.STATUS_LINKS_APPLIED && s.getSpans(0, s.length(), TextLinks.TextLinkSpan.class).length == 3;
    TextLinks emailsOnly = tc.generateLinks(new TextLinks.Request.Builder(TEXT)
        .setEntityConfig(TextClassifier.EntityConfig.createWithExplicitEntityList(Collections.singletonList(TextClassifier.TYPE_EMAIL))).build());
    linksOk &= emailsOnly.getLinks().size() == 1;

    int at = TEXT.indexOf("example.com/docs");
    TextSelection sel = tc.suggestSelection(new TextSelection.Request.Builder(TEXT, at, at + 7).setIncludeTextClassification(true).build());
    boolean selection = sel.getSelectionStartIndex() == TEXT.indexOf("https") && sel.getSelectionEndIndex() == TEXT.indexOf(" today")
        && TextClassifier.TYPE_URL.equals(sel.getEntity(0)) && sel.getConfidenceScore(TextClassifier.TYPE_URL) == 1f
        && sel.getTextClassification() != null && "Open".contentEquals(sel.getTextClassification().getActions().get(0).getTitle());
    int plain = TEXT.indexOf("today");
    TextSelection none = tc.suggestSelection(new TextSelection.Request.Builder(TEXT, plain, plain + 5).build());
    selection &= none.getSelectionStartIndex() == plain && none.getEntityCount() == 0;

    int e0 = TEXT.indexOf("ann@");
    TextClassification c = tc.classifyText(new TextClassification.Request.Builder(TEXT, e0, e0 + "ann@example.com".length()).build());
    boolean classification = TextClassifier.TYPE_EMAIL.equals(c.getEntity(0)) && c.getActions().size() == 2 && "Email".contentEquals(c.getActions().get(0).getTitle())
        && c.getActions().get(0).getActionIntent() != null && "ann@example.com".equals(c.getText()) && c.getId() != null;
    TextClassification phone = tc.classifyText(TEXT, 5, 17, LocaleList.getDefault());
    classification &= TextClassifier.TYPE_PHONE.equals(phone.getEntity(0)) && phone.getActions().size() == 3;

    TextLanguage de = tc.detectLanguage(new TextLanguage.Request.Builder("Der Hund ist nicht hier und die Katze auch nicht").build());
    TextLanguage ru = tc.detectLanguage(new TextLanguage.Request.Builder("Привет, как дела?").build());
    TextLanguage ja = tc.detectLanguage(new TextLanguage.Request.Builder("こんにちは世界").build());
    boolean languages = "de".equals(de.getLocale(0).getLanguage()) && de.getConfidenceScore(de.getLocale(0)) > 0.5f
        && "ru".equals(ru.getLocale(0).getLanguage()) && "ja".equals(ja.getLocale(0).getLanguage());

    Person other = new Person.Builder().setName("Ann").build();
    ConversationActions.Message m = new ConversationActions.Message.Builder(other).setText("Call me at 555-123-4567").build();
    ConversationActions actions = tc.suggestConversationActions(new ConversationActions.Request.Builder(Collections.singletonList(m)).build());
    List<String> kinds = new ArrayList<>();
    for (ConversationAction a : actions.getConversationActions()) kinds.add(a.getType());
    boolean conversation = kinds.contains(ConversationAction.TYPE_CALL_PHONE) && kinds.contains(ConversationAction.TYPE_SEND_SMS)
        && actions.getConversationActions().get(0).getAction() != null;

    b.append(" classify{links=").append(types).append('/').append(linksOk).append(" applied=").append(applied).append(" selection=").append(selection)
        .append(" classification=").append(classification).append(" languages=").append(de.getLocale(0)).append('/').append(ru.getLocale(0)).append('/')
        .append(ja.getLocale(0)).append(" conversation=").append(kinds).append('}');
    return linksOk && applied && selection && classification && languages && conversation;
  }

  static boolean sessions(MainActivity t, StringBuilder b) {
    TextClassificationManager tcm = t.getSystemService(TextClassificationManager.class);
    TextClassifier session = tcm.createTextClassificationSession(
        new TextClassificationContext.Builder(t.getPackageName(), TextClassifier.WIDGET_TYPE_TEXTVIEW).build());
    TextClassification c = session.classifyText(new TextClassification.Request.Builder(TEXT, 5, 17).build());
    boolean works = TextClassifier.TYPE_PHONE.equals(c.getEntity(0)) && !session.isDestroyed();
    session.onTextClassifierEvent(new TextClassifierEvent.TextSelectionEvent.Builder(TextClassifierEvent.TYPE_SELECTION_STARTED)
        .setEntityTypes(TextClassifier.TYPE_PHONE).setRelativeWordStartIndex(0).build());
    session.destroy();
    boolean refused = false;
    try {
      session.classifyText(new TextClassification.Request.Builder(TEXT, 5, 17).build());
    } catch (IllegalStateException e) {
      refused = true;
    }
    // a custom classifier replaces the system one until cleared
    TextClassifier custom = new TextClassifier() {};
    tcm.setTextClassifier(custom);
    boolean customOk = tcm.getTextClassifier() == custom;
    tcm.setTextClassifier(null);
    customOk &= tcm.getTextClassifier() != custom;
    b.append(" sessions{works=").append(works).append(" destroyed=").append(session.isDestroyed()).append('/').append(refused).append(" custom=").append(customOk).append('}');
    return works && session.isDestroyed() && refused && customOk;
  }

  @SuppressWarnings("unchecked")
  static <T extends android.os.Parcelable> T roundTrip(T p, android.os.Parcelable.Creator<T> creator) {
    Parcel parcel = Parcel.obtain();
    try {
      p.writeToParcel(parcel, 0);
      parcel.setDataPosition(0);
      return creator.createFromParcel(parcel);
    } finally {
      parcel.recycle();
    }
  }

  static boolean parcels(StringBuilder b) {
    TextLinks links = new TextLinks.Builder(TEXT).addLink(5, 17, Collections.singletonMap(TextClassifier.TYPE_PHONE, 0.75f)).build();
    TextLinks l2 = roundTrip(links, TextLinks.CREATOR);
    TextLinks.TextLink link = l2.getLinks().iterator().next();
    boolean linksOk = l2.getText().toString().equals(TEXT) && link.getStart() == 5 && link.getConfidenceScore(TextClassifier.TYPE_PHONE) == 0.75f;
    TextSelection sel = roundTrip(new TextSelection.Builder(3, 9).setEntityType(TextClassifier.TYPE_URL, 0.5f).setId("x").build(), TextSelection.CREATOR);
    boolean selOk = sel.getSelectionStartIndex() == 3 && sel.getSelectionEndIndex() == 9 && "x".equals(sel.getId()) && sel.getConfidenceScore(TextClassifier.TYPE_URL) == 0.5f;
    TextClassification cl = roundTrip(new TextClassification.Builder().setText("hi").setEntityType(TextClassifier.TYPE_OTHER, 0.25f).build(), TextClassification.CREATOR);
    boolean clOk = "hi".equals(cl.getText()) && cl.getConfidenceScore(TextClassifier.TYPE_OTHER) == 0.25f;
    TextLanguage lang = roundTrip(new TextLanguage.Builder().putLocale(android.icu.util.ULocale.FRENCH, 0.9f).build(), TextLanguage.CREATOR);
    boolean langOk = lang.getLocaleHypothesisCount() == 1 && "fr".equals(lang.getLocale(0).getLanguage());
    TextClassifierEvent ev = roundTrip(new TextClassifierEvent.TextLinkifyEvent.Builder(TextClassifierEvent.TYPE_LINK_CLICKED)
        .setEntityTypes(TextClassifier.TYPE_URL).setEventIndex(2).build(), TextClassifierEvent.CREATOR);
    boolean evOk = ev instanceof TextClassifierEvent.TextLinkifyEvent && ev.getEventType() == TextClassifierEvent.TYPE_LINK_CLICKED && ev.getEventIndex() == 2
        && TextClassifier.TYPE_URL.equals(ev.getEntityTypes()[0]);
    b.append(" parcels{links=").append(linksOk).append(" selection=").append(selOk).append(" classification=").append(clOk).append(" language=").append(langOk)
        .append(" event=").append(evOk).append('}');
    return linksOk && selOk && clOk && langOk && evOk;
  }
}

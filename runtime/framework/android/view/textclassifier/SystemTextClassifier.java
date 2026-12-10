// Written for the runtime in place of AOSP's SystemTextClassifier (which asks the TextClassifierService the system
// binds): the page has no such service, so this classifier answers in the app's process.
package android.view.textclassifier;

import android.app.PendingIntent;
import android.app.RemoteAction;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.icu.util.ULocale;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.URLSpan;
import android.text.util.Linkify;
import com.android.internal.util.IndentingPrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The page's system text classifier: entities are what Linkify finds (web URLs, email addresses, phone numbers,
 * street addresses), each with certainty 1; their actions are the intents a device's classifier offers for them
 * (open, email, call, text, map, add to contacts) as RemoteActions. Selections grow to the entity they fall in,
 * languages come from the text's scripts and, for Latin text, its most common short words, and conversation actions
 * are those of the entities in the last message.
 */
public final class SystemTextClassifier implements TextClassifier {
  private static final String LOG_TAG = TextClassifier.LOG_TAG;
  private static final AtomicInteger sIds = new AtomicInteger();
  private static final List<String> LINK_TYPES = Collections.unmodifiableList(Arrays.asList(TYPE_ADDRESS, TYPE_EMAIL, TYPE_PHONE, TYPE_URL));
  private static final List<String> CONVERSATION_TYPES = Collections.unmodifiableList(Arrays.asList(
      ConversationAction.TYPE_OPEN_URL, ConversationAction.TYPE_CALL_PHONE, ConversationAction.TYPE_SEND_SMS,
      ConversationAction.TYPE_SEND_EMAIL, ConversationAction.TYPE_VIEW_MAP));

  private final Context mContext;
  private final TextClassificationConstants mSettings;
  private final boolean mUseDefault;
  private volatile boolean mDestroyed;
  private TextClassificationContext mClassificationContext;
  private TextClassificationSessionId mSessionId;

  public SystemTextClassifier(Context context, TextClassificationConstants settings, boolean useDefault) {
    mContext = Objects.requireNonNull(context);
    mSettings = Objects.requireNonNull(settings);
    mUseDefault = useDefault;
  }

  /** an entity found in the text */
  static final class Entity {
    final int start, end;
    final String type, url;
    Entity(int start, int end, String type, String url) {
      this.start = start;
      this.end = end;
      this.type = type;
      this.url = url;
    }
  }

  /** the entities Linkify finds in text[from, to), of the given types */
  static List<Entity> find(CharSequence text, int from, int to, Collection<String> types) {
    List<Entity> out = new ArrayList<>();
    int mask = 0;
    if (types.contains(TYPE_URL)) mask |= Linkify.WEB_URLS;
    if (types.contains(TYPE_EMAIL)) mask |= Linkify.EMAIL_ADDRESSES;
    if (types.contains(TYPE_PHONE)) mask |= Linkify.PHONE_NUMBERS;
    if (types.contains(TYPE_ADDRESS)) mask |= Linkify.MAP_ADDRESSES;
    if (mask == 0 || from >= to) return out;
    SpannableString s = new SpannableString(text.subSequence(from, to).toString());
    if (!Linkify.addLinks(s, mask)) return out;
    for (URLSpan span : s.getSpans(0, s.length(), URLSpan.class)) {
      String url = span.getURL();
      String type = url.startsWith("tel:") ? TYPE_PHONE : url.startsWith("mailto:") ? TYPE_EMAIL : url.startsWith("geo:") ? TYPE_ADDRESS : TYPE_URL;
      out.add(new Entity(from + s.getSpanStart(span), from + s.getSpanEnd(span), type, url));
    }
    out.sort((a, b) -> Integer.compare(a.start, b.start));
    return out;
  }

  private String newId() { return "a2w|" + mContext.getPackageName() + "|" + sIds.incrementAndGet(); }

  @Override
  public TextSelection suggestSelection(TextSelection.Request request) {
    Objects.requireNonNull(request);
    Utils.checkMainThread();
    CharSequence text = request.getText();
    int start = request.getStartIndex(), end = request.getEndIndex();
    int delta = mSettings.getSmartSelectionTrimDelta();
    int from = Math.max(0, start - delta), to = Math.min(text.length(), end + delta);
    TextSelection.Builder b = null;
    for (Entity e : find(text, from, to, LINK_TYPES)) {
      if (e.start <= start && e.end >= end) {
        b = new TextSelection.Builder(e.start, e.end).setEntityType(e.type, 1f);
        start = e.start;
        end = e.end;
        break;
      }
    }
    if (b == null) b = new TextSelection.Builder(start, end);
    if (request.shouldIncludeTextClassification()) {
      b.setTextClassification(classifyText(new TextClassification.Request.Builder(text, start, end)
          .setDefaultLocales(request.getDefaultLocales()).build()));
    }
    return b.setId(newId()).build();
  }

  @Override
  public TextClassification classifyText(TextClassification.Request request) {
    Objects.requireNonNull(request);
    Utils.checkMainThread();
    CharSequence text = request.getText();
    int start = request.getStartIndex(), end = request.getEndIndex();
    String sub = text.subSequence(start, end).toString();
    TextClassification.Builder b = new TextClassification.Builder().setText(sub).setId(newId());
    Entity match = null;
    for (Entity e : find(sub, 0, sub.length(), LINK_TYPES)) {
      if (e.start == 0 && e.end == sub.length()) { match = e; break; }
    }
    if (match == null) return b.build();
    b.setEntityType(match.type, 1f);
    for (RemoteAction a : actions(match.type, sub, match.url)) b.addAction(a);
    return b.build();
  }

  /** the actions for an entity, the primary one first */
  List<RemoteAction> actions(String type, String text, String url) {
    List<RemoteAction> l = new ArrayList<>();
    switch (type) {
      case TYPE_URL:
        l.add(action(android.R.drawable.ic_menu_view, "Open", "Open URL", new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
        break;
      case TYPE_EMAIL:
        l.add(action(android.R.drawable.sym_action_email, "Email", "Email " + text, new Intent(Intent.ACTION_SENDTO, Uri.parse(url))));
        l.add(action(android.R.drawable.ic_menu_add, "Add", "Add to contacts", new Intent(Intent.ACTION_INSERT_OR_EDIT)
            .setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE).putExtra(ContactsContract.Intents.Insert.EMAIL, text)));
        break;
      case TYPE_PHONE:
        String number = url.substring(4);
        l.add(action(android.R.drawable.sym_action_call, "Call", "Call " + text, new Intent(Intent.ACTION_DIAL, Uri.parse(url))));
        l.add(action(android.R.drawable.ic_menu_add, "Add", "Add to contacts", new Intent(Intent.ACTION_INSERT_OR_EDIT)
            .setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE).putExtra(ContactsContract.Intents.Insert.PHONE, number)));
        l.add(action(android.R.drawable.sym_action_chat, "Text", "Text " + text, new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + number))));
        break;
      case TYPE_ADDRESS:
        l.add(action(android.R.drawable.ic_menu_mapmode, "Map", "Locate on map", new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
        break;
      default:
        break;
    }
    return l;
  }

  private RemoteAction action(int icon, String title, String description, Intent intent) {
    PendingIntent pi = PendingIntent.getActivity(mContext, title.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    return new RemoteAction(Icon.createWithResource("android", icon), title, description, pi);
  }

  @Override
  public TextLinks generateLinks(TextLinks.Request request) {
    Objects.requireNonNull(request);
    Utils.checkMainThread();
    CharSequence text = request.getText();
    if (!Utils.checkTextLength(text, getMaxGenerateLinksTextLength())) {
      throw new IllegalArgumentException("text.length() cannot be greater than " + getMaxGenerateLinksTextLength());
    }
    TextClassifier.EntityConfig config = request.getEntityConfig();
    Collection<String> types = config != null ? config.resolveEntityListModifications(LINK_TYPES) : LINK_TYPES;
    TextLinks.Builder b = new TextLinks.Builder(text.toString());
    for (Entity e : find(text, 0, text.length(), types)) {
      b.addLink(e.start, e.end, Collections.singletonMap(e.type, 1f));
    }
    return b.build();
  }

  @Override
  public int getMaxGenerateLinksTextLength() { return mSettings.getGenerateLinksMaxTextLength(); }

  // ---- languages: scripts, and for Latin text the commonest short words of a few languages

  private static final String[][] WORDS = {
      {"en", "the", "and", "is", "of", "to", "in", "it", "you", "that", "this", "with", "for", "are", "was"},
      {"de", "der", "die", "und", "das", "ist", "nicht", "ich", "du", "sie", "ein", "eine", "mit", "zu", "auf"},
      {"fr", "le", "la", "les", "et", "est", "un", "une", "des", "je", "vous", "pas", "que", "dans", "pour"},
      {"es", "el", "los", "las", "y", "es", "un", "una", "que", "de", "en", "no", "por", "con", "para"},
      {"it", "il", "lo", "gli", "e", "è", "un", "una", "che", "di", "non", "per", "con", "sono", "della"},
      {"pt", "o", "os", "as", "e", "é", "um", "uma", "que", "de", "não", "em", "com", "para", "do"},
      {"nl", "de", "het", "een", "en", "is", "niet", "ik", "je", "dat", "van", "met", "op", "zijn", "voor"},
  };

  @Override
  public TextLanguage detectLanguage(TextLanguage.Request request) {
    Objects.requireNonNull(request);
    Utils.checkMainThread();
    String text = request.getText().toString();
    int[] scripts = new int[8];   // latin, han, kana, hangul, cyrillic, arabic, greek, hebrew
    for (int i = 0; i < text.length(); ) {
      int cp = text.codePointAt(i);
      i += Character.charCount(cp);
      if (!Character.isLetter(cp)) continue;
      a2w.jdk.lang.Character$UnicodeScript s = a2w.jdk.lang.Character$UnicodeScript.of(cp);
      if (s == a2w.jdk.lang.Character$UnicodeScript.LATIN) scripts[0]++;
      else if (s == a2w.jdk.lang.Character$UnicodeScript.HAN) scripts[1]++;
      else if (s == a2w.jdk.lang.Character$UnicodeScript.HIRAGANA || s == a2w.jdk.lang.Character$UnicodeScript.KATAKANA) scripts[2]++;
      else if (s == a2w.jdk.lang.Character$UnicodeScript.HANGUL) scripts[3]++;
      else if (s == a2w.jdk.lang.Character$UnicodeScript.CYRILLIC) scripts[4]++;
      else if (s == a2w.jdk.lang.Character$UnicodeScript.ARABIC) scripts[5]++;
      else if (s == a2w.jdk.lang.Character$UnicodeScript.GREEK) scripts[6]++;
      else if (s == a2w.jdk.lang.Character$UnicodeScript.HEBREW) scripts[7]++;
    }
    TextLanguage.Builder b = new TextLanguage.Builder().setId(newId());
    int total = 0;
    for (int n : scripts) total += n;
    if (total == 0) return b.build();
    if (scripts[2] > 0) return b.putLocale(ULocale.JAPANESE, 1f).build();
    String[] tags = {null, "zh", null, "ko", "ru", "ar", "el", "he"};
    int best = 0;
    for (int i = 1; i < scripts.length; i++) if (scripts[i] > scripts[best]) best = i;
    if (best != 0) return b.putLocale(ULocale.forLanguageTag(tags[best]), scripts[best] / (float) total).build();
    // Latin: the languages whose common words the text has, by share
    String[] words = text.toLowerCase(Locale.ROOT).split("[^\\p{L}]+");
    int[] hits = new int[WORDS.length];
    int all = 0;
    for (String w : words) {
      if (w.isEmpty()) continue;
      for (int l = 0; l < WORDS.length; l++) {
        for (int k = 1; k < WORDS[l].length; k++) if (WORDS[l][k].equals(w)) { hits[l]++; all++; break; }
      }
    }
    if (all == 0) return b.putLocale(ULocale.ENGLISH, 0.1f).build();
    for (int l = 0; l < WORDS.length; l++) if (hits[l] > 0) b.putLocale(ULocale.forLanguageTag(WORDS[l][0]), hits[l] / (float) all);
    return b.build();
  }

  @Override
  public ConversationActions suggestConversationActions(ConversationActions.Request request) {
    Objects.requireNonNull(request);
    Utils.checkMainThread();
    List<ConversationActions.Message> conversation = request.getConversation();
    List<ConversationAction> actions = new ArrayList<>();
    if (!conversation.isEmpty()) {
      CharSequence text = conversation.get(conversation.size() - 1).getText();
      Collection<String> types = request.getTypeConfig().resolveEntityListModifications(CONVERSATION_TYPES);
      int max = request.getMaxSuggestions() < 0 ? Integer.MAX_VALUE : request.getMaxSuggestions();
      if (text != null) {
        for (Entity e : find(text, 0, text.length(), LINK_TYPES)) {
          String s = text.subSequence(e.start, e.end).toString();
          List<RemoteAction> ra = actions(e.type, s, e.url);
          String[] kinds;
          switch (e.type) {
            case TYPE_URL: kinds = new String[] {ConversationAction.TYPE_OPEN_URL}; break;
            case TYPE_EMAIL: kinds = new String[] {ConversationAction.TYPE_SEND_EMAIL, null}; break;
            case TYPE_PHONE: kinds = new String[] {ConversationAction.TYPE_CALL_PHONE, null, ConversationAction.TYPE_SEND_SMS}; break;
            case TYPE_ADDRESS: kinds = new String[] {ConversationAction.TYPE_VIEW_MAP}; break;
            default: kinds = new String[0];
          }
          for (int i = 0; i < kinds.length && i < ra.size(); i++) {
            if (kinds[i] == null || !types.contains(kinds[i]) || actions.size() >= max) continue;
            Bundle extras = new Bundle();
            actions.add(new ConversationAction.Builder(kinds[i]).setAction(ra.get(i)).setConfidenceScore(1f).setExtras(extras).build());
          }
        }
      }
    }
    return new ConversationActions(actions, newId());
  }

  @Override
  public void onSelectionEvent(SelectionEvent event) {
    Objects.requireNonNull(event);
    Log.d(LOG_TAG, "onSelectionEvent: " + event);
  }

  @Override
  public void onTextClassifierEvent(TextClassifierEvent event) {
    Objects.requireNonNull(event);
    Log.d(LOG_TAG, "onTextClassifierEvent: " + event);
  }

  @Override
  public void destroy() { mDestroyed = true; }

  @Override
  public boolean isDestroyed() { return mDestroyed; }

  @Override
  public void dump(IndentingPrintWriter printWriter) {
    printWriter.println("SystemTextClassifier (the page's):");
    printWriter.increaseIndent();
    printWriter.printPair("mUseDefault", mUseDefault);
    printWriter.printPair("mClassificationContext", mClassificationContext);
    printWriter.printPair("mSessionId", mSessionId);
    printWriter.decreaseIndent();
    printWriter.println();
  }

  void initializeRemoteSession(TextClassificationContext classificationContext, TextClassificationSessionId sessionId) {
    mClassificationContext = Objects.requireNonNull(classificationContext);
    mSessionId = Objects.requireNonNull(sessionId);
  }
}

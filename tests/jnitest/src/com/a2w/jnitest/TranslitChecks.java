package com.a2w.jnitest;

import android.icu.lang.UCharacter;
import android.icu.lang.UProperty;
import android.icu.text.IDNA;
import android.icu.text.Normalizer2;
import android.icu.text.Replaceable;
import android.icu.text.Transliterator;
import java.util.Collections;
import java.util.Enumeration;

/** android.icu's Transliterator (ICU's rules), the UTS #46 IDNA, and the FCD normalizer. */
final class TranslitChecks {
  private TranslitChecks() {}

  /** a Replaceable over a StringBuilder (ReplaceableString is hidden) */
  static final class Text implements Replaceable {
    final StringBuilder sb;
    Text(String s) { sb = new StringBuilder(s); }
    @Override public int length() { return sb.length(); }
    @Override public char charAt(int i) { return sb.charAt(i); }
    @Override public int char32At(int i) { return Character.codePointAt(sb, i); }
    @Override public void getChars(int start, int limit, char[] dst, int at) { sb.getChars(start, limit, dst, at); }
    @Override public void replace(int start, int limit, String text) { sb.replace(start, limit, text); }
    @Override public void replace(int start, int limit, char[] chars, int at, int count) { sb.replace(start, limit, new String(chars, at, count)); }
    @Override public void copy(int start, int limit, int dest) { sb.insert(dest, sb.substring(start, limit)); }
    @Override public boolean hasMetaData() { return false; }
    @Override public String toString() { return sb.toString(); }
  }

  static String tr(String id, String s) {
    return Transliterator.getInstance(id).transliterate(s);
  }

  static String ascii(IDNA idna, String s, IDNA.Info info) {
    return idna.nameToASCII(s, new StringBuilder(), info).toString();
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      // ---- rule-based transliterators from ICU's data
      long t0 = System.currentTimeMillis();
      String any = tr("Any-Latin", "Москва 中文 Αθήνα 서울");
      String latinAscii = tr("Latin-ASCII", "Ærøskøbing Straße “façade”");
      String chain = tr("Any-Latin; Latin-ASCII; Lower", "Привет МИР");
      String accents = tr("NFD; [:Nonspacing Mark:] Remove; NFC", "Crème brûlée");
      String kana = tr("Hiragana-Katakana", "ひらがな");
      String back = tr("Latin-Cyrillic", "Moskva");
      long ms = System.currentTimeMillis() - t0;
      boolean rules = "Moskva zhōng wén Athḗna seoul".equals(any) && "AEroskobing Strasse \"facade\"".equals(latinAscii)
          && "privet mir".equals(chain) && "Creme brulee".equals(accents) && "ヒラガナ".equals(kana) && "Москва".equals(back);
      b.append(rules ? " rules" : " rules?" + any + "|" + latinAscii + "|" + chain + "|" + accents + "|" + kana + "|" + back).append(" (" + ms + " ms)");

      // ---- the built-in ones, filters, inverses, custom rules
      String upper = tr("[a-c] Upper", "abcdef");
      String title = tr("Title", "hello wide world");
      String hex = tr("Any-Hex", "aé€");
      String unhex = tr("Hex-Any", hex);
      String name = tr("Any-Name", "€");
      String unname = tr("Name-Any", "\\N{EURO SIGN}\\N{LATIN SMALL LETTER A}");
      String fw = tr("Fullwidth-Halfwidth", "ＡＢＣ１２３");
      Transliterator custom = Transliterator.createFromRules("custom", "$v = [aeiou]; $v } x > Y; a > b;", Transliterator.FORWARD);
      String inverse = Transliterator.getInstance("Latin-Cyrillic").getInverse().getID();
      boolean builtin = "ABCdef".equals(upper) && "Hello Wide World".equals(title) && "\\u0061\\u00E9\\u20AC".equals(hex)
          && "aé€".equals(unhex) && "😀".equals(tr("Hex-Any", "\\U0001F600")) && "\\N{EURO SIGN}".equals(name) && "€a".equals(unname) && "ABC123".equals(fw)
          && "Yxbb".equals(custom.transliterate("axab")) && "Cyrillic-Latin".equals(inverse)
          && custom.toRules(false).contains("a > b");
      b.append(builtin ? " builtin" : " builtin?" + upper + "|" + title + "|" + hex + "|" + unhex + "|" + name + "|" + unname + "|" + fw
          + "|" + custom.transliterate("axab") + "|" + inverse);

      // ---- incremental transliteration, the registry
      Transliterator cyr = Transliterator.getInstance("Cyrillic-Latin");
      Text text = new Text("Мос");
      Transliterator.Position pos = new Transliterator.Position(0, 3, 0);
      cyr.transliterate(text, pos);
      text.replace(text.length(), text.length(), "ква");
      pos.contextLimit = pos.limit = text.length();
      cyr.transliterate(text, pos);
      cyr.finishTransliteration(text, pos);
      int ids = 0;
      for (Enumeration<String> e = Transliterator.getAvailableIDs(); e.hasMoreElements(); e.nextElement()) ids++;
      boolean registry = "Moskva".equals(text.toString()) && ids > 500
          && Collections.list(Transliterator.getAvailableTargets("Latin")).contains("Cyrillic")
          && "Latin to Greek".equals(Transliterator.getDisplayName("Latin-Greek"))
          && Transliterator.getInstance("Greek-Latin").getSourceSet().contains('α');
      b.append(registry ? " registry" : " registry?" + text + "|" + ids + "|" + Transliterator.getDisplayName("Latin-Greek"));

      // ---- IDNA (UTS #46)
      IDNA trans = IDNA.getUTS46Instance(IDNA.DEFAULT);
      IDNA nontrans = IDNA.getUTS46Instance(IDNA.NONTRANSITIONAL_TO_ASCII | IDNA.NONTRANSITIONAL_TO_UNICODE
          | IDNA.CHECK_BIDI | IDNA.CHECK_CONTEXTJ | IDNA.USE_STD3_RULES);
      IDNA.Info i1 = new IDNA.Info(), i2 = new IDNA.Info(), i3 = new IDNA.Info(), i4 = new IDNA.Info(), i5 = new IDNA.Info();
      String bucher = ascii(trans, "Bücher.example", i1);
      String fass = ascii(trans, "faß.de", i2);
      String fassNt = ascii(nontrans, "faß.de", i3);
      String hyphen = ascii(nontrans, "abc-.com", i4);
      String unicode = nontrans.nameToUnicode("xn--bcher-kva.example", new StringBuilder(), i5).toString();
      IDNA.Info i6 = new IDNA.Info();
      String label = trans.labelToASCII("日本語", new StringBuilder(), i6).toString();
      boolean idna = "xn--bcher-kva.example".equals(bucher) && !i1.hasErrors() && "fass.de".equals(fass) && i2.isTransitionalDifferent()
          && "xn--fa-hia.de".equals(fassNt) && i4.getErrors().contains(IDNA.Error.TRAILING_HYPHEN) && "bücher.example".equals(unicode)
          && !i5.hasErrors() && "xn--wgv71a119e".equals(label);
      b.append(idna ? " idna" : " idna?" + bucher + "|" + fass + "|" + fassNt + "|" + i4.getErrors() + "|" + unicode + "|" + label);

      // ---- FCD and case-ignorable characters
      Normalizer2 fcd = Normalizer2.getInstance(null, "nfc", Normalizer2.Mode.FCD);
      boolean misc = "é".equals(fcd.normalize("é")) && "ȩ́".equals(fcd.normalize("ȩ́"))
          && UCharacter.hasBinaryProperty('\'', UProperty.CASE_IGNORABLE) && !UCharacter.hasBinaryProperty('a', UProperty.CASE_IGNORABLE);
      b.append(misc ? " misc" : " misc?");
      ok = rules && builtin && registry && idna && misc;
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "translit", e);
      b.append(' ').append(e);
      ok = false;
    }
    t.check("Transliterator, IDNA: ICU's rules, built-in transliterators, incremental use, UTS #46", ok, b.toString());
  }
}

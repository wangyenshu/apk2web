package com.a2w.jnitest;

/** android.icu: decimal arithmetic, message patterns, edits, versions, character properties, bidi (ICU and java.text). */
final class IcuChecks {
  private IcuChecks() {}
  static void run(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      android.icu.math.BigDecimal sum = new android.icu.math.BigDecimal("1.10").add(new android.icu.math.BigDecimal("2.205"));
      android.icu.math.BigDecimal third = android.icu.math.BigDecimal.ONE.divide(new android.icu.math.BigDecimal(3), new android.icu.math.MathContext(5));
      boolean decimal = "3.305".equals(sum.toString()) && "0.33333".equals(third.toString())
          && new java.math.BigDecimal("3.305").equals(sum.toBigDecimal()) && sum.setScale(1, android.icu.math.BigDecimal.ROUND_HALF_UP).toString().equals("3.3");
      b.append(decimal).append(' ');
      android.icu.text.MessagePattern mp = new android.icu.text.MessagePattern("Hello {0}, you have {1,number,integer} items");
      int args = 0;
      for (int i = 0; i < mp.countParts(); i++) if (mp.getPartType(i) == android.icu.text.MessagePattern.Part.Type.ARG_START) args++;
      android.icu.text.Edits edits = new android.icu.text.Edits();
      edits.addUnchanged(2);
      edits.addReplace(1, 3);
      boolean patterns = args == 2 && edits.lengthDelta() == 2 && edits.hasChanges() && edits.numberOfChanges() == 1;
      b.append(patterns).append(' ');
      android.icu.util.VersionInfo v = android.icu.util.VersionInfo.getInstance("1.2.3");
      boolean props = v.getMajor() == 1 && v.getMilli() == 3 && android.icu.lang.UCharacter.getUnicodeVersion().compareTo(android.icu.util.VersionInfo.UNICODE_15_0) > 0
          && android.icu.lang.UCharacter.getIntPropertyValue('a', android.icu.lang.UProperty.SCRIPT) == android.icu.lang.UScript.LATIN
          && android.icu.lang.UCharacter.getIntPropertyValue(0x5D0, android.icu.lang.UProperty.BIDI_CLASS) == android.icu.lang.UCharacterDirection.RIGHT_TO_LEFT
          && android.icu.lang.UCharacter.getIntPropertyValue(0x0416, android.icu.lang.UProperty.SCRIPT) == android.icu.lang.UScript.CYRILLIC
          && android.icu.lang.UCharacter.hasBinaryProperty(0x1F600, android.icu.lang.UProperty.EMOJI)
          && !android.icu.lang.UCharacter.hasBinaryProperty('a', android.icu.lang.UProperty.EMOJI)
          && android.icu.lang.UCharacter.getIntPropertyValue(0xAC01, android.icu.lang.UProperty.HANGUL_SYLLABLE_TYPE) == android.icu.lang.UCharacter.HangulSyllableType.LVT_SYLLABLE
          && android.icu.lang.UCharacter.getIntPropertyMaxValue(android.icu.lang.UProperty.BIDI_CLASS) == 22;
      b.append(props).append(' ');
      String text = "abc אבג def";
      android.icu.text.Bidi bidi = new android.icu.text.Bidi(text, android.icu.text.Bidi.LEVEL_DEFAULT_LTR);
      String visual = bidi.writeReordered(android.icu.text.Bidi.DO_MIRRORING);
      java.text.Bidi jb = new java.text.Bidi("abc אבג", java.text.Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT);
      boolean bidiOk = bidi.countRuns() == 3 && bidi.getParaLevel() == 0 && "abc גבא def".equals(visual)
          && jb.isMixed() && jb.getRunCount() == 2 && jb.getRunLevel(1) == 1 && java.text.Bidi.requiresBidi("xא".toCharArray(), 0, 2)
          && !java.text.Bidi.requiresBidi("abc".toCharArray(), 0, 3)
          && new android.icu.text.Bidi("(א)", android.icu.text.Bidi.RTL).writeReordered(android.icu.text.Bidi.DO_MIRRORING).equals("(א)");
      b.append(bidiOk).append(' ').append(visual);
      t.check("android.icu: BigDecimal, MessagePattern, Edits, VersionInfo, character properties, Bidi (ICU and java.text)",
          decimal && patterns && props && bidiOk, b.toString());
    } catch (Throwable e) { t.check("android.icu", false, String.valueOf(e)); android.util.Log.e("JNITEST", "icu", e); }
  }
  /** ULocale: IDs, BCP 47 tags and the u extension, likely subtags, aliases, display names, builder */
  static void locales(MainActivity t) {
    try {
      android.icu.util.ULocale u = android.icu.util.ULocale.forLanguageTag("zh-Hant-TW-u-ca-chinese-co-pinyin");
      StringBuilder b = new StringBuilder();
      b.append(new android.icu.util.ULocale("en_us@Calendar=japanese")).append(' ')
          .append(u.getName()).append(' ').append(u.getUnicodeLocaleType("ca")).append(' ')
          .append(new android.icu.util.ULocale("en_US_POSIX").toLanguageTag()).append(' ')
          .append(android.icu.util.ULocale.addLikelySubtags(new android.icu.util.ULocale("sr"))).append(' ')
          .append(android.icu.util.ULocale.minimizeSubtags(new android.icu.util.ULocale("zh_Hant_TW"))).append(' ')
          .append(android.icu.util.ULocale.canonicalize("iw_IL")).append(' ')
          .append(new android.icu.util.ULocale("ar").isRightToLeft()).append(' ')
          .append(new android.icu.util.ULocale("en_GB").getDisplayNameWithDialect(android.icu.util.ULocale.ENGLISH)).append(' ')
          .append(new android.icu.util.ULocale.Builder().setLanguage("SR").setScript("latn").setRegion("rs").setUnicodeLocaleKeyword("ca", "buddhist").build()).append(' ')
          .append(android.os.LocaleList.forLanguageTags("ja-JP,en").get(0).getLanguage());
      boolean[] fb = new boolean[1];
      b.append(' ').append(android.icu.util.ULocale.acceptLanguage("fr-CH, en;q=0.8", new android.icu.util.ULocale[] {android.icu.util.ULocale.US, android.icu.util.ULocale.FRENCH}, fb)).append(fb[0]);
      android.media.AudioPresentation ap = new android.media.AudioPresentation.Builder(7).setProgramId(2)
          .setLocale(android.icu.util.ULocale.forLanguageTag("de-DE")).setHasAudioDescription(true).build();
      b.append(' ').append(ap.getLocale()).append(ap.hasAudioDescription()).append(ap.getPresentationId());
      b.append(' ').append(android.icu.lang.UCharacter.toTitleCase(android.icu.util.ULocale.ENGLISH, "hello wORLD, it's", null));
      String l = b.toString();
      t.check("android.icu ULocale: IDs, language tags, likely subtags, aliases, dialect names, Builder; AudioPresentation",
          l.equals("en_US@calendar=japanese zh_Hant_TW@calendar=chinese;collation=pinyin chinese en-US-u-va-posix sr_Cyrl_RS zh_TW he_IL true British English"
              + " sr_Latn_RS@calendar=buddhist ja frtrue de_DEtrue7 Hello World, It's"), l);
    } catch (Throwable e) { t.check("android.icu ULocale", false, String.valueOf(e)); android.util.Log.e("JNITEST", "ulocale", e); }
  }
  /** ICU calendars, time zones, units and currencies */
  static void calendars(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      android.icu.util.TimeZone tz = android.icu.util.TimeZone.getTimeZone("America/Los_Angeles");
      b.append(tz.getRawOffset() / 3600000).append(tz.useDaylightTime()).append(' ')
          .append(android.icu.util.TimeZone.getCanonicalID("US/Pacific")).append(' ')
          .append(android.icu.util.TimeZone.getRegion("Europe/Paris")).append(' ')
          .append(android.icu.util.TimeZone.getWindowsID("America/New_York")).append(' ')
          .append(tz.getDisplayName(false, android.icu.util.TimeZone.LONG_GMT, android.icu.util.ULocale.US)).append(' ')
          .append(android.icu.util.TimeZone.getTimeZone("GMT+5:30").getID()).append(' ');
      android.icu.util.Calendar c = android.icu.util.Calendar.getInstance(android.icu.util.TimeZone.getTimeZone("UTC"), android.icu.util.ULocale.US);
      c.clear();
      c.set(2024, android.icu.util.Calendar.FEBRUARY, 28, 12, 0);
      c.add(android.icu.util.Calendar.DATE, 2);
      b.append(c.getType()).append(c.get(android.icu.util.Calendar.YEAR)).append('-').append(c.get(android.icu.util.Calendar.MONTH) + 1).append('-')
          .append(c.get(android.icu.util.Calendar.DATE)).append(" dow").append(c.get(android.icu.util.Calendar.DAY_OF_WEEK))
          .append(" woy").append(c.get(android.icu.util.Calendar.WEEK_OF_YEAR)).append(' ');
      android.icu.util.Calendar j = android.icu.util.Calendar.getInstance(new android.icu.util.ULocale("ja_JP@calendar=japanese"));
      j.setTimeZone(android.icu.util.TimeZone.getTimeZone("UTC"));
      j.setTimeInMillis(1700000000000L);
      b.append(j.getType()).append(j.get(android.icu.util.Calendar.ERA) == android.icu.util.JapaneseCalendar.REIWA).append(j.get(android.icu.util.Calendar.YEAR)).append(' ');
      android.icu.util.Calendar h = new android.icu.util.HebrewCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), android.icu.util.ULocale.US);
      h.setTimeInMillis(1700000000000L);
      android.icu.util.Calendar is = new android.icu.util.IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), android.icu.util.ULocale.US);
      is.setTimeInMillis(1700000000000L);
      b.append(h.get(android.icu.util.Calendar.YEAR)).append('/').append(is.get(android.icu.util.Calendar.YEAR)).append(' ');
      android.icu.util.MeasureUnit u = android.icu.util.MeasureUnit.forIdentifier("kilometer-per-hour");
      b.append(u == android.icu.util.MeasureUnit.KILOMETER_PER_HOUR).append(u.getType()).append(' ')
          .append(android.icu.util.MeasureUnit.METER.product(android.icu.util.MeasureUnit.SECOND.reciprocal()).getIdentifier()).append(' ')
          .append(android.icu.util.MeasureUnit.forIdentifier("foot-and-inch").getComplexity()).append(' ');
      android.icu.util.Currency cur = android.icu.util.Currency.getInstance("usd");
      b.append(cur).append(cur.getDefaultFractionDigits()).append(android.icu.util.Currency.getInstance(android.icu.util.ULocale.JAPAN));
      String l = b.toString();
      t.check("android.icu calendars (Gregorian, Japanese, Hebrew, Islamic), time zones, measure units, currencies",
          l.equals("-8true America/Los_Angeles FR Eastern Standard Time GMT-08:00 GMT+05:30 gregorian2024-3-1 dow6 woy9 japanesetrue5 5784/1445 truespeed meter-per-second MIXED USD2JPY"), l);
    } catch (Throwable e) { t.check("android.icu calendars", false, String.valueOf(e)); android.util.Log.e("JNITEST", "icucal", e); }
  }
  /** ICU's formatters over the runtime's ICU data: dates, time zones, messages, plurals, Unicode sets, display names */
  static void formats(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      android.icu.util.ULocale us = android.icu.util.ULocale.US;
      android.icu.util.TimeZone ny = android.icu.util.TimeZone.getTimeZone("America/New_York");
      java.util.Date d = new java.util.Date(1700000000000L);
      android.icu.text.DateFormat full = android.icu.text.DateFormat.getDateTimeInstance(android.icu.text.DateFormat.FULL, android.icu.text.DateFormat.SHORT, us);
      full.setTimeZone(ny);
      b.append(full.format(d).replace(' ', ' ')).append(" | ");
      android.icu.text.SimpleDateFormat f = new android.icu.text.SimpleDateFormat("QQQQ w EEEEE B VVVV zzzz", us);
      f.setTimeZone(ny);
      b.append(f.format(d)).append(" | ");
      android.icu.text.DateFormat jp = android.icu.text.DateFormat.getDateInstance(android.icu.text.DateFormat.LONG, new android.icu.util.ULocale("en_US@calendar=japanese"));
      jp.setTimeZone(ny);
      b.append(jp.format(d)).append(" | ");
      android.icu.text.SimpleDateFormat p = new android.icu.text.SimpleDateFormat("MMM d, yyyy HH:mm zzz", us);
      b.append(p.parse("Nov 14, 2023 17:13 EST").getTime()).append(" | ");
      android.icu.text.MessageFormat m = new android.icu.text.MessageFormat("{0, plural, one{# file} other{# files}} {1, select, female{she} other{they}} {2, spellout} {3, ordinal} {4, number, percent}", us);
      b.append(m.format(new Object[]{3, "female", 42, 3, 0.5})).append(" | ");
      android.icu.text.PluralRules ru = android.icu.text.PluralRules.forLocale(new android.icu.util.ULocale("ru"));
      b.append(ru.select(1)).append(ru.select(3)).append(ru.select(5)).append(ru.select(21)).append(" | ");
      android.icu.text.UnicodeSet lu = new android.icu.text.UnicodeSet("[:Lu:]");
      b.append(lu.contains(0x3a9)).append(lu.contains(0x3c9)).append(' ').append(new android.icu.text.UnicodeSet("[kß]").closeOver(android.icu.text.UnicodeSet.CASE_INSENSITIVE).toPattern(true)).append(' ')
          .append(new android.icu.text.UnicodeSet("[[:sc=Grek:]&[:Ll:]]").contains(0x3b1)).append(" | ");
      b.append(android.icu.text.DateTimePatternGenerator.getInstance(us).getBestPattern("yMMMdjmm").replace(' ', ' ')).append(" | ");
      android.icu.text.LocaleDisplayNames ldn = android.icu.text.LocaleDisplayNames.getInstance(us);
      b.append(ldn.localeDisplayName("zh_Hant_TW")).append(", ").append(android.icu.util.Currency.getInstance("JPY").getDisplayName(java.util.Locale.US)).append(android.icu.util.Currency.getInstance("USD").getSymbol(new android.icu.util.ULocale("en_CA"))).append(" | ");
      b.append(android.icu.text.CaseMap.toTitle().wholeString().apply(java.util.Locale.US, null, "hello WORLD")).append(' ')
          .append(android.icu.lang.UScript.getName(android.icu.lang.UScript.getScript(0x416))).append(' ')
          .append(android.icu.lang.UCharacter.getAge(0x1F600)).append(" | ");
      android.icu.text.TimeZoneFormat tzf = android.icu.text.TimeZoneFormat.getInstance(us);
      b.append(tzf.format(android.icu.text.TimeZoneFormat.Style.GENERIC_LOCATION, android.icu.util.TimeZone.getTimeZone("Europe/Paris"), 1700000000000L)).append(' ')
          .append(tzf.format(android.icu.text.TimeZoneFormat.Style.ISO_EXTENDED_FULL, android.icu.util.TimeZone.getTimeZone("Asia/Kolkata"), 1700000000000L));
      String l = b.toString();
      t.check("android.icu formats: DateFormat, SimpleDateFormat, MessageFormat, PluralRules, UnicodeSet, DateTimePatternGenerator, LocaleDisplayNames, CaseMap, TimeZoneFormat",
          l.equals("Tuesday, November 14, 2023 at 5:13 PM | 4th quarter 46 T in the afternoon New York Time Eastern Standard Time | November 14, 5 Reiwa | 1699999980000 | 3 files she forty-two 3rd 50% | onefewmanyone | truefalse [Kk\\u00DF\\u1E9E\\u212A{ss}] true | MMM d, y, h:mm a | Chinese (Traditional, Taiwan), Japanese YenUS$ | Hello world Cyrillic 6.1.0.0 | France Time +05:30"), l);
    } catch (Throwable e) { t.check("android.icu formats", false, String.valueOf(e)); android.util.Log.e("JNITEST", "icufmt", e); }
  }
  /** text boundaries (UAX #29 and #14 over the runtime's break properties), normalization, break properties */
  static void text(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      String[] texts = {"éa\r\n👩‍👩🇺🇸", "Hello, world! It's 3.14 o'clock U.S.A. 日本 カタ", "Mr. Smith left. He said \"Hi!\" Then went.", "The (brown) fox can't jump 32.3 feet? well-known 日本"};
      android.icu.text.BreakIterator[] its = {android.icu.text.BreakIterator.getCharacterInstance(), android.icu.text.BreakIterator.getWordInstance(android.icu.util.ULocale.US),
          android.icu.text.BreakIterator.getSentenceInstance(android.icu.util.ULocale.US), android.icu.text.BreakIterator.getLineInstance(android.icu.util.ULocale.US)};
      for (int k = 0; k < 4; k++) {
        its[k].setText(texts[k]);
        for (int e = its[k].first(); e != android.icu.text.BreakIterator.DONE; e = its[k].next()) {
          b.append(e);
          if (k == 1) b.append('/').append(its[k].getRuleStatus());
          b.append(',');
        }
        b.append(" | ");
      }
      android.icu.text.Normalizer2 nfc = android.icu.text.Normalizer2.getNFCInstance(), nfkd = android.icu.text.Normalizer2.getNFKDInstance();
      b.append(nfc.normalize("éÅ").equals("éÅ")).append(nfkd.normalize("ﬁ①").equals("fi1")).append(nfc.isNormalized("é"))
          .append(Integer.toHexString(nfc.composePair('e', 0x301))).append(' ').append(android.icu.text.Normalizer.compare("é", "É", android.icu.text.Normalizer.COMPARE_IGNORE_CASE)).append(" | ");
      b.append(android.icu.lang.UCharacter.getIntPropertyValue(0x1F1E6, android.icu.lang.UProperty.GRAPHEME_CLUSTER_BREAK) == android.icu.lang.UCharacter.GraphemeClusterBreak.REGIONAL_INDICATOR)
          .append(android.icu.lang.UCharacter.getIntPropertyValue(0x4E00, android.icu.lang.UProperty.LINE_BREAK) == android.icu.lang.UCharacter.LineBreak.IDEOGRAPHIC)
          .append(android.icu.lang.UCharacter.getIntPropertyValue(0x0627, android.icu.lang.UProperty.JOINING_TYPE) == android.icu.lang.UCharacter.JoiningType.RIGHT_JOINING)
          .append(android.icu.lang.UCharacter.getPropertyValueName(android.icu.lang.UProperty.WORD_BREAK, android.icu.lang.UCharacter.getIntPropertyValue('.', android.icu.lang.UProperty.WORD_BREAK), android.icu.lang.UProperty.NameChoice.LONG));
      String l = b.toString();
      t.check("android.icu text: BreakIterator (characters, words, sentences, lines), Normalizer2, break properties",
          l.equals("0,2,3,5,10,14, | 0/0,5/200,6/0,7/0,12/200,13/0,14/0,18/200,19/0,23/100,24/0,31/200,32/0,37/200,38/0,39/0,40/400,41/400,42/0,44/300, | 0,4,16,30,40, | 0,4,12,16,22,27,32,38,43,49,50,51, | truetruefalsee9 0 | truetruetrueMidNumLet"), l);
    } catch (Throwable e) { t.check("android.icu text", false, String.valueOf(e)); android.util.Log.e("JNITEST", "icutext", e); }
  }
  /** collation over the runtime's root ordering: sorting, numeric and shifted settings, keys, search, index */
  static void collation(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      android.icu.text.Collator c = android.icu.text.Collator.getInstance(android.icu.util.ULocale.US);
      java.util.List<String> l = new java.util.ArrayList<>(java.util.Arrays.asList("banana", "Apple", "apple", "ápple", "cherry", "a-b", "ab", "Zebra", "zebra"));
      java.util.Collections.sort(l, c);
      b.append(l.toString().replace('\u00e1', '~')).append(" | ");
      android.icu.text.Collator n = android.icu.text.Collator.getInstance(new android.icu.util.ULocale("en@colnumeric=yes"));
      java.util.List<String> m = new java.util.ArrayList<>(java.util.Arrays.asList("a10", "a9", "a100"));
      java.util.Collections.sort(m, n);
      b.append(m).append(' ');
      android.icu.text.RuleBasedCollator s = (android.icu.text.RuleBasedCollator) android.icu.text.Collator.getInstance(android.icu.util.ULocale.ROOT);
      s.setAlternateHandlingShifted(true);
      android.icu.text.Collator p = android.icu.text.Collator.getInstance(android.icu.util.ULocale.US);
      p.setStrength(android.icu.text.Collator.PRIMARY);
      b.append(s.compare("a-b", "ab")).append(p.compare("apple", "ÁPPLE")).append(c.getCollationKey("abc").compareTo(c.getCollationKey("abd"))).append(" | ");
      android.icu.text.StringSearch ss = new android.icu.text.StringSearch("cafe", "A café and a CAFE and cafe.");
      ss.getCollator().setStrength(android.icu.text.Collator.PRIMARY);
      for (int i = ss.first(); i != android.icu.text.SearchIterator.DONE; i = ss.next()) b.append(i).append('+').append(ss.getMatchLength()).append(' ');
      android.icu.text.AlphabeticIndex<Integer> idx = new android.icu.text.AlphabeticIndex<Integer>(android.icu.util.ULocale.US);
      idx.addRecord("Apple", 1).addRecord("banana", 2).addRecord("Éclair", 3).addRecord("zebra", 4);
      for (android.icu.text.AlphabeticIndex.Bucket<Integer> bk : idx) if (bk.size() > 0) b.append(bk.getLabel());
      b.append(idx.getBucketCount());
      String l2 = b.toString();
      t.check("android.icu collation: Collator, RuleBasedCollator settings, CollationKey, StringSearch, AlphabeticIndex",
          l2.equals("[a-b, ab, apple, Apple, ~pple, banana, cherry, zebra, Zebra] | [a9, a10, a100] 00-1 | 2+4 13+4 22+4 ABEZ28"), l2);
    } catch (Throwable e) { t.check("android.icu collation", false, String.valueOf(e)); android.util.Log.e("JNITEST", "icucoll", e); }
  }
  /** ICU's number formatting: NumberFormatter, ranges, MeasureFormat, compact and scientific formats, DecimalFormat */
  static void numbers(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      android.icu.number.LocalizedNumberFormatter f = android.icu.number.NumberFormatter.withLocale(android.icu.util.ULocale.US);
      b.append(f.format(1234567.891)).append(" | ").append(f.notation(android.icu.number.Notation.compactShort()).format(1234567)).append(" | ")
          .append(f.unit(android.icu.util.MeasureUnit.KILOMETER).unitWidth(android.icu.number.NumberFormatter.UnitWidth.FULL_NAME).format(5)).append(" | ")
          .append(f.unit(android.icu.util.Currency.getInstance("USD")).format(12.5)).append(" | ")
          .append(f.unit(android.icu.util.MeasureUnit.PERCENT).precision(android.icu.number.Precision.fixedFraction(1)).format(25.25)).append(" | ")
          .append(android.icu.number.NumberRangeFormatter.withLocale(android.icu.util.ULocale.US).formatRange(3, 5).toString().replace('–', '-')).append(" | ");
      android.icu.text.MeasureFormat mf = android.icu.text.MeasureFormat.getInstance(android.icu.util.ULocale.US, android.icu.text.MeasureFormat.FormatWidth.SHORT);
      b.append(mf.formatMeasures(new android.icu.util.Measure(5, android.icu.util.MeasureUnit.HOUR), new android.icu.util.Measure(3, android.icu.util.MeasureUnit.MINUTE))).append(" | ")
          .append(android.icu.text.CompactDecimalFormat.getInstance(android.icu.util.ULocale.US, android.icu.text.CompactDecimalFormat.CompactStyle.LONG).format(45000)).append(" | ")
          .append(android.icu.text.ScientificNumberFormatter.getMarkupInstance(android.icu.util.ULocale.US, "<sup>", "</sup>").format(12345).replace('×', 'x')).append(" | ");
      android.icu.text.DecimalFormat df = new android.icu.text.DecimalFormat("#,##0.00;(#,##0.00)", new android.icu.text.DecimalFormatSymbols(android.icu.util.ULocale.US));
      b.append(df.format(-1234.5)).append(' ').append(df.parse("(1,234.50)")).append(' ')
          .append(android.icu.text.NumberFormat.getCurrencyInstance(android.icu.util.ULocale.JAPAN).format(1234.5).substring(1)).append(' ')
          .append(android.icu.text.NumberFormat.getPercentInstance(android.icu.util.ULocale.US).parse("50%"));
      String l3 = b.toString();
      t.check("android.icu numbers: NumberFormatter, NumberRangeFormatter, MeasureFormat, CompactDecimalFormat, ScientificNumberFormatter, DecimalFormat",
          l3.equals("1,234,567.891 | 1.2M | 5 kilometers | $12.50 | 25.2% | 3-5 | 5 hr, 3 min | 45 thousand | 1.2345x10<sup>4</sup> | (1,234.50) -1234.5 1,234 0.5"), l3);
    } catch (Throwable e) { t.check("android.icu numbers", false, String.valueOf(e)); android.util.Log.e("JNITEST", "icunum", e); }
  }
}

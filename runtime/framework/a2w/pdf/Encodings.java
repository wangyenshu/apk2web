package a2w.pdf;

import java.util.HashMap;

/**
 * (not API) The simple fonts' encodings (ISO 32000-1 Annex D: StandardEncoding, WinAnsiEncoding, MacRomanEncoding,
 * the Symbol and ZapfDingbats built-in encodings) as code to Unicode, and glyph names to Unicode (the Adobe Glyph
 * List's names of the Latin, Greek, Cyrillic and symbol glyphs in common use, "uniXXXX", "uXXXX[XX]", one-letter
 * names), written out from the published tables.
 */
final class Encodings {
  private Encodings() {}

  static final char[] STANDARD = new char[256], WIN_ANSI = new char[256], MAC_ROMAN = new char[256], SYMBOL = new char[256], ZAPF = new char[256];
  static final HashMap<String, Integer> NAMES = new HashMap<>();

  private static void put(char[] t, int from, String chars) {
    for (int i = 0; i < chars.length(); i++) t[from + i] = chars.charAt(i);
  }
  static {
    for (int i = 0x20; i < 0x7f; i++) { STANDARD[i] = (char) i; WIN_ANSI[i] = (char) i; MAC_ROMAN[i] = (char) i; }
    STANDARD[0x27] = '’';
    STANDARD[0x60] = '‘';
    put(STANDARD, 0xa1, "¡¢£⁄¥ƒ§¤'“«‹›ﬁﬂ");
    put(STANDARD, 0xb1, "–†‡·");
    put(STANDARD, 0xb6, "¶•‚„”»…‰");
    STANDARD[0xbf] = '¿';
    put(STANDARD, 0xc1, "`´ˆ˜¯˘˙¨");
    put(STANDARD, 0xca, "˚¸");
    put(STANDARD, 0xcd, "˝˛ˇ—");
    STANDARD[0xe1] = 'Æ'; STANDARD[0xe3] = 'ª'; STANDARD[0xe8] = 'Ł'; STANDARD[0xe9] = 'Ø';
    STANDARD[0xea] = 'Œ'; STANDARD[0xeb] = 'º'; STANDARD[0xf1] = 'æ'; STANDARD[0xf5] = 'ı';
    STANDARD[0xf8] = 'ł'; STANDARD[0xf9] = 'ø'; STANDARD[0xfa] = 'œ'; STANDARD[0xfb] = 'ß';

    for (int i = 0xa0; i < 0x100; i++) WIN_ANSI[i] = (char) i;
    put(WIN_ANSI, 0x80, "€•‚ƒ„…†‡ˆ‰Š‹Œ•Ž•"
        + "•‘’“”•–—˜™š›œ•žŸ");
    WIN_ANSI[0x7f] = '•';
    WIN_ANSI[0xa0] = ' ';
    WIN_ANSI[0xad] = '-';

    put(MAC_ROMAN, 0x80, "ÄÅÇÉÑÖÜáàâäãåçéè"
        + "êëíìîïñóòôöõúùûü"
        + "†°¢£§•¶ß®©™´¨≠ÆØ"
        + "∞±≤≥¥µ∂∑∏π∫ªºΩæø"
        + "¿¡¬√ƒ≈∆«»… ÀÃÕŒœ"
        + "–—“”‘’÷◊ÿŸ⁄€‹›ﬁﬂ"
        + "‡·‚„‰ÂÊÁËÈÍÎÏÌÓÔ"
        + "ÒÚÛÙıˆ˜¯˘˙˚¸˝˛ˇ");

    put(SYMBOL, 0x20, " !∀#∃%&∋()∗+,−./0123456789:;<=>?"
        + "≅ΑΒΧΔΕΦΓΗΙϑΚΛΜΝΟ"
        + "ΠΘΡΣΤΥςΩΞΨΖ[∴]⊥_"
        + "‾αβχδεφγηιϕκλμνο"
        + "πθρστυϖωξψζ{|}∼");
    put(SYMBOL, 0xa0, "€ϒ′≤⁄∞ƒ♣♦♥♠↔←↑→↓"
        + "°±″≥×∝∂•÷≠≡≈…⏐⎯↵"
        + "ℵℑℜ℘⊗⊕∅∩∪⊃⊇⊄⊂⊆∈∉"
        + "∠∇®©™∏√⋅¬∧∨⇔⇐⇑⇒⇓"
        + "◊〈®©™∑⎛⎜⎝⎡⎢⎣⎧⎨⎩⎪"
        + "\u0000〉∫⌠⎮⌡⎞⎟⎠⎤⎥⎦⎫⎬⎭\u0000");
    // ZapfDingbats: the Dingbats block, in the font's order (a1-a191 and the circled numbers)
    put(ZAPF, 0x20, " ✁✂✃✄☎✆✇✈✉☛☞✌✍✎✏"
        + "✐✑✒✓✔✕✖✗✘✙✚✛✜✝✞✟"
        + "✠✡✢✣✤✥✦✧★✩✪✫✬✭✮✯"
        + "✰✱✲✳✴✵✶✷✸✹✺✻✼✽✾✿"
        + "❀❁❂❃❄❅❆❇❈❉❊❋●❍■❏"
        + "❐❑❒▲▼◆❖◗❘❙❚❛❜❝❞");
    put(ZAPF, 0xa1, "❡❢❣❤❥❦❧♣♦♥♠①②③④"
        + "⑤⑥⑦⑧⑨⑩❶❷❸❹❺❻❼❽❾❿"
        + "➀➁➂➃➄➅➆➇➈➉➊➋➌➍➎➏"
        + "➐➑➒➓➔→↔↕➘➙➚➛➜➝➞➟"
        + "➠➡➢➣➤➥➦➧➨➩➪➫➬➭➮➯"
        + "\u0000➱➲➳➴➵➶➷➸➹➺➻➼➽➾");

    // glyph names: the Latin set (with its accented letters), punctuation and symbols
    String names =
        "space 20 exclam 21 quotedbl 22 numbersign 23 dollar 24 percent 25 ampersand 26 quotesingle 27 quoteright 2019 parenleft 28 "
        + "parenright 29 asterisk 2a plus 2b comma 2c hyphen 2d period 2e slash 2f zero 30 one 31 two 32 three 33 four 34 five 35 six 36 "
        + "seven 37 eight 38 nine 39 colon 3a semicolon 3b less 3c equal 3d greater 3e question 3f at 40 bracketleft 5b backslash 5c "
        + "bracketright 5d asciicircum 5e underscore 5f grave 60 quoteleft 2018 braceleft 7b bar 7c braceright 7d asciitilde 7e "
        + "exclamdown a1 cent a2 sterling a3 currency a4 yen a5 brokenbar a6 section a7 dieresis a8 copyright a9 ordfeminine aa "
        + "guillemotleft ab guillemetleft ab logicalnot ac sfthyphen ad registered ae macron af degree b0 plusminus b1 twosuperior b2 "
        + "threesuperior b3 acute b4 mu b5 paragraph b6 periodcentered b7 cedilla b8 onesuperior b9 ordmasculine ba guillemotright bb "
        + "guillemetright bb onequarter bc onehalf bd threequarters be questiondown bf Agrave c0 Aacute c1 Acircumflex c2 Atilde c3 "
        + "Adieresis c4 Aring c5 AE c6 Ccedilla c7 Egrave c8 Eacute c9 Ecircumflex ca Edieresis cb Igrave cc Iacute cd Icircumflex ce "
        + "Idieresis cf Eth d0 Ntilde d1 Ograve d2 Oacute d3 Ocircumflex d4 Otilde d5 Odieresis d6 multiply d7 Oslash d8 Ugrave d9 "
        + "Uacute da Ucircumflex db Udieresis dc Yacute dd Thorn de germandbls df agrave e0 aacute e1 acircumflex e2 atilde e3 "
        + "adieresis e4 aring e5 ae e6 ccedilla e7 egrave e8 eacute e9 ecircumflex ea edieresis eb igrave ec iacute ed icircumflex ee "
        + "idieresis ef eth f0 ntilde f1 ograve f2 oacute f3 ocircumflex f4 otilde f5 odieresis f6 divide f7 oslash f8 ugrave f9 "
        + "uacute fa ucircumflex fb udieresis fc yacute fd thorn fe ydieresis ff dotlessi 131 Lslash 141 lslash 142 OE 152 oe 153 "
        + "Scaron 160 scaron 161 Ydieresis 178 Zcaron 17d zcaron 17e florin 192 circumflex 2c6 caron 2c7 breve 2d8 dotaccent 2d9 "
        + "ring 2da ogonek 2db tilde 2dc hungarumlaut 2dd endash 2013 emdash 2014 quotesinglbase 201a quotedblleft 201c "
        + "quotedblright 201d quotedblbase 201e dagger 2020 daggerdbl 2021 bullet 2022 ellipsis 2026 perthousand 2030 "
        + "guilsinglleft 2039 guilsinglright 203a fraction 2044 Euro 20ac trademark 2122 minus 2212 fi fb01 fl fb02 ff fb00 ffi fb03 "
        + "ffl fb04 nbspace a0 nonbreakingspace a0 Abreve 102 abreve 103 Aogonek 104 aogonek 105 Cacute 106 cacute 107 Ccaron 10c "
        + "ccaron 10d Dcaron 10e dcaron 10f Dcroat 110 dcroat 111 Eogonek 118 eogonek 119 Ecaron 11a ecaron 11b Gbreve 11e gbreve 11f "
        + "Idotaccent 130 Lacute 139 lacute 13a Lcaron 13d lcaron 13e Nacute 143 nacute 144 Ncaron 147 ncaron 148 Ohungarumlaut 150 "
        + "ohungarumlaut 151 Racute 154 racute 155 Rcaron 158 rcaron 159 Sacute 15a sacute 15b Scedilla 15e scedilla 15f Tcaron 164 "
        + "tcaron 165 Tcommaaccent 162 tcommaaccent 163 Uring 16e uring 16f Uhungarumlaut 170 uhungarumlaut 171 Zacute 179 "
        + "zacute 17a Zdotaccent 17b zdotaccent 17c Amacron 100 amacron 101 Emacron 112 emacron 113 Imacron 12a imacron 12b "
        + "Omacron 14c omacron 14d Umacron 16a umacron 16b Iogonek 12e iogonek 12f Uogonek 172 uogonek 173 Gcommaaccent 122 "
        + "gcommaaccent 123 Kcommaaccent 136 kcommaaccent 137 Lcommaaccent 13b lcommaaccent 13c Ncommaaccent 145 ncommaaccent 146 "
        + "Rcommaaccent 156 rcommaaccent 157 Scommaaccent 218 scommaaccent 219 Edotaccent 116 edotaccent 117 Ccircumflex 108 "
        + "notequal 2260 lessequal 2264 greaterequal 2265 infinity 221e partialdiff 2202 summation 2211 product 220f pi 3c0 "
        + "integral 222b Omega 3a9 radical 221a approxequal 2248 Delta 2206 lozenge 25ca apple f8ff onesuperior b9 "
        + "Alpha 391 Beta 392 Gamma 393 Epsilon 395 Zeta 396 Eta 397 Theta 398 Iota 399 Kappa 39a Lambda 39b Mu 39c Nu 39d Xi 39e "
        + "Omicron 39f Rho 3a1 Sigma 3a3 Tau 3a4 Upsilon 3a5 Phi 3a6 Chi 3a7 Psi 3a8 alpha 3b1 beta 3b2 gamma 3b3 delta 3b4 "
        + "epsilon 3b5 zeta 3b6 eta 3b7 theta 3b8 iota 3b9 kappa 3ba lambda 3bb nu 3bd xi 3be omicron 3bf rho 3c1 sigma1 3c2 "
        + "sigma 3c3 tau 3c4 upsilon 3c5 phi 3c6 chi 3c7 psi 3c8 omega 3c9 arrowleft 2190 arrowup 2191 arrowright 2192 "
        + "arrowdown 2193 arrowboth 2194 universal 2200 existential 2203 element 2208 notelement 2209 emptyset 2205 "
        + "intersection 2229 union 222a therefore 2234 similar 223c congruent 2245 equivalence 2261 propersubset 2282 "
        + "propersuperset 2283 reflexsubset 2286 reflexsuperset 2287 circleplus 2295 circlemultiply 2297 perpendicular 22a5 "
        + "dotmath 22c5 angle 2220 gradient 2207 logicaland 2227 logicalor 2228 club 2663 diamond 2666 heart 2665 spade 2660 "
        + "minute 2032 second 2033 proportional 221d asteriskmath 2217 suchthat 220b aleph 2135 copyrightserif a9 "
        + "registerserif ae trademarkserif 2122 arrowdblleft 21d0 arrowdblup 21d1 arrowdblright 21d2 arrowdbldown 21d3 "
        + "arrowdblboth 21d4 dotlessj 237 commaaccent 326 overscore af middot b7 Ohorn 1a0 ohorn 1a1 Uhorn 1af uhorn 1b0";
    String[] t = names.split(" ");
    for (int i = 0; i + 1 < t.length; i += 2) NAMES.put(t[i], Integer.parseInt(t[i + 1], 16));
    for (char c = 'A'; c <= 'Z'; c++) NAMES.put(String.valueOf(c), (int) c);
    for (char c = 'a'; c <= 'z'; c++) NAMES.put(String.valueOf(c), (int) c);
  }

  /** a glyph name's Unicode text, or null */
  static String unicode(String name) {
    if (name == null || name.isEmpty()) return null;
    int dot = name.indexOf('.');
    if (dot > 0) name = name.substring(0, dot);   // "a.sc", "one.oldstyle"
    if (name.indexOf('_') > 0) {   // ligatures: "f_f_i"
      StringBuilder b = new StringBuilder();
      for (String part : name.split("_")) {
        String u = unicode(part);
        if (u == null) return null;
        b.append(u);
      }
      return b.toString();
    }
    Integer v = NAMES.get(name);
    if (v != null) return new String(Character.toChars(v));
    try {
      if (name.startsWith("uni") && name.length() >= 7 && (name.length() - 3) % 4 == 0) {
        StringBuilder b = new StringBuilder();
        for (int i = 3; i < name.length(); i += 4) b.append((char) Integer.parseInt(name.substring(i, i + 4), 16));
        return b.toString();
      }
      if (name.startsWith("u") && name.length() >= 5 && name.length() <= 7) {
        int cp = Integer.parseInt(name.substring(1), 16);
        if (Character.isValidCodePoint(cp)) return new String(Character.toChars(cp));
      }
      if (name.startsWith("afii")) {
        int n = Integer.parseInt(name.substring(4));
        // Cyrillic: A-YE, then YO, then ZHE-YA (and the same for the small letters)
        if (n == 10023) return "\u0401";
        if (n == 10071) return "\u0451";
        if (n >= 10017 && n <= 10022) return String.valueOf((char) (0x410 + n - 10017));
        if (n >= 10024 && n <= 10049) return String.valueOf((char) (0x416 + n - 10024));
        if (n >= 10065 && n <= 10070) return String.valueOf((char) (0x430 + n - 10065));
        if (n >= 10072 && n <= 10097) return String.valueOf((char) (0x436 + n - 10072));
      }
    } catch (NumberFormatException e) {
      return null;
    }
    return null;
  }
  /** the names of an encoding's codes (for Differences over a base encoding: code -> Unicode stays as the table has it) */
  static char[] table(String name) {
    if (name == null) return null;
    switch (name) {
      case "WinAnsiEncoding": return WIN_ANSI;
      case "MacRomanEncoding": return MAC_ROMAN;
      case "StandardEncoding": return STANDARD;
      case "MacExpertEncoding": return STANDARD;
      case "PDFDocEncoding": return Obj.PDF_DOC;
      default: return null;
    }
  }
}

package com.a2w.jnitest;

import android.telephony.PhoneNumberFormattingTextWatcher;
import android.telephony.PhoneNumberUtils;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.util.Log;
import java.util.Locale;

/** PhoneNumberUtils and the as-you-type formatter with libphonenumber's metadata. */
final class PhoneNumberChecks {
  private PhoneNumberChecks() {}
  static final String TITLE = "PhoneNumberUtils and PhoneNumberFormattingTextWatcher: libphonenumber's formats, parsing, comparison";

  /** types the digits into an editable through the watcher, as an EditText would call it */
  static String type(PhoneNumberFormattingTextWatcher w, String digits) {
    Editable e = new SpannableStringBuilder();
    for (char c : digits.toCharArray()) {
      int at = e.length();
      w.beforeTextChanged(e, at, 0, 1);
      e.append(c);
      w.onTextChanged(e, at, 0, 1);
      w.afterTextChanged(e);
    }
    return e.toString();
  }

  static void step(String s) { Log.i("JNITEST", "phone numbers: " + s); }

  /** on a thread of its own (the metadata loads as numbers need it) */
  static void run(MainActivity t) {
    new Thread(() -> checks(t)).start();
  }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      new PhoneNumberUtils();
      step("format US");
      String us = PhoneNumberUtils.formatNumber("6502530000", "US");
      step("format GB");
      String gb = PhoneNumberUtils.formatNumber("+442083661177", "GB");
      String de = PhoneNumberUtils.formatNumber("030123456", "DE");
      step("E164");
      String e164 = PhoneNumberUtils.formatNumberToE164("(650) 253-0000", "US");
      String rfc = PhoneNumberUtils.formatNumberToRFC3966("6502530000", "US");
      boolean formats = "(650) 253-0000".equals(us) && "+44 20 8366 1177".equals(gb) && "030 123456".equals(de)
          && "+16502530000".equals(e164) && "tel:+1-650-253-0000".equals(rfc);
      b.append(formats ? " formats" : " formats?" + us + "|" + gb + "|" + de + "|" + e164 + "|" + rfc);

      step("helpers");
      boolean helpers = "+16502530000".equals(PhoneNumberUtils.normalizeNumber("+1 (650) 253-0000"))
          && "+16502530000".equals(PhoneNumberUtils.stripSeparators("+1 (650) 253-0000"))
          && "1-800-3569377".equals(PhoneNumberUtils.convertKeypadLettersToDigits("1-800-FLOWERS"))
          && PhoneNumberUtils.isGlobalPhoneNumber("+16502530000") && !PhoneNumberUtils.isGlobalPhoneNumber("+1650abc")
          && PhoneNumberUtils.areSamePhoneNumber("6502530000", "+1 650-253-0000", "us")
          && !PhoneNumberUtils.areSamePhoneNumber("6502530000", "6502530001", "us")
          && PhoneNumberUtils.compare("650-253-0000", "6502530000")
          && PhoneNumberUtils.getFormatTypeForLocale(Locale.US) == PhoneNumberUtils.FORMAT_NANP
          && PhoneNumberUtils.getFormatTypeForLocale(Locale.JAPAN) == PhoneNumberUtils.FORMAT_JAPAN;
      Editable nanp = new SpannableStringBuilder("6502530000");
      PhoneNumberUtils.formatNumber(nanp, PhoneNumberUtils.FORMAT_NANP);
      Editable jp = new SpannableStringBuilder("0312345678");
      PhoneNumberUtils.formatNumber(jp, PhoneNumberUtils.FORMAT_JAPAN);
      boolean legacy = "650-253-0000".equals(nanp.toString()) && "03-1234-5678".equals(jp.toString());
      b.append(helpers ? " helpers" : " helpers?");
      b.append(legacy ? " legacy" : " legacy?" + nanp + "|" + jp);

      step("watcher");
      String typedUs = type(new PhoneNumberFormattingTextWatcher("US"), "6502530000");
      String typedFr = type(new PhoneNumberFormattingTextWatcher("FR"), "0123456789");
      boolean watcher = "(650) 253-0000".equals(typedUs) && "01 23 45 67 89".equals(typedFr);
      b.append(watcher ? " watcher" : " watcher?" + typedUs + "|" + typedFr);
      t.check(TITLE, formats && helpers && legacy && watcher, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "phone numbers", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}

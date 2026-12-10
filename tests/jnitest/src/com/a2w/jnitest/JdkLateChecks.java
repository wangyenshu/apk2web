package com.a2w.jnitest;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.CharBuffer;
import java.nio.DoubleBuffer;
import java.nio.IntBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CoderMalfunctionError;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.text.DateFormatSymbols;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Currency;
import java.util.Date;
import java.util.Locale;
import java.util.SortedMap;
import java.util.TreeMap;

/** JDK members TeaVM's classes lack: Buffer slices, mismatch, aligned slices, charsets, DecimalFormat patterns, SortedMap.reversed. */
final class JdkLateChecks {
  private JdkLateChecks() {}

  static final String TITLE = "JDK late additions: Buffer.slice/duplicate, mismatch, alignedSlice, Charset.availableCharsets/isSupported, coder errors, DecimalFormat.toPattern and localized patterns, currency symbols, SortedMap.reversed";

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok = true;
    try { ok &= buffers(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "jdk late", e); b.append(" buffers=").append(e); ok = false; }
    try { ok &= charsets(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "jdk late", e); b.append(" charsets=").append(e); ok = false; }
    try { ok &= text(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "jdk late", e); b.append(" text=").append(e); ok = false; }
    try { ok &= maps(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "jdk late", e); b.append(" maps=").append(e); ok = false; }
    t.check(TITLE, ok, b.toString());
  }

  static boolean buffers(StringBuilder b) {
    IntBuffer ib = IntBuffer.wrap(new int[] {1, 2, 3, 4, 5, 6});
    Buffer asBuffer = ib;
    IntBuffer sl = (IntBuffer) asBuffer.slice(1, 3);
    Buffer dup = asBuffer.duplicate();
    boolean slices = sl.capacity() == 3 && sl.get(0) == 2 && sl.get(2) == 4 && dup.capacity() == 6 && dup != ib
        && CharBuffer.wrap("hello").slice(1, 3).toString().equals("ell") && DoubleBuffer.wrap(new double[] {1, 2, 3}).slice(2, 1).get(0) == 3.0;
    boolean mismatch = IntBuffer.wrap(new int[] {1, 2, 3}).mismatch(IntBuffer.wrap(new int[] {1, 2, 4})) == 2
        && CharBuffer.wrap("abc").mismatch(CharBuffer.wrap("abc")) == -1 && CharBuffer.wrap("ab").mismatch(CharBuffer.wrap("abc")) == 2
        && DoubleBuffer.wrap(new double[] {Double.NaN}).mismatch(DoubleBuffer.wrap(new double[] {Double.NaN})) == -1;
    ByteBuffer bb = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN);
    bb.position(3).limit(29);
    ByteBuffer aligned = bb.alignedSlice(8);
    boolean align = bb.alignmentOffset(3, 4) == 3 && bb.alignmentOffset(8, 8) == 0 && aligned.capacity() == 16
        && aligned.order() == ByteOrder.LITTLE_ENDIAN;
    boolean refused = false;
    try {
      bb.alignmentOffset(0, 3);
    } catch (IllegalArgumentException e) {
      refused = true;
    }
    b.append(" buffers{slices=").append(slices).append(" mismatch=").append(mismatch).append(" align=").append(align).append('/').append(refused).append('}');
    return slices && mismatch && align && refused;
  }

  static boolean charsets(StringBuilder b) throws Exception {
    SortedMap<String, Charset> all = Charset.availableCharsets();
    boolean available = all.containsKey("UTF-8") && all.containsKey("utf-8") && all.get("ISO-8859-1") != null
        && Charset.isSupported("UTF-16LE") && !Charset.isSupported("x-no-such-charset") && StandardCharsets.UTF_8.isRegistered()
        && "UTF-8".equals(StandardCharsets.UTF_8.displayName(Locale.GERMAN));
    boolean illegal = false;
    try {
      Charset.isSupported("bad name!");
    } catch (java.nio.charset.IllegalCharsetNameException e) {
      illegal = true;
    }
    boolean legal = StandardCharsets.UTF_8.newEncoder().isLegalReplacement(new byte[] {'?'})
        && !StandardCharsets.UTF_8.newEncoder().isLegalReplacement(new byte[] {(byte) 0xff});
    int length = -1;
    CharsetDecoder d = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT);
    try {
      d.decode(ByteBuffer.wrap(new byte[] {'a', (byte) 0xc3, 'b'}));
    } catch (MalformedInputException e) {
      length = e.getInputLength();
    } catch (CharacterCodingException e) {
      length = -2;
    }
    CoderMalfunctionError err = new CoderMalfunctionError(new IllegalStateException("inner"));
    boolean error = err.getCause() instanceof IllegalStateException && "inner".equals(err.getCause().getMessage());
    b.append(" charsets{available=").append(available).append('/').append(all.size()).append(" illegal=").append(illegal).append(" legal=").append(legal)
        .append(" length=").append(length).append(" error=").append(error).append('}');
    return available && illegal && legal && length == 1 && error;
  }

  static boolean text(StringBuilder b) {
    DecimalFormat f = new DecimalFormat("#,##0.###", DecimalFormatSymbols.getInstance(Locale.US));
    String p1 = f.toPattern();
    f.setMinimumFractionDigits(2);
    String p2 = f.toPattern();
    DecimalFormat plain = new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(Locale.US));
    String p3 = plain.toPattern();
    DecimalFormat pct = new DecimalFormat("#,##0%", DecimalFormatSymbols.getInstance(Locale.US));
    String p4 = pct.toPattern();
    // (symbols set here: the page's locale data may not have German's)
    DecimalFormatSymbols ds = DecimalFormatSymbols.getInstance(Locale.US);
    ds.setGroupingSeparator('.');
    ds.setDecimalSeparator(',');
    DecimalFormat de = new DecimalFormat("#,##0.00", ds);
    String localized = de.toLocalizedPattern();
    de.applyLocalizedPattern("#.##0,0");
    String afterLocalized = de.toPattern() + "=" + de.format(1234.5);
    DecimalFormatSymbols s = DecimalFormatSymbols.getInstance(Locale.US);
    s.setCurrency(Currency.getInstance("EUR"));
    s.setMonetaryGroupingSeparator('\'');
    boolean currency = "EUR".equals(s.getInternationalCurrencySymbol()) && s.getCurrency().getCurrencyCode().equals("EUR") && s.getMonetaryGroupingSeparator() == '\'';
    s.setInternationalCurrencySymbol("JPY");
    currency &= s.getCurrency().getCurrencyCode().equals("JPY");
    s.setCurrencySymbol("YEN");
    currency &= "YEN".equals(s.getCurrencySymbol());
    SimpleDateFormat sdf = new SimpleDateFormat("yy-MM-dd", Locale.US);
    Date start = new Date(0);
    sdf.set2DigitYearStart(start);
    NumberFormat nf = NumberFormat.getIntegerInstance(Locale.US);
    sdf.setNumberFormat(nf);
    boolean dates = sdf.get2DigitYearStart().getTime() == 0 && sdf.getNumberFormat() == nf && DateFormatSymbols.getInstance() != null
        && DateFormatSymbols.getAvailableLocales().length > 0;
    boolean patterns = "#,##0.###".equals(p1) && "#,##0.00#".equals(p2) && "#0.00".equals(p3) && "#,##0%".equals(p4) && "#.##0,00".equals(localized)
        && "#,##0.0=1.234,5".equals(afterLocalized);
    b.append(" text{patterns=").append(p1).append('|').append(p2).append('|').append(p3).append('|').append(p4).append('|').append(localized)
        .append('|').append(afterLocalized).append(" currency=").append(currency).append(" dates=").append(dates).append('}');
    return patterns && currency && dates;
  }

  static boolean maps(StringBuilder b) {
    TreeMap<String, Integer> tm = new TreeMap<>();
    tm.put("a", 1);
    tm.put("b", 2);
    tm.put("c", 3);
    SortedMap<String, Integer> plain = java.util.Collections.unmodifiableSortedMap(tm);
    SortedMap<String, Integer> rev = plain.reversed();
    String order = String.join("", rev.keySet());
    boolean reversed = "cba".equals(order) && "c".equals(rev.firstKey()) && "a".equals(rev.lastKey()) && rev.get("b") == 2
        && "ba".equals(String.join("", rev.tailMap("b").keySet())) && "c".equals(String.join("", rev.headMap("b").keySet()))
        && "cba".equals(String.join("", ((SortedMap<String, Integer>) tm).reversed().keySet()));
    b.append(" maps{reversed=").append(order).append('/').append(reversed).append('}');
    return reversed;
  }
}

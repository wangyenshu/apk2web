package a2w.crypto;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * An X.500 distinguished name: its DER encoding and the string forms of javax.security.auth.x500.X500Principal (RFC
 * 2253, RFC 1779, the canonical form and toString), with the JDK's keywords, value encodings, quoting and escaping.
 */
public final class X500Name {
  /** an attribute type and value: the type's OID and the value's DER encoding */
  public static final class Ava {
    public final String oid;
    public final byte[] value;
    public Ava(String oid, byte[] value) { this.oid = oid; this.value = value; }
    Der.Value der() throws IOException { return Der.read(value); }
    /** the value as a string when it is one of the string types (else null) */
    public String string() {
      try {
        Der.Value v = der();
        return isString(v.tag, false) ? v.string() : null;
      } catch (IOException e) {
        return null;
      }
    }
  }

  /** the relative distinguished names, most significant first (the DER order) */
  public final List<List<Ava>> rdns;

  public X500Name(List<List<Ava>> rdns) { this.rdns = rdns; }

  // ------------------------------------------------------------------ keywords

  static final class Keyword {
    final String name, oid;
    final boolean rfc1779, rfc2253;
    Keyword(String name, String oid, boolean rfc1779, boolean rfc2253) { this.name = name; this.oid = oid; this.rfc1779 = rfc1779; this.rfc2253 = rfc2253; }
  }
  private static final Map<String, Keyword> BY_NAME = new HashMap<>(), BY_OID = new HashMap<>();
  private static void kw(String name, String oid, boolean rfc1779, boolean rfc2253) {
    Keyword k = new Keyword(name, oid, rfc1779, rfc2253);
    BY_NAME.put(name, k);
    BY_OID.put(oid, k);   // a later keyword for the same OID is the one names are printed with
  }
  public static final String CN = "2.5.4.3", C = "2.5.4.6", EMAIL = "1.2.840.113549.1.9.1", DC = "0.9.2342.19200300.100.1.25",
      DNQ = "2.5.4.46", SERIALNUMBER = "2.5.4.5";
  static {
    kw("CN", CN, true, true);
    kw("C", C, true, true);
    kw("L", "2.5.4.7", true, true);
    kw("S", "2.5.4.8", false, false);
    kw("ST", "2.5.4.8", true, true);
    kw("O", "2.5.4.10", true, true);
    kw("OU", "2.5.4.11", true, true);
    kw("T", "2.5.4.12", false, false);
    kw("IP", "1.3.6.1.4.1.42.2.11.2.1", false, false);
    kw("STREET", "2.5.4.9", true, true);
    kw("DC", DC, false, true);
    kw("DNQUALIFIER", DNQ, false, false);
    kw("DNQ", DNQ, false, false);
    kw("SURNAME", "2.5.4.4", false, false);
    kw("GIVENNAME", "2.5.4.42", false, false);
    kw("INITIALS", "2.5.4.43", false, false);
    kw("GENERATION", "2.5.4.44", false, false);
    kw("EMAIL", EMAIL, false, false);
    kw("EMAILADDRESS", EMAIL, false, false);
    kw("UID", "0.9.2342.19200300.100.1.1", false, true);
    kw("SERIALNUMBER", SERIALNUMBER, false, false);
  }

  static final int DEFAULT = 0, RFC1779 = 1, RFC2253 = 2;

  /** the keyword a name prints an OID with (else the OID itself, "OID."-prefixed except in RFC 2253) */
  static String keyword(String oid, int style, Map<String, String> oidMap) {
    String k = oidMap == null ? null : oidMap.get(oid);
    if (k != null) return k;
    Keyword kw = BY_OID.get(oid);
    if (kw != null && (style == DEFAULT || style == RFC1779 && kw.rfc1779 || style == RFC2253 && kw.rfc2253)) return kw.name;
    return style == RFC2253 ? oid : "OID." + oid;
  }

  // ------------------------------------------------------------------ DER

  public static X500Name decode(byte[] der) throws IOException { return decode(Der.read(der)); }

  public static X500Name decode(Der.Value name) throws IOException {
    name.expect(Der.SEQUENCE);
    List<List<Ava>> rdns = new ArrayList<>();
    for (Der.Value rdn : name.children()) {
      rdn.expect(Der.SET);
      List<Ava> avas = new ArrayList<>();
      for (Der.Value ava : rdn.children()) {
        ava.expect(Der.SEQUENCE);
        List<Der.Value> c = ava.children();
        if (c.size() != 2) throw new IOException("Invalid AttributeTypeAndValue");
        avas.add(new Ava(c.get(0).oid(), c.get(1).encoded()));
      }
      if (avas.isEmpty()) throw new IOException("Empty RDN");
      rdns.add(avas);
    }
    return new X500Name(rdns);
  }

  public byte[] encode() {
    byte[][] parts = new byte[rdns.size()][];
    for (int i = 0; i < parts.length; i++) {
      List<Ava> avas = rdns.get(i);
      byte[][] enc = new byte[avas.size()][];
      for (int j = 0; j < enc.length; j++) enc[j] = Der.seq(Der.oid(avas.get(j).oid), avas.get(j).value);
      // a SET OF in DER: its elements in the order of their encodings
      Arrays.sort(enc, X500Name::compareBytes);
      parts[i] = Der.set(enc);
    }
    return Der.seq(parts);
  }

  static int compareBytes(byte[] a, byte[] b) {
    int n = Math.min(a.length, b.length);
    for (int i = 0; i < n; i++) {
      int d = (a[i] & 0xff) - (b[i] & 0xff);
      if (d != 0) return d;
    }
    return a.length - b.length;
  }

  // ------------------------------------------------------------------ parsing a string name

  /** RFC 2253 or RFC 1779 (',' or ';' between RDNs, '+' within, quotes, escapes, #hex values, OID.n.n or n.n types) */
  public static X500Name parse(String dn, Map<String, String> keywordMap) throws IOException {
    if (dn == null) throw new NullPointerException("Name must not be null");
    List<List<Ava>> rdns = new ArrayList<>();
    int[] pos = {0};
    String s = dn;
    skipSpace(s, pos);
    if (pos[0] == s.length()) return new X500Name(rdns);
    while (true) {
      List<Ava> rdn = new ArrayList<>();
      while (true) {
        rdn.add(parseAva(s, pos, keywordMap));
        skipSpace(s, pos);
        if (pos[0] < s.length() && s.charAt(pos[0]) == '+') { pos[0]++; continue; }
        break;
      }
      rdns.add(rdn);
      skipSpace(s, pos);
      if (pos[0] == s.length()) break;
      char c = s.charAt(pos[0]);
      if (c != ',' && c != ';') throw new IOException("Invalid separator '" + c + "' in name " + dn);
      pos[0]++;
      skipSpace(s, pos);
      if (pos[0] == s.length()) throw new IOException("Name ends with a separator: " + dn);
    }
    Collections.reverse(rdns);   // the string lists the most specific RDN first
    return new X500Name(rdns);
  }

  private static void skipSpace(String s, int[] pos) {
    while (pos[0] < s.length() && (s.charAt(pos[0]) == ' ' || s.charAt(pos[0]) == '\n' || s.charAt(pos[0]) == '\r' || s.charAt(pos[0]) == '\t')) pos[0]++;
  }

  private static Ava parseAva(String s, int[] pos, Map<String, String> keywordMap) throws IOException {
    int eq = s.indexOf('=', pos[0]);
    if (eq < 0) throw new IOException("No '=' in name: " + s);
    String type = s.substring(pos[0], eq).trim();
    pos[0] = eq + 1;
    String oid = typeOid(type, keywordMap);
    skipSpace(s, pos);
    if (pos[0] < s.length() && s.charAt(pos[0]) == '#') {
      int start = ++pos[0];
      while (pos[0] < s.length() && isHex(s.charAt(pos[0]))) pos[0]++;
      String hex = s.substring(start, pos[0]);
      if (hex.isEmpty() || hex.length() % 2 != 0) throw new IOException("Invalid hex value in name");
      byte[] v = new byte[hex.length() / 2];
      for (int i = 0; i < v.length; i++) v[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
      Der.read(v);   // must be one DER value
      return new Ava(oid, v);
    }
    java.io.ByteArrayOutputStream value = new java.io.ByteArrayOutputStream();
    if (pos[0] < s.length() && s.charAt(pos[0]) == '"') {
      pos[0]++;
      while (true) {
        if (pos[0] >= s.length()) throw new IOException("Unterminated quoted value in name");
        char c = s.charAt(pos[0]++);
        if (c == '"') break;
        if (c == '\\') {
          pos[0] = escape(s, pos[0], value);
          continue;
        }
        pos[0] = utf8(value, s, pos[0] - 1);
      }
      return new Ava(oid, encodeValue(oid, new String(value.toByteArray(), java.nio.charset.StandardCharsets.UTF_8)));
    }
    int lastSignificant = 0;
    while (pos[0] < s.length()) {
      char c = s.charAt(pos[0]);
      if (c == ',' || c == ';' || c == '+') break;
      if (c == '"' || c == '<' || c == '>' || c == '=') throw new IOException("Character '" + c + "' must be escaped in name");
      pos[0]++;
      if (c == '\\') {
        pos[0] = escape(s, pos[0], value);
        lastSignificant = value.size();
        continue;
      }
      pos[0] = utf8(value, s, pos[0] - 1);
      if (c != ' ') lastSignificant = value.size();
    }
    byte[] b = java.util.Arrays.copyOf(value.toByteArray(), lastSignificant);
    return new Ava(oid, encodeValue(oid, new String(b, java.nio.charset.StandardCharsets.UTF_8)));
  }

  private static void utf8(java.io.ByteArrayOutputStream out, char c) {
    byte[] b = String.valueOf(c).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    out.write(b, 0, b.length);
  }
  /** the character at p (a surrogate pair as one) as UTF-8; the position after it */
  private static int utf8(java.io.ByteArrayOutputStream out, String s, int p) {
    int n = Character.isHighSurrogate(s.charAt(p)) && p + 1 < s.length() && Character.isLowSurrogate(s.charAt(p + 1)) ? 2 : 1;
    byte[] b = s.substring(p, p + n).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    out.write(b, 0, b.length);
    return p + n;
  }

  /** after a backslash: an escaped special character or a hex pair (a UTF-8 byte) */
  private static int escape(String s, int p, java.io.ByteArrayOutputStream value) throws IOException {
    if (p >= s.length()) throw new IOException("Name ends with an escape");
    char c = s.charAt(p);
    if (isHex(c) && p + 1 < s.length() && isHex(s.charAt(p + 1))) {
      value.write(Integer.parseInt(s.substring(p, p + 2), 16));
      return p + 2;
    }
    utf8(value, c);
    return p + 1;
  }

  private static boolean isHex(char c) { return c >= '0' && c <= '9' || c >= 'a' && c <= 'f' || c >= 'A' && c <= 'F'; }

  private static String typeOid(String type, Map<String, String> keywordMap) throws IOException {
    if (type.isEmpty()) throw new IOException("Empty attribute type in name");
    String upper = type.toUpperCase(Locale.ENGLISH);
    if (keywordMap != null) {
      for (Map.Entry<String, String> e : keywordMap.entrySet()) if (e.getKey().equalsIgnoreCase(type)) return e.getValue();
    }
    Keyword k = BY_NAME.get(upper);
    if (k != null) return k.oid;
    String o = upper.startsWith("OID.") ? type.substring(4) : type;
    if (!o.isEmpty() && Character.isDigit(o.charAt(0))) {
      for (int i = 0; i < o.length(); i++) {
        char c = o.charAt(i);
        if (!Character.isDigit(c) && c != '.') throw new IOException("Invalid OID: " + o);
      }
      return o;
    }
    throw new IOException("Invalid keyword \"" + type + "\"");
  }

  /** IA5String for e-mail addresses and domain components, PrintableString when it fits, else UTF8String */
  static byte[] encodeValue(String oid, String value) {
    if (oid.equals(EMAIL) || oid.equals(DC)) return Der.tlv(Der.IA5_STRING, ascii(value));
    if (isPrintable(value)) return Der.tlv(Der.PRINTABLE_STRING, ascii(value));
    return Der.utf8(value);
  }

  private static byte[] ascii(String s) {
    byte[] b = new byte[s.length()];
    for (int i = 0; i < b.length; i++) b[i] = (byte) s.charAt(i);
    return b;
  }

  static boolean isPrintableChar(char c) {
    if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9') return true;
    return " '()+,-./:=?".indexOf(c) >= 0;
  }
  static boolean isPrintable(String s) {
    for (int i = 0; i < s.length(); i++) if (!isPrintableChar(s.charAt(i))) return false;
    return true;
  }
  /** a string type (the canonical form: PrintableString and UTF8String only) */
  static boolean isString(int tag, boolean canonical) {
    if (canonical) return tag == Der.PRINTABLE_STRING || tag == Der.UTF8_STRING;
    switch (tag) {
      case Der.PRINTABLE_STRING: case Der.UTF8_STRING: case Der.T61_STRING: case Der.IA5_STRING: case Der.BMP_STRING:
      case Der.UNIVERSAL_STRING: case 0x1b /* GeneralString */: return true;
      default: return false;
    }
  }

  // ------------------------------------------------------------------ printing

  private static String hex(byte[] b) {
    StringBuilder sb = new StringBuilder();
    for (byte x : b) sb.append(Character.forDigit((x >> 4) & 0xf, 16)).append(Character.forDigit(x & 0xf, 16));
    return sb.toString();
  }

  /** RFC 2253: ',' and '+', RFC 2253's keywords (others as OIDs with #hex values), its escapes */
  public String rfc2253(Map<String, String> oidMap) {
    StringBuilder sb = new StringBuilder();
    for (int i = rdns.size() - 1; i >= 0; i--) {
      if (sb.length() > 0) sb.append(',');
      List<Ava> rdn = rdns.get(i);
      for (int j = 0; j < rdn.size(); j++) {
        if (j > 0) sb.append('+');
        sb.append(rfc2253(rdn.get(j), oidMap));
      }
    }
    return sb.toString();
  }

  private static String rfc2253(Ava a, Map<String, String> oidMap) {
    String k = keyword(a.oid, RFC2253, oidMap);
    StringBuilder sb = new StringBuilder(k).append('=');
    String str = a.string();
    if (Character.isDigit(k.charAt(0)) || str == null) return sb.append('#').append(hex(a.value)).toString();
    final String escapees = ",=+<>#;\"\\";
    StringBuilder v = new StringBuilder();
    for (int i = 0; i < str.length(); i++) {
      char c = str.charAt(i);
      if (escapees.indexOf(c) >= 0) v.append('\\');
      v.append(c);
    }
    char[] chars = v.toString().toCharArray();
    int lead = 0, trail = chars.length - 1;
    while (lead < chars.length && (chars[lead] == ' ' || chars[lead] == '\r')) lead++;
    while (trail >= 0 && (chars[trail] == ' ' || chars[trail] == '\r')) trail--;
    for (int i = 0; i < chars.length; i++) {
      if (i < lead || i > trail) sb.append('\\');
      sb.append(chars[i]);
    }
    return sb.toString();
  }

  /** RFC 1779: ", " and " + ", its keywords (others "OID."-prefixed), quoted values */
  public String rfc1779(Map<String, String> oidMap) { return joined(RFC1779, oidMap); }

  /** X500Principal.toString (the JDK's X500Name): every keyword it knows, quoted values */
  @Override public String toString() { return joined(DEFAULT, null); }

  private String joined(int style, Map<String, String> oidMap) {
    StringBuilder sb = new StringBuilder();
    for (int i = rdns.size() - 1; i >= 0; i--) {
      if (i < rdns.size() - 1) sb.append(", ");
      List<Ava> rdn = rdns.get(i);
      for (int j = 0; j < rdn.size(); j++) {
        if (j > 0) sb.append(" + ");
        Ava a = rdn.get(j);
        sb.append(keyword(a.oid, style, oidMap)).append('=');
        String str = a.string();
        if (str == null) sb.append('#').append(hex(a.value));
        else sb.append(quoted(str));
      }
    }
    return sb.toString();
  }

  private static String quoted(String valStr) {
    boolean quoteNeeded = false, previousWhite = false;
    StringBuilder sb = new StringBuilder();
    final String escapees = ",+=\n<>#;\\\"";
    int length = valStr.length();
    boolean alreadyQuoted = length > 1 && valStr.charAt(0) == '"' && valStr.charAt(length - 1) == '"';
    for (int i = 0; i < length; i++) {
      char c = valStr.charAt(i);
      if (alreadyQuoted && (i == 0 || i == length - 1)) {
        sb.append(c);
        continue;
      }
      if (isPrintableChar(c) || escapees.indexOf(c) >= 0) {
        if (!quoteNeeded && (i == 0 && (c == ' ' || c == '\n') || escapees.indexOf(c) >= 0)) quoteNeeded = true;
        if (!(c == ' ' || c == '\n')) {
          if (c == '"' || c == '\\') sb.append('\\');
          previousWhite = false;
        } else {
          if (!quoteNeeded && previousWhite) quoteNeeded = true;
          previousWhite = true;
        }
        sb.append(c);
      } else {
        previousWhite = false;
        sb.append(c);
      }
    }
    if (sb.length() > 0) {
      char t = sb.charAt(sb.length() - 1);
      if (t == ' ' || t == '\n') quoteNeeded = true;
    }
    return !alreadyQuoted && quoteNeeded ? "\"" + sb + "\"" : sb.toString();
  }

  /** the canonical form X500Principal compares names by */
  public String canonical() {
    StringBuilder sb = new StringBuilder();
    for (int i = rdns.size() - 1; i >= 0; i--) {
      if (sb.length() > 0) sb.append(',');
      List<String> avas = new ArrayList<>();
      for (Ava a : rdns.get(i)) avas.add(canonical(a));
      if (avas.size() > 1) {
        avas.sort((x, y) -> {
          boolean xd = Character.isDigit(x.charAt(0)), yd = Character.isDigit(y.charAt(0));
          if (xd != yd) return xd ? 1 : -1;
          return x.compareTo(y);
        });
      }
      for (int j = 0; j < avas.size(); j++) {
        if (j > 0) sb.append('+');
        sb.append(avas.get(j));
      }
    }
    return sb.toString();
  }

  private static String canonical(Ava a) {
    String k = keyword(a.oid, RFC2253, null);
    if (Character.isDigit(k.charAt(0))) k = stripZeros(k);
    StringBuilder sb = new StringBuilder(k).append('=');
    String str = null;
    try {
      Der.Value v = a.der();
      if (isString(v.tag, true)) str = v.string();
    } catch (IOException e) {
      // hex
    }
    if (Character.isDigit(sb.charAt(0)) || str == null) {
      sb.append('#').append(hex(a.value));
    } else {
      final String escapees = ",+<>;\"\\";
      StringBuilder v = new StringBuilder();
      boolean previousWhite = false;
      for (int i = 0; i < str.length(); i++) {
        char c = str.charAt(i);
        if (isPrintableChar(c) || escapees.indexOf(c) >= 0 || i == 0 && c == '#') {
          if (i == 0 && c == '#' || escapees.indexOf(c) >= 0) v.append('\\');
          if (!Character.isWhitespace(c)) {
            previousWhite = false;
            v.append(c);
          } else if (!previousWhite) {
            previousWhite = true;
            v.append(c);
          }
        } else {
          previousWhite = false;
          v.append(c);
        }
      }
      sb.append(v.toString().trim());
    }
    String canon = sb.toString().toUpperCase(Locale.US).toLowerCase(Locale.US);
    return a2w.jdk.text.Normalizer.normalize(canon, a2w.jdk.text.Normalizer.Form.NFKD);
  }

  private static String stripZeros(String oid) {
    StringBuilder sb = new StringBuilder();
    for (String part : oid.split("\\.")) {
      if (sb.length() > 0) sb.append('.');
      int i = 0;
      while (i < part.length() - 1 && part.charAt(i) == '0') i++;
      sb.append(part.substring(i));
    }
    return sb.toString();
  }

  /** the first value of an attribute (the most specific one), as a string */
  public String find(String oid) {
    for (int i = rdns.size() - 1; i >= 0; i--) for (Ava a : rdns.get(i)) if (a.oid.equals(oid)) return a.string();
    return null;
  }
}

package a2w;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.xmlpull.v1.XmlPullParser;

/**
 * (not API) SharedPreferences as the platform's XML files (shared_prefs/NAME.xml: a map of string, int, long, float,
 * boolean and string set elements). The runtime keeps preferences in the page's store; backup writes them out as these
 * files, and a restore's files are read back in.
 */
public final class PrefsXml {
  private PrefsXml() {}

  private static String esc(String s) {
    StringBuilder b = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '&': b.append("&amp;"); break;
        case '<': b.append("&lt;"); break;
        case '>': b.append("&gt;"); break;
        case '"': b.append("&quot;"); break;
        default: b.append(c);
      }
    }
    return b.toString();
  }

  /** the map's XML, keys in order (as XmlUtils.writeMapXml) */
  public static String toXml(Map<String, ?> map) {
    StringBuilder b = new StringBuilder("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n");
    for (String k : new java.util.TreeSet<>(map.keySet())) {
      Object v = map.get(k);
      String n = esc(k);
      if (v instanceof String) b.append("    <string name=\"").append(n).append("\">").append(esc((String) v)).append("</string>\n");
      else if (v instanceof Integer) b.append("    <int name=\"").append(n).append("\" value=\"").append(v).append("\" />\n");
      else if (v instanceof Long) b.append("    <long name=\"").append(n).append("\" value=\"").append(v).append("\" />\n");
      else if (v instanceof Float) b.append("    <float name=\"").append(n).append("\" value=\"").append(v).append("\" />\n");
      else if (v instanceof Boolean) b.append("    <boolean name=\"").append(n).append("\" value=\"").append(v).append("\" />\n");
      else if (v instanceof Set) {
        b.append("    <set name=\"").append(n).append("\">\n");
        for (Object s : new java.util.TreeSet<>((Set<?>) v)) b.append("        <string>").append(esc(String.valueOf(s))).append("</string>\n");
        b.append("    </set>\n");
      }
    }
    return b.append("</map>\n").toString();
  }

  /** writes the file, if its content changes (so an unchanged file keeps its time) */
  public static void write(File f, Map<String, ?> map) throws IOException {
    byte[] data = toXml(map).getBytes(StandardCharsets.UTF_8);
    if (f.isFile() && f.length() == data.length) {
      try (FileInputStream in = new FileInputStream(f)) {
        byte[] old = new byte[data.length];
        int n = 0;
        for (int r; n < old.length && (r = in.read(old, n, old.length - n)) > 0; ) n += r;
        if (n == data.length && java.util.Arrays.equals(old, data)) return;
      }
    }
    File dir = f.getParentFile();
    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("can't create " + dir);
    try (FileOutputStream out = new FileOutputStream(f)) { out.write(data); }
  }

  /** the map of a preferences file */
  public static Map<String, Object> read(File f) throws IOException {
    HashMap<String, Object> map = new HashMap<>();
    try (FileInputStream in = new FileInputStream(f)) {
      XmlPullParser p = android.util.Xml.newPullParser();
      p.setInput(in, "UTF-8");
      String setName = null;
      HashSet<String> set = null;
      for (int e = p.getEventType(); e != XmlPullParser.END_DOCUMENT; e = p.next()) {
        if (e == XmlPullParser.START_TAG) {
          String tag = p.getName(), name = p.getAttributeValue(null, "name"), value = p.getAttributeValue(null, "value");
          switch (tag) {
            case "string":
              if (set != null && name == null) set.add(p.nextText());
              else if (name != null) map.put(name, p.nextText());
              break;
            case "int": map.put(name, Integer.parseInt(value)); break;
            case "long": map.put(name, Long.parseLong(value)); break;
            case "float": map.put(name, Float.parseFloat(value)); break;
            case "boolean": map.put(name, Boolean.parseBoolean(value)); break;
            case "set": setName = name; set = new HashSet<>(); break;
          }
        } else if (e == XmlPullParser.END_TAG && "set".equals(p.getName()) && set != null) {
          map.put(setName, set);
          set = null;
        }
      }
    } catch (org.xmlpull.v1.XmlPullParserException | RuntimeException e) {
      throw new IOException("bad preferences file " + f + ": " + e);
    }
    return map;
  }
}

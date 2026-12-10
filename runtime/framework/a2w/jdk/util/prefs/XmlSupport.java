package a2w.jdk.util.prefs;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** (not API) The preferences XML format (preferences.dtd) for export and import. */
final class XmlSupport {
  private XmlSupport() {}
  private static final String DTD = "<!DOCTYPE preferences SYSTEM \"http://java.sun.com/dtd/preferences.dtd\">";

  static void export(OutputStream os, AbstractPreferences p, boolean subtree) throws IOException, BackingStoreException {
    if (p.isRemoved()) throw new IllegalStateException("Node has been removed");
    Writer w = new OutputStreamWriter(os, "UTF-8");
    w.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n" + DTD + "\n<preferences EXTERNAL_XML_VERSION=\"1.0\">\n");
    w.write("  <root type=\"" + (p.isUserNode() ? "user" : "system") + "\">\n");
    // the ancestors, with empty maps
    ArrayList<AbstractPreferences> chain = new ArrayList<>();
    for (AbstractPreferences k = p; k.parent != null; k = k.parent) chain.add(k);
    Collections.reverse(chain);
    String indent = "    ";
    if (chain.isEmpty()) {
      writeNode(w, p, subtree, indent);
    } else {
      w.write(indent + "<map/>\n");
      for (int i = 0; i < chain.size(); i++) {
        AbstractPreferences k = chain.get(i);
        w.write(indent + "<node name=\"" + esc(k.name()) + "\">\n");
        indent += "  ";
        if (i < chain.size() - 1) w.write(indent + "<map/>\n");
        else writeNode(w, k, subtree, indent);
      }
      for (int i = chain.size() - 1; i >= 0; i--) {
        indent = indent.substring(2);
        w.write(indent + "</node>\n");
      }
    }
    w.write("  </root>\n</preferences>\n");
    w.flush();
  }
  private static void writeNode(Writer w, AbstractPreferences p, boolean subtree, String indent) throws IOException, BackingStoreException {
    String[] keys = p.keys();
    if (keys.length == 0) {
      w.write(indent + "<map/>\n");
    } else {
      w.write(indent + "<map>\n");
      for (String k : keys) w.write(indent + "  <entry key=\"" + esc(k) + "\" value=\"" + esc(p.get(k, "")) + "\"/>\n");
      w.write(indent + "</map>\n");
    }
    if (subtree) {
      for (String kid : p.childrenNames()) {
        w.write(indent + "<node name=\"" + esc(kid) + "\">\n");
        writeNode(w, (AbstractPreferences) p.node(kid), true, indent + "  ");
        w.write(indent + "</node>\n");
      }
    }
  }
  private static String esc(String s) {
    StringBuilder b = new StringBuilder();
    for (char c : s.toCharArray()) {
      switch (c) {
        case '<': b.append("&lt;"); break;
        case '>': b.append("&gt;"); break;
        case '&': b.append("&amp;"); break;
        case '"': b.append("&quot;"); break;
        case '\'': b.append("&apos;"); break;
        default: b.append(c);
      }
    }
    return b.toString();
  }

  static void importPreferences(InputStream is) throws IOException, InvalidPreferencesFormatException {
    try {
      XmlPullParser x = android.util.Xml.newPullParser();
      x.setInput(is, null);
      Preferences node = null;
      boolean sawPreferences = false;
      for (int ev = x.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = x.next()) {
        if (ev == XmlPullParser.START_TAG) {
          switch (x.getName()) {
            case "preferences":
              sawPreferences = true;
              String v = x.getAttributeValue(null, "EXTERNAL_XML_VERSION");
              if (v != null && v.compareTo("1.0") > 0) throw new InvalidPreferencesFormatException("Exported preferences file format version " + v
                  + " is not supported. This java installation can read versions 1.0 or older.");
              break;
            case "root":
              node = "system".equals(x.getAttributeValue(null, "type")) ? Preferences.systemRoot() : Preferences.userRoot();
              break;
            case "node":
              if (node == null) throw new InvalidPreferencesFormatException("node outside root");
              node = node.node(x.getAttributeValue(null, "name"));
              break;
            case "entry":
              if (node == null) throw new InvalidPreferencesFormatException("entry outside root");
              node.put(x.getAttributeValue(null, "key"), x.getAttributeValue(null, "value"));
              break;
            default: break;
          }
        } else if (ev == XmlPullParser.END_TAG && x.getName().equals("node") && node != null) {
          node = node.parent();
        }
      }
      if (!sawPreferences) throw new InvalidPreferencesFormatException("not a preferences document");
    } catch (XmlPullParserException e) {
      throw new InvalidPreferencesFormatException(e);
    }
  }
}

package a2w.xml.sax.helpers;

import java.util.ArrayList;

import a2w.xml.sax.AttributeList;

/**
 * org.xml.sax.helpers.AttributeListImpl (SAX 1, deprecated): a list of attributes with names, types and values.
 * Written for the runtime after SAX's public-domain reference implementation.
 */
@Deprecated
public class AttributeListImpl implements AttributeList {
    private final ArrayList<String> names = new ArrayList<>(), types = new ArrayList<>(), values = new ArrayList<>();

    public AttributeListImpl() {}

    public AttributeListImpl(AttributeList atts) { setAttributeList(atts); }

    public void setAttributeList(AttributeList atts) {
        clear();
        int count = atts.getLength();
        for (int i = 0; i < count; i++) addAttribute(atts.getName(i), atts.getType(i), atts.getValue(i));
    }

    public void addAttribute(String name, String type, String value) {
        names.add(name);
        types.add(type);
        values.add(value);
    }

    public void removeAttribute(String name) {
        int i = names.indexOf(name);
        if (i < 0) return;
        names.remove(i);
        types.remove(i);
        values.remove(i);
    }

    public void clear() {
        names.clear();
        types.clear();
        values.clear();
    }

    public int getLength() { return names.size(); }

    public String getName(int i) { return i < 0 || i >= names.size() ? null : names.get(i); }

    public String getType(int i) {
        if (i < 0 || i >= types.size()) return null;
        String t = types.get(i);
        return t == null ? "CDATA" : t;
    }

    public String getValue(int i) { return i < 0 || i >= values.size() ? null : values.get(i); }

    public String getType(String name) { return getType(names.indexOf(name)); }

    public String getValue(String name) { return getValue(names.indexOf(name)); }
}

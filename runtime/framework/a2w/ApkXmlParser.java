package a2w;

import android.content.res.XmlResourceParser;
import android.util.TypedValue;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import org.xmlpull.v1.XmlPullParserException;

/** The pull parser over an APK's binary XML (PackageManager.parseAndroidManifest): XmlBlock.Parser's answers. */
public final class ApkXmlParser implements XmlResourceParser {
    private final ArrayList<Object[]> events = new ArrayList<>();   // {type, node}
    private int pos = -1;
    private int depth;
    private boolean closed;

    public ApkXmlParser(ApkArchive.Node root) {
        events.add(new Object[] {START_DOCUMENT, null});
        flatten(root);
        events.add(new Object[] {END_DOCUMENT, null});
    }
    private void flatten(ApkArchive.Node n) {
        events.add(new Object[] {START_TAG, n});
        for (ApkArchive.Node c : n.children) flatten(c);
        events.add(new Object[] {END_TAG, n});
    }
    private int type() { return pos < 0 ? START_DOCUMENT : (int) events.get(pos)[0]; }
    private ApkArchive.Node node() { return pos < 0 ? null : (ApkArchive.Node) events.get(pos)[1]; }
    private ApkArchive.Node tag() { return type() == START_TAG ? node() : null; }
    private ApkArchive.Attr attr(int i) {
        ApkArchive.Node n = tag();
        if (n == null || i < 0 || i >= n.attrs.size()) throw new IndexOutOfBoundsException(String.valueOf(i));
        return n.attrs.get(i);
    }
    private int index(String namespace, String name) {
        ApkArchive.Node n = tag();
        if (n == null || name == null) return -1;
        for (int i = 0; i < n.attrs.size(); i++) {
            ApkArchive.Attr a = n.attrs.get(i);
            String ns = a.ns == null ? "" : a.ns;
            if (name.equals(a.name) && (namespace == null ? ns.isEmpty() : namespace.equals(ns))) return i;
        }
        return -1;
    }

    // ---------------------------------------------------------------- XmlPullParser
    @Override public int next() throws XmlPullParserException {
        if (closed) throw new XmlPullParserException("Parser is closed");
        if (pos >= 0 && type() == END_TAG) depth--;
        if (pos + 1 >= events.size()) return END_DOCUMENT;
        pos++;
        if (type() == START_TAG) depth++;
        return type();
    }
    @Override public int nextToken() throws XmlPullParserException { return next(); }
    @Override public int getEventType() { return type(); }
    @Override public int nextTag() throws XmlPullParserException {
        int t = next();
        if (t != START_TAG && t != END_TAG) throw new XmlPullParserException(getPositionDescription() + ": expected start or end tag", this, null);
        return t;
    }
    @Override public String nextText() throws XmlPullParserException {
        if (type() != START_TAG) throw new XmlPullParserException(getPositionDescription() + ": parser must be on START_TAG to read next text", this, null);
        int t = next();
        if (t == END_TAG) return "";
        throw new XmlPullParserException(getPositionDescription() + ": event TEXT it must be immediately followed by END_TAG", this, null);
    }
    @Override public void require(int type, String namespace, String name) throws XmlPullParserException {
        if (type != type() || (namespace != null && !namespace.equals(getNamespace())) || (name != null && !name.equals(getName()))) {
            throw new XmlPullParserException("expected " + TYPES[type] + getPositionDescription());
        }
    }
    @Override public String getName() {
        int t = type();
        return t == START_TAG || t == END_TAG ? node().name : null;
    }
    @Override public String getText() { return null; }
    @Override public char[] getTextCharacters(int[] holder) { return null; }
    @Override public boolean isWhitespace() throws XmlPullParserException { return false; }
    @Override public boolean isEmptyElementTag() throws XmlPullParserException { return false; }
    @Override public int getDepth() { return depth; }
    @Override public String getNamespace() {
        int t = type();
        String ns = t == START_TAG || t == END_TAG ? node().ns : null;
        return ns == null ? "" : ns;
    }
    @Override public String getPrefix() { return null; }
    @Override public int getLineNumber() {
        int t = type();
        return t == START_TAG || t == END_TAG ? node().line : -1;
    }
    @Override public int getColumnNumber() { return -1; }
    @Override public void setFeature(String name, boolean state) throws XmlPullParserException {
        if (FEATURE_PROCESS_NAMESPACES.equals(name) && state) return;
        if (FEATURE_REPORT_NAMESPACE_ATTRIBUTES.equals(name) && state) return;
        throw new XmlPullParserException("Unsupported feature: " + name);
    }
    @Override public boolean getFeature(String name) {
        return FEATURE_PROCESS_NAMESPACES.equals(name) || FEATURE_REPORT_NAMESPACE_ATTRIBUTES.equals(name);
    }
    @Override public void setProperty(String name, Object value) throws XmlPullParserException { throw new XmlPullParserException("setProperty() not supported"); }
    @Override public Object getProperty(String name) { return null; }
    @Override public void setInput(Reader in) throws XmlPullParserException { throw new XmlPullParserException("setInput() not supported"); }
    @Override public void setInput(InputStream in, String enc) throws XmlPullParserException { throw new XmlPullParserException("setInput() not supported"); }
    @Override public String getInputEncoding() { return null; }
    @Override public void defineEntityReplacementText(String entityName, String replacementText) throws XmlPullParserException {
        throw new XmlPullParserException("defineEntityReplacementText() not supported");
    }
    @Override public int getNamespaceCount(int depth) { return 0; }
    @Override public String getNamespacePrefix(int pos) { return null; }
    @Override public String getNamespaceUri(int pos) { return null; }
    @Override public String getNamespace(String prefix) { return "android".equals(prefix) ? ApkArchive.ANDROID_NS : null; }
    @Override public boolean isAttributeDefault(int index) { return false; }
    @Override public String getAttributeType(int index) { return "CDATA"; }
    @Override public String getAttributePrefix(int index) { return ApkArchive.ANDROID_NS.equals(attr(index).ns) ? "android" : null; }
    @Override public String getAttributeNamespace(int index) { String ns = attr(index).ns; return ns == null ? "" : ns; }
    @Override public void close() { closed = true; }

    // ---------------------------------------------------------------- AttributeSet
    @Override public int getAttributeCount() { ApkArchive.Node n = tag(); return n == null ? -1 : n.attrs.size(); }
    @Override public String getAttributeName(int index) { return attr(index).name; }
    @Override public String getAttributeValue(int index) {
        ApkArchive.Attr a = attr(index);
        if (a.raw != null) return a.raw;
        if (a.type == TypedValue.TYPE_NULL) throw new IndexOutOfBoundsException(String.valueOf(index));
        return TypedValue.coerceToString(a.type, a.data);
    }
    @Override public String getAttributeValue(String namespace, String name) {
        int i = index(namespace, name);
        return i < 0 ? null : getAttributeValue(i);
    }
    @Override public String getPositionDescription() { return "Binary XML file line #" + getLineNumber(); }
    @Override public int getAttributeNameResource(int index) { return attr(index).resId; }
    @Override public int getAttributeListValue(String namespace, String attribute, String[] options, int defaultValue) {
        int i = index(namespace, attribute);
        return i < 0 ? defaultValue : getAttributeListValue(i, options, defaultValue);
    }
    @Override public boolean getAttributeBooleanValue(String namespace, String attribute, boolean defaultValue) {
        int i = index(namespace, attribute);
        return i < 0 ? defaultValue : getAttributeBooleanValue(i, defaultValue);
    }
    @Override public int getAttributeResourceValue(String namespace, String attribute, int defaultValue) {
        int i = index(namespace, attribute);
        return i < 0 ? defaultValue : getAttributeResourceValue(i, defaultValue);
    }
    @Override public int getAttributeIntValue(String namespace, String attribute, int defaultValue) {
        int i = index(namespace, attribute);
        return i < 0 ? defaultValue : getAttributeIntValue(i, defaultValue);
    }
    @Override public int getAttributeUnsignedIntValue(String namespace, String attribute, int defaultValue) {
        int i = index(namespace, attribute);
        return i < 0 ? defaultValue : getAttributeUnsignedIntValue(i, defaultValue);
    }
    @Override public float getAttributeFloatValue(String namespace, String attribute, float defaultValue) {
        int i = index(namespace, attribute);
        return i < 0 ? defaultValue : getAttributeFloatValue(i, defaultValue);
    }
    @Override public int getAttributeListValue(int index, String[] options, int defaultValue) {
        ApkArchive.Attr a = attr(index);
        if (a.type == TypedValue.TYPE_STRING && a.raw != null && options != null) {
            for (int i = 0; i < options.length; i++) if (a.raw.equals(options[i])) return i;
            return defaultValue;
        }
        return a.type >= TypedValue.TYPE_FIRST_INT && a.type <= TypedValue.TYPE_LAST_INT ? a.data : defaultValue;
    }
    @Override public boolean getAttributeBooleanValue(int index, boolean defaultValue) {
        ApkArchive.Attr a = attr(index);
        return a.type >= TypedValue.TYPE_FIRST_INT && a.type <= TypedValue.TYPE_LAST_INT ? a.data != 0 : defaultValue;
    }
    @Override public int getAttributeResourceValue(int index, int defaultValue) {
        ApkArchive.Attr a = attr(index);
        return a.type == TypedValue.TYPE_REFERENCE ? a.data : defaultValue;
    }
    @Override public int getAttributeIntValue(int index, int defaultValue) {
        ApkArchive.Attr a = attr(index);
        return a.type >= TypedValue.TYPE_FIRST_INT && a.type <= TypedValue.TYPE_LAST_INT ? a.data : defaultValue;
    }
    @Override public int getAttributeUnsignedIntValue(int index, int defaultValue) { return getAttributeIntValue(index, defaultValue); }
    @Override public float getAttributeFloatValue(int index, float defaultValue) {
        ApkArchive.Attr a = attr(index);
        return a.type == TypedValue.TYPE_FLOAT ? Float.intBitsToFloat(a.data) : defaultValue;
    }
    @Override public String getIdAttribute() { ApkArchive.Node n = tag(); return n == null ? null : n.plain("id"); }
    @Override public String getClassAttribute() { ApkArchive.Node n = tag(); return n == null ? null : n.plain("class"); }
    @Override public int getIdAttributeResourceValue(int defaultValue) {
        int i = index(null, "id");
        return i < 0 ? defaultValue : getAttributeResourceValue(i, defaultValue);
    }
    @Override public int getStyleAttribute() {
        int i = index(null, "style");
        return i < 0 ? 0 : getAttributeResourceValue(i, 0);
    }
}

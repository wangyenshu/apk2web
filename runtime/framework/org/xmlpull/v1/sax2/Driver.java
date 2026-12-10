package org.xmlpull.v1.sax2;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.net.MalformedURLException;
import java.net.URL;

import a2w.xml.sax.Attributes;
import a2w.xml.sax.ContentHandler;
import a2w.xml.sax.DTDHandler;
import a2w.xml.sax.EntityResolver;
import a2w.xml.sax.ErrorHandler;
import a2w.xml.sax.InputSource;
import a2w.xml.sax.Locator;
import a2w.xml.sax.SAXException;
import a2w.xml.sax.SAXNotRecognizedException;
import a2w.xml.sax.SAXNotSupportedException;
import a2w.xml.sax.SAXParseException;
import a2w.xml.sax.XMLReader;
import a2w.xml.sax.helpers.DefaultHandler;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;
import org.xmlpull.v1.XmlPullParserFactory;

/**
 * org.xmlpull.v1.sax2.Driver: a SAX 2 XMLReader over an XmlPullParser, which is also the Locator and the Attributes
 * of the events it reports. Written for the runtime after XmlPull's public-domain driver.
 */
public class Driver implements Locator, XMLReader, Attributes {
    protected static final String DECLARATION_HANDLER_PROPERTY = "http://xml.org/sax/properties/declaration-handler";
    protected static final String LEXICAL_HANDLER_PROPERTY = "http://xml.org/sax/properties/lexical-handler";
    protected static final String NAMESPACES_FEATURE = "http://xml.org/sax/features/namespaces";
    protected static final String NAMESPACE_PREFIXES_FEATURE = "http://xml.org/sax/features/namespace-prefixes";
    protected static final String VALIDATION_FEATURE = "http://xml.org/sax/features/validation";
    protected static final String APACHE_SCHEMA_VALIDATION_FEATURE = "http://apache.org/xml/features/validation/schema";
    protected static final String APACHE_DYNAMIC_VALIDATION_FEATURE = "http://apache.org/xml/features/validation/dynamic";

    protected ContentHandler contentHandler = new DefaultHandler();
    protected ErrorHandler errorHandler = new DefaultHandler();
    protected String systemId;
    protected XmlPullParser pp;

    public Driver() throws XmlPullParserException {
        XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
        factory.setNamespaceAware(true);
        pp = factory.newPullParser();
    }

    public Driver(XmlPullParser pp) throws XmlPullParserException {
        this.pp = pp;
    }

    // Attributes: the parser's attributes of the current start tag

    public int getLength() { return pp.getAttributeCount(); }
    public String getURI(int index) { return pp.getAttributeNamespace(index); }
    public String getLocalName(int index) { return pp.getAttributeName(index); }

    public String getQName(int index) {
        String prefix = pp.getAttributePrefix(index);
        return prefix != null ? prefix + ':' + pp.getAttributeName(index) : pp.getAttributeName(index);
    }

    public String getType(int index) { return pp.getAttributeType(index); }
    public String getValue(int index) { return pp.getAttributeValue(index); }

    public int getIndex(String uri, String localName) {
        for (int i = 0; i < pp.getAttributeCount(); i++) {
            if (pp.getAttributeNamespace(i).equals(uri) && pp.getAttributeName(i).equals(localName)) return i;
        }
        return -1;
    }

    public int getIndex(String qName) {
        for (int i = 0; i < pp.getAttributeCount(); i++) {
            if (getQName(i).equals(qName)) return i;
        }
        return -1;
    }

    public String getType(String uri, String localName) {
        int i = getIndex(uri, localName);
        return i < 0 ? null : pp.getAttributeType(i);
    }

    public String getType(String qName) {
        int i = getIndex(qName);
        return i < 0 ? null : pp.getAttributeType(i);
    }

    public String getValue(String uri, String localName) { return pp.getAttributeValue(uri, localName); }

    public String getValue(String qName) {
        int i = getIndex(qName);
        return i < 0 ? null : pp.getAttributeValue(i);
    }

    // Locator

    public String getPublicId() { return null; }
    public String getSystemId() { return systemId; }
    public int getLineNumber() { return pp.getLineNumber(); }
    public int getColumnNumber() { return pp.getColumnNumber(); }

    // XMLReader

    public boolean getFeature(String name) throws SAXNotRecognizedException, SAXNotSupportedException {
        if (NAMESPACES_FEATURE.equals(name)) return pp.getFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES);
        if (NAMESPACE_PREFIXES_FEATURE.equals(name)) return pp.getFeature(XmlPullParser.FEATURE_REPORT_NAMESPACE_ATTRIBUTES);
        if (VALIDATION_FEATURE.equals(name)) return pp.getFeature(XmlPullParser.FEATURE_VALIDATION);
        return pp.getFeature(name);
    }

    public void setFeature(String name, boolean value) throws SAXNotRecognizedException, SAXNotSupportedException {
        try {
            if (NAMESPACES_FEATURE.equals(name)) {
                pp.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, value);
            } else if (NAMESPACE_PREFIXES_FEATURE.equals(name)) {
                if (pp.getFeature(XmlPullParser.FEATURE_REPORT_NAMESPACE_ATTRIBUTES) != value) {
                    pp.setFeature(XmlPullParser.FEATURE_REPORT_NAMESPACE_ATTRIBUTES, value);
                }
            } else if (VALIDATION_FEATURE.equals(name)) {
                pp.setFeature(XmlPullParser.FEATURE_VALIDATION, value);
            } else {
                pp.setFeature(name, value);
            }
        } catch (XmlPullParserException ex) {
            throw new SAXNotSupportedException("problem with setting feature " + name + ": " + ex);
        }
    }

    public Object getProperty(String name) throws SAXNotRecognizedException, SAXNotSupportedException {
        if (DECLARATION_HANDLER_PROPERTY.equals(name) || LEXICAL_HANDLER_PROPERTY.equals(name)) return null;
        return pp.getProperty(name);
    }

    public void setProperty(String name, Object value) throws SAXNotRecognizedException, SAXNotSupportedException {
        if (DECLARATION_HANDLER_PROPERTY.equals(name) || LEXICAL_HANDLER_PROPERTY.equals(name)) {
            throw new SAXNotSupportedException("not supported setting property " + name);
        }
        try {
            pp.setProperty(name, value);
        } catch (XmlPullParserException ex) {
            throw new SAXNotSupportedException("not supported set property " + name + ": " + ex);
        }
    }

    public void setEntityResolver(EntityResolver resolver) {}
    public EntityResolver getEntityResolver() { return null; }
    public void setDTDHandler(DTDHandler handler) {}
    public DTDHandler getDTDHandler() { return null; }
    public void setContentHandler(ContentHandler handler) { this.contentHandler = handler; }
    public ContentHandler getContentHandler() { return contentHandler; }
    public void setErrorHandler(ErrorHandler handler) { this.errorHandler = handler; }
    public ErrorHandler getErrorHandler() { return errorHandler; }

    public void parse(InputSource source) throws SAXException, IOException {
        systemId = source.getSystemId();
        contentHandler.setDocumentLocator(this);
        Reader reader = source.getCharacterStream();
        try {
            if (reader == null) {
                InputStream stream = source.getByteStream();
                String encoding = source.getEncoding();
                if (stream == null) {
                    systemId = source.getSystemId();
                    if (systemId == null) {
                        errorHandler.fatalError(new SAXParseException("null source systemId", this));
                        return;
                    }
                    try {
                        stream = new URL(systemId).openStream();
                    } catch (MalformedURLException nue) {
                        try {
                            stream = new a2w.jdk.FileInputStream(systemId);
                        } catch (java.io.FileNotFoundException fnfe) {
                            errorHandler.fatalError(new SAXParseException("could not open file with systemId " + systemId, this, fnfe));
                            return;
                        }
                    }
                }
                pp.setInput(stream, encoding);
            } else {
                pp.setInput(reader);
            }
        } catch (XmlPullParserException ex) {
            errorHandler.fatalError(new SAXParseException("parsing initialization error: " + ex, this, ex));
            return;
        }
        try {
            contentHandler.startDocument();
            pp.next();
            if (pp.getEventType() != XmlPullParser.START_TAG) {
                errorHandler.fatalError(new SAXParseException("expected start tag not" + pp.getPositionDescription(), this));
                return;
            }
        } catch (XmlPullParserException ex) {
            errorHandler.fatalError(new SAXParseException("parsing initialization error: " + ex, this, ex));
            return;
        }
        parseSubTree(pp);
        contentHandler.endDocument();
    }

    public void parse(String systemId) throws SAXException, IOException {
        parse(new InputSource(systemId));
    }

    /** reports the element the parser is on (its start tag read), and everything in it */
    public void parseSubTree(XmlPullParser pp) throws SAXException, IOException {
        this.pp = pp;
        boolean namespaceAware = pp.getFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES);
        try {
            if (pp.getEventType() != XmlPullParser.START_TAG) {
                throw new SAXException("start tag must be read before skiping subtree" + pp.getPositionDescription());
            }
            int[] holderForStartAndLength = new int[2];
            StringBuilder rawName = new StringBuilder(16);
            int level = pp.getDepth() - 1;
            int type = XmlPullParser.START_TAG;
            LOOP:
            do {
                switch (type) {
                    case XmlPullParser.START_TAG:
                        if (namespaceAware) {
                            int depth = pp.getDepth();
                            int countPrev = pp.getNamespaceCount(depth - 1);
                            int count = pp.getNamespaceCount(depth);
                            for (int i = countPrev; i < count; i++) {
                                contentHandler.startPrefixMapping(pp.getNamespacePrefix(i), pp.getNamespaceUri(i));
                            }
                            String name = pp.getName(), prefix = pp.getPrefix();
                            if (prefix != null) {
                                rawName.setLength(0);
                                rawName.append(prefix).append(':').append(name);
                            }
                            startElement(pp.getNamespace(), name, prefix == null ? name : rawName.toString());
                        } else {
                            startElement(pp.getNamespace(), pp.getName(), pp.getName());
                        }
                        break;
                    case XmlPullParser.TEXT: {
                        char[] chars = pp.getTextCharacters(holderForStartAndLength);
                        contentHandler.characters(chars, holderForStartAndLength[0], holderForStartAndLength[1]);
                        break;
                    }
                    case XmlPullParser.END_TAG:
                        if (namespaceAware) {
                            String name = pp.getName(), prefix = pp.getPrefix();
                            if (prefix != null) {
                                rawName.setLength(0);
                                rawName.append(prefix).append(':').append(name);
                            }
                            contentHandler.endElement(pp.getNamespace(), name, prefix != null ? rawName.toString() : name);
                            int depth = pp.getDepth();
                            int countPrev = pp.getNamespaceCount(depth - 1);
                            int count = pp.getNamespaceCount(depth);
                            for (int i = count - 1; i >= countPrev; i--) contentHandler.endPrefixMapping(pp.getNamespacePrefix(i));
                        } else {
                            contentHandler.endElement(pp.getNamespace(), pp.getName(), pp.getName());
                        }
                        break;
                    case XmlPullParser.END_DOCUMENT:
                        break LOOP;
                    default:
                        break;
                }
                type = pp.next();
            } while (pp.getDepth() > level);
        } catch (XmlPullParserException ex) {
            errorHandler.fatalError(new SAXParseException("parsing error: " + ex, this, ex));
        }
    }

    protected void startElement(String namespace, String localName, String qName) throws SAXException {
        contentHandler.startElement(namespace, localName, qName, this);
    }
}

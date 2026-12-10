package a2w.xml.sax;

/**
 * org.xml.sax.HandlerBase (SAX 1, deprecated): the default handler of SAX 1 events, which does nothing but throw
 * on fatal errors. Written for the runtime after SAX's public-domain reference implementation.
 */
@Deprecated
public class HandlerBase implements EntityResolver, DTDHandler, DocumentHandler, ErrorHandler {
    public HandlerBase() {}

    public InputSource resolveEntity(String publicId, String systemId) throws SAXException { return null; }
    public void notationDecl(String name, String publicId, String systemId) {}
    public void unparsedEntityDecl(String name, String publicId, String systemId, String notationName) {}
    public void setDocumentLocator(Locator locator) {}
    public void startDocument() throws SAXException {}
    public void endDocument() throws SAXException {}
    public void startElement(String name, AttributeList attributes) throws SAXException {}
    public void endElement(String name) throws SAXException {}
    public void characters(char[] ch, int start, int length) throws SAXException {}
    public void ignorableWhitespace(char[] ch, int start, int length) throws SAXException {}
    public void processingInstruction(String target, String data) throws SAXException {}
    public void warning(SAXParseException e) throws SAXException {}
    public void error(SAXParseException e) throws SAXException {}
    public void fatalError(SAXParseException e) throws SAXException { throw e; }
}

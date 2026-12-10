package a2w.xml.sax.helpers;

import a2w.xml.sax.Parser;

/**
 * org.xml.sax.helpers.ParserFactory (SAX 1, deprecated): makes the SAX 1 parser the org.xml.sax.parser system
 * property names. Written for the runtime after SAX's public-domain reference implementation.
 */
@Deprecated
public class ParserFactory {
    private ParserFactory() {}

    public static Parser makeParser() throws ClassNotFoundException, IllegalAccessException, InstantiationException,
            NullPointerException, ClassCastException {
        String className = System.getProperty("org.xml.sax.parser");
        if (className == null) throw new NullPointerException("No value for sax.parser property");
        return makeParser(className);
    }

    public static Parser makeParser(String className) throws ClassNotFoundException, IllegalAccessException,
            InstantiationException, ClassCastException {
        return (Parser) Class.forName(className).newInstance();
    }
}

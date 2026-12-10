// The element-walking helpers of AOSP platform/frameworks/base core/java/com/android/internal/util/XmlUtils.java
// (Apache License 2.0) that ported framework sources use.
package com.android.internal.util;

import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class XmlUtils {
    private XmlUtils() {}

    public static final void beginDocument(XmlPullParser parser, String firstElementName)
            throws XmlPullParserException, IOException {
        int type;
        while ((type = parser.next()) != XmlPullParser.START_TAG
                && type != XmlPullParser.END_DOCUMENT) {
            ;
        }
        if (type != XmlPullParser.START_TAG) {
            throw new XmlPullParserException("No start tag found");
        }
        if (!parser.getName().equals(firstElementName)) {
            throw new XmlPullParserException("Unexpected start tag: found " + parser.getName()
                    + ", expected " + firstElementName);
        }
    }

    public static final void nextElement(XmlPullParser parser)
            throws XmlPullParserException, IOException {
        int type;
        while ((type = parser.next()) != XmlPullParser.START_TAG
                && type != XmlPullParser.END_DOCUMENT) {
            ;
        }
    }

    public static boolean nextElementWithin(XmlPullParser parser, int outerDepth)
            throws IOException, XmlPullParserException {
        for (;;) {
            int type = parser.next();
            if (type == XmlPullParser.END_DOCUMENT
                    || (type == XmlPullParser.END_TAG && parser.getDepth() == outerDepth)) {
                return false;
            }
            if (type == XmlPullParser.START_TAG && parser.getDepth() == outerDepth + 1) {
                return true;
            }
        }
    }

    public static void skipCurrentTag(XmlPullParser parser)
            throws XmlPullParserException, IOException {
        int outerDepth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > outerDepth)) {
        }
    }
  // ---------------------------------------------------------------- attributes (AOSP's helpers)
  public static void writeStringAttribute(org.xmlpull.v1.XmlSerializer out, String name, CharSequence value) throws java.io.IOException {
    if (value != null) out.attribute(null, name, value.toString());
  }
  public static void writeLongAttribute(org.xmlpull.v1.XmlSerializer out, String name, long value) throws java.io.IOException {
    out.attribute(null, name, Long.toString(value));
  }
  public static void writeByteArrayAttribute(org.xmlpull.v1.XmlSerializer out, String name, byte[] value) throws java.io.IOException {
    if (value != null) out.attribute(null, name, android.util.Base64.encodeToString(value, android.util.Base64.DEFAULT));
  }
  public static String readStringAttribute(org.xmlpull.v1.XmlPullParser in, String name) { return in.getAttributeValue(null, name); }
  public static long readLongAttribute(org.xmlpull.v1.XmlPullParser in, String name) throws java.io.IOException {
    final String value = in.getAttributeValue(null, name);
    try {
      return Long.parseLong(value);
    } catch (NumberFormatException e) {
      throw new java.net.ProtocolException("problem parsing " + name + "=" + value + " as long");
    }
  }
  public static byte[] readByteArrayAttribute(org.xmlpull.v1.XmlPullParser in, String name) {
    final String value = in.getAttributeValue(null, name);
    return android.text.TextUtils.isEmpty(value) ? null : android.util.Base64.decode(value, android.util.Base64.DEFAULT);
  }
}

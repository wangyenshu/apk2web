// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.app;

public class AliasActivity extends android.app.Activity {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AliasActivity(a2w.Hidden hidden) { super(); }
  /** the <alias> element's <intent> */
  private android.content.Intent parseAlias(android.content.res.XmlResourceParser parser) throws org.xmlpull.v1.XmlPullParserException, java.io.IOException {
    android.util.AttributeSet attrs = android.util.Xml.asAttributeSet(parser);
    int type;
    while ((type = parser.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && type != org.xmlpull.v1.XmlPullParser.START_TAG) { }
    if (!"alias".equals(parser.getName())) throw new RuntimeException("Alias meta-data must start with <alias> tag; found" + parser.getName() + " at " + parser.getPositionDescription());
    int outerDepth = parser.getDepth();
    android.content.Intent intent = null;
    while ((type = parser.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && (type != org.xmlpull.v1.XmlPullParser.END_TAG || parser.getDepth() > outerDepth)) {
      if (type == org.xmlpull.v1.XmlPullParser.END_TAG || type == org.xmlpull.v1.XmlPullParser.TEXT) continue;
      if ("intent".equals(parser.getName())) {
        android.content.Intent gotIntent = android.content.Intent.parseIntent(getResources(), parser, attrs);
        if (intent == null) intent = gotIntent;
      } else {
        int depth = parser.getDepth();
        while ((type = parser.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && (type != org.xmlpull.v1.XmlPullParser.END_TAG || parser.getDepth() > depth)) { }
      }
    }
    return intent;
  }
  public AliasActivity() { this((a2w.Hidden) null); }
  protected void onCreate(android.os.Bundle savedInstanceState) { super.onCreate(savedInstanceState);
    android.content.res.XmlResourceParser parser = null;
    try {
      android.content.pm.ActivityInfo ai = getPackageManager().getActivityInfo(getComponentName(), android.content.pm.PackageManager.GET_META_DATA);
      parser = ai.loadXmlMetaData(getPackageManager(), "android.app.alias");
      if (parser == null) throw new RuntimeException("Alias requires a meta-data field android.app.alias");
      android.content.Intent intent = parseAlias(parser);
      if (intent == null) throw new RuntimeException("No <intent> tag found in alias description");
      startActivity(intent);
      finish();
    } catch (android.content.pm.PackageManager.NameNotFoundException e) {
      throw new RuntimeException("Error parsing alias", e);
    } catch (org.xmlpull.v1.XmlPullParserException | java.io.IOException e) {
      throw new RuntimeException("Error parsing alias", e);
    } finally {
      if (parser != null) parser.close();
    } }
}

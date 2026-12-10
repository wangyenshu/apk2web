// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.content;

public class RestrictionsManager {
  public static final java.lang.String ACTION_PERMISSION_RESPONSE_RECEIVED = "android.content.action.PERMISSION_RESPONSE_RECEIVED";
  public static final java.lang.String ACTION_REQUEST_LOCAL_APPROVAL = "android.content.action.REQUEST_LOCAL_APPROVAL";
  public static final java.lang.String ACTION_REQUEST_PERMISSION = "android.content.action.REQUEST_PERMISSION";
  public static final java.lang.String EXTRA_PACKAGE_NAME = "android.content.extra.PACKAGE_NAME";
  public static final java.lang.String EXTRA_REQUEST_BUNDLE = "android.content.extra.REQUEST_BUNDLE";
  public static final java.lang.String EXTRA_REQUEST_ID = "android.content.extra.REQUEST_ID";
  public static final java.lang.String EXTRA_REQUEST_TYPE = "android.content.extra.REQUEST_TYPE";
  public static final java.lang.String EXTRA_RESPONSE_BUNDLE = "android.content.extra.RESPONSE_BUNDLE";
  public static final java.lang.String META_DATA_APP_RESTRICTIONS = "android.content.APP_RESTRICTIONS";
  public static final java.lang.String REQUEST_KEY_APPROVE_LABEL = "android.request.approve_label";
  public static final java.lang.String REQUEST_KEY_DATA = "android.request.data";
  public static final java.lang.String REQUEST_KEY_DENY_LABEL = "android.request.deny_label";
  public static final java.lang.String REQUEST_KEY_ICON = "android.request.icon";
  public static final java.lang.String REQUEST_KEY_ID = "android.request.id";
  public static final java.lang.String REQUEST_KEY_MESSAGE = "android.request.mesg";
  public static final java.lang.String REQUEST_KEY_NEW_REQUEST = "android.request.new_request";
  public static final java.lang.String REQUEST_KEY_TITLE = "android.request.title";
  public static final java.lang.String REQUEST_TYPE_APPROVAL = "android.request.type.approval";
  public static final java.lang.String RESPONSE_KEY_ERROR_CODE = "android.response.errorcode";
  public static final java.lang.String RESPONSE_KEY_MESSAGE = "android.response.msg";
  public static final java.lang.String RESPONSE_KEY_RESPONSE_TIMESTAMP = "android.response.timestamp";
  public static final java.lang.String RESPONSE_KEY_RESULT = "android.response.result";
  public static final int RESULT_APPROVED = 1;
  public static final int RESULT_DENIED = 2;
  public static final int RESULT_ERROR = 5;
  public static final int RESULT_ERROR_BAD_REQUEST = 1;
  public static final int RESULT_ERROR_INTERNAL = 3;
  public static final int RESULT_ERROR_NETWORK = 2;
  public static final int RESULT_NO_RESPONSE = 3;
  public static final int RESULT_UNKNOWN_REQUEST = 4;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RestrictionsManager(a2w.Hidden hidden) { }
  private static final String ANDROID = "http://schemas.android.com/apk/res/android";
  private static Context mContext() { return android.app.ActivityThread.currentApplication(); }
  private static String str(android.content.res.XmlResourceParser xml, String name) {
    int id = xml.getAttributeResourceValue(ANDROID, name, 0);
    if (id != 0) { try { return mContext().getResources().getString(id); } catch (RuntimeException e) { } }
    return xml.getAttributeValue(ANDROID, name);
  }
  private static int type(String v) {
    if (v == null) return -1;
    switch (v) {
      case "hidden": return RestrictionEntry.TYPE_NULL;
      case "bool": return RestrictionEntry.TYPE_BOOLEAN;
      case "choice": return RestrictionEntry.TYPE_CHOICE;
      case "multi-select": return RestrictionEntry.TYPE_MULTI_SELECT;
      case "integer": return RestrictionEntry.TYPE_INTEGER;
      case "string": return RestrictionEntry.TYPE_STRING;
      case "bundle": return RestrictionEntry.TYPE_BUNDLE;
      case "bundle_array": return RestrictionEntry.TYPE_BUNDLE_ARRAY;
      default: try { return v.startsWith("0x") ? Integer.parseInt(v.substring(2), 16) : Integer.parseInt(v); } catch (NumberFormatException e) { return -1; }
    }
  }
  /** a restriction element and its children (AOSP's loader, reading the attributes off the parser) */
  private static RestrictionEntry loadRestrictionElement(android.content.res.XmlResourceParser xml) throws org.xmlpull.v1.XmlPullParserException, java.io.IOException {
    if (!"restriction".equals(xml.getName())) return null;
    String key = str(xml, "key");
    int restrictionType = type(xml.getAttributeValue(ANDROID, "restrictionType"));
    if (restrictionType == -1) { android.util.Log.w("RestrictionsManager", "restrictionType cannot be omitted"); return null; }
    if (key == null) { android.util.Log.w("RestrictionsManager", "key cannot be omitted"); return null; }
    RestrictionEntry restriction = new RestrictionEntry(restrictionType, key);
    restriction.setTitle(str(xml, "title"));
    restriction.setDescription(str(xml, "description"));
    int entries = xml.getAttributeResourceValue(ANDROID, "entries", 0), entryValues = xml.getAttributeResourceValue(ANDROID, "entryValues", 0);
    if (entries != 0) restriction.setChoiceEntries(mContext(), entries);
    if (entryValues != 0) restriction.setChoiceValues(mContext(), entryValues);
    switch (restrictionType) {
      case RestrictionEntry.TYPE_NULL: case RestrictionEntry.TYPE_STRING: case RestrictionEntry.TYPE_CHOICE:
        restriction.setSelectedString(str(xml, "defaultValue")); break;
      case RestrictionEntry.TYPE_INTEGER: {
        int id = xml.getAttributeResourceValue(ANDROID, "defaultValue", 0);
        restriction.setIntValue(id != 0 ? mContext().getResources().getInteger(id) : xml.getAttributeIntValue(ANDROID, "defaultValue", 0));
        break;
      }
      case RestrictionEntry.TYPE_MULTI_SELECT: {
        int id = xml.getAttributeResourceValue(ANDROID, "defaultValue", 0);
        if (id != 0) restriction.setAllSelectedStrings(mContext().getResources().getStringArray(id));
        break;
      }
      case RestrictionEntry.TYPE_BOOLEAN: {
        int id = xml.getAttributeResourceValue(ANDROID, "defaultValue", 0);
        restriction.setSelectedState(id != 0 ? mContext().getResources().getBoolean(id) : xml.getAttributeBooleanValue(ANDROID, "defaultValue", false));
        break;
      }
      case RestrictionEntry.TYPE_BUNDLE: case RestrictionEntry.TYPE_BUNDLE_ARRAY: {
        int outer = xml.getDepth();
        java.util.ArrayList<RestrictionEntry> children = new java.util.ArrayList<>();
        for (int t = xml.next(); t != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && (t != org.xmlpull.v1.XmlPullParser.END_TAG || xml.getDepth() > outer); t = xml.next()) {
          if (t == org.xmlpull.v1.XmlPullParser.START_TAG && xml.getDepth() == outer + 1) {
            RestrictionEntry child = loadRestrictionElement(xml);
            if (child == null) android.util.Log.w("RestrictionsManager", "Child entry cannot be loaded for bundle restriction " + key);
            else children.add(child);
          }
        }
        restriction.setRestrictions(children.toArray(new RestrictionEntry[0]));
        break;
      }
      default: android.util.Log.w("RestrictionsManager", "Unknown restriction type " + restrictionType);
    }
    return restriction;
  }
  private static android.os.Bundle addRestrictionToBundle(android.os.Bundle bundle, RestrictionEntry entry) {
    switch (entry.getType()) {
      case RestrictionEntry.TYPE_BOOLEAN: bundle.putBoolean(entry.getKey(), entry.getSelectedState()); break;
      case RestrictionEntry.TYPE_CHOICE: case RestrictionEntry.TYPE_CHOICE_LEVEL: case RestrictionEntry.TYPE_MULTI_SELECT:
        bundle.putStringArray(entry.getKey(), entry.getAllSelectedStrings()); break;
      case RestrictionEntry.TYPE_INTEGER: bundle.putInt(entry.getKey(), entry.getIntValue()); break;
      case RestrictionEntry.TYPE_STRING: case RestrictionEntry.TYPE_NULL: bundle.putString(entry.getKey(), entry.getSelectedString()); break;
      case RestrictionEntry.TYPE_BUNDLE:
        bundle.putBundle(entry.getKey(), convertRestrictionsToBundle(java.util.Arrays.asList(entry.getRestrictions()))); break;
      case RestrictionEntry.TYPE_BUNDLE_ARRAY: {
        RestrictionEntry[] array = entry.getRestrictions();
        android.os.Bundle[] bundles = new android.os.Bundle[array.length];
        for (int i = 0; i < array.length; i++) {
          RestrictionEntry[] r = array[i].getRestrictions();
          bundles[i] = r == null ? new android.os.Bundle() : convertRestrictionsToBundle(java.util.Arrays.asList(r));
        }
        bundle.putParcelableArray(entry.getKey(), bundles);
        break;
      }
      default: throw new IllegalArgumentException("Unsupported restrictionEntry type: " + entry.getType());
    }
    return bundle;
  }
  public static android.os.Bundle convertRestrictionsToBundle(java.util.List<android.content.RestrictionEntry> entries) { final android.os.Bundle bundle = new android.os.Bundle();
    for (RestrictionEntry entry : entries) addRestrictionToBundle(bundle, entry);
    return bundle; }
  public android.content.Intent createLocalApprovalIntent() { return null;   /* no restrictions provider offers local approval */ }
  public android.os.Bundle getApplicationRestrictions() { return new android.os.Bundle();   /* no profile owner manages the app */ }
  public java.util.List<android.os.Bundle> getApplicationRestrictionsPerAdmin() { return new java.util.ArrayList<>(); }
  public java.util.List<android.content.RestrictionEntry> getManifestRestrictions(java.lang.String packageName) { android.content.pm.ApplicationInfo appInfo;
    try { appInfo = mContext().getPackageManager().getApplicationInfo(packageName, android.content.pm.PackageManager.GET_META_DATA); }
    catch (android.content.pm.PackageManager.NameNotFoundException e) { throw new IllegalArgumentException("No such package " + packageName); }
    if (appInfo == null || appInfo.metaData == null || !appInfo.metaData.containsKey(META_DATA_APP_RESTRICTIONS)) return null;
    android.content.res.XmlResourceParser xml = appInfo.loadXmlMetaData(mContext().getPackageManager(), META_DATA_APP_RESTRICTIONS);
    if (xml == null) return null;
    java.util.ArrayList<RestrictionEntry> restrictions = new java.util.ArrayList<>();
    try {
      for (int t = xml.next(); t != org.xmlpull.v1.XmlPullParser.END_DOCUMENT; t = xml.next()) {
        if (t == org.xmlpull.v1.XmlPullParser.START_TAG) { RestrictionEntry r = loadRestrictionElement(xml); if (r != null) restrictions.add(r); }
      }
    } catch (org.xmlpull.v1.XmlPullParserException | java.io.IOException e) {
      android.util.Log.w("RestrictionsManager", "Reading restriction metadata for " + packageName, e);
      return null;
    }
    return restrictions; }
  public boolean hasRestrictionsProvider() { return false; }
  public void notifyPermissionResponse(java.lang.String packageName, android.os.PersistableBundle response) { if (packageName == null) throw new NullPointerException("packageName cannot be null");
    if (response == null) throw new NullPointerException("request cannot be null");
    if (!response.containsKey(REQUEST_KEY_ID)) throw new IllegalArgumentException("REQUEST_KEY_ID must be specified");
    if (!response.containsKey(RESPONSE_KEY_RESULT)) throw new IllegalArgumentException("RESPONSE_KEY_RESULT must be specified");
    throw new SecurityException("Only the restrictions provider can respond to permission requests"); }
  public void requestPermission(java.lang.String requestType, java.lang.String requestId, android.os.PersistableBundle request) { if (requestType == null) throw new NullPointerException("requestType cannot be null");
    if (requestId == null) throw new NullPointerException("requestId cannot be null");
    if (request == null) throw new NullPointerException("request cannot be null");
    /* no restrictions provider is installed to ask */ }
}

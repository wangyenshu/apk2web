package android.icu.impl;

import java.io.InputStream;
import java.util.MissingResourceException;

/**
 * (hidden; written for the runtime) The names of ICU's data trees. The runtime's ICU data are the resource bundles of
 * a2w.IcuBundles, read by ICUResourceBundleReader; there are no data files to open.
 */
public final class ICUData {
    private ICUData() {}
    static final String ICU_DATA_PATH = "android/icu/impl/";
    static final String PACKAGE_NAME = "icudt" + android.icu.util.VersionInfo.ICU_DATA_VERSION_PATH;
    public static final String ICU_BUNDLE = "data/" + PACKAGE_NAME;
    public static final String ICU_BASE_NAME = ICU_DATA_PATH + ICU_BUNDLE;
    public static final String ICU_COLLATION_BASE_NAME = ICU_BASE_NAME + "/coll";
    public static final String ICU_BRKITR_NAME = "brkitr";
    public static final String ICU_BRKITR_BASE_NAME = ICU_BASE_NAME + '/' + ICU_BRKITR_NAME;
    public static final String ICU_RBNF_BASE_NAME = ICU_BASE_NAME + "/rbnf";
    public static final String ICU_TRANSLIT_BASE_NAME = ICU_BASE_NAME + "/translit";
    public static final String ICU_LANG_BASE_NAME = ICU_BASE_NAME + "/lang";
    public static final String ICU_CURR_BASE_NAME = ICU_BASE_NAME + "/curr";
    public static final String ICU_REGION_BASE_NAME = ICU_BASE_NAME + "/region";
    public static final String ICU_ZONE_BASE_NAME = ICU_BASE_NAME + "/zone";
    public static final String ICU_UNIT_BASE_NAME = ICU_BASE_NAME + "/unit";

    public static boolean exists(String resourceName) { return false; }
    public static InputStream getStream(ClassLoader loader, String resourceName) { return null; }
    public static InputStream getRequiredStream(ClassLoader loader, String resourceName) {
        throw new MissingResourceException("could not locate data " + resourceName, "", resourceName);
    }
    public static InputStream getStream(String resourceName) { return null; }
    public static InputStream getRequiredStream(String resourceName) { return getRequiredStream((ClassLoader) null, resourceName); }
    public static InputStream getStream(Class<?> root, String resourceName) { return null; }
    public static InputStream getRequiredStream(Class<?> root, String resourceName) { return getRequiredStream((ClassLoader) null, resourceName); }
}

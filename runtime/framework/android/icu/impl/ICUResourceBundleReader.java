package android.icu.impl;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.icu.util.ULocale;
import android.icu.util.UResourceBundle;
import android.icu.util.UResourceTypeMismatchException;
import android.icu.util.VersionInfo;

/**
 * (hidden; written for the runtime) Reads the runtime's ICU resource bundles: the encoded strings of a2w.IcuBundles
 * (see tools/icubundles.py), with the interface ICU4J's reader of *.res files gives ICUResourceBundle. A resource is
 * an int as in ICU: its type in the top 4 bits, and an index (into this bundle's strings, containers or integer
 * vectors) or the integer itself in the other 28.
 */
public final class ICUResourceBundleReader {
    /** strings at least this long are not cached by ICUResourceBundleImpl */
    static final int LARGE_SIZE = 24;

    private static final ICUResourceBundleReader NULL_READER = new ICUResourceBundleReader();
    private static final Map<String, ICUResourceBundleReader> CACHE = new HashMap<>();

    private final List<String> strings = new ArrayList<>();
    private final List<Container> containers = new ArrayList<>();
    private final List<int[]> intVectors = new ArrayList<>();
    private int rootRes = ICUResourceBundle.RES_BOGUS;
    private boolean noFallback;
    private String data;
    private int pos;

    private ICUResourceBundleReader() {}

    private ICUResourceBundleReader(String data, boolean noFallback) {
        this.data = data;
        this.noFallback = noFallback;
        strings.add("");   // offset 0: the empty string
        rootRes = value();
        this.data = null;
    }

    /** the bundle's name in a2w.IcuBundles: tree/locale, or the locale in the main tree; null outside ICU's data */
    private static String bundleName(String baseName, String localeID) {
        if (baseName == null || baseName.isEmpty()) baseName = ICUData.ICU_BASE_NAME;
        if (!baseName.startsWith(ICUData.ICU_BASE_NAME)) return null;
        String tree = baseName.substring(ICUData.ICU_BASE_NAME.length());
        while (tree.startsWith("/")) tree = tree.substring(1);
        while (tree.endsWith("/")) tree = tree.substring(0, tree.length() - 1);
        if (localeID == null || localeID.isEmpty()) localeID = "root";
        return tree.isEmpty() ? localeID : tree + "/" + localeID;
    }

    static ICUResourceBundleReader getReader(String baseName, String localeID, ClassLoader root) {
        String name = bundleName(baseName, localeID);
        if (name == null) return null;
        synchronized (CACHE) {
            ICUResourceBundleReader reader = CACHE.get(name);
            if (reader == null) {
                boolean translit = name.startsWith("translit/");
                String data = translit ? a2w.IcuTranslit.get(name) : a2w.IcuBundles.get(name);
                boolean nf = translit ? name.equals("translit/root") || name.equals("translit/res_index")
                    : ("," + a2w.IcuBundles.NO_FALLBACK + ",").contains("," + name + ",");
                reader = data == null ? NULL_READER : new ICUResourceBundleReader(data, nf);
                CACHE.put(name, reader);
            }
            return reader == NULL_READER ? null : reader;
        }
    }

    // parsing the encoded bundle (tools/icubundles.py)

    private String text() {
        int end = data.indexOf('\u0006', pos);
        String s = data.substring(pos, end);
        pos = end + 1;
        return s;
    }

    private int addString(String s) {
        if (s.isEmpty()) return 0;
        strings.add(s);
        return strings.size() - 1;
    }

    private int value() {
        char tag = data.charAt(pos++);
        switch (tag) {
            case '\u0001': {
                List<String> keys = new ArrayList<>();
                List<Integer> items = new ArrayList<>();
                while (data.charAt(pos) != '\u0002') {
                    int sep = data.indexOf('\u0003', pos);
                    keys.add(data.substring(pos, sep));
                    pos = sep + 1;
                    items.add(value());
                }
                pos++;
                Table t = new Table();
                t.keys = keys.toArray(new String[0]);
                t.items = toInts(items);
                t.size = t.keys.length;
                containers.add(t);
                return (UResourceBundle.TABLE << 28) | (containers.size() - 1);
            }
            case '\u0004': {
                List<Integer> items = new ArrayList<>();
                while (data.charAt(pos) != '\u0002') items.add(value());
                pos++;
                Array a = new Array();
                a.items = toInts(items);
                a.size = a.items.length;
                containers.add(a);
                return (UResourceBundle.ARRAY << 28) | (containers.size() - 1);
            }
            case '\u0005':
                return (UResourceBundle.STRING << 28) | addString(text());
            case '\u0007':
                return (ICUResourceBundle.ALIAS << 28) | addString(text());
            case '\u000e':
                return (UResourceBundle.INT << 28) | (Integer.parseInt(text()) & 0x0fffffff);
            case '\u000f': {
                String s = text();
                int[] v;
                if (s.isEmpty()) {
                    v = new int[0];
                } else {
                    String[] parts = s.split(",");
                    v = new int[parts.length];
                    for (int i = 0; i < parts.length; i++) v[i] = (int) Long.parseLong(parts[i]);
                }
                intVectors.add(v);
                return (UResourceBundle.INT_VECTOR << 28) | (intVectors.size() - 1);
            }
            default:
                throw new IllegalStateException("bad ICU bundle data at " + (pos - 1));
        }
    }

    private static int[] toInts(List<Integer> l) {
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }

    // the reader's interface

    VersionInfo getVersion() {
        return VersionInfo.ICU_DATA_VERSION;
    }

    int getRootResource() {
        return rootRes;
    }
    boolean getNoFallback() {
        return noFallback;
    }
    boolean getUsesPoolBundle() {
        return false;
    }

    static int RES_GET_TYPE(int res) {
        return res >>> 28;
    }
    private static int RES_GET_OFFSET(int res) {
        return res & 0x0fffffff;
    }
    static int RES_GET_INT(int res) {
        return (res << 4) >> 4;
    }
    static int RES_GET_UINT(int res) {
        return res & 0x0fffffff;
    }
    static boolean URES_IS_ARRAY(int type) {
        return type == UResourceBundle.ARRAY || type == ICUResourceBundle.ARRAY16;
    }
    static boolean URES_IS_TABLE(int type) {
        return type == UResourceBundle.TABLE || type == ICUResourceBundle.TABLE16 || type == ICUResourceBundle.TABLE32;
    }

    String getString(int res) {
        if (res == ICUResourceBundle.RES_BOGUS) return null;
        int type = RES_GET_TYPE(res);
        if (type != UResourceBundle.STRING && type != ICUResourceBundle.STRING_V2) return null;
        return strings.get(RES_GET_OFFSET(res));
    }

    /** ICU's no-inheritance marker: a string of three U+2205 EMPTY SET */
    private boolean isNoInheritanceMarker(int res) {
        String s = getString(res);
        return "∅∅∅".equals(s);
    }

    String getAlias(int res) {
        return RES_GET_TYPE(res) == ICUResourceBundle.ALIAS ? strings.get(RES_GET_OFFSET(res)) : null;
    }

    byte[] getBinary(int res, byte[] ba) {
        return RES_GET_TYPE(res) == UResourceBundle.BINARY ? new byte[0] : null;
    }

    ByteBuffer getBinary(int res) {
        return RES_GET_TYPE(res) == UResourceBundle.BINARY ? ByteBuffer.allocate(0).asReadOnlyBuffer() : null;
    }

    int[] getIntVector(int res) {
        if (RES_GET_TYPE(res) != UResourceBundle.INT_VECTOR) return null;
        return intVectors.get(RES_GET_OFFSET(res)).clone();
    }

    Array getArray(int res) {
        if (res == ICUResourceBundle.RES_BOGUS || !URES_IS_ARRAY(RES_GET_TYPE(res))) return null;
        return (Array) containers.get(RES_GET_OFFSET(res));
    }

    Table getTable(int res) {
        if (res == ICUResourceBundle.RES_BOGUS || !URES_IS_TABLE(RES_GET_TYPE(res))) return null;
        return (Table) containers.get(RES_GET_OFFSET(res));
    }

    private static final int[] PUBLIC_TYPES = {
        UResourceBundle.STRING,
        UResourceBundle.BINARY,
        UResourceBundle.TABLE,
        ICUResourceBundle.ALIAS,

        UResourceBundle.TABLE,     /* URES_TABLE32 */
        UResourceBundle.TABLE,     /* URES_TABLE16 */
        UResourceBundle.STRING,    /* URES_STRING_V2 */
        UResourceBundle.INT,

        UResourceBundle.ARRAY,
        UResourceBundle.ARRAY,     /* URES_ARRAY16 */
        UResourceBundle.NONE,
        UResourceBundle.NONE,

        UResourceBundle.NONE,
        UResourceBundle.NONE,
        UResourceBundle.INT_VECTOR,
        UResourceBundle.NONE
    };

    static class ReaderValue extends UResource.Value {
        ICUResourceBundleReader reader;
        int res;

        @Override
        public int getType() {
            return PUBLIC_TYPES[RES_GET_TYPE(res)];
        }

        @Override
        public String getString() {
            String s = reader.getString(res);
            if (s == null) {
                throw new UResourceTypeMismatchException("");
            }
            return s;
        }

        @Override
        public String getAliasString() {
            String s = reader.getAlias(res);
            if (s == null) {
                throw new UResourceTypeMismatchException("");
            }
            return s;
        }

        @Override
        public int getInt() {
            if (RES_GET_TYPE(res) != UResourceBundle.INT) {
                throw new UResourceTypeMismatchException("");
            }
            return RES_GET_INT(res);
        }

        @Override
        public int getUInt() {
            if (RES_GET_TYPE(res) != UResourceBundle.INT) {
                throw new UResourceTypeMismatchException("");
            }
            return RES_GET_UINT(res);
        }

        @Override
        public int[] getIntVector() {
            int[] iv = reader.getIntVector(res);
            if (iv == null) {
                throw new UResourceTypeMismatchException("");
            }
            return iv;
        }

        @Override
        public ByteBuffer getBinary() {
            ByteBuffer bb = reader.getBinary(res);
            if (bb == null) {
                throw new UResourceTypeMismatchException("");
            }
            return bb;
        }

        @Override
        public android.icu.impl.UResource.Array getArray() {
            Array array = reader.getArray(res);
            if (array == null) {
                throw new UResourceTypeMismatchException("");
            }
            return array;
        }

        @Override
        public android.icu.impl.UResource.Table getTable() {
            Table table = reader.getTable(res);
            if (table == null) {
                throw new UResourceTypeMismatchException("");
            }
            return table;
        }

        @Override
        public boolean isNoInheritanceMarker() {
            return reader.isNoInheritanceMarker(res);
        }

        @Override
        public String[] getStringArray() {
            Array array = reader.getArray(res);
            if (array == null) {
                throw new UResourceTypeMismatchException("");
            }
            return getStringArray(array);
        }

        @Override
        public String[] getStringArrayOrStringAsArray() {
            Array array = reader.getArray(res);
            if (array != null) {
                return getStringArray(array);
            }
            String s = reader.getString(res);
            if (s != null) {
                return new String[] { s };
            }
            throw new UResourceTypeMismatchException("");
        }

        @Override
        public String getStringOrFirstOfArray() {
            String s = reader.getString(res);
            if (s != null) {
                return s;
            }
            Array array = reader.getArray(res);
            if (array != null && array.size > 0) {
                int r = array.getContainerResource(reader, 0);
                s = reader.getString(r);
                if (s != null) {
                    return s;
                }
            }
            throw new UResourceTypeMismatchException("");
        }

        private String[] getStringArray(Array array) {
            String[] result = new String[array.size];
            for (int i = 0; i < array.size; ++i) {
                int r = array.getContainerResource(reader, i);
                String s = reader.getString(r);
                if (s == null) {
                    throw new UResourceTypeMismatchException("");
                }
                result[i] = s;
            }
            return result;
        }
    }

    // Container value classes

    static class Container {
        protected int size;
        protected int[] items = new int[0];

        public final int getSize() {
            return size;
        }
        int getContainerResource(ICUResourceBundleReader reader, int index) {
            if (index < 0 || size <= index) {
                return ICUResourceBundle.RES_BOGUS;
            }
            return items[index];
        }
        int getResource(ICUResourceBundleReader reader, String resKey) {
            try {
                return getContainerResource(reader, Integer.parseInt(resKey));
            } catch (NumberFormatException e) {
                return ICUResourceBundle.RES_BOGUS;
            }
        }
        Container() {
        }
    }

    static class Array extends Container implements UResource.Array {
        Array() {}
        @Override
        public boolean getValue(int i, UResource.Value value) {
            if (0 <= i && i < size) {
                ReaderValue readerValue = (ReaderValue) value;
                readerValue.res = getContainerResource(readerValue.reader, i);
                return true;
            }
            return false;
        }
    }

    static class Table extends Container implements UResource.Table {
        String[] keys = new String[0];

        Table() {
        }
        String getKey(ICUResourceBundleReader reader, int index) {
            if (index < 0 || size <= index) {
                return null;
            }
            return keys[index];
        }
        private static final int URESDATA_ITEM_NOT_FOUND = -1;
        private static int compareKeys(CharSequence key, String tableKey) {
            int n = Math.min(key.length(), tableKey.length());
            for (int i = 0; i < n; i++) {
                int d = key.charAt(i) - tableKey.charAt(i);
                if (d != 0) return d;
            }
            return key.length() - tableKey.length();
        }
        int findTableItem(ICUResourceBundleReader reader, CharSequence key) {
            int start = 0, limit = size;
            while (start < limit) {
                int mid = (start + limit) >>> 1;
                int result = compareKeys(key, keys[mid]);
                if (result < 0) {
                    limit = mid;
                } else if (result > 0) {
                    start = mid + 1;
                } else {
                    return mid;
                }
            }
            return URESDATA_ITEM_NOT_FOUND;
        }
        @Override
        int getResource(ICUResourceBundleReader reader, String resKey) {
            return getContainerResource(reader, findTableItem(reader, resKey));
        }
        @Override
        public boolean getKeyAndValue(int i, UResource.Key key, UResource.Value value) {
            if (0 <= i && i < size) {
                ReaderValue readerValue = (ReaderValue) value;
                key.setString(keys[i]);
                readerValue.res = getContainerResource(readerValue.reader, i);
                return true;
            }
            return false;
        }
        @Override
        public boolean findValue(CharSequence key, UResource.Value value) {
            ReaderValue readerValue = (ReaderValue) value;
            int i = findTableItem(readerValue.reader, key);
            if (i >= 0) {
                readerValue.res = getContainerResource(readerValue.reader, i);
                return true;
            } else {
                return false;
            }
        }
    }

    private static final String ICU_RESOURCE_SUFFIX = ".res";

    /**
     * Gets the full name of the resource with suffix.
     */
    public static String getFullName(String baseName, String localeName) {
        if (baseName == null || baseName.length() == 0) {
            if (localeName.length() == 0) {
                return localeName = ULocale.getDefault().toString();
            }
            return localeName + ICU_RESOURCE_SUFFIX;
        } else {
            if (baseName.indexOf('.') == -1) {
                if (baseName.charAt(baseName.length() - 1) != '/') {
                    return baseName + "/" + localeName + ICU_RESOURCE_SUFFIX;
                } else {
                    return baseName + localeName + ICU_RESOURCE_SUFFIX;
                }
            } else {
                baseName = baseName.replace('.', '/');
                if (localeName.length() == 0) {
                    return baseName + ICU_RESOURCE_SUFFIX;
                } else {
                    return baseName + "_" + localeName + ICU_RESOURCE_SUFFIX;
                }
            }
        }
    }
}

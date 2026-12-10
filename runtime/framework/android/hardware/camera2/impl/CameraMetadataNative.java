package android.hardware.camera2.impl;

import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.params.RecommendedStreamConfigurationMap;
import android.hardware.camera2.utils.TypeReference;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * (hidden) The camera metadata AOSP keeps in native buffers: here values by key name, as the objects the keys' types
 * are (the characteristics hold their synthetic values, such as the stream configuration map, ready made). A key's tag
 * is its index among the names the runtime registers. A parceled metadata names its values by a handle this process
 * keeps.
 */
public class CameraMetadataNative implements Parcelable {
    private static final String TAG = "CameraMetadataJV";

    /** a metadata key: its name, type (a label here) and vendor id */
    public static class Key<T> {
        private final String mName;
        private final String mFallbackName;
        private final Class<T> mType;
        private final TypeReference<T> mTypeReference;
        private final long mVendorId;
        private final int mHash;

        public Key(String name, Class<T> type, long vendorId) {
            this(name, null, type, null, vendorId);
        }
        public Key(String name, String fallbackName, Class<T> type) {
            this(name, fallbackName, type, null, Long.MAX_VALUE);
        }
        public Key(String name, Class<T> type) {
            this(name, null, type, null, Long.MAX_VALUE);
        }
        public Key(String name, TypeReference<T> typeReference) {
            this(name, null, null, typeReference, Long.MAX_VALUE);
        }
        private Key(String name, String fallbackName, Class<T> type, TypeReference<T> typeReference, long vendorId) {
            if (name == null) throw new NullPointerException("Key needs a valid name");
            mName = name;
            mFallbackName = fallbackName;
            mType = type;
            mTypeReference = typeReference;
            mVendorId = vendorId;
            mHash = name.hashCode();
            CameraMetadataNative.getTag(name, vendorId);
        }
        public final String getName() { return mName; }
        public final long getVendorId() { return mVendorId; }
        public final Class<T> getType() { return mType; }
        public final TypeReference<T> getTypeReference() { return mTypeReference; }
        public final int getTag() { return CameraMetadataNative.getTag(mName, mVendorId); }
        @Override public final int hashCode() { return mHash; }
        @Override public final boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || o.getClass() != Key.class) return false;
            return mName.equals(((Key<?>) o).mName);
        }
    }

    // ------------------------------------------------------------------ tags: the names' registry
    private static final HashMap<String, Integer> sTags = new HashMap<>();
    private static final ArrayList<String> sNames = new ArrayList<>();
    /** a key's tag: its name's place in the registry (made when first asked) */
    public static int getTag(String key) { return getTag(key, Long.MAX_VALUE); }
    public static int getTag(String key, long vendorId) {
        synchronized (sTags) {
            Integer t = sTags.get(key);
            if (t == null) {
                t = 0x10000 + sNames.size();
                sTags.put(key, t);
                sNames.add(key);
            }
            return t;
        }
    }
    /** the name a tag stands for, or null */
    public static String getName(int tag) {
        synchronized (sTags) {
            int i = tag - 0x10000;
            return i >= 0 && i < sNames.size() ? sNames.get(i) : null;
        }
    }
    public static void setupGlobalVendorTagDescriptor() { }

    // ------------------------------------------------------------------ the values
    private final LinkedHashMap<String, Object> mValues = new LinkedHashMap<>();
    private int mCameraId = -1;
    private boolean mHasMandatoryConcurrentStreams;
    private ArrayList<String> mPhysicalCameraIds = new ArrayList<>();
    private ArrayList<RecommendedStreamConfigurationMap> mRecommendedConfigurations;

    public CameraMetadataNative() { }
    public CameraMetadataNative(CameraMetadataNative other) {
        synchronized (other.mValues) { mValues.putAll(other.mValues); }
        mCameraId = other.mCameraId;
        mHasMandatoryConcurrentStreams = other.mHasMandatoryConcurrentStreams;
        mPhysicalCameraIds = new ArrayList<>(other.mPhysicalCameraIds);
        mRecommendedConfigurations = other.mRecommendedConfigurations;
    }
    /** the other's values, moved here (the other is left empty) */
    public static CameraMetadataNative move(CameraMetadataNative other) {
        CameraMetadataNative newObject = new CameraMetadataNative();
        newObject.swap(other);
        return newObject;
    }
    public void swap(CameraMetadataNative other) {
        LinkedHashMap<String, Object> a = new LinkedHashMap<>(mValues);
        mValues.clear();
        mValues.putAll(other.mValues);
        other.mValues.clear();
        other.mValues.putAll(a);
        int id = mCameraId; mCameraId = other.mCameraId; other.mCameraId = id;
        boolean c = mHasMandatoryConcurrentStreams; mHasMandatoryConcurrentStreams = other.mHasMandatoryConcurrentStreams; other.mHasMandatoryConcurrentStreams = c;
        ArrayList<String> p = mPhysicalCameraIds; mPhysicalCameraIds = other.mPhysicalCameraIds; other.mPhysicalCameraIds = p;
        ArrayList<RecommendedStreamConfigurationMap> r = mRecommendedConfigurations; mRecommendedConfigurations = other.mRecommendedConfigurations; other.mRecommendedConfigurations = r;
    }

    @SuppressWarnings("unchecked")
    public <T> T get(Key<T> key) {
        synchronized (mValues) {
            Object v = mValues.get(key.getName());
            if (v == null && key.mFallbackName != null) v = mValues.get(key.mFallbackName);
            return (T) copyOf(v);
        }
    }
    public <T> T get(CameraCharacteristics.Key<T> key) { return get(key.getNativeKey()); }
    public <T> T get(CaptureResult.Key<T> key) { return get(key.getNativeKey()); }
    public <T> T get(CaptureRequest.Key<T> key) { return get(key.getNativeKey()); }
    /** a boolean value, false when absent */
    public boolean getBoolean(Key<Boolean> key) { Boolean b = get(key); return b != null && b; }

    public <T> void set(Key<T> key, T value) {
        synchronized (mValues) {
            if (value == null) mValues.remove(key.getName());
            else mValues.put(key.getName(), copyOf(value));
        }
    }
    public <T> void set(CaptureRequest.Key<T> key, T value) { set(key.getNativeKey(), value); }
    public <T> void set(CaptureResult.Key<T> key, T value) { set(key.getNativeKey(), value); }
    public <T> void set(CameraCharacteristics.Key<T> key, T value) { set(key.getNativeKey(), value); }
    /** (runtime) a value by its key's name */
    public void a2w$set(String name, Object value) { synchronized (mValues) { if (value == null) mValues.remove(name); else mValues.put(name, value); } }
    public Object a2w$get(String name) { synchronized (mValues) { return mValues.get(name); } }
    /** (runtime) the names of the values held */
    public List<String> a2w$names() { synchronized (mValues) { return new ArrayList<>(mValues.keySet()); } }

    /** arrays are values the caller may change: each get and set copies them */
    private static Object copyOf(Object v) {
        if (v instanceof int[]) return ((int[]) v).clone();
        if (v instanceof long[]) return ((long[]) v).clone();
        if (v instanceof float[]) return ((float[]) v).clone();
        if (v instanceof double[]) return ((double[]) v).clone();
        if (v instanceof byte[]) return ((byte[]) v).clone();
        if (v instanceof boolean[]) return ((boolean[]) v).clone();
        if (v instanceof Object[]) return ((Object[]) v).clone();
        return v;
    }

    public boolean isEmpty() { synchronized (mValues) { return mValues.isEmpty(); } }
    public int getEntryCount() { synchronized (mValues) { return mValues.size(); } }
    public void clear() { synchronized (mValues) { mValues.clear(); } }
    public long getMetadataPtr() { return 0; }
    public void setCameraId(int cameraId) { mCameraId = cameraId; }
    public void setHasMandatoryConcurrentStreams(boolean hasMandatoryConcurrentStreams) { mHasMandatoryConcurrentStreams = hasMandatoryConcurrentStreams; }
    public void setDisplaySize(android.util.Size displaySize) { }
    /** (runtime) the physical cameras of a logical camera (none: each camera here is one) */
    public void a2w$setPhysicalCameraIds(List<String> ids) { mPhysicalCameraIds = new ArrayList<>(ids); }
    public java.util.Set<String> getPhysicalCameraIds() { return new java.util.HashSet<>(mPhysicalCameraIds); }
    public ArrayList<RecommendedStreamConfigurationMap> getRecommendedStreamConfigurations() { return mRecommendedConfigurations; }
    public void a2w$setRecommendedStreamConfigurations(ArrayList<RecommendedStreamConfigurationMap> l) { mRecommendedConfigurations = l; }
    /** (no vendor tags) */
    public <K> ArrayList<K> getAllVendorKeys(Class<K> keyClass) { return null; }

    public void dumpToLog() {
        synchronized (mValues) {
            for (Map.Entry<String, Object> e : mValues.entrySet()) Log.i(TAG, e.getKey() + " = " + e.getValue());
        }
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof CameraMetadataNative)) return false;
        CameraMetadataNative other = (CameraMetadataNative) o;
        synchronized (mValues) {
            if (mValues.size() != other.mValues.size()) return false;
            for (Map.Entry<String, Object> e : mValues.entrySet()) {
                Object x = other.mValues.get(e.getKey());
                if (!java.util.Objects.deepEquals(e.getValue(), x)) return false;
            }
        }
        return true;
    }
    @Override public int hashCode() { synchronized (mValues) { return mValues.keySet().hashCode(); } }

    // ------------------------------------------------------------------ parcels: a handle to a copy kept in the process
    private static final HashMap<Integer, CameraMetadataNative> sParceled = new HashMap<>();
    private static int sNextHandle = 1;
    public static final Parcelable.Creator<CameraMetadataNative> CREATOR = new Parcelable.Creator<CameraMetadataNative>() {
        @Override public CameraMetadataNative createFromParcel(Parcel in) { CameraMetadataNative m = new CameraMetadataNative(); m.readFromParcel(in); return m; }
        @Override public CameraMetadataNative[] newArray(int size) { return new CameraMetadataNative[size]; }
    };
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) {
        int h;
        synchronized (sParceled) { h = sNextHandle++; sParceled.put(h, new CameraMetadataNative(this)); }
        dest.writeInt(h);
    }
    public void readFromParcel(Parcel in) {
        CameraMetadataNative m;
        synchronized (sParceled) { m = sParceled.get(in.readInt()); }
        mValues.clear();
        if (m != null) {
            mValues.putAll(m.mValues);
            mCameraId = m.mCameraId;
            mPhysicalCameraIds = new ArrayList<>(m.mPhysicalCameraIds);
        }
    }
}

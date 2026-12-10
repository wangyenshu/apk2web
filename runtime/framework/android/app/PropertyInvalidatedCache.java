package android.app;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @hide AOSP's PropertyInvalidatedCache for one process: a bounded cache of a binder call's results that is dropped when
 * its property is invalidated (in AOSP a system property nonce the service bumps; here a counter in the process, which
 * is where the services live).
 */
public abstract class PropertyInvalidatedCache<Query, Result> {
    private static final HashMap<String, Long> sNonces = new HashMap<>();
    private final String mPropertyName;
    private final int mMaxEntries;
    private final LinkedHashMap<Query, Result> mCache;
    private long mLastNonce = -1;
    private boolean mDisabled;

    public PropertyInvalidatedCache(int maxEntries, String propertyName) {
        mPropertyName = propertyName;
        mMaxEntries = maxEntries;
        mCache = new LinkedHashMap<Query, Result>(16, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<Query, Result> eldest) { return size() > mMaxEntries; }
        };
    }

    public abstract Result recompute(Query query);

    public boolean bypass(Query query) { return false; }

    public boolean resultEquals(Result cachedResult, Result fetchedResult) {
        return cachedResult == null ? fetchedResult == null : cachedResult.equals(fetchedResult);
    }

    public Result query(Query query) {
        if (mDisabled || bypass(query)) return recompute(query);
        long nonce = nonce(mPropertyName);
        synchronized (mCache) {
            if (nonce != mLastNonce) {
                mCache.clear();
                mLastNonce = nonce;
            }
            if (mCache.containsKey(query)) return mCache.get(query);
        }
        Result r = recompute(query);
        synchronized (mCache) {
            if (nonce(mPropertyName) == nonce) mCache.put(query, r);
        }
        return r;
    }

    public void clear() {
        synchronized (mCache) { mCache.clear(); }
    }

    public void disableLocal() {
        mDisabled = true;
        clear();
    }

    public final void invalidateCache() {
        invalidateCache(mPropertyName);
    }

    public static void invalidateCache(String name) {
        synchronized (sNonces) {
            Long n = sNonces.get(name);
            sNonces.put(name, n == null ? 1 : n + 1);
        }
    }

    private static long nonce(String name) {
        synchronized (sNonces) {
            Long n = sNonces.get(name);
            return n == null ? 0 : n;
        }
    }

    public String cacheName() { return mPropertyName; }
}

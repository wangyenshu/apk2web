package android.os;

import java.util.ArrayList;
import java.util.Objects;

/**
 * android.os.WorkSource, written for the runtime: the apps (uids, with optional package names) that work is done
 * for. The page is one app, so sources are what callers put in them; nothing attributes power use.
 */
public class WorkSource implements Parcelable {
    private final ArrayList<Integer> mUids = new ArrayList<>();
    private final ArrayList<String> mNames = new ArrayList<>();

    public WorkSource() {}

    public WorkSource(WorkSource orig) {
        if (orig != null) set(orig);
    }

    /** (hidden) a source for one uid */
    public WorkSource(int uid) { add(uid); }

    /** (hidden) a source for one uid and package */
    public WorkSource(int uid, String packageName) { add(uid, packageName); }

    /** (hidden) the number of uids */
    public int size() { return mUids.size(); }

    /** (hidden) the uid at the index */
    public int get(int index) { return mUids.get(index); }

    /** (hidden) the package name at the index, or null */
    public String getName(int index) { return mNames.get(index); }

    /** (hidden) whether there are no uids */
    public boolean isEmpty() { return mUids.isEmpty(); }

    private int indexOf(int uid, String name) {
        for (int i = 0; i < mUids.size(); i++) {
            if (mUids.get(i) == uid && Objects.equals(mNames.get(i), name)) return i;
        }
        return -1;
    }

    /** (hidden) adds a uid; false if it was there */
    public boolean add(int uid) { return add(uid, null); }

    /** (hidden) adds a uid and package; false if they were there */
    public boolean add(int uid, String name) {
        if (indexOf(uid, name) >= 0) return false;
        mUids.add(uid);
        mNames.add(name);
        return true;
    }

    public boolean add(WorkSource other) {
        boolean changed = false;
        if (other != null) for (int i = 0; i < other.mUids.size(); i++) changed |= add(other.mUids.get(i), other.mNames.get(i));
        return changed;
    }

    public void clear() {
        mUids.clear();
        mNames.clear();
    }

    /** whether other has different uids (and names) */
    public boolean diff(WorkSource other) {
        if (other == null) return !mUids.isEmpty();
        if (other.mUids.size() != mUids.size()) return true;
        for (int i = 0; i < mUids.size(); i++) if (other.indexOf(mUids.get(i), mNames.get(i)) < 0) return true;
        return false;
    }

    public boolean remove(WorkSource other) {
        boolean changed = false;
        if (other == null) return false;
        for (int i = 0; i < other.mUids.size(); i++) {
            int k = indexOf(other.mUids.get(i), other.mNames.get(i));
            if (k >= 0) {
                mUids.remove(k);
                mNames.remove(k);
                changed = true;
            }
        }
        return changed;
    }

    public void set(WorkSource other) {
        clear();
        if (other != null) {
            mUids.addAll(other.mUids);
            mNames.addAll(other.mNames);
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof WorkSource && !diff((WorkSource) o);
    }

    @Override
    public int hashCode() {
        int h = 0;
        for (int i = 0; i < mUids.size(); i++) h += mUids.get(i) * 31 + Objects.hashCode(mNames.get(i));
        return h;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("WorkSource{");
        for (int i = 0; i < mUids.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(mUids.get(i));
            if (mNames.get(i) != null) sb.append(' ').append(mNames.get(i));
        }
        return sb.append('}').toString();
    }

    @Override
    public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(mUids.size());
        for (int i = 0; i < mUids.size(); i++) {
            dest.writeInt(mUids.get(i));
            dest.writeString(mNames.get(i));
        }
    }

    public static final Parcelable.Creator<WorkSource> CREATOR = new Parcelable.Creator<WorkSource>() {
        @Override
        public WorkSource createFromParcel(Parcel in) {
            WorkSource w = new WorkSource();
            int n = in.readInt();
            for (int i = 0; i < n; i++) w.add(in.readInt(), in.readString());
            return w;
        }

        @Override
        public WorkSource[] newArray(int size) {
            return new WorkSource[size];
        }
    };
}

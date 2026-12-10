package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ParceledListSlice (hidden): a list of parcelables sent through a binder. AOSP sends a large list in slices over a
 * binder of its own; in one process the parcel carries the list itself.
 * @hide
 */
public class ParceledListSlice<T extends Parcelable> implements Parcelable {
    private final List<T> mList;
    private int mInlineCountLimit = Integer.MAX_VALUE;

    public ParceledListSlice(List<T> list) {
        mList = list;
    }

    public static <T extends Parcelable> ParceledListSlice<T> emptyList() {
        return new ParceledListSlice<T>(Collections.<T>emptyList());
    }

    public List<T> getList() {
        return mList;
    }

    public void setInlineCountLimit(int maxCount) {
        mInlineCountLimit = maxCount;
    }

    @Override
    public int describeContents() {
        int contents = 0;
        for (T item : mList) if (item != null) contents |= item.describeContents();
        return contents;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeValue(new ArrayList<Object>(mList));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static final Parcelable.ClassLoaderCreator<ParceledListSlice> CREATOR =
            new Parcelable.ClassLoaderCreator<ParceledListSlice>() {
        @Override
        public ParceledListSlice createFromParcel(Parcel in) {
            return new ParceledListSlice((List) in.readValue(null));
        }

        @Override
        public ParceledListSlice createFromParcel(Parcel in, ClassLoader loader) {
            return new ParceledListSlice((List) in.readValue(loader));
        }

        @Override
        public ParceledListSlice[] newArray(int size) {
            return new ParceledListSlice[size];
        }
    };
}

package android.widget;
import android.database.DataSetObserver;
import android.view.View;
import android.view.ViewGroup;
public interface Adapter {
  /** the options an autofill service may offer for the adapter's view, or null */
  default CharSequence[] getAutofillOptions() { return null; }
  int IGNORE_ITEM_VIEW_TYPE = -1, NO_SELECTION = Integer.MIN_VALUE;
  void registerDataSetObserver(DataSetObserver o);
  void unregisterDataSetObserver(DataSetObserver o);
  int getCount();
  Object getItem(int position);
  long getItemId(int position);
  boolean hasStableIds();
  View getView(int position, View convertView, ViewGroup parent);
  int getItemViewType(int position);
  int getViewTypeCount();
  boolean isEmpty();
}

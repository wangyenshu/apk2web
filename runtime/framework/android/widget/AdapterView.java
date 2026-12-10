package android.widget;

import android.content.Context;
import android.database.DataSetObserver;
import android.util.AttributeSet;
import android.view.ContextMenu;
import android.view.View;
import android.view.ViewGroup;

public abstract class AdapterView<T extends Adapter> extends ViewGroup {
  public static final int ITEM_VIEW_TYPE_IGNORE = -1, ITEM_VIEW_TYPE_HEADER_OR_FOOTER = -2, INVALID_POSITION = -1;
  public static final long INVALID_ROW_ID = Long.MIN_VALUE;
  public interface OnItemClickListener { void onItemClick(AdapterView<?> parent, View view, int position, long id); }
  public interface OnItemLongClickListener { boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id); }
  public interface OnItemSelectedListener { void onItemSelected(AdapterView<?> parent, View view, int position, long id); void onNothingSelected(AdapterView<?> parent); }
  public static class AdapterContextMenuInfo implements ContextMenu.ContextMenuInfo {
    public View targetView; public int position; public long id;
    public AdapterContextMenuInfo(View v, int p, long i) { targetView = v; position = p; id = i; }
  }
  int mFirstPosition;
  int mItemCount, mOldItemCount;
  boolean mDataChanged;
  int mSelectedPosition = INVALID_POSITION, mNextSelectedPosition = INVALID_POSITION;
  // (AOSP) keeping the selection, or the first visible row, across data changes; layout state
  int mSpecificTop, mSyncPosition, mSyncMode;
  long mSyncRowId = INVALID_ROW_ID, mSyncHeight;
  boolean mNeedSync;
  int mLayoutHeight;
  static final int SYNC_SELECTED_POSITION = 0, SYNC_FIRST_POSITION = 1, SYNC_MAX_DURATION_MILLIS = 100;
  boolean mInLayout, mBlockLayoutRequests;
  long mNextSelectedRowId = INVALID_ROW_ID, mSelectedRowId = INVALID_ROW_ID, mOldSelectedRowId = INVALID_ROW_ID;
  int mOldSelectedPosition = INVALID_POSITION;
  private SelectionNotifier mSelectionNotifier, mPendingSelectionNotifier;
  OnItemClickListener mOnItemClickListener;
  OnItemLongClickListener mOnItemLongClickListener;
  OnItemSelectedListener mOnItemSelectedListener;
  View mEmptyView;

  public AdapterView(Context c) { super(c); }
  public AdapterView(Context c, AttributeSet a) { super(c, a); }
  public AdapterView(Context c, AttributeSet a, int d) { super(c, a, d); }
  public AdapterView(Context c, AttributeSet a, int d, int r) { super(c, a, d, r); }
  public void setOnItemClickListener(OnItemClickListener l) { mOnItemClickListener = l; }
  public final OnItemClickListener getOnItemClickListener() { return mOnItemClickListener; }
  public boolean performItemClick(View view, int position, long id) {
    if (mOnItemClickListener != null) { playSoundEffect(0); mOnItemClickListener.onItemClick(this, view, position, id); return true; }
    return false;
  }
  public void setOnItemLongClickListener(OnItemLongClickListener l) { if (!isLongClickable()) setLongClickable(true); mOnItemLongClickListener = l; }
  public final OnItemLongClickListener getOnItemLongClickListener() { return mOnItemLongClickListener; }
  public void setOnItemSelectedListener(OnItemSelectedListener l) { mOnItemSelectedListener = l; }
  public final OnItemSelectedListener getOnItemSelectedListener() { return mOnItemSelectedListener; }
  public abstract T getAdapter();
  public abstract void setAdapter(T adapter);
  public abstract View getSelectedView();
  public abstract void setSelection(int position);
  @Override public void addView(View child) { throw new UnsupportedOperationException("addView(View) is not supported in AdapterView"); }
  @Override public void addView(View child, int index) { throw new UnsupportedOperationException("addView(View, int) is not supported in AdapterView"); }
  @Override public void addView(View child, LayoutParams params) { throw new UnsupportedOperationException("addView(View, LayoutParams) is not supported in AdapterView"); }
  @Override public void addView(View child, int index, LayoutParams params) { throw new UnsupportedOperationException("addView(View, int, LayoutParams) is not supported in AdapterView"); }
  @Override public void removeView(View child) { throw new UnsupportedOperationException("removeView(View) is not supported in AdapterView"); }
  @Override public void removeViewAt(int index) { throw new UnsupportedOperationException("removeViewAt(int) is not supported in AdapterView"); }
  @Override public void removeAllViews() { throw new UnsupportedOperationException("removeAllViews() is not supported in AdapterView"); }
  @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { mLayoutHeight = getHeight(); }
  @Override protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    removeCallbacks(mSelectionNotifier);
  }
  @Override protected boolean canAnimate() { return super.canAnimate() && mItemCount > 0; }

  // ---- (AOSP) selection: the listener hears of a change after layout settles
  private class SelectionNotifier implements Runnable {
    public void run() {
      mPendingSelectionNotifier = null;
      if (mDataChanged && isAttachedToWindow() && getRootView().isLayoutRequested()) {   // the window lays out first
        if (getAdapter() != null) mPendingSelectionNotifier = this;   // after the next layout
      } else {
        fireOnSelected();
      }
    }
  }
  void selectionChanged() {
    mPendingSelectionNotifier = null;
    if (mOnItemSelectedListener == null) return;
    if (mInLayout || mBlockLayoutRequests) {
      if (mSelectionNotifier == null) mSelectionNotifier = new SelectionNotifier();
      else removeCallbacks(mSelectionNotifier);
      post(mSelectionNotifier);
    } else {
      fireOnSelected();
    }
  }
  private void fireOnSelected() {
    if (mOnItemSelectedListener == null) return;
    int selection = getSelectedItemPosition();
    if (selection >= 0) mOnItemSelectedListener.onItemSelected(this, getSelectedView(), selection, getAdapter().getItemId(selection));
    else mOnItemSelectedListener.onNothingSelected(this);
  }
  void checkSelectionChanged() {
    if (mSelectedPosition != mOldSelectedPosition || mSelectedRowId != mOldSelectedRowId) {
      selectionChanged();
      mOldSelectedPosition = mSelectedPosition;
      mOldSelectedRowId = mSelectedRowId;
    }
    if (mPendingSelectionNotifier != null) mPendingSelectionNotifier.run();
  }
  boolean isInFilterMode() { return false; }
  /** an empty adapter's view takes no focus, and shows the empty view */
  void checkFocus() {
    T adapter = getAdapter();
    boolean empty = adapter == null || adapter.getCount() == 0;
    boolean focusable = !empty || isInFilterMode();
    super.setFocusableInTouchMode(focusable && mDesiredFocusableInTouchMode);
    super.setFocusable(focusable ? mDesiredFocusable : NOT_FOCUSABLE);
    if (mEmptyView != null) updateEmptyStatus();
  }
  private int mDesiredFocusable = FOCUSABLE_AUTO;
  private boolean mDesiredFocusableInTouchMode;
  /** what the app asked for: checkFocus restores it once the adapter has items */
  @Override public void setFocusable(int focusable) {
    mDesiredFocusable = focusable;
    if ((focusable & (FOCUSABLE_AUTO | FOCUSABLE)) == 0) mDesiredFocusableInTouchMode = false;
    super.setFocusable(focusable);
  }
  @Override public void setFocusableInTouchMode(boolean focusable) {
    mDesiredFocusableInTouchMode = focusable;
    if (focusable) mDesiredFocusable = FOCUSABLE;
    super.setFocusableInTouchMode(focusable);
  }
  void handleDataChanged() {
    int count = mItemCount;
    boolean found = false;
    if (count > 0) {
      int newPos;
      if (mNeedSync) {
        mNeedSync = false;
        newPos = findSyncPosition();
        if (newPos >= 0 && lookForSelectablePosition(newPos, true) == newPos) {
          setNextSelectedPositionInt(newPos);
          found = true;
        }
      }
      if (!found) {
        newPos = getSelectedItemPosition();
        if (newPos >= count) newPos = count - 1;
        if (newPos < 0) newPos = 0;
        int selectablePos = lookForSelectablePosition(newPos, true);
        if (selectablePos < 0) selectablePos = lookForSelectablePosition(newPos, false);
        if (selectablePos >= 0) {
          setNextSelectedPositionInt(selectablePos);
          checkSelectionChanged();
          found = true;
        }
      }
    }
    if (!found) {
      mSelectedPosition = INVALID_POSITION;
      mSelectedRowId = INVALID_ROW_ID;
      mNextSelectedPosition = INVALID_POSITION;
      mNextSelectedRowId = INVALID_ROW_ID;
      mNeedSync = false;
      checkSelectionChanged();
    }
  }
  /** the row with the remembered id: searched from where it was, alternately up and down (for at most 100 ms) */
  int findSyncPosition() {
    int count = mItemCount;
    if (count == 0) return INVALID_POSITION;
    long idToMatch = mSyncRowId;
    if (idToMatch == INVALID_ROW_ID) return INVALID_POSITION;
    int seed = Math.min(count - 1, Math.max(0, mSyncPosition));
    long endTime = android.os.SystemClock.uptimeMillis() + SYNC_MAX_DURATION_MILLIS;
    int first = seed, last = seed;
    boolean next = false;
    T adapter = getAdapter();
    if (adapter == null) return INVALID_POSITION;
    while (android.os.SystemClock.uptimeMillis() <= endTime) {
      if (adapter.getItemId(seed) == idToMatch) return seed;
      boolean hitLast = last == count - 1, hitFirst = first == 0;
      if (hitLast && hitFirst) break;
      if (hitFirst || (next && !hitLast)) { seed = ++last; next = false; }
      else if (hitLast || (!next && !hitFirst)) { seed = --first; next = true; }
    }
    return INVALID_POSITION;
  }
  int lookForSelectablePosition(int position, boolean lookDown) { return position; }
  void setSelectedPositionInt(int position) {
    mSelectedPosition = position;
    mSelectedRowId = getItemIdAtPosition(position);
  }
  void setNextSelectedPositionInt(int position) {
    mNextSelectedPosition = position;
    mNextSelectedRowId = getItemIdAtPosition(position);
    if (mNeedSync && mSyncMode == SYNC_SELECTED_POSITION && position >= 0) {
      mSyncPosition = position;
      mSyncRowId = mNextSelectedRowId;
    }
  }
  void rememberSyncState() {
    if (getChildCount() <= 0) return;
    mNeedSync = true;
    mSyncHeight = mLayoutHeight;
    if (mSelectedPosition >= 0) {
      View v = getChildAt(mSelectedPosition - mFirstPosition);
      mSyncRowId = mNextSelectedRowId;
      mSyncPosition = mNextSelectedPosition;
      if (v != null) mSpecificTop = v.getTop();
      mSyncMode = SYNC_SELECTED_POSITION;
    } else {
      View v = getChildAt(0);
      T adapter = getAdapter();
      mSyncRowId = mFirstPosition >= 0 && mFirstPosition < adapter.getCount() ? adapter.getItemId(mFirstPosition) : NO_ID;
      mSyncPosition = mFirstPosition;
      if (v != null) mSpecificTop = v.getTop();
      mSyncMode = SYNC_FIRST_POSITION;
    }
  }
  public int getSelectedItemPosition() { return mNextSelectedPosition; }
  public long getSelectedItemId() { return mNextSelectedPosition < 0 || getAdapter() == null ? INVALID_ROW_ID : getAdapter().getItemId(mNextSelectedPosition); }
  public Object getSelectedItem() { T a = getAdapter(); int s = getSelectedItemPosition(); return a != null && a.getCount() > 0 && s >= 0 ? a.getItem(s) : null; }
  public int getCount() { return mItemCount; }
  public int getPositionForView(View view) {
    View listItem = view;
    try {
      View v;
      while (!(v = (View) listItem.getParent()).equals(this)) listItem = v;
    } catch (ClassCastException e) { return INVALID_POSITION; } catch (NullPointerException e) { return INVALID_POSITION; }
    final int childCount = getChildCount();
    for (int i = 0; i < childCount; i++) if (getChildAt(i).equals(listItem)) return mFirstPosition + i;
    return INVALID_POSITION;
  }
  public int getFirstVisiblePosition() { return mFirstPosition; }
  public int getLastVisiblePosition() { return mFirstPosition + getChildCount() - 1; }
  public void setEmptyView(View v) { mEmptyView = v; updateEmptyStatus(); }
  public View getEmptyView() { return mEmptyView; }
  void updateEmptyStatus() {
    T a = getAdapter();
    boolean empty = a == null || a.isEmpty();
    if (mEmptyView != null) { mEmptyView.setVisibility(empty ? VISIBLE : GONE); setVisibility(empty ? GONE : VISIBLE); }
  }
  public Object getItemAtPosition(int p) { T a = getAdapter(); return a == null || p < 0 ? null : a.getItem(p); }
  public long getItemIdAtPosition(int p) { T a = getAdapter(); return a == null || p < 0 ? INVALID_ROW_ID : a.getItemId(p); }
  @Override public void setOnClickListener(OnClickListener l) { throw new RuntimeException("Don't call setOnClickListener for an AdapterView. You probably want setOnItemClickListener instead"); }
  class AdapterDataSetObserver extends DataSetObserver {
    @Override public void onChanged() {
      mDataChanged = true;
      mOldItemCount = mItemCount;
      mItemCount = getAdapter().getCount();
      requestLayout();
      invalidate();
      updateEmptyStatus();
    }
    @Override public void onInvalidated() {
      mDataChanged = true;
      mOldItemCount = mItemCount;
      mItemCount = 0;
      requestLayout();
      updateEmptyStatus();
    }
  }
}

package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import java.util.Calendar;

/** A calendar: here a DatePicker's spinners holding the selected date. */
public class CalendarView extends FrameLayout {
  public interface OnDateChangeListener { void onSelectedDayChange(CalendarView view, int year, int month, int dayOfMonth); }
  private final DatePicker mPicker;
  private OnDateChangeListener mListener;
  public CalendarView(Context c) { this(c, null); }
  public CalendarView(Context c, AttributeSet a) { this(c, a, 0); }
  public CalendarView(Context c, AttributeSet a, int d) { this(c, a, d, 0); }
  public CalendarView(Context c, AttributeSet a, int d, int r) {
    super(c, a, d);
    mPicker = new DatePicker(c);
    mPicker.setOnDateChangedListener((v, y, m, day) -> { if (mListener != null) mListener.onSelectedDayChange(this, y, m, day); });
    addView(mPicker);
  }
  public void setOnDateChangeListener(OnDateChangeListener l) { mListener = l; }
  public long getDate() { Calendar c = Calendar.getInstance(); c.clear(); c.set(mPicker.getYear(), mPicker.getMonth(), mPicker.getDayOfMonth()); return c.getTimeInMillis(); }
  public void setDate(long date) { setDate(date, false, false); }
  public void setDate(long date, boolean animate, boolean center) { Calendar c = Calendar.getInstance(); c.setTimeInMillis(date); mPicker.updateDate(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)); }
  public long getMinDate() { return mPicker.getMinDate(); }
  public void setMinDate(long t) { mPicker.setMinDate(t); }
  public long getMaxDate() { return mPicker.getMaxDate(); }
  public void setMaxDate(long t) { mPicker.setMaxDate(t); }
  public void setFirstDayOfWeek(int d) { mPicker.setFirstDayOfWeek(d); }
  public int getFirstDayOfWeek() { return mPicker.getFirstDayOfWeek(); }
  // the legacy calendar's styling: kept and returned (the material calendar, which this is, draws with its theme)
  private boolean mShowWeekNumber;
  private int mShownWeekCount = 6, mSelectedWeekBackgroundColor, mFocusedMonthDateColor, mUnfocusedMonthDateColor, mWeekSeparatorLineColor,
      mWeekNumberColor, mWeekDayTextAppearance = android.R.style.TextAppearance_Small, mDateTextAppearance = android.R.style.TextAppearance_Small;
  private android.graphics.drawable.Drawable mSelectedDateVerticalBar;
  public void setShowWeekNumber(boolean show) { mShowWeekNumber = show; }
  public boolean getShowWeekNumber() { return mShowWeekNumber; }
  public void setShownWeekCount(int count) { mShownWeekCount = count; }
  public int getShownWeekCount() { return mShownWeekCount; }
  public void setSelectedWeekBackgroundColor(int color) { mSelectedWeekBackgroundColor = color; }
  public int getSelectedWeekBackgroundColor() { return mSelectedWeekBackgroundColor; }
  public void setFocusedMonthDateColor(int color) { mFocusedMonthDateColor = color; }
  public int getFocusedMonthDateColor() { return mFocusedMonthDateColor; }
  public void setUnfocusedMonthDateColor(int color) { mUnfocusedMonthDateColor = color; }
  public int getUnfocusedMonthDateColor() { return mUnfocusedMonthDateColor; }
  public void setWeekNumberColor(int color) { mWeekNumberColor = color; }
  public int getWeekNumberColor() { return mWeekNumberColor; }
  public void setWeekSeparatorLineColor(int color) { mWeekSeparatorLineColor = color; }
  public int getWeekSeparatorLineColor() { return mWeekSeparatorLineColor; }
  public void setSelectedDateVerticalBar(int resourceId) { setSelectedDateVerticalBar(getContext().getDrawable(resourceId)); }
  public void setSelectedDateVerticalBar(android.graphics.drawable.Drawable drawable) { mSelectedDateVerticalBar = drawable; }
  public android.graphics.drawable.Drawable getSelectedDateVerticalBar() { return mSelectedDateVerticalBar; }
  public void setWeekDayTextAppearance(int resourceId) { mWeekDayTextAppearance = resourceId; }
  public int getWeekDayTextAppearance() { return mWeekDayTextAppearance; }
  public void setDateTextAppearance(int resourceId) { mDateTextAppearance = resourceId; }
  public int getDateTextAppearance() { return mDateTextAppearance; }
}

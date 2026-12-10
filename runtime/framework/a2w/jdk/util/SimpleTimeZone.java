package a2w.jdk.util;

import java.util.Date;

/**
 * java.util.SimpleTimeZone (TeaVM has none): a time zone with a raw offset and one rule each for the start and the
 * end of daylight time, in Gregorian years. The rules are kept and evaluated by android.icu.util.SimpleTimeZone,
 * which has java.util's rule syntax (day-of-month, day-of-week-in-month and day-of-week on or after/before modes,
 * wall, standard or UTC times).
 */
public class SimpleTimeZone extends java.util.TimeZone {
    public static final int WALL_TIME = 0;
    public static final int STANDARD_TIME = 1;
    public static final int UTC_TIME = 2;

    private android.icu.util.SimpleTimeZone zone;

    public SimpleTimeZone(int rawOffset, String ID) {
        zone = new android.icu.util.SimpleTimeZone(rawOffset, ID);
        setID(ID);
    }

    public SimpleTimeZone(int rawOffset, String ID, int startMonth, int startDay, int startDayOfWeek, int startTime,
            int endMonth, int endDay, int endDayOfWeek, int endTime) {
        this(rawOffset, ID, startMonth, startDay, startDayOfWeek, startTime, WALL_TIME, endMonth, endDay, endDayOfWeek,
            endTime, WALL_TIME, 3600000);
    }

    public SimpleTimeZone(int rawOffset, String ID, int startMonth, int startDay, int startDayOfWeek, int startTime,
            int endMonth, int endDay, int endDayOfWeek, int endTime, int dstSavings) {
        this(rawOffset, ID, startMonth, startDay, startDayOfWeek, startTime, WALL_TIME, endMonth, endDay, endDayOfWeek,
            endTime, WALL_TIME, dstSavings);
    }

    public SimpleTimeZone(int rawOffset, String ID, int startMonth, int startDay, int startDayOfWeek, int startTime,
            int startTimeMode, int endMonth, int endDay, int endDayOfWeek, int endTime, int endTimeMode, int dstSavings) {
        zone = new android.icu.util.SimpleTimeZone(rawOffset, ID, startMonth, startDay, startDayOfWeek, startTime,
            startTimeMode, endMonth, endDay, endDayOfWeek, endTime, endTimeMode, dstSavings);
        setID(ID);
    }

    @Override
    public void setID(String ID) {
        super.setID(ID);
        if (zone != null && !zone.getID().equals(ID)) zone.setID(ID);
    }

    public void setStartYear(int year) { zone.setStartYear(year); }

    public void setStartRule(int startMonth, int startDay, int startDayOfWeek, int startTime) {
        zone.setStartRule(startMonth, startDay, startDayOfWeek, startTime);
    }

    public void setStartRule(int startMonth, int startDay, int startTime) {
        zone.setStartRule(startMonth, startDay, startTime);
    }

    public void setStartRule(int startMonth, int startDay, int startDayOfWeek, int startTime, boolean after) {
        zone.setStartRule(startMonth, startDay, startDayOfWeek, startTime, after);
    }

    public void setEndRule(int endMonth, int endDay, int endDayOfWeek, int endTime) {
        zone.setEndRule(endMonth, endDay, endDayOfWeek, endTime);
    }

    public void setEndRule(int endMonth, int endDay, int endTime) {
        zone.setEndRule(endMonth, endDay, endTime);
    }

    public void setEndRule(int endMonth, int endDay, int endDayOfWeek, int endTime, boolean after) {
        zone.setEndRule(endMonth, endDay, endDayOfWeek, endTime, after);
    }

    @Override
    public int getOffset(long date) { return zone.getOffset(date); }

    @Override
    public int getOffset(int era, int year, int month, int day, int dayOfWeek, int millis) {
        return zone.getOffset(era, year, month, day, dayOfWeek, millis);
    }

    @Override public int getRawOffset() { return zone.getRawOffset(); }
    @Override public void setRawOffset(int offsetMillis) { zone.setRawOffset(offsetMillis); }
    public void setDSTSavings(int millisSavedDuringDST) { zone.setDSTSavings(millisSavedDuringDST); }
    @Override public int getDSTSavings() { return zone.getDSTSavings(); }
    @Override public boolean useDaylightTime() { return zone.useDaylightTime(); }
    @Override public boolean observesDaylightTime() { return useDaylightTime(); }
    @Override public boolean inDaylightTime(Date date) { return zone.inDaylightTime(date); }

    @Override
    public Object clone() {
        SimpleTimeZone c = (SimpleTimeZone) super.clone();
        c.zone = (android.icu.util.SimpleTimeZone) zone.clone();
        return c;
    }

    @Override
    public int hashCode() { return zone.hashCode(); }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof SimpleTimeZone && getID().equals(((SimpleTimeZone) obj).getID()) && hasSameRules((SimpleTimeZone) obj);
    }

    @Override
    public boolean hasSameRules(java.util.TimeZone other) {
        return other instanceof SimpleTimeZone && zone.hasSameRules(((SimpleTimeZone) other).zone);
    }

    @Override
    public String toString() {
        return getClass().getName() + "[id=" + getID() + ",offset=" + getRawOffset() + ",dstSavings=" + getDSTSavings()
            + ",useDaylight=" + useDaylightTime() + "]";
    }
}

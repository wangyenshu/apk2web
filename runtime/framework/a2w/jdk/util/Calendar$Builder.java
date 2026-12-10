package a2w.jdk.util;

import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * java.util.Calendar.Builder (TeaVM has none), as Android's libcore has it: an instant, or fields set in order (later
 * ones winning in the calendar's resolution), with the calendar types "gregory" (also "gregorian") and "iso8601".
 */
public class Calendar$Builder {
    private static final int NFIELDS = Calendar.FIELD_COUNT + 1; // + WEEK_YEAR
    private static final int WEEK_YEAR = Calendar.FIELD_COUNT;
    private static final int MINIMUM_USER_STAMP = 2;
    private long instant;
    // fields[0..NFIELDS-1]: the stamp of each field, fields[NFIELDS + i]: its value
    private int[] fields;
    private int nextStamp;
    private int maxFieldIndex;
    private String type;
    private TimeZone zone;
    private boolean lenient = true;
    private Locale locale;
    private int firstDayOfWeek, minimalDaysInFirstWeek;

    public Calendar$Builder() {}

    public Calendar$Builder setInstant(long instant) {
        if (fields != null) throw new IllegalStateException();
        this.instant = instant;
        nextStamp = 1; // COMPUTED
        return this;
    }

    public Calendar$Builder setInstant(Date instant) {
        return setInstant(instant.getTime()); // NPE if instant == null
    }

    public Calendar$Builder set(int field, int value) {
        if (field < 0 || field >= Calendar.FIELD_COUNT) throw new IllegalArgumentException("field is invalid");
        if (isInstantSet()) throw new IllegalStateException("instant has been set");
        allocateFields();
        internalSet(field, value);
        return this;
    }

    public Calendar$Builder setFields(int... fieldValuePairs) {
        int len = fieldValuePairs.length;
        if ((len % 2) != 0) throw new IllegalArgumentException();
        if (isInstantSet()) throw new IllegalStateException("instant has been set");
        if ((nextStamp + len / 2) < 0) throw new IllegalStateException("stamp counter overflow");
        allocateFields();
        for (int i = 0; i < len; ) {
            int field = fieldValuePairs[i++];
            if (field < 0 || field >= Calendar.FIELD_COUNT) throw new IllegalArgumentException("field is invalid");
            internalSet(field, fieldValuePairs[i++]);
        }
        return this;
    }

    public Calendar$Builder setDate(int year, int month, int dayOfMonth) {
        return setFields(Calendar.YEAR, year, Calendar.MONTH, month, Calendar.DAY_OF_MONTH, dayOfMonth);
    }

    public Calendar$Builder setTimeOfDay(int hourOfDay, int minute, int second) {
        return setTimeOfDay(hourOfDay, minute, second, 0);
    }

    public Calendar$Builder setTimeOfDay(int hourOfDay, int minute, int second, int millis) {
        return setFields(Calendar.HOUR_OF_DAY, hourOfDay, Calendar.MINUTE, minute, Calendar.SECOND, second,
            Calendar.MILLISECOND, millis);
    }

    public Calendar$Builder setWeekDate(int weekYear, int weekOfYear, int dayOfWeek) {
        allocateFields();
        internalSet(WEEK_YEAR, weekYear);
        internalSet(Calendar.WEEK_OF_YEAR, weekOfYear);
        internalSet(Calendar.DAY_OF_WEEK, dayOfWeek);
        return this;
    }

    public Calendar$Builder setTimeZone(TimeZone zone) {
        if (zone == null) throw new NullPointerException();
        this.zone = zone;
        return this;
    }

    public Calendar$Builder setLenient(boolean lenient) {
        this.lenient = lenient;
        return this;
    }

    public Calendar$Builder setCalendarType(String type) {
        if (type.equals("gregorian")) type = "gregory"; // NPE if type == null
        if (!type.equals("gregory") && !type.equals("iso8601")) {
            throw new IllegalArgumentException("unknown calendar type: " + type);
        }
        if (this.type != null && !this.type.equals(type)) throw new IllegalStateException("calendar type override");
        this.type = type;
        return this;
    }

    public Calendar$Builder setLocale(Locale locale) {
        if (locale == null) throw new NullPointerException();
        this.locale = locale;
        return this;
    }

    public Calendar$Builder setWeekDefinition(int firstDayOfWeek, int minimalDaysInFirstWeek) {
        if (!isValidWeekParameter(firstDayOfWeek) || !isValidWeekParameter(minimalDaysInFirstWeek)) {
            throw new IllegalArgumentException();
        }
        this.firstDayOfWeek = firstDayOfWeek;
        this.minimalDaysInFirstWeek = minimalDaysInFirstWeek;
        return this;
    }

    public Calendar build() {
        Locale loc = locale == null ? Locale.getDefault() : locale;
        TimeZone tz = zone == null ? TimeZone.getDefault() : zone;
        String t = type == null ? "gregory" : type;
        GregorianCalendar cal = new GregorianCalendar(tz, loc);
        if (t.equals("iso8601")) {
            cal.setGregorianChange(new Date(Long.MIN_VALUE));
            setWeekDefinition(Calendar.MONDAY, 4);
        }
        cal.clear();
        cal.setLenient(lenient);
        if (firstDayOfWeek != 0) {
            cal.setFirstDayOfWeek(firstDayOfWeek);
            cal.setMinimalDaysInFirstWeek(minimalDaysInFirstWeek);
        }
        if (isInstantSet()) {
            cal.setTimeInMillis(instant);
            cal.get(Calendar.ERA);
            return cal;
        }
        if (fields != null) {
            boolean weekDate = isSet(WEEK_YEAR) && fields[WEEK_YEAR] > fields[Calendar.YEAR];
            for (int stamp = MINIMUM_USER_STAMP; stamp < nextStamp; stamp++) {
                for (int index = 0; index <= maxFieldIndex && index < Calendar.FIELD_COUNT; index++) {
                    if (fields[index] == stamp) {
                        cal.set(index, fields[NFIELDS + index]);
                        break;
                    }
                }
            }
            if (weekDate) {
                int weekOfYear = isSet(Calendar.WEEK_OF_YEAR) ? fields[NFIELDS + Calendar.WEEK_OF_YEAR] : 1;
                int dayOfWeek = isSet(Calendar.DAY_OF_WEEK) ? fields[NFIELDS + Calendar.DAY_OF_WEEK] : cal.getFirstDayOfWeek();
                setWeekDate(cal, fields[NFIELDS + WEEK_YEAR], weekOfYear, dayOfWeek);
            }
            cal.get(Calendar.ERA);
        }
        return cal;
    }

    /** Calendar.setWeekDate, which TeaVM's GregorianCalendar lacks: the day of the week-numbering year's week. */
    private static void setWeekDate(GregorianCalendar cal, int weekYear, int weekOfYear, int dayOfWeek) {
        if (dayOfWeek < Calendar.SUNDAY || dayOfWeek > Calendar.SATURDAY) {
            throw new IllegalArgumentException("invalid dayOfWeek: " + dayOfWeek);
        }
        int first = cal.getFirstDayOfWeek(), minDays = cal.getMinimalDaysInFirstWeek();
        GregorianCalendar jan1 = (GregorianCalendar) cal.clone();
        jan1.clear();
        jan1.setLenient(true);
        jan1.set(weekYear, Calendar.JANUARY, 1);
        int offset = (jan1.get(Calendar.DAY_OF_WEEK) - first + 7) % 7; // days of the week before 1 January
        int week1Start = 1 - offset;
        if (7 - offset < minDays) week1Start += 7;
        int day = week1Start + (weekOfYear - 1) * 7 + (dayOfWeek - first + 7) % 7;
        if (!cal.isLenient()) {
            int weeks = weeksInWeekYear(cal, weekYear);
            if (weekOfYear < 1 || weekOfYear > weeks) throw new IllegalArgumentException("invalid weekOfYear: " + weekOfYear);
        }
        boolean lenient = cal.isLenient();
        cal.setLenient(true);
        cal.set(Calendar.YEAR, weekYear);
        cal.set(Calendar.MONTH, Calendar.JANUARY);
        cal.set(Calendar.DAY_OF_MONTH, day);
        cal.get(Calendar.ERA);
        cal.setLenient(lenient);
    }

    private static int weeksInWeekYear(GregorianCalendar cal, int weekYear) {
        GregorianCalendar g = (GregorianCalendar) cal.clone();
        g.clear();
        g.setLenient(true);
        g.set(weekYear, Calendar.DECEMBER, 31);
        int w = g.get(Calendar.WEEK_OF_YEAR);
        if (w == 1) {
            g.add(Calendar.DAY_OF_MONTH, -7);
            w = g.get(Calendar.WEEK_OF_YEAR);
        }
        return w;
    }

    private void allocateFields() {
        if (fields == null) {
            fields = new int[NFIELDS * 2];
            nextStamp = MINIMUM_USER_STAMP;
            maxFieldIndex = -1;
        }
    }

    private void internalSet(int field, int value) {
        fields[field] = nextStamp++;
        if (nextStamp < 0) throw new IllegalStateException("stamp counter overflow");
        fields[NFIELDS + field] = value;
        if (field > maxFieldIndex && field < WEEK_YEAR) maxFieldIndex = field;
    }

    private boolean isInstantSet() {
        return nextStamp == 1;
    }

    private boolean isSet(int index) {
        return fields != null && fields[index] > 0;
    }

    private static boolean isValidWeekParameter(int value) {
        return value > 0 && value <= 7;
    }
}

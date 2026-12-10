package a2w.jdk.sql;

/** java.sql.Time (TeaVM has none): a time of day on 1 January 1970, as SQL's TIME. */
public class Time extends java.util.Date {
    @Deprecated
    @SuppressWarnings("deprecation")
    public Time(int hour, int minute, int second) {
        // (through a plain Date: TeaVM's constructor calls the setters this class refuses)
        super(new java.util.Date(70, 0, 1, hour, minute, second).getTime());
    }

    public Time(long time) {
        super(time);
    }

    @Override
    public void setTime(long time) {
        super.setTime(time);
    }

    public static Time valueOf(String s) {
        if (s == null) throw new IllegalArgumentException();
        int first = s.indexOf(':'), second = s.indexOf(':', first + 1);
        if (first <= 0 || second <= first + 1 || second >= s.length() - 1) throw new IllegalArgumentException();
        try {
            int hour = Integer.parseInt(s.substring(0, first));
            int minute = Integer.parseInt(s.substring(first + 1, second));
            int second2 = Integer.parseInt(s.substring(second + 1));
            return new Time(hour, minute, second2);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(e.getMessage());
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public String toString() {
        return String.format("%02d:%02d:%02d", getHours(), getMinutes(), getSeconds());
    }

    @Deprecated @Override public int getYear() { throw new IllegalArgumentException(); }
    @Deprecated @Override public int getMonth() { throw new IllegalArgumentException(); }
    @Deprecated @Override public int getDay() { throw new IllegalArgumentException(); }
    @Deprecated @Override public int getDate() { throw new IllegalArgumentException(); }
    @Deprecated @Override public void setYear(int i) { throw new IllegalArgumentException(); }
    @Deprecated @Override public void setMonth(int i) { throw new IllegalArgumentException(); }
    @Deprecated @Override public void setDate(int i) { throw new IllegalArgumentException(); }
}

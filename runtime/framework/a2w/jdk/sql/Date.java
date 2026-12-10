package a2w.jdk.sql;

/** java.sql.Date (TeaVM has none): a date without a time of day, as SQL's DATE. */
public class Date extends java.util.Date {
    @Deprecated
    @SuppressWarnings("deprecation")
    public Date(int year, int month, int day) {
        // (through a plain Date: TeaVM's constructor calls the setters this class refuses)
        super(new java.util.Date(year, month, day).getTime());
    }

    public Date(long date) {
        super(date);
    }

    @Override
    public void setTime(long date) {
        super.setTime(date);
    }

    public static Date valueOf(String s) {
        if (s == null) throw new IllegalArgumentException();
        int first = s.indexOf('-'), second = s.indexOf('-', first + 1);
        if (first != 4 || second < 0 || second - first < 2 || second - first > 3 || s.length() - second < 2 || s.length() - second > 3) {
            throw new IllegalArgumentException();
        }
        try {
            int year = Integer.parseInt(s.substring(0, first));
            int month = Integer.parseInt(s.substring(first + 1, second));
            int day = Integer.parseInt(s.substring(second + 1));
            if (month < 1 || month > 12 || day < 1 || day > 31) throw new IllegalArgumentException();
            return new Date(year - 1900, month - 1, day);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(e.getMessage());
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public String toString() {
        return String.format("%04d-%02d-%02d", getYear() + 1900, getMonth() + 1, getDate());
    }

    @Deprecated @Override public int getHours() { throw new IllegalArgumentException(); }
    @Deprecated @Override public int getMinutes() { throw new IllegalArgumentException(); }
    @Deprecated @Override public int getSeconds() { throw new IllegalArgumentException(); }
    @Deprecated @Override public void setHours(int i) { throw new IllegalArgumentException(); }
    @Deprecated @Override public void setMinutes(int i) { throw new IllegalArgumentException(); }
    @Deprecated @Override public void setSeconds(int i) { throw new IllegalArgumentException(); }
}

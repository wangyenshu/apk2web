package a2w.jdk.sql;

/** java.sql.Timestamp (TeaVM has none): a date and time with nanoseconds, as SQL's TIMESTAMP. */
public class Timestamp extends java.util.Date {
    private int nanos;

    @Deprecated
    public Timestamp(int year, int month, int date, int hour, int minute, int second, int nano) {
        super(new java.util.Date(year, month, date, hour, minute, second).getTime());
        if (nano > 999999999 || nano < 0) throw new IllegalArgumentException("nanos > 999999999 or < 0");
        nanos = nano;
    }

    public Timestamp(long time) {
        super((time / 1000) * 1000);
        nanos = (int) ((time % 1000) * 1000000);
        if (nanos < 0) {
            nanos = 1000000000 + nanos;
            super.setTime(((time / 1000) - 1) * 1000);
        }
    }

    @Override
    public void setTime(long time) {
        super.setTime((time / 1000) * 1000);
        nanos = (int) ((time % 1000) * 1000000);
        if (nanos < 0) {
            nanos = 1000000000 + nanos;
            super.setTime(((time / 1000) - 1) * 1000);
        }
    }

    @Override
    public long getTime() {
        long time = super.getTime();
        return time + (nanos / 1000000);
    }

    public static Timestamp valueOf(String s) {
        if (s == null) throw new IllegalArgumentException("null string");
        s = s.trim();
        int space = s.indexOf(' ');
        if (space < 0) throw new IllegalArgumentException("Timestamp format must be yyyy-mm-dd hh:mm:ss[.fffffffff]");
        Date d = Date.valueOf(s.substring(0, space));
        String t = s.substring(space + 1);
        int dot = t.indexOf('.');
        Time tm = Time.valueOf(dot < 0 ? t : t.substring(0, dot));
        int nano = 0;
        if (dot >= 0) {
            String f = t.substring(dot + 1);
            if (f.isEmpty() || f.length() > 9) throw new IllegalArgumentException("Timestamp format must be yyyy-mm-dd hh:mm:ss[.fffffffff]");
            try {
                nano = Integer.parseInt((f + "000000000").substring(0, 9));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Timestamp format must be yyyy-mm-dd hh:mm:ss[.fffffffff]");
            }
        }
        @SuppressWarnings("deprecation")
        Timestamp ts = new Timestamp(d.getYear(), d.getMonth(), d.getDate(), tm.getHours(), tm.getMinutes(), tm.getSeconds(), nano);
        return ts;
    }

    @Override
    @SuppressWarnings("deprecation")
    public String toString() {
        String n;
        if (nanos == 0) {
            n = "0";
        } else {
            n = String.format("%09d", nanos);
            int end = n.length();
            while (end > 1 && n.charAt(end - 1) == '0') end--;
            n = n.substring(0, end);
        }
        return String.format("%04d-%02d-%02d %02d:%02d:%02d.", getYear() + 1900, getMonth() + 1, getDate(), getHours(),
            getMinutes(), getSeconds()) + n;
    }

    public int getNanos() { return nanos; }

    public void setNanos(int n) {
        if (n > 999999999 || n < 0) throw new IllegalArgumentException("nanos > 999999999 or < 0");
        nanos = n;
    }

    public boolean equals(Timestamp ts) {
        return ts != null && super.equals(ts) && nanos == ts.nanos;
    }

    @Override
    public boolean equals(Object ts) {
        return ts instanceof Timestamp && equals((Timestamp) ts);
    }

    public boolean before(Timestamp ts) { return compareTo(ts) < 0; }
    public boolean after(Timestamp ts) { return compareTo(ts) > 0; }

    public int compareTo(Timestamp ts) {
        long thisTime = super.getTime(), anotherTime = ts.superTime();
        int i = Long.compare(thisTime, anotherTime);
        if (i == 0) i = Integer.compare(nanos, ts.nanos);
        return i;
    }

    private long superTime() { return super.getTime(); }

    @Override
    public int compareTo(java.util.Date o) {
        if (o instanceof Timestamp) return compareTo((Timestamp) o);
        return compareTo(new Timestamp(o.getTime()));
    }

    @Override
    public int hashCode() { return super.hashCode(); }
}

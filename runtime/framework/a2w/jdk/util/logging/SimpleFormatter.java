package a2w.jdk.util.logging;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Calendar;
import java.util.Locale;

/**
 * java.util.logging.SimpleFormatter: "date source\nLEVEL: message[\nstack]\n", the JDK's default format
 * ("%1$tb %1$td, %1$tY %1$tl:%1$tM:%1$tS %1$Tp %2$s%n%4$s: %5$s%6$s%n"), written out here because the page's
 * String.format has no date conversions. A format in "java.util.logging.SimpleFormatter.format" (system property,
 * then LogManager property) goes to String.format with the record's time in milliseconds as argument 1.
 */
public class SimpleFormatter extends Formatter {
    private final String format;

    public SimpleFormatter() {
        String f = System.getProperty("java.util.logging.SimpleFormatter.format");
        if (f == null) f = LogManager.getLogManager().getProperty("java.util.logging.SimpleFormatter.format");
        format = f;
    }

    @Override
    public String format(LogRecord record) {
        String source;
        if (record.getSourceClassName() != null) {
            source = record.getSourceClassName();
            if (record.getSourceMethodName() != null) source += " " + record.getSourceMethodName();
        } else {
            source = record.getLoggerName();
        }
        String message = formatMessage(record);
        String throwable = "";
        if (record.getThrown() != null) {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println();
            record.getThrown().printStackTrace(pw);
            pw.close();
            throwable = sw.toString();
        }
        if (format != null) {
            try {
                return String.format(format, record.getMillis(), source, record.getLoggerName(),
                    record.getLevel().getLocalizedName(), message, throwable);
            } catch (RuntimeException e) {
                // the default format below
            }
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(record.getMillis());
        java.text.DateFormatSymbols symbols = new java.text.DateFormatSymbols(Locale.getDefault());
        int hour = c.get(Calendar.HOUR);
        StringBuilder sb = new StringBuilder();
        sb.append(symbols.getShortMonths()[c.get(Calendar.MONTH)]).append(' ');
        two(sb, c.get(Calendar.DAY_OF_MONTH)).append(", ").append(c.get(Calendar.YEAR)).append(' ');
        sb.append(hour == 0 ? 12 : hour).append(':');
        two(sb, c.get(Calendar.MINUTE)).append(':');
        two(sb, c.get(Calendar.SECOND)).append(' ');
        sb.append(symbols.getAmPmStrings()[c.get(Calendar.AM_PM)].toUpperCase(Locale.getDefault())).append(' ');
        sb.append(source).append('\n');
        sb.append(record.getLevel().getLocalizedName()).append(": ").append(message).append(throwable).append('\n');
        return sb.toString();
    }

    private static StringBuilder two(StringBuilder sb, int v) {
        if (v < 10) sb.append('0');
        return sb.append(v);
    }
}

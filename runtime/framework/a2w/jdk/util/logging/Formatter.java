package a2w.jdk.util.logging;

import java.util.MissingResourceException;
import a2w.jdk.util.ResourceBundle;

/** java.util.logging.Formatter (replacing TeaVM's): a record's text, its message localized and formatted. */
public abstract class Formatter {
    protected Formatter() {}

    public abstract String format(LogRecord record);

    public String getHead(Handler h) { return ""; }

    public String getTail(Handler h) { return ""; }

    public String formatMessage(LogRecord record) {
        String format = record.getMessage();
        ResourceBundle catalog = record.getResourceBundle();
        if (catalog != null && format != null) {
            try {
                format = catalog.getString(format);
            } catch (MissingResourceException ex) {
                // use the record's message as the format
            }
        }
        try {
            Object[] parameters = record.getParameters();
            if (parameters == null || parameters.length == 0 || format == null) return format;
            int index = -1, fence = format.length() - 1;
            while ((index = format.indexOf('{', index + 1)) > -1) {
                if (index >= fence) break;
                char digit = format.charAt(index + 1);
                if (digit >= '0' && digit <= '9') return java.text.MessageFormat.format(format, parameters);
            }
            return format;
        } catch (Exception ex) {
            return format;
        }
    }
}

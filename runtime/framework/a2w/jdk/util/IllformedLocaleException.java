package a2w.jdk.util;

/** java.util.IllformedLocaleException (TeaVM has none): a locale part or tag that is not well-formed BCP 47. */
public class IllformedLocaleException extends RuntimeException {
    private int errIdx = -1;

    public IllformedLocaleException() {
        super();
    }

    public IllformedLocaleException(String message) {
        super(message);
    }

    public IllformedLocaleException(String message, int errorIndex) {
        super(message + ((errorIndex < 0) ? "" : " [at index " + errorIndex + "]"));
        errIdx = errorIndex;
    }

    public int getErrorIndex() {
        return errIdx;
    }
}

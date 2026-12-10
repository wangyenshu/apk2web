package android.net;

/** Thrown when parsing a URL fails (AOSP's android.net.ParseException). */
public class ParseException extends RuntimeException {
    public String response;

    ParseException(String response) {
        super(response);
        this.response = response;
    }

    ParseException(String response, Throwable cause) {
        super(response, cause);
        this.response = response;
    }
}

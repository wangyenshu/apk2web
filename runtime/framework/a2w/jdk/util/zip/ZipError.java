package a2w.jdk.util.zip;

/** java.util.zip.ZipError (TeaVM has none): an unrecoverable error reading a zip file. */
public class ZipError extends InternalError {
    public ZipError(String s) {
        super(s);
    }
}

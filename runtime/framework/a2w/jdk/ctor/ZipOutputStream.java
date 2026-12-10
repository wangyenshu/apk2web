package a2w.jdk.ctor;

import java.io.OutputStream;
import java.nio.charset.Charset;

/**
 * java.util.zip.ZipOutputStream with a charset (TeaVM's constructor takes none): TeaVM's stream writes entry names
 * and comments in UTF-8 whatever the charset, which is what other charsets write for ASCII names.
 */
public class ZipOutputStream extends java.util.zip.ZipOutputStream {
  public ZipOutputStream(OutputStream out, Charset charset) {
    super(out);
    if (charset == null) throw new NullPointerException("charset is null");
  }
}

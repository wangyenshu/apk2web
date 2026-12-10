package android.net.http;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;

/** Provides a request's body, read in chunks into the engine's buffers. */
public abstract class UploadDataProvider implements Closeable {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UploadDataProvider(a2w.Hidden hidden) { }

  public UploadDataProvider() { }

  /** the body's length in bytes, or -1 when it is not known (a chunked upload) */
  public abstract long getLength() throws IOException;

  public abstract void read(UploadDataSink uploadDataSink, ByteBuffer byteBuffer) throws IOException;

  public abstract void rewind(UploadDataSink uploadDataSink) throws IOException;

  /** called when the request is done with the provider; nothing to release by default */
  @Override public void close() throws IOException {}
}

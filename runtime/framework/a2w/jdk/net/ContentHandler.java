package a2w.jdk.net;

/** java.net.ContentHandler */
public abstract class ContentHandler {
  public ContentHandler() {}
  public abstract Object getContent(java.net.URLConnection urlc) throws java.io.IOException;
  @SuppressWarnings("rawtypes")
  public Object getContent(java.net.URLConnection urlc, Class[] classes) throws java.io.IOException {
    Object obj = getContent(urlc);
    for (Class c : classes) if (c.isInstance(obj)) return obj;
    return null;
  }
}

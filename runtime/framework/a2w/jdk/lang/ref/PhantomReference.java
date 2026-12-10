package a2w.jdk.lang.ref;

import java.lang.ref.ReferenceQueue;

/**
 * java.lang.ref.PhantomReference: get() is always null; the reference is enqueued when its referent is collected.
 * Made on the page's weak references (TeaVM's Reference has no other kind it collects), so it is also a WeakReference.
 */
public class PhantomReference<T> extends java.lang.ref.WeakReference<T> {
  public PhantomReference(T referent, ReferenceQueue<? super T> q) { super(referent, (ReferenceQueue<T>) q); }

  @Override public T get() { return null; }

  /** the referent, for Reference.refersTo */
  public T referent() { return super.get(); }
}

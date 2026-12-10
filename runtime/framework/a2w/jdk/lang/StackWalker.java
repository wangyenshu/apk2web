package a2w.jdk.lang;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * java.lang.StackWalker over the current thread's stack trace (Throwable.getStackTrace): its frames below the caller
 * of walk, forEach or getCallerClass.
 */
public final class StackWalker {
  public enum Option { RETAIN_CLASS_REFERENCE, SHOW_REFLECT_FRAMES, SHOW_HIDDEN_FRAMES }

  /** java.lang.StackWalker.StackFrame */
  public interface StackFrame {
    String getClassName();
    String getMethodName();
    Class<?> getDeclaringClass();
    int getByteCodeIndex();
    String getFileName();
    int getLineNumber();
    boolean isNativeMethod();
    StackTraceElement toStackTraceElement();
    default String getDescriptor() { throw new UnsupportedOperationException(); }
    default a2w.jdk.lang.invoke.MethodType getMethodType() { throw new UnsupportedOperationException(); }
  }

  private static final StackWalker DEFAULT = new StackWalker(EnumSet.noneOf(Option.class));
  private final Set<Option> options;

  private StackWalker(Set<Option> options) { this.options = options; }

  public static StackWalker getInstance() { return DEFAULT; }
  public static StackWalker getInstance(Option option) { return new StackWalker(EnumSet.of(Objects.requireNonNull(option))); }
  public static StackWalker getInstance(Set<Option> options) {
    if (options.isEmpty()) return DEFAULT;
    return new StackWalker(EnumSet.copyOf(options));
  }
  public static StackWalker getInstance(Set<Option> options, int estimateDepth) {
    if (estimateDepth <= 0) throw new IllegalArgumentException("estimateDepth must be > 0");
    return getInstance(options);
  }

  private boolean retainClass() { return options.contains(Option.RETAIN_CLASS_REFERENCE); }

  /** the frames of the stack, from the caller of the method of this class the app called */
  private List<StackFrame> frames() {
    StackTraceElement[] trace = new Throwable().getStackTrace();
    int i = 0;
    // past this class's own frames
    while (i < trace.length && !trace[i].getClassName().equals(StackWalker.class.getName())) i++;
    while (i < trace.length && trace[i].getClassName().startsWith(StackWalker.class.getName())) i++;
    if (i >= trace.length) i = 0;   // (a trace without class names: all of it)
    List<StackFrame> out = new ArrayList<>(trace.length - i);
    for (; i < trace.length; i++) out.add(new Frame(trace[i], retainClass()));
    return out;
  }

  public <T> T walk(Function<? super Stream<StackFrame>, ? extends T> function) {
    Objects.requireNonNull(function);
    final boolean[] done = {false};
    final Iterator<StackFrame> it = frames().iterator();
    Iterator<StackFrame> guarded = new Iterator<StackFrame>() {
      public boolean hasNext() {
        if (done[0]) throw new IllegalStateException("This stream is not valid for traversal");
        return it.hasNext();
      }
      public StackFrame next() {
        if (done[0]) throw new IllegalStateException("This stream is not valid for traversal");
        return it.next();
      }
    };
    try {
      return function.apply(StreamSupport.stream(Spliterators.spliteratorUnknownSize(guarded, Spliterator.ORDERED | Spliterator.NONNULL), false));
    } finally {
      done[0] = true;
    }
  }

  public void forEach(Consumer<? super StackFrame> action) {
    Objects.requireNonNull(action);
    for (StackFrame f : frames()) action.accept(f);
  }

  /** the class of the method that called the method calling this */
  public Class<?> getCallerClass() {
    if (!retainClass()) throw new UnsupportedOperationException("This stack walker does not have RETAIN_CLASS_REFERENCE access");
    List<StackFrame> f = frames();
    if (f.size() < 2) throw new IllegalStateException("no caller frame");
    return f.get(1).getDeclaringClass();
  }

  private static final class Frame implements StackFrame {
    private final StackTraceElement e;
    private final boolean retain;
    Frame(StackTraceElement e, boolean retain) { this.e = e; this.retain = retain; }
    public String getClassName() { return e.getClassName(); }
    public String getMethodName() { return e.getMethodName(); }
    public Class<?> getDeclaringClass() {
      if (!retain) throw new UnsupportedOperationException("No access to RETAIN_CLASS_REFERENCE");
      try {
        return a2w.Reflection.forName(e.getClassName());
      } catch (ClassNotFoundException x) {
        throw new IllegalStateException(x);
      }
    }
    public int getByteCodeIndex() { return -1; }
    public String getFileName() { return e.getFileName(); }
    public int getLineNumber() { return e.getLineNumber(); }
    public boolean isNativeMethod() { return e.isNativeMethod(); }
    public StackTraceElement toStackTraceElement() { return e; }
    public String toString() { return e.toString(); }
  }
}

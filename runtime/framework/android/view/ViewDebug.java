// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

public class ViewDebug {
  public static final boolean TRACE_HIERARCHY = false;
  public static final boolean TRACE_RECYCLER = false;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ViewDebug(a2w.Hidden hidden) { }
  public ViewDebug() { this((a2w.Hidden) null); }
  public static void dumpCapturedView(java.lang.String tag, java.lang.Object view) { if (view == null) return;
    StringBuilder sb = new StringBuilder(view.getClass().getName()).append(": ");
    for (java.lang.reflect.Method m : view.getClass().getMethods()) {
      if (m.getParameterCount() == 0 && m.isAnnotationPresent(CapturedViewProperty.class)) {
        try { sb.append(m.getName()).append("()=").append(m.invoke(view)).append(' '); } catch (Exception e) { }
      }
    }
    android.util.Log.d(tag, sb.toString()); }
  public static void startHierarchyTracing(java.lang.String prefix, android.view.View view) { /* (deprecated: tracing was removed from the platform) */ }
  public static void startRecyclerTracing(java.lang.String prefix, android.view.View view) { /* (deprecated: tracing was removed from the platform) */ }
  public static void stopHierarchyTracing() { /* (deprecated: tracing was removed from the platform) */ }
  public static void stopRecyclerTracing() { /* (deprecated: tracing was removed from the platform) */ }
  public static void trace(android.view.View view, android.view.ViewDebug.HierarchyTraceType type) { /* (deprecated: tracing was removed from the platform) */ }
  public static void trace(android.view.View view, android.view.ViewDebug.RecyclerTraceType type, int... parameters) { /* (deprecated: tracing was removed from the platform) */ }

    public @interface CapturedViewProperty {
    boolean retrieveReturn() default false;
  }

    public @interface ExportedProperty {
    java.lang.String category() default "";
    boolean deepExport() default false;
    android.view.ViewDebug.FlagToString[] flagMapping() default {};
    boolean formatToHexString() default false;
    boolean hasAdjacentMapping() default false;
    android.view.ViewDebug.IntToString[] indexMapping() default {};
    android.view.ViewDebug.IntToString[] mapping() default {};
    java.lang.String prefix() default "";
    boolean resolveId() default false;
  }

    public @interface FlagToString {
    int equals();
    int mask();
    java.lang.String name();
    boolean outputIf() default true;
  }

    public enum HierarchyTraceType {
    BUILD_CACHE, DRAW, INVALIDATE, INVALIDATE_CHILD, INVALIDATE_CHILD_IN_PARENT, ON_LAYOUT, ON_MEASURE, REQUEST_LAYOUT;
  }

    public @interface IntToString {
    int from();
    java.lang.String to();
  }

    public enum RecyclerTraceType {
    BIND_VIEW, MOVE_FROM_ACTIVE_TO_SCRAP_HEAP, MOVE_TO_SCRAP_HEAP, NEW_VIEW, RECYCLE_FROM_ACTIVE_HEAP, RECYCLE_FROM_SCRAP_HEAP;
  }
}

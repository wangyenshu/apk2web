package a2w;

import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import java.util.ArrayList;

/**
 * Setters and getters that property animations call by name ("setAlpha" on a view): the platform's own animatable
 * properties of views, drawables and vector drawable parts directly, everything else through the runtime's reflection
 * tables (where the linker registers the setters and getters an app's animators name). Stands in for the JNI method
 * ids and reflection AOSP's PropertyValuesHolder uses: a positive id is a reflected method, a negative one a
 * platform property.
 */
public final class AnimProps {
  private AnimProps() {}
  private static final ArrayList<String> PROPS = new ArrayList<>();

  /** a setter (params values) or getter (params 0, name "get...") of the class, or 0 */
  public static synchronized long method(Class<?> c, String methodName, int params) {
    String prop = property(methodName);
    if (prop != null && (params == 1 && settable(c, prop) || params == 0 && methodName.startsWith("get") && settable(c, prop))) {
      int i = PROPS.indexOf(prop);
      if (i < 0) { PROPS.add(prop); i = PROPS.size() - 1; }
      return -(i + 1);
    }
    for (Class<?> k = c; k != null; k = k.getSuperclass()) {
      int id = Reflection.method(k, methodName, params);
      if (id > 0) return id;
    }
    return 0;
  }
  /** calls the setter (or getter) with the arguments */
  public static Object call(Object target, long id, Object... args) {
    if (id < 0) {
      String prop;
      synchronized (AnimProps.class) { prop = PROPS.get((int) -id - 1); }
      if (args.length == 0) return get(target, prop);
      set(target, prop, args[0]);
      return null;
    }
    return Reflection.invoke((int) id, target, args);
  }
  private static String property(String methodName) {
    if (methodName.length() < 4 || !(methodName.startsWith("set") || methodName.startsWith("get"))) return null;
    return Character.toLowerCase(methodName.charAt(3)) + methodName.substring(4);
  }
  private static boolean settable(Class<?> c, String prop) {
    if (View.class.isAssignableFrom(c)) {
      switch (prop) {
        case "alpha": case "transitionAlpha": case "translationX": case "translationY": case "translationZ": case "x": case "y": case "z":
        case "scaleX": case "scaleY": case "rotation": case "rotationX": case "rotationY": case "pivotX": case "pivotY": case "elevation":
        case "scrollX": case "scrollY": case "left": case "top": case "right": case "bottom": case "backgroundColor": case "clipBounds":
          return true;
        case "textColor": case "textSize": return android.widget.TextView.class.isAssignableFrom(c);
        case "progress": case "secondaryProgress": return android.widget.ProgressBar.class.isAssignableFrom(c);
        default: return false;
      }
    }
    if (Drawable.class.isAssignableFrom(c)) {
      switch (prop) {
        case "alpha": case "level": case "bounds": return true;
        case "color": return android.graphics.drawable.ColorDrawable.class.isAssignableFrom(c);
        default: return VectorTarget.class.isAssignableFrom(c) && vectorProp(c, prop);
      }
    }
    if (VectorTarget.class.isAssignableFrom(c)) return vectorProp(c, prop);
    return false;
  }
  private static boolean vectorProp(Class<?> c, String prop) {
    for (String p : VectorTarget.PROPERTIES) if (p.equals(prop)) return true;
    return false;
  }
  /** a framework object an animated vector drawable animates by property name */
  public interface VectorTarget {
    String[] PROPERTIES = {"rotation", "pivotX", "pivotY", "scaleX", "scaleY", "translateX", "translateY", "pathData", "fillColor", "strokeColor",
        "strokeWidth", "strokeAlpha", "fillAlpha", "trimPathStart", "trimPathEnd", "trimPathOffset", "alpha"};
    void setAnimatedProperty(String name, Object value);
    Object getAnimatedProperty(String name);
  }
  private static float f(Object v) { return ((Number) v).floatValue(); }
  private static int i(Object v) { return ((Number) v).intValue(); }

  /** sets a platform property; false when the target has none of the name */
  public static boolean set(Object target, String name, Object value) {
    if (target instanceof VectorTarget && vectorProp(target.getClass(), name)) { ((VectorTarget) target).setAnimatedProperty(name, value); return true; }
    if (target instanceof View) {
      View v = (View) target;
      switch (name) {
        case "alpha": v.setAlpha(f(value)); return true;
        case "transitionAlpha": v.setTransitionAlpha(f(value)); return true;
        case "translationX": v.setTranslationX(f(value)); return true;
        case "translationY": v.setTranslationY(f(value)); return true;
        case "translationZ": v.setTranslationZ(f(value)); return true;
        case "x": v.setX(f(value)); return true;
        case "y": v.setY(f(value)); return true;
        case "z": v.setZ(f(value)); return true;
        case "scaleX": v.setScaleX(f(value)); return true;
        case "scaleY": v.setScaleY(f(value)); return true;
        case "rotation": v.setRotation(f(value)); return true;
        case "rotationX": v.setRotationX(f(value)); return true;
        case "rotationY": v.setRotationY(f(value)); return true;
        case "pivotX": v.setPivotX(f(value)); return true;
        case "pivotY": v.setPivotY(f(value)); return true;
        case "elevation": v.setElevation(f(value)); return true;
        case "scrollX": v.setScrollX(i(value)); return true;
        case "scrollY": v.setScrollY(i(value)); return true;
        case "left": v.setLeft(i(value)); return true;
        case "top": v.setTop(i(value)); return true;
        case "right": v.setRight(i(value)); return true;
        case "bottom": v.setBottom(i(value)); return true;
        case "backgroundColor": v.setBackgroundColor(i(value)); return true;
        case "clipBounds": v.setClipBounds((Rect) value); return true;
        case "textColor": if (v instanceof android.widget.TextView) { ((android.widget.TextView) v).setTextColor(i(value)); return true; } return false;
        case "textSize": if (v instanceof android.widget.TextView) { ((android.widget.TextView) v).setTextSize(f(value)); return true; } return false;
        case "progress": if (v instanceof android.widget.ProgressBar) { ((android.widget.ProgressBar) v).setProgress(i(value)); return true; } return false;
        case "secondaryProgress": if (v instanceof android.widget.ProgressBar) { ((android.widget.ProgressBar) v).setSecondaryProgress(i(value)); return true; } return false;
        default: return false;
      }
    }
    if (target instanceof Drawable) {
      Drawable d = (Drawable) target;
      switch (name) {
        case "alpha": d.setAlpha(i(value)); return true;
        case "level": d.setLevel(i(value)); return true;
        case "bounds": d.setBounds((Rect) value); return true;
        case "color": if (d instanceof android.graphics.drawable.ColorDrawable) { ((android.graphics.drawable.ColorDrawable) d).setColor(i(value)); return true; } return false;
        default: return false;
      }
    }
    return false;
  }
  /** a platform property's value, or null */
  public static Object get(Object target, String name) {
    if (target instanceof VectorTarget && vectorProp(target.getClass(), name)) return ((VectorTarget) target).getAnimatedProperty(name);
    if (target instanceof View) {
      View v = (View) target;
      switch (name) {
        case "alpha": return v.getAlpha();
        case "transitionAlpha": return v.getTransitionAlpha();
        case "translationX": return v.getTranslationX();
        case "translationY": return v.getTranslationY();
        case "translationZ": return v.getTranslationZ();
        case "x": return v.getX();
        case "y": return v.getY();
        case "z": return v.getZ();
        case "scaleX": return v.getScaleX();
        case "scaleY": return v.getScaleY();
        case "rotation": return v.getRotation();
        case "rotationX": return v.getRotationX();
        case "rotationY": return v.getRotationY();
        case "pivotX": return v.getPivotX();
        case "pivotY": return v.getPivotY();
        case "elevation": return v.getElevation();
        case "scrollX": return v.getScrollX();
        case "scrollY": return v.getScrollY();
        case "left": return v.getLeft();
        case "top": return v.getTop();
        case "right": return v.getRight();
        case "bottom": return v.getBottom();
        case "clipBounds": return v.getClipBounds();
        case "textColor": return v instanceof android.widget.TextView ? ((android.widget.TextView) v).getCurrentTextColor() : null;
        case "textSize": return v instanceof android.widget.TextView ? ((android.widget.TextView) v).getTextSize() : null;
        case "progress": return v instanceof android.widget.ProgressBar ? ((android.widget.ProgressBar) v).getProgress() : null;
        case "secondaryProgress": return v instanceof android.widget.ProgressBar ? ((android.widget.ProgressBar) v).getSecondaryProgress() : null;
        default: return null;
      }
    }
    if (target instanceof Drawable) {
      Drawable d = (Drawable) target;
      switch (name) {
        case "alpha": return d.getAlpha();
        case "level": return d.getLevel();
        case "bounds": return d.copyBounds();
        case "color": return d instanceof android.graphics.drawable.ColorDrawable ? ((android.graphics.drawable.ColorDrawable) d).getColor() : null;
        default: return null;
      }
    }
    return null;
  }
}

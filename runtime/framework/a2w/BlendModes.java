package a2w;

import android.graphics.BlendMode;
import android.graphics.PorterDuff;

/** BlendMode and PorterDuff.Mode for the modes both have (Android's BlendMode.blendModeToPorterDuffMode and back). */
public final class BlendModes {
  private BlendModes() {}

  public static PorterDuff.Mode toPorterDuff(BlendMode m) {
    if (m == null) return null;
    if (m == BlendMode.PLUS) return PorterDuff.Mode.ADD;
    try { return PorterDuff.Mode.valueOf(m.name()); } catch (IllegalArgumentException e) { return null; }
  }

  public static BlendMode fromPorterDuff(PorterDuff.Mode m) {
    if (m == null) return null;
    if (m == PorterDuff.Mode.ADD) return BlendMode.PLUS;
    try { return BlendMode.valueOf(m.name()); } catch (IllegalArgumentException e) { return null; }
  }
}

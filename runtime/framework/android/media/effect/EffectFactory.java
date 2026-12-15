package android.media.effect;

/**
 * Creates effects by name (AOSP's): the platform's, in android.media.effect.effects (by their full or short class
 * names), each AOSP's filter run by GlEffect, or an app's own Effect subclass by its full class name, constructed with
 * (EffectContext, String). The background replacer (BackDropperEffect) is not supported: its learning filter graph
 * needs the device's video pipeline.
 */
public class EffectFactory {
  private static final String PACKAGE = "android.media.effect.effects.";
  public static final String EFFECT_AUTOFIX = "android.media.effect.effects.AutoFixEffect";
  public static final String EFFECT_BACKDROPPER = "android.media.effect.effects.BackDropperEffect";
  public static final String EFFECT_BITMAPOVERLAY = "android.media.effect.effects.BitmapOverlayEffect";
  public static final String EFFECT_BLACKWHITE = "android.media.effect.effects.BlackWhiteEffect";
  public static final String EFFECT_BRIGHTNESS = "android.media.effect.effects.BrightnessEffect";
  public static final String EFFECT_CONTRAST = "android.media.effect.effects.ContrastEffect";
  public static final String EFFECT_CROP = "android.media.effect.effects.CropEffect";
  public static final String EFFECT_CROSSPROCESS = "android.media.effect.effects.CrossProcessEffect";
  public static final String EFFECT_DOCUMENTARY = "android.media.effect.effects.DocumentaryEffect";
  public static final String EFFECT_DUOTONE = "android.media.effect.effects.DuotoneEffect";
  public static final String EFFECT_FILLLIGHT = "android.media.effect.effects.FillLightEffect";
  public static final String EFFECT_FISHEYE = "android.media.effect.effects.FisheyeEffect";
  public static final String EFFECT_FLIP = "android.media.effect.effects.FlipEffect";
  public static final String EFFECT_GRAIN = "android.media.effect.effects.GrainEffect";
  public static final String EFFECT_GRAYSCALE = "android.media.effect.effects.GrayscaleEffect";
  public static final String EFFECT_LOMOISH = "android.media.effect.effects.LomoishEffect";
  public static final String EFFECT_NEGATIVE = "android.media.effect.effects.NegativeEffect";
  public static final String EFFECT_POSTERIZE = "android.media.effect.effects.PosterizeEffect";
  public static final String EFFECT_REDEYE = "android.media.effect.effects.RedEyeEffect";
  public static final String EFFECT_ROTATE = "android.media.effect.effects.RotateEffect";
  public static final String EFFECT_SATURATE = "android.media.effect.effects.SaturateEffect";
  public static final String EFFECT_SEPIA = "android.media.effect.effects.SepiaEffect";
  public static final String EFFECT_SHARPEN = "android.media.effect.effects.SharpenEffect";
  public static final String EFFECT_STRAIGHTEN = "android.media.effect.effects.StraightenEffect";
  public static final String EFFECT_TEMPERATURE = "android.media.effect.effects.ColorTemperatureEffect";
  public static final String EFFECT_TINT = "android.media.effect.effects.TintEffect";
  public static final String EFFECT_VIGNETTE = "android.media.effect.effects.VignetteEffect";
  /** @hide the identity effect (a copy) */
  public static final String EFFECT_IDENTITY = "IdentityEffect";
  private final EffectContext mEffectContext;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EffectFactory(a2w.Hidden hidden) { mEffectContext = null; }
  EffectFactory(EffectContext effectContext) { mEffectContext = effectContext; }

  public Effect createEffect(String effectName) {
    if (effectName == null) throw new IllegalArgumentException("Cannot instantiate unknown effect 'null'!");
    Effect e = platform(effectName.startsWith(PACKAGE) ? effectName.substring(PACKAGE.length()) : effectName, effectName);
    if (e != null) return e;
    Class<?> c = appClass(effectName);
    if (c == null) throw new IllegalArgumentException("Cannot instantiate unknown effect '" + effectName + "'!");
    if (!Effect.class.isAssignableFrom(c)) {
      throw new IllegalArgumentException("Attempting to allocate effect '" + c + "' which is not a subclass of Effect!");
    }
    java.lang.reflect.Constructor<?> ctor;
    try {
      ctor = c.getConstructor(EffectContext.class, String.class);
    } catch (NoSuchMethodException ex) {
      throw new RuntimeException("The effect class '" + c + "' does not have the required constructor.", ex);
    }
    try {
      return (Effect) ctor.newInstance(mEffectContext, effectName);
    } catch (Throwable t) {
      throw new RuntimeException("There was an error constructing the effect '" + c + "'!", t);
    }
  }

  public static boolean isEffectSupported(String effectName) {
    if (effectName == null) return false;
    String simple = effectName.startsWith(PACKAGE) ? effectName.substring(PACKAGE.length()) : effectName;
    if (isPlatform(simple)) return true;
    Class<?> c = appClass(effectName);
    return c != null;
  }

  private static boolean isPlatform(String simple) {
    switch (simple) {
      case "AutoFixEffect":
      case "BitmapOverlayEffect":
      case "BlackWhiteEffect":
      case "BrightnessEffect":
      case "ContrastEffect":
      case "CropEffect":
      case "CrossProcessEffect":
      case "DocumentaryEffect":
      case "DuotoneEffect":
      case "FillLightEffect":
      case "FisheyeEffect":
      case "FlipEffect":
      case "GrainEffect":
      case "GrayscaleEffect":
      case "LomoishEffect":
      case "NegativeEffect":
      case "PosterizeEffect":
      case "RedEyeEffect":
      case "RotateEffect":
      case "SaturateEffect":
      case "SepiaEffect":
      case "SharpenEffect":
      case "StraightenEffect":
      case "ColorTemperatureEffect":
      case "TintEffect":
      case "VignetteEffect":
      case "IdentityEffect":
        return true;
      default:
        return false;
    }
  }

  private Effect platform(String simple, String name) {
    switch (simple) {
      case "AutoFixEffect": return new android.media.effect.effects.AutoFixEffect(mEffectContext, name);
      case "BitmapOverlayEffect": return new android.media.effect.effects.BitmapOverlayEffect(mEffectContext, name);
      case "BlackWhiteEffect": return new android.media.effect.effects.BlackWhiteEffect(mEffectContext, name);
      case "BrightnessEffect": return new android.media.effect.effects.BrightnessEffect(mEffectContext, name);
      case "ContrastEffect": return new android.media.effect.effects.ContrastEffect(mEffectContext, name);
      case "CropEffect": return new android.media.effect.effects.CropEffect(mEffectContext, name);
      case "CrossProcessEffect": return new android.media.effect.effects.CrossProcessEffect(mEffectContext, name);
      case "DocumentaryEffect": return new android.media.effect.effects.DocumentaryEffect(mEffectContext, name);
      case "DuotoneEffect": return new android.media.effect.effects.DuotoneEffect(mEffectContext, name);
      case "FillLightEffect": return new android.media.effect.effects.FillLightEffect(mEffectContext, name);
      case "FisheyeEffect": return new android.media.effect.effects.FisheyeEffect(mEffectContext, name);
      case "FlipEffect": return new android.media.effect.effects.FlipEffect(mEffectContext, name);
      case "GrainEffect": return new android.media.effect.effects.GrainEffect(mEffectContext, name);
      case "GrayscaleEffect": return new android.media.effect.effects.GrayscaleEffect(mEffectContext, name);
      case "LomoishEffect": return new android.media.effect.effects.LomoishEffect(mEffectContext, name);
      case "NegativeEffect": return new android.media.effect.effects.NegativeEffect(mEffectContext, name);
      case "PosterizeEffect": return new android.media.effect.effects.PosterizeEffect(mEffectContext, name);
      case "RedEyeEffect": return new android.media.effect.effects.RedEyeEffect(mEffectContext, name);
      case "RotateEffect": return new android.media.effect.effects.RotateEffect(mEffectContext, name);
      case "SaturateEffect": return new android.media.effect.effects.SaturateEffect(mEffectContext, name);
      case "SepiaEffect": return new android.media.effect.effects.SepiaEffect(mEffectContext, name);
      case "SharpenEffect": return new android.media.effect.effects.SharpenEffect(mEffectContext, name);
      case "StraightenEffect": return new android.media.effect.effects.StraightenEffect(mEffectContext, name);
      case "ColorTemperatureEffect": return new android.media.effect.effects.ColorTemperatureEffect(mEffectContext, name);
      case "TintEffect": return new android.media.effect.effects.TintEffect(mEffectContext, name);
      case "VignetteEffect": return new android.media.effect.effects.VignetteEffect(mEffectContext, name);
      case "IdentityEffect": return new android.media.effect.effects.IdentityEffect(mEffectContext, name);
      default: return null;
    }
  }

  private static Class<?> appClass(String name) {
    if (name.indexOf('.') < 0) return null;
    try {
      return Class.forName(name);
    } catch (ClassNotFoundException | RuntimeException | LinkageError e) {
      return null;
    }
  }
}

package a2w.jdk.awt.font;

import java.util.HashMap;
import java.util.Map;

/**
 * java.awt.font.TextAttribute (TeaVM has none): the attribute keys of styled text, and their standard values (as
 * java.awt.font defines them). Android has no text layout that reads them; they key AttributedStrings.
 */
public final class TextAttribute extends java.text.AttributedCharacterIterator.Attribute {
    private static final Map<String, TextAttribute> instanceMap = new HashMap<>(29);

    protected TextAttribute(String name) {
        super(name);
        if (getClass() == TextAttribute.class) instanceMap.put(name, this);
    }

    /** the instance of this name (for deserialization) */
    protected Object readResolve() throws java.io.InvalidObjectException {
        if (getClass() != TextAttribute.class) throw new java.io.InvalidObjectException("subclass didn't correctly implement readResolve");
        TextAttribute instance = instanceMap.get(getName());
        if (instance != null) return instance;
        throw new java.io.InvalidObjectException("unknown attribute name");
    }

    public static final TextAttribute BACKGROUND = new TextAttribute("background");
    public static final TextAttribute BIDI_EMBEDDING = new TextAttribute("bidi_embedding");
    public static final TextAttribute CHAR_REPLACEMENT = new TextAttribute("char_replacement");
    public static final TextAttribute FAMILY = new TextAttribute("family");
    public static final TextAttribute FONT = new TextAttribute("font");
    public static final TextAttribute FOREGROUND = new TextAttribute("foreground");
    public static final TextAttribute INPUT_METHOD_HIGHLIGHT = new TextAttribute("input method highlight");
    public static final TextAttribute INPUT_METHOD_UNDERLINE = new TextAttribute("input method underline");
    public static final TextAttribute JUSTIFICATION = new TextAttribute("justification");
    public static final TextAttribute KERNING = new TextAttribute("kerning");
    public static final TextAttribute LIGATURES = new TextAttribute("ligatures");
    public static final TextAttribute NUMERIC_SHAPING = new TextAttribute("numeric_shaping");
    public static final TextAttribute POSTURE = new TextAttribute("posture");
    public static final TextAttribute RUN_DIRECTION = new TextAttribute("run_direction");
    public static final TextAttribute SIZE = new TextAttribute("size");
    public static final TextAttribute STRIKETHROUGH = new TextAttribute("strikethrough");
    public static final TextAttribute SUPERSCRIPT = new TextAttribute("superscript");
    public static final TextAttribute SWAP_COLORS = new TextAttribute("swap_colors");
    public static final TextAttribute TRACKING = new TextAttribute("tracking");
    public static final TextAttribute TRANSFORM = new TextAttribute("transform");
    public static final TextAttribute UNDERLINE = new TextAttribute("underline");
    public static final TextAttribute WEIGHT = new TextAttribute("weight");
    public static final TextAttribute WIDTH = new TextAttribute("width");
    public static final Float JUSTIFICATION_FULL = Float.valueOf(1.0f);
    public static final Float JUSTIFICATION_NONE = Float.valueOf(0.0f);
    public static final Integer KERNING_ON = Integer.valueOf(1);
    public static final Integer LIGATURES_ON = Integer.valueOf(1);
    public static final Float POSTURE_OBLIQUE = Float.valueOf(0.20f);
    public static final Float POSTURE_REGULAR = Float.valueOf(0.0f);
    public static final Boolean RUN_DIRECTION_LTR = Boolean.valueOf(false);
    public static final Boolean RUN_DIRECTION_RTL = Boolean.valueOf(true);
    public static final Boolean STRIKETHROUGH_ON = Boolean.valueOf(true);
    public static final Integer SUPERSCRIPT_SUB = Integer.valueOf(-1);
    public static final Integer SUPERSCRIPT_SUPER = Integer.valueOf(1);
    public static final Boolean SWAP_COLORS_ON = Boolean.valueOf(true);
    public static final Float TRACKING_LOOSE = Float.valueOf(0.04f);
    public static final Float TRACKING_TIGHT = Float.valueOf(-0.04f);
    public static final Integer UNDERLINE_LOW_DASHED = Integer.valueOf(5);
    public static final Integer UNDERLINE_LOW_DOTTED = Integer.valueOf(3);
    public static final Integer UNDERLINE_LOW_GRAY = Integer.valueOf(4);
    public static final Integer UNDERLINE_LOW_ONE_PIXEL = Integer.valueOf(1);
    public static final Integer UNDERLINE_LOW_TWO_PIXEL = Integer.valueOf(2);
    public static final Integer UNDERLINE_ON = Integer.valueOf(0);
    public static final Float WEIGHT_BOLD = Float.valueOf(2.0f);
    public static final Float WEIGHT_DEMIBOLD = Float.valueOf(1.75f);
    public static final Float WEIGHT_DEMILIGHT = Float.valueOf(0.875f);
    public static final Float WEIGHT_EXTRABOLD = Float.valueOf(2.5f);
    public static final Float WEIGHT_EXTRA_LIGHT = Float.valueOf(0.5f);
    public static final Float WEIGHT_HEAVY = Float.valueOf(2.25f);
    public static final Float WEIGHT_LIGHT = Float.valueOf(0.75f);
    public static final Float WEIGHT_MEDIUM = Float.valueOf(1.5f);
    public static final Float WEIGHT_REGULAR = Float.valueOf(1.0f);
    public static final Float WEIGHT_SEMIBOLD = Float.valueOf(1.25f);
    public static final Float WEIGHT_ULTRABOLD = Float.valueOf(2.75f);
    public static final Float WIDTH_CONDENSED = Float.valueOf(0.75f);
    public static final Float WIDTH_EXTENDED = Float.valueOf(1.5f);
    public static final Float WIDTH_REGULAR = Float.valueOf(1.0f);
    public static final Float WIDTH_SEMI_CONDENSED = Float.valueOf(0.875f);
    public static final Float WIDTH_SEMI_EXTENDED = Float.valueOf(1.25f);
}

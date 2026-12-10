package a2w.jdk.util;

import android.icu.util.ULocale;
import java.util.Locale;

/**
 * java.util.Locale.Builder (TeaVM has none), over ULocale.Builder: it checks each part as BCP 47 does and throws
 * java.util.IllformedLocaleException. TeaVM's java.util.Locale holds only a language, a country and a variant, so
 * build() keeps those, and the script and extensions survive only as far as ULocale.toLocale carries them.
 */
public final class Locale$Builder {
    private final ULocale.Builder b = new ULocale.Builder();

    public Locale$Builder() {}

    private static IllformedLocaleException ill(android.icu.util.IllformedLocaleException e) {
        IllformedLocaleException x = new IllformedLocaleException(e.getMessage(), e.getErrorIndex());
        x.initCause(e);
        return x;
    }

    public Locale$Builder setLocale(Locale locale) {
        try { b.setLocale(ULocale.forLocale(locale)); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder setLanguageTag(String languageTag) {
        try { b.setLanguageTag(languageTag); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder setLanguage(String language) {
        try { b.setLanguage(language); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder setScript(String script) {
        try { b.setScript(script); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder setRegion(String region) {
        try { b.setRegion(region); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder setVariant(String variant) {
        try { b.setVariant(variant); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder setExtension(char key, String value) {
        try { b.setExtension(key, value); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder setUnicodeLocaleKeyword(String key, String type) {
        try { b.setUnicodeLocaleKeyword(key, type); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder addUnicodeLocaleAttribute(String attribute) {
        try { b.addUnicodeLocaleAttribute(attribute); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder removeUnicodeLocaleAttribute(String attribute) {
        try { b.removeUnicodeLocaleAttribute(attribute); } catch (android.icu.util.IllformedLocaleException e) { throw ill(e); }
        return this;
    }

    public Locale$Builder clear() {
        b.clear();
        return this;
    }

    public Locale$Builder clearExtensions() {
        b.clearExtensions();
        return this;
    }

    public Locale build() {
        return b.build().toLocale();
    }
}

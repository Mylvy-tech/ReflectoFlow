package com.mylvy.reflectoflow.BusinessLayer;

import java.util.Locale;

// The site speaks French and English. Any other language, or none, becomes French.
public final class SupportedLanguage {

    public static final String FRENCH = "fr";
    public static final String ENGLISH = "en";

    private SupportedLanguage() {
    }

    // "en", "en-US" or "en-CA" give "en"; everything else gives "fr"
    public static String from(Locale locale) {
        if (locale != null && ENGLISH.equals(locale.getLanguage())) {
            return ENGLISH;
        }
        return FRENCH;
    }
}

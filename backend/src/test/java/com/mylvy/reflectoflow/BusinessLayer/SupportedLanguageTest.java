package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;

class SupportedLanguageTest {

    // Fails if a Visitor who uses the site in English gets French emails
    @Test
    void english_givesEn_withOrWithoutACountry() {
        assertThat(SupportedLanguage.from(Locale.forLanguageTag("en"))).isEqualTo("en");
        assertThat(SupportedLanguage.from(Locale.forLanguageTag("en-US"))).isEqualTo("en");
    }

    // Fails if an unknown or missing language is stored (the database only accepts fr and en)
    @Test
    void frenchOtherOrMissing_giveFr() {
        assertThat(SupportedLanguage.from(Locale.forLanguageTag("fr-CA"))).isEqualTo("fr");
        assertThat(SupportedLanguage.from(Locale.forLanguageTag("es"))).isEqualTo("fr");
        assertThat(SupportedLanguage.from(null)).isEqualTo("fr");
    }
}

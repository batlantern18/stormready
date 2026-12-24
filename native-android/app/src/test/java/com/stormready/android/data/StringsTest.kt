package com.stormready.android.data

import kotlin.test.assertEquals
import org.junit.Test

class StringsTest {
  @Test
  fun englishLocaleUsesEnglishCopy() {
    val s = Strings("en")
    assertEquals("English", s.t("English", "Español"))
    assertEquals("United States", s.countryName("US"))
    assertEquals("Official state lookup", s.confidence(ZoneConfidence.AUTHORITATIVE))
    assertEquals("Community-mapped — verify locally", s.confidence(ZoneConfidence.COMMUNITY))
    assertEquals("Enter it yourself", s.confidence(ZoneConfidence.MANUAL_ONLY))
  }

  @Test
  fun spanishLocaleUsesSpanishCopy() {
    val s = Strings("es")
    assertEquals("Español", s.t("English", "Español"))
    assertEquals("Estados Unidos", s.countryName("US"))
    assertEquals("México", s.countryName("MX"))
    assertEquals("Consulta oficial estatal", s.confidence(ZoneConfidence.AUTHORITATIVE))
  }

  @Test
  fun templatesReplacePlaceholders() {
    assertEquals("Hello 5", Strings("en").t("Hello {0}", "Hola {0}", 5))
  }

  @Test
  fun labelFormats() {
    val s = Strings("en")
    assertEquals("5 min", s.minutesLabel(5))
    assertEquals("2.0 mi", s.milesLabel(2.0))
    assertEquals("1.5 h", s.hoursLabel(1.5))
    assertEquals("3%", s.percent(3))
  }
}

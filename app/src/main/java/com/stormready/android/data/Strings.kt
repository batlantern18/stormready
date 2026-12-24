package com.stormready.android.data

import androidx.compose.runtime.staticCompositionLocalOf

/** Bilingual copy for the native app. Every user-facing string carries its
 * English and Spanish text together so no key can go untranslated, and a few
 * helpers adapt country-specific wording (U.S. vs Mexico). */
class Strings(val locale: String) {
  val isEs: Boolean get() = locale == "es"

  fun t(en: String, es: String): String = if (isEs) es else en

  fun t(en: String, es: String, vararg values: Any?): String {
    var text = t(en, es)
    values.forEachIndexed { index, value -> text = text.replace("{$index}", value.toString()) }
    return text
  }

  fun countryName(country: String): String = when (country.uppercase(java.util.Locale.US)) {
    "MX" -> t("México", "México")
    else -> t("United States", "Estados Unidos")
  }

  fun confidence(confidence: ZoneConfidence): String = when (confidence) {
    ZoneConfidence.AUTHORITATIVE -> t("Official state lookup", "Consulta oficial estatal")
    ZoneConfidence.COMMUNITY -> t("Community-mapped — verify locally", "Mapeado por la comunidad — verifica localmente")
    ZoneConfidence.MANUAL_ONLY -> t("Enter it yourself", "Ingrésalo tú mismo")
  }

  fun monthDay(epochMs: Long): String {
    val pattern = if (isEs) "d 'de' MMMM 'de' yyyy" else "MMM d, yyyy"
    return java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault())
      .format(java.time.format.DateTimeFormatter.ofPattern(pattern, if (isEs) java.util.Locale("es") else java.util.Locale.US))
  }

  fun dateTime(epochMs: Long): String {
    val pattern = if (isEs) "d 'de' MMMM 'de' yyyy · h:mm a" else "MMM d, yyyy · h:mm a"
    return java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault())
      .format(java.time.format.DateTimeFormatter.ofPattern(pattern, if (isEs) java.util.Locale("es") else java.util.Locale.US))
  }

  fun timeOfDay(epochMs: Long): String {
    val pattern = if (isEs) "h:mm a" else "h:mm a"
    return java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault())
      .format(java.time.format.DateTimeFormatter.ofPattern(pattern, if (isEs) java.util.Locale("es") else java.util.Locale.US))
  }

  fun minutesLabel(minutes: Int): String = t("{0} min", "{0} min", minutes)
  fun milesLabel(miles: Double): String = t("{0} mi", "{0} mi", "%.1f".format(java.util.Locale.US, miles))
  fun hoursLabel(hours: Double): String = t("{0} h", "{0} h", "%.1f".format(java.util.Locale.US, hours))
  fun percent(percent: Int): String = t("{0}%", "{0}%", percent)
}

val LocalStrings = staticCompositionLocalOf { Strings("en") }

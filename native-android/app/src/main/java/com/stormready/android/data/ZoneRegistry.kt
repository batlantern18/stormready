package com.stormready.android.data

import com.stormready.android.data.offline.RoutePoint

enum class ZoneConfidence(val key: String) {
  AUTHORITATIVE("authoritative"),
  COMMUNITY("community"),
  MANUAL_ONLY("manual-only"),
}

data class ZoneProvider(
  val id: String,
  val country: String,
  val regions: List<String>,
  val label: String,
  val authority: String,
  val authorityUrl: String,
  val confidence: ZoneConfidence,
  val hasLookup: Boolean = false,
)

val ZONE_PROVIDERS = listOf(
  ZoneProvider(
    id = "florida-dem", country = "US", regions = listOf("fl", "florida"),
    label = "Florida Know Your Zone (DEM)", authority = "Florida Division of Emergency Management",
    authorityUrl = "https://www.floridadisaster.org/knowyourzone/",
    confidence = ZoneConfidence.AUTHORITATIVE, hasLookup = true,
  ),
  ZoneProvider(
    id = "us-fema-regions", country = "US", regions = listOf("*"),
    label = "Find your state emergency management agency", authority = "FEMA regional and state directory",
    authorityUrl = "https://www.fema.gov/about/organization/regions",
    confidence = ZoneConfidence.MANUAL_ONLY,
  ),
  ZoneProvider(
    id = "us-ready-state-local", country = "US", regions = listOf("*"),
    label = "State and local emergency information", authority = "Ready.gov",
    authorityUrl = "https://www.ready.gov/state-local-information",
    confidence = ZoneConfidence.MANUAL_ONLY,
  ),
  ZoneProvider(
    id = "mx-proteccion-civil", country = "MX", regions = listOf("*"),
    label = "Mexico Protección Civil", authority = "Coordinación Nacional de Protección Civil",
    authorityUrl = "https://www.gob.mx/proteccioncivil",
    confidence = ZoneConfidence.MANUAL_ONLY,
  ),
  ZoneProvider(
    id = "mx-cenapred", country = "MX", regions = listOf("*"),
    label = "CENAPRED risk atlas", authority = "Atlas Nacional de Riesgos (CENAPRED)",
    authorityUrl = "https://www.atlasnacionalderiesgos.gob.mx/",
    confidence = ZoneConfidence.MANUAL_ONLY,
  ),
)

fun providersFor(country: String, region: String? = null): List<ZoneProvider> {
  val normalized = region?.trim()?.lowercase(java.util.Locale.US).orEmpty()
  val forCountry = ZONE_PROVIDERS.filter { it.country == country }
  val regional = if (normalized.isEmpty()) emptyList() else forCountry.filter { normalized in it.regions && "*" !in it.regions }
  val regionalIds = regional.map { it.id }.toSet()
  val catchAll = forCountry.filter { "*" in it.regions && it.id !in regionalIds }
  return regional + catchAll
}

fun providerForCountryAndRegion(country: String, region: String? = null): ZoneProvider? =
  providersFor(country, region).firstOrNull { it.hasLookup }

data class ZoneLookup(
  val zone: String,
  val county: String,
  val status: String,
  val provider: ZoneProvider,
)

object ZoneLookupService {
  /** Returns null when the region has no automated provider or lookup failed. */
  fun lookup(country: String, region: String?, point: RoutePoint): ZoneLookup? {
    val provider = providerForCountryAndRegion(country, region) ?: return null
    if (provider.id != "florida-dem") return null
    return when (val result = FloridaZoneRepository.lookup(point.latitude, point.longitude)) {
      is FloridaZoneResult.Found -> ZoneLookup(result.zone, result.county, result.status, provider)
      else -> null
    }
  }
}

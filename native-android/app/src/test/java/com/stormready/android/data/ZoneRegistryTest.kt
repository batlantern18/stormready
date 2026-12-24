package com.stormready.android.data

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import org.junit.Test

class ZoneRegistryTest {
  @Test
  fun providersForCountryReturnsCatchAllOnly() {
    val providers = providersFor("US")
    assertEquals(
      listOf("us-fema-regions", "us-ready-state-local"),
      providers.map { it.id },
    )
    assertFalse(providers.first { it.id == "us-fema-regions" }.hasLookup)
  }

  @Test
  fun providersForCountryAndRegionKeepsRegionalAndCatchAll() {
    val providers = providersFor("US", "fl")
    assertEquals(
      listOf("florida-dem", "us-fema-regions", "us-ready-state-local"),
      providers.map { it.id },
    )
  }

  @Test
  fun providersForUnknownRegionReturnsCatchAllOnly() {
    val providers = providersFor("US", "zz")
    assertEquals(
      listOf("us-fema-regions", "us-ready-state-local"),
      providers.map { it.id },
    )
  }

  @Test
  fun providersForMexicoReturnsCommunityProviders() {
    val providers = providersFor("MX")
    assertEquals(
      listOf("mx-proteccion-civil", "mx-cenapred"),
      providers.map { it.id },
    )
  }

  @Test
  fun providerForCountryAndRegionReturnsAutomatedLookupOnly() {
    assertNull(providerForCountryAndRegion("US"))
    assertNull(providerForCountryAndRegion("MX"))
    assertEquals("florida-dem", providerForCountryAndRegion("US", "fl")!!.id)
  }

  @Test
  fun zoneConfidenceKeysAreStable() {
    assertEquals("authoritative", ZoneConfidence.AUTHORITATIVE.key)
    assertEquals("community", ZoneConfidence.COMMUNITY.key)
    assertEquals("manual-only", ZoneConfidence.MANUAL_ONLY.key)
  }
}

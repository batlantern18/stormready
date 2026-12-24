package com.stormready.android.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.stormready.android.data.FloridaZoneRepository
import com.stormready.android.data.FloridaZoneResult
import com.stormready.android.data.LocalStrings
import com.stormready.android.data.Plan
import com.stormready.android.data.SavedMapArea
import com.stormready.android.data.ShelterRepository
import com.stormready.android.data.ShelterSearchResult
import com.stormready.android.data.Strings
import com.stormready.android.data.ZoneLookupService
import com.stormready.android.data.hasHomeCoordinates
import com.stormready.android.data.offline.LocationHelper
import com.stormready.android.data.offline.RoutePoint
import com.stormready.android.data.providersFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Trusted evacuation-zone providers and shelter listings, adapted to country
 * and state/region so every source names its confidence level. */
@Composable
internal fun ZoneAndShelterTools(
  plan: Plan,
  model: StormReadyViewModel,
  area: SavedMapArea?,
  location: RoutePoint?,
  s: Strings,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val homePoint = if (plan.hasHomeCoordinates()) RoutePoint(plan.homeLatitude!!, plan.homeLongitude!!) else null
  val searchPoint = location ?: homePoint
  var shelterQuery by remember(plan.homeAddress) { mutableStateOf(plan.homeAddress) }
  var shelterResult by remember { mutableStateOf<ShelterSearchResult?>(null) }
  var shelterChecking by remember { mutableStateOf(false) }
  var zoneMessage by remember { mutableStateOf("") }
  var zoneChecking by remember { mutableStateOf(false) }
  var showProviders by remember { mutableStateOf(false) }

  fun openUrl(url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
  }

  fun openDirections(lat: Double, lon: Double, name: String) {
    val label = android.net.Uri.encode(name)
    val uri = "geo:$lat,$lon?q=$lat,$lon($label)".toUri()
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
  }

  AppCard {
    Eyebrow(s.t("LOCAL SHELTERS", "REFUGIOS LOCALES"))
    val shelters = shelterResult?.let { (it as? ShelterSearchResult.Success)?.shelters } ?: area?.shelters.orEmpty()
    Text(
      s.t("U.S. listings come from FEMA; Mexico listings come from OpenStreetMap community data. Call ahead to confirm availability and access.",
        "Las listas de EE. UU. provienen de FEMA; las de México de datos comunitarios de OpenStreetMap. Llama antes para confirmar disponibilidad y acceso."),
      color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
    )
    OutlinedTextField(shelterQuery, { shelterQuery = it.take(300) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
      label = { Text(s.t("Address, city, or postal code", "Dirección, ciudad o código postal")) }, singleLine = true)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 7.dp)) {
      SecondaryAction(if (shelterChecking) s.t("Searching…", "Buscando…") else s.t("Search shelters", "Buscar refugios"), false) {
        val query = shelterQuery.trim()
        if (query.isEmpty() && searchPoint == null) return@SecondaryAction
        shelterChecking = true
        scope.launch {
          val result = withContext(Dispatchers.IO) {
            if (query.isEmpty()) {
              val place = shelterResult as? ShelterSearchResult.Success
              val country = place?.countryCode ?: area?.countryCode ?: plan.country
              ShelterRepository.searchCoordinates(searchPoint!!.latitude, searchPoint.longitude, country, s)
            } else ShelterRepository.search(query, s)
          }
          shelterChecking = false
          shelterResult = result
        }
      }
      if (searchPoint != null) SecondaryAction(s.t("Near me", "Cerca de mí"), false) {
        shelterChecking = true
        scope.launch {
          shelterResult = withContext(Dispatchers.IO) {
            ShelterRepository.searchCoordinates(searchPoint.latitude, searchPoint.longitude, area?.countryCode ?: plan.country, s)
          }
          shelterChecking = false
        }
      }
    }
    when (val result = shelterResult) {
      is ShelterSearchResult.Failure -> Text(result.message, color = Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
      is ShelterSearchResult.Success -> if (result.shelters.isEmpty()) {
        Text(s.t("No shelter listings were returned within about 31 miles. Contact local emergency management.", "No se encontraron refugios en un radio de ~50 km. Contacta a protección civil local."), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
      }
      null -> Unit
    }
    shelters.take(15).forEach { shelter ->
      Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(shelter.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(listOf(s.milesLabel(shelter.distanceMiles), shelter.address, shelter.city).filter(String::isNotBlank).joinToString(" · "),
          color = Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp))
        if (shelter.phone.isNotBlank()) Text(s.t("Phone: {0}", "Teléfono: {0}", shelter.phone), color = Ink, fontSize = 11.sp)
        SecondaryAction(s.t("Open directions", "Abrir indicaciones"), false) {
          openDirections(shelter.latitude, shelter.longitude, shelter.name)
        }
        HorizontalDivider(color = Line)
      }
    }
    if (shelters.size > 15) Text(s.t("Showing the 15 closest of {0} listings.", "Mostrando los 15 más cercanos de {0}.", shelters.size), color = Muted, fontSize = 11.sp)
  }

  AppCard {
    Eyebrow(s.t("YOUR EVACUATION ZONE", "TU ZONA DE EVACUACIÓN"))
    Text(
      if (plan.zone.isBlank()) s.t("No zone recorded", "Sin zona registrada")
      else if (plan.zoneSource == "florida") s.t("Florida Zone {0}{1}", "Zona de Florida {0}{1}", plan.zone,
        plan.zoneCounty.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty())
      else s.t("Zone {0}", "Zona {0}", plan.zone),
      color = Ink, fontWeight = FontWeight.SemiBold,
    )
    if (plan.zoneCheckedAt > 0L) {
      val sourceLabel = if (plan.zoneSource == "florida") s.t("Official lookup", "Consulta oficial") else s.t("Entered manually", "Ingresada manualmente")
      Text("$sourceLabel · ${s.monthDay(plan.zoneCheckedAt)}${if (plan.zoneSource == "florida" && plan.zoneStatus.isNotBlank()) " · ${plan.zoneStatus}" else ""}",
        color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
    }
    if (plan.zoneNotes.isNotBlank()) Text(plan.zoneNotes, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
    Text(
      s.t("Always follow current directions from your local emergency authority. StormReady does not make evacuation decisions.",
        "Sigue siempre las indicaciones vigentes de tu autoridad local. StormReady no toma decisiones de evacuación."),
      color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp),
    )
    OutlinedTextField(plan.zone, { model.setZone(it) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
      label = { Text(s.t("Zone from your local authority", "Zona según tu autoridad local")) }, singleLine = true)
    OutlinedTextField(plan.zoneNotes, { model.setZoneNotes(it) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
      label = { Text(s.t("Notes (shelter route, meeting point)", "Notas (ruta al refugio, punto de encuentro)")) }, singleLine = true)
    if (zoneMessage.isNotBlank()) Text(zoneMessage, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
      SecondaryAction(if (zoneChecking) s.t("Looking up zone…", "Consultando zona…") else s.t("Check official zone", "Consultar zona oficial"), false) {
        if (zoneChecking) return@SecondaryAction
        zoneChecking = true
        zoneMessage = ""
        scope.launch {
          val point = location ?: homePoint ?: area?.let { RoutePoint(it.latitude, it.longitude) }
          if (point == null) {
            zoneMessage = s.t("Add your home location, use my location, or save a map area first.", "Añade tu ubicación de casa, usa mi ubicación o guarda un área primero.")
          } else {
            val region = plan.state.ifBlank { area?.region.orEmpty() }
            val lookup = withContext(Dispatchers.IO) { ZoneLookupService.lookup(plan.country, region, point) }
            zoneMessage = if (lookup != null) {
              model.setZoneVerification(lookup.zone, lookup.county, lookup.status, lookup.provider.id, lookup.provider.authorityUrl)
              s.t("Official zone lookup complete. Verify current directions locally.", "Consulta oficial completa. Verifica las indicaciones locales.")
            } else {
              val fallback = withContext(Dispatchers.IO) { FloridaZoneRepository.lookup(point.latitude, point.longitude) }
              if (fallback is FloridaZoneResult.Found) {
                model.setFloridaZone(fallback.zone, fallback.county, fallback.status)
                s.t("Florida zone found. Verify current directions locally.", "Se encontró la zona de Florida. Verifica las indicaciones locales.")
              } else s.t("No official automated zone lookup covers this location. Enter the zone published by local emergency management.", "No hay consulta oficial automatizada para esta ubicación. Ingresa la zona publicada por protección civil local.")
            }
          }
          zoneChecking = false
        }
      }
      SecondaryAction(if (showProviders) s.t("Hide sources", "Ocultar fuentes") else s.t("Trusted sources", "Fuentes confiables"), false) {
        showProviders = !showProviders
      }
    }
    if (showProviders) {
      HorizontalDivider(color = Line, modifier = Modifier.padding(top = 8.dp))
      val region = plan.state.ifBlank { area?.region.orEmpty() }
      val providers = providersFor(plan.country, region)
      providers.forEach { provider ->
        Column(Modifier.fillMaxWidth().clickable { openUrl(provider.authorityUrl) }.padding(vertical = 8.dp)) {
          Text(provider.label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          Text("${s.confidence(provider.confidence)} · ${provider.authority}", color = Muted, fontSize = 11.sp)
          Text(provider.authorityUrl, color = LinkInk, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          HorizontalDivider(color = Line)
        }
      }
    }
  }
}

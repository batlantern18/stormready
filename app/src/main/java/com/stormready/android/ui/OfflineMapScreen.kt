package com.stormready.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.stormready.android.data.LocalStrings
import com.stormready.android.data.OfflineStore
import com.stormready.android.data.Plan
import com.stormready.android.data.SavedMapArea
import com.stormready.android.data.Strings
import com.stormready.android.data.hasHomeCoordinates
import com.stormready.android.data.offline.DownloadToken
import com.stormready.android.data.offline.Geocoding
import com.stormready.android.data.offline.LocationHelper
import com.stormready.android.data.offline.OfflineDestination
import com.stormready.android.data.offline.OfflineDestinationIndex
import com.stormready.android.data.offline.OfflineRoadNetwork
import com.stormready.android.data.offline.OfflineRoute
import com.stormready.android.data.offline.OfflineTileRepository
import com.stormready.android.data.offline.OnlineRouter
import com.stormready.android.data.offline.RoadDownloadCancelledError
import com.stormready.android.data.offline.RouteOutOfAreaError
import com.stormready.android.data.offline.RoutePoint
import com.stormready.android.data.offline.corridorBounds
import com.stormready.android.data.offline.distanceAlongRouteMeters
import com.stormready.android.data.offline.distanceToRouteMeters
import com.stormready.android.data.offline.downloadOfflineDestinationIndex
import com.stormready.android.data.offline.downloadOfflineRoadNetworkTiled
import com.stormready.android.data.offline.mergeOfflineRoadNetworks
import com.stormready.android.data.offline.routeOffline
import com.stormready.android.data.offline.searchOfflineDestinations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** Native offline map with saved styled MapLibre tiles, downloaded OSM roads,
 * an offline destination index, on-device routing, and guidance. */
@Composable
fun MapScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val s = LocalStrings.current
  val scope = rememberCoroutineScope()
  var roads by remember { mutableStateOf<OfflineRoadNetwork?>(null) }
  var destinationIndex by remember { mutableStateOf<OfflineDestinationIndex?>(null) }
  var currentLocation by remember { mutableStateOf<RoutePoint?>(null) }
  val homePoint = if (plan.hasHomeCoordinates()) RoutePoint(plan.homeLatitude!!, plan.homeLongitude!!) else null
  var center by remember { mutableStateOf(homePoint ?: RoutePoint(27.95, -82.46)) }
  var scale by remember { mutableDoubleStateOf(11.5) }
  var following by remember { mutableStateOf(true) }
  var route by remember { mutableStateOf<OfflineRoute?>(null) }
  var guidance by remember { mutableStateOf(false) }
  var offRoute by remember { mutableStateOf(false) }
  var activeStep by remember { mutableIntStateOf(0) }
  var remainingMeters by remember { mutableDoubleStateOf(0.0) }
  var status by remember { mutableStateOf("") }
  var error by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var progress by remember { mutableIntStateOf(0) }
  var progressTotal by remember { mutableIntStateOf(1) }
  var token by remember { mutableStateOf<DownloadToken?>(null) }
  var areaQuery by rememberSaveable { mutableStateOf(plan.homeAddress) }
  var destQuery by rememberSaveable { mutableStateOf("") }
  var destResults by remember { mutableStateOf<List<OfflineDestination>>(emptyList()) }
  var showUrl by remember { mutableStateOf(false) }

  val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
    if (granted.values.any { it }) {
      scope.launch {
        val loc = withContext(Dispatchers.IO) { LocationHelper.currentLocation(context) }
        loc?.let { location ->
          currentLocation = location
          if (following) center = location
        }
      }
    }
  }

  val area = plan.mapArea
  val destination = plan.destinationLatitude?.let { lat ->
    plan.destinationLongitude?.let { lon -> RoutePoint(lat, lon) }
  }
  val latestRoute by rememberUpdatedState(route)
  val latestGuidance by rememberUpdatedState(guidance)
  val latestFollowing by rememberUpdatedState(following)

  LaunchedEffect(area?.roadsPath, area?.destinationsPath) {
    withContext(Dispatchers.IO) {
      val loadedRoads = OfflineStore.loadRoads(context, area?.roadsPath)
      val loadedDestinations = OfflineStore.loadDestinations(context, area?.destinationsPath)
      withContext(Dispatchers.Main) {
        roads = loadedRoads
        destinationIndex = loadedDestinations
        if (area != null) {
          val bounds = loadedRoads?.bounds
          val west = bounds?.getOrNull(0) ?: area.longitude - 0.035
          val south = bounds?.getOrNull(1) ?: area.latitude - 0.035
          val east = bounds?.getOrNull(2) ?: area.longitude + 0.035
          val north = bounds?.getOrNull(3) ?: area.latitude + 0.035
          center = RoutePoint((south + north) / 2, (west + east) / 2)
          val latSpan = max(0.02, north - south)
          val lonSpan = max(0.02, (east - west) * max(0.45, cos(Math.toRadians(area.latitude))))
          scale = (ln(360.0 / max(latSpan, lonSpan)) / ln(2.0)).coerceIn(5.0, 15.0)
        }
      }
    }
  }

  LaunchedEffect(plan.locale, destQuery, destinationIndex) {
    val index = destinationIndex
    destResults = if (index != null && destQuery.trim().length >= 2) searchOfflineDestinations(index, destQuery) else emptyList()
  }

  LaunchedEffect(LocationHelper.hasPermission(context)) {
    if (!LocationHelper.hasPermission(context)) return@LaunchedEffect
    LocationHelper.locationFlow(context).collectLatest { loc ->
      currentLocation = loc
      if (latestFollowing) center = loc
      val currentRoute = latestRoute
      if (latestGuidance && currentRoute != null && currentRoute.geometry.size >= 2) {
        val (distance, index) = distanceToRouteMeters(loc, currentRoute.geometry)
        offRoute = distance > 90
        val stepIdx = currentRoute.steps.indexOfLast { it.coordinateIndex <= index }.coerceAtLeast(0)
        activeStep = stepIdx
        remainingMeters = distanceAlongRouteMeters(currentRoute.geometry, index, currentRoute.geometry.size - 1)
      }
    }
  }

  fun requestLocation() {
    if (LocationHelper.hasPermission(context)) scope.launch {
      val result = withContext(Dispatchers.IO) {
        val loc = LocationHelper.currentLocation(context)
        loc to loc?.let { Geocoding.reverse(it.latitude, it.longitude)?.label }
      }
      result.first?.let { loc ->
        currentLocation = loc
        center = loc
        following = true
        areaQuery = result.second ?: "${"%.4f".format(java.util.Locale.US, loc.latitude)}, ${"%.4f".format(java.util.Locale.US, loc.longitude)}"
      }
    } else locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
  }

  fun saveArea(centerPoint: RoutePoint, label: String) {
    if (busy) return
    busy = true
    error = ""
    status = s.t("Downloading road network…", "Descargando red de carreteras…")
    progress = 0
    val cancel = DownloadToken()
    token = cancel
    scope.launch {
      val result = withContext(Dispatchers.IO) {
        val padLat = 0.035
        val padLon = 0.035 / max(0.45, cos(Math.toRadians(centerPoint.latitude)))
        val bounds = listOf(
          centerPoint.longitude - padLon, centerPoint.latitude - padLat,
          centerPoint.longitude + padLon, centerPoint.latitude + padLat,
        )
        val reverse = Geocoding.reverse(centerPoint.latitude, centerPoint.longitude)
        val roadsNetwork = downloadOfflineRoadNetworkTiled(
          bounds,
          detail = "core",
          onProgress = { done, total ->
            launch(Dispatchers.Main) { progress = done; progressTotal = maxOf(1, total) }
          },
          token = cancel,
        )
        val countryCode = reverse?.countryCode?.ifBlank { plan.country } ?: plan.country
        val shelters = com.stormready.android.data.ShelterRepository
          .searchCoordinates(centerPoint.latitude, centerPoint.longitude, countryCode, s)
        var destinationIndex: OfflineDestinationIndex? = null
        val destinationFile = try {
          withContext(Dispatchers.Main) {
            status = s.t("Downloading address & place index…", "Descargando índice de direcciones y lugares…")
          }
          destinationIndex = downloadOfflineDestinationIndex(bounds, token = cancel)
          OfflineStore.saveDestinations(context, destinationIndex!!)
        } catch (cancelled: RoadDownloadCancelledError) {
          throw cancelled
        } catch (_: Throwable) { null }
        cancel.check()
        withContext(Dispatchers.Main) {
          status = s.t("Downloading light and dark offline map tiles…", "Descargando mosaicos sin conexión claros y oscuros…")
        }
        var lightTiles: Long? = null
        var darkTiles: Long? = null
        var tileFailure: Throwable? = null
        try {
          lightTiles = OfflineTileRepository.download(context, bounds, OfflineTileRepository.LIGHT_STYLE, cancel) { done, total, bytes ->
            launch(Dispatchers.Main) {
              progress = done.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
              progressTotal = total.coerceAtLeast(1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
              status = s.t("Downloading light map style · {0} MB", "Descargando mapa claro · {0} MB", bytes / (1024 * 1024))
            }
          }
          cancel.check()
          darkTiles = OfflineTileRepository.download(context, bounds, OfflineTileRepository.DARK_STYLE, cancel) { done, total, bytes ->
            launch(Dispatchers.Main) {
              progress = done.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
              progressTotal = total.coerceAtLeast(1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
              status = s.t("Downloading dark map style · {0} MB", "Descargando mapa oscuro · {0} MB", bytes / (1024 * 1024))
            }
          }
        } catch (cancelled: RoadDownloadCancelledError) {
          throw cancelled
        } catch (failure: Throwable) {
          tileFailure = failure
        }
        cancel.check()
        val roadsFile = OfflineStore.saveRoads(context, roadsNetwork)
          ?: throw IllegalStateException("The downloaded road data could not be saved on this device.")
        val saved = SavedMapArea(
          label = label.ifBlank { reverse?.label?.take(90) ?: "${"%.3f".format(java.util.Locale.US, centerPoint.latitude)}, ${"%.3f".format(java.util.Locale.US, centerPoint.longitude)}" },
          latitude = centerPoint.latitude, longitude = centerPoint.longitude,
          county = reverse?.county.orEmpty(), region = reverse?.state.orEmpty(), countryCode = countryCode,
          roadsPath = roadsFile, destinationsPath = destinationFile,
          lightTileRegionIds = listOfNotNull(lightTiles), darkTileRegionIds = listOfNotNull(darkTiles),
          savedAt = System.currentTimeMillis(),
          partialRoads = roadsNetwork.partial, missingRoadSections = roadsNetwork.missingSections,
          partialDestinations = destinationIndex?.partial ?: true,
          missingDestinationSections = destinationIndex?.missingSections ?: 0,
          shelters = if (shelters is com.stormready.android.data.ShelterSearchResult.Success) shelters.shelters.take(50) else emptyList(),
          shelterCheckedAt = if (shelters is com.stormready.android.data.ShelterSearchResult.Success) System.currentTimeMillis() else 0L,
        )
        if (tileFailure != null && lightTiles == null && darkTiles == null) {
          throw IllegalStateException(tileFailure.message ?: "The offline basemap could not be downloaded.")
        }
        Triple(saved, roadsNetwork, destinationFile?.let { OfflineStore.loadDestinations(context, it) })
      }
      withContext(Dispatchers.Main) {
        busy = false
        token = null
        area?.lightTileRegionIds.orEmpty().forEach { oldId -> if (oldId != result.first.lightTileRegionIds.firstOrNull()) runCatching { OfflineTileRepository.delete(context, oldId) } }
        area?.darkTileRegionIds.orEmpty().forEach { oldId -> if (oldId != result.first.darkTileRegionIds.firstOrNull()) runCatching { OfflineTileRepository.delete(context, oldId) } }
        roads = result.second
        destinationIndex = result.third
        model.saveMapArea(result.first)
        center = centerPoint
        following = false
        route = null
        guidance = false
        status = s.t("Offline map saved. Routing works without a connection.", "Mapa sin conexión guardado. Las rutas funcionan sin internet.")
        if (result.first.partialRoads || result.first.partialDestinations || result.first.destinationsPath == null || result.first.lightTileRegionIds.isEmpty() || result.first.darkTileRegionIds.isEmpty()) {
          error = s.t("Some map sections did not download; saved roads are usable but incomplete.", "Algunas secciones no se descargaron; las carreteras guardadas son útiles pero incompletas.")
        }
      }
    }.invokeOnCompletion { failure ->
      if (failure != null) {
        scope.launch {
          busy = false
          token = null
          error = if (failure is RoadDownloadCancelledError) s.t("Map download cancelled.", "Descarga del mapa cancelada.")
          else failure.message ?: s.t("The offline map could not be saved.", "No se pudo guardar el mapa sin conexión.")
        }
      }
    }
  }

  fun calculateRoute(destinationPoint: RoutePoint) {
    if (busy) return
    val origin = currentLocation
    if (origin == null) {
      error = s.t("Tap My location before starting a route. Directions then begin from where you are.", "Toca Mi ubicación antes de iniciar una ruta. Así las indicaciones empiezan donde estás.")
      return
    }
    busy = true
    error = ""
    status = s.t("Calculating route…", "Calculando ruta…")
    val cancel = DownloadToken()
    token = cancel
    scope.launch {
      var corridorFile: String? = null
      try {
      val outcome = withContext(Dispatchers.IO) {
        val network = roads ?: area?.roadsPath?.let { OfflineStore.loadRoads(context, it) }
        if (network != null) {
          try {
            return@withContext Result.success(routeOffline(network, origin, destinationPoint) to false)
          } catch (_: RouteOutOfAreaError) { /* try online / corridor below */ }
        }
        // Online fallback for guidance right now, plus a corridor download so
        // the same trip works offline next time.
        var online: OfflineRoute? = null
        try { online = OnlineRouter.fetchRoute(origin, destinationPoint) } catch (_: Throwable) { }
        if (area != null) {
          try {
            val corridor = downloadOfflineRoadNetworkTiled(
              corridorBounds(origin, destinationPoint), detail = "core", token = cancel,
            )
            val merged = mergeOfflineRoadNetworks(listOfNotNull(network, corridor))
            val file = OfflineStore.saveRoads(context, merged)
            if (file != null) {
              corridorFile = file
              val offline = runCatching { routeOffline(merged, origin, destinationPoint) }.getOrNull()
              if (offline != null) return@withContext Result.success(offline to false)
            }
          } catch (cancelled: RoadDownloadCancelledError) {
            throw cancelled
          } catch (_: Throwable) { }
        }
        if (online != null) Result.success(online to true) else Result.failure(
          IllegalStateException(s.t("No route could be found. Download a map covering both points, or check your connection.", "No se encontró una ruta. Descarga un mapa que cubra ambos puntos o revisa tu conexión."))
        )
      }
      withContext(Dispatchers.Main) {
        busy = false
        token = null
        if (corridorFile != null) {
          model.updateMapArea { it.copy(roadsPath = corridorFile, savedAt = System.currentTimeMillis()) }
        }
        outcome.onSuccess { (foundRoute, online) ->
          route = foundRoute
          guidance = true
          activeStep = 0
          offRoute = false
          remainingMeters = foundRoute.distance
          status = if (online) s.t("Showing an online route for guidance. No offline road data was added.", "Se muestra una ruta en línea para la guía. No se agregaron carreteras sin conexión.")
              else s.t("Offline route ready. Turn-by-turn guidance started.", "Ruta sin conexión lista. Guía paso a paso iniciada.")
        }.onFailure { failure ->
          error = failure.message ?: s.t("Could not calculate a route.", "No se pudo calcular la ruta.")
        }
      }
      token = null
      } catch (failure: Throwable) {
        busy = false
        token = null
        error = failure.message ?: s.t("Could not calculate a route.", "No se pudo calcular la ruta.")
      }
    }
  }

  fun downloadMissingStyles() {
    val savedArea = area ?: return
    if (busy) return
    val bounds = roads?.bounds ?: listOf(
      savedArea.longitude - 0.035 / max(0.45, cos(Math.toRadians(savedArea.latitude))),
      savedArea.latitude - 0.035,
      savedArea.longitude + 0.035 / max(0.45, cos(Math.toRadians(savedArea.latitude))),
      savedArea.latitude + 0.035,
    )
    val cancel = DownloadToken()
    token = cancel
    busy = true
    error = ""
    progress = 0
    progressTotal = 1
    status = s.t("Finishing offline map tiles…", "Terminando mosaicos sin conexión…")
    scope.launch {
      var addedLight: Long? = null
      var addedDark: Long? = null
      try {
        val result = withContext(Dispatchers.IO) {
          val light = if (savedArea.lightTileRegionIds.isEmpty()) OfflineTileRepository.download(context, bounds, OfflineTileRepository.LIGHT_STYLE, cancel) { done, total, _ ->
            launch(Dispatchers.Main) { progress = done.toInt(); progressTotal = total.coerceAtLeast(1).toInt() }
          } else null
          addedLight = light
          val dark = if (savedArea.darkTileRegionIds.isEmpty()) OfflineTileRepository.download(context, bounds, OfflineTileRepository.DARK_STYLE, cancel) { done, total, _ ->
            launch(Dispatchers.Main) { progress = done.toInt(); progressTotal = total.coerceAtLeast(1).toInt() }
          } else null
          addedDark = dark
          light to dark
        }
        val updated = savedArea.copy(
          lightTileRegionIds = savedArea.lightTileRegionIds + listOfNotNull(result.first),
          darkTileRegionIds = savedArea.darkTileRegionIds + listOfNotNull(result.second),
        )
        model.saveMapArea(updated)
        status = s.t("Offline basemap tiles are ready.", "Los mosaicos del mapa sin conexión están listos.")
      } catch (failure: Throwable) {
        if (addedLight != null || addedDark != null) {
          model.saveMapArea(savedArea.copy(
            lightTileRegionIds = savedArea.lightTileRegionIds + listOfNotNull(addedLight),
            darkTileRegionIds = savedArea.darkTileRegionIds + listOfNotNull(addedDark),
          ))
        }
        error = failure.message ?: s.t("Could not finish the offline basemap.", "No se pudo terminar el mapa sin conexión.")
      } finally {
        busy = false
        token = null
      }
    }
  }

  Column(modifier.fillMaxSize()) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Eyebrow(s.t("OFFLINE MAP & GUIDANCE", "MAPA SIN CONEXIÓN Y GUÍA"))
        Text(s.t("Plan routes without a connection", "Planifica rutas sin conexión"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
      }
      TextButton(onClick = { requestLocation() }) {
        Text(s.t("My location", "Mi ubicación"), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
      }
    }

    Box(
      Modifier.fillMaxWidth().weight(0.38f).padding(horizontal = 14.dp, vertical = 6.dp)
        .background(if (plan.darkTheme) Color(0xFF1A1A1A) else Color(0xFFE6EDE5), RoundedCornerShape(16.dp))
    ) {
      OfflineBasemap(
        modifier = Modifier.fillMaxSize(), center = center, zoom = scale, dark = plan.darkTheme,
        route = route, currentLocation = currentLocation, destination = destination,
        area = area?.let { RoutePoint(it.latitude, it.longitude) }, shelters = area?.shelters.orEmpty(),
        onUserMove = { following = false },
        onCameraIdle = { point, cameraZoom -> center = point; scale = cameraZoom },
      )
      Row(Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MapButton("+", s.t("Zoom in", "Acercar")) { scale = (scale + 1.0).coerceAtMost(15.0) }
        MapButton("−", s.t("Zoom out", "Alejar")) { scale = (scale - 1.0).coerceAtLeast(5.0) }
        MapButton(if (following) "◎" else "⌖", s.t("Follow location", "Seguir ubicación")) {
          following = !following
          if (following) currentLocation?.let { center = it }
        }
      }
      if (busy) CircularProgressIndicator(
        Modifier.align(Alignment.BottomStart).padding(10.dp).size(22.dp),
        color = Ink, strokeWidth = 2.dp,
      )
    }

    LazyColumn(
      modifier = Modifier.weight(0.62f).fillMaxWidth(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
    ) {
      item {
        if (status.isNotBlank()) Text(status, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        if (busy) LinearProgress(progress, progressTotal)
        if (busy && token != null) SecondaryAction(s.t("Cancel", "Cancelar"), false) { token?.cancel() }
        if (error.isNotBlank()) Text(error, color = Danger, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
      }
      item {
        AppCard {
          Eyebrow(s.t("SAVED OFFLINE AREA", "ÁREA SIN CONEXIÓN GUARDADA"))
          if (area == null) {
            Text(s.t("Save roads, addresses, and detailed light and dark map tiles for offline use. Each style is limited to 45 MB.", "Guarda carreteras, direcciones y mapas detallados claros y oscuros para usarlos sin conexión. Cada estilo está limitado a 45 MB."), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            Text(s.t("Search your address or use your location before saving so the offline map covers the right area.", "Busca tu dirección o usa tu ubicación antes de guardar para incluir el área correcta en el mapa sin conexión."), color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp))
            OutlinedTextField(areaQuery, { areaQuery = it.take(300) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
              label = { Text(s.t("Address, city, or postal code", "Dirección, ciudad o código postal")) }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
              SecondaryAction(s.t("Use my location", "Usar mi ubicación"), false) { requestLocation() }
              SecondaryAction(s.t("Search area", "Buscar área"), false) {
                val query = areaQuery.trim()
                if (query.isEmpty()) { error = s.t("Enter an address or use your location.", "Ingresa una dirección o usa tu ubicación."); return@SecondaryAction }
                error = ""
                scope.launch {
                  val place = withContext(Dispatchers.IO) { Geocoding.search(query) }
                  if (place == null) error = s.t("No location was found. Try a fuller address.", "No se encontró la ubicación. Prueba con una dirección más completa.")
                  else saveArea(RoutePoint(place.latitude, place.longitude), query.take(90))
                }
              }
            }
            Spacer(Modifier.height(8.dp))
            SecondaryAction(s.t("Download current map center", "Descargar centro del mapa"), false) {
              saveArea(center, s.t("Custom area", "Área personalizada"))
            }
          } else {
            Text(area.label, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("${s.monthDay(area.savedAt)} · ${roads?.roads?.size ?: 0} ${s.t("roads", "carreteras")} · ${destinationIndex?.destinations?.size ?: 0} ${s.t("places", "lugares")}", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
            Text(
              s.t("Styled tiles: light {0} · dark {1}", "Mapa detallado: claro {0} · oscuro {1}",
                if (area.lightTileRegionIds.isEmpty()) s.t("missing", "falta") else s.t("saved", "guardado"),
                if (area.darkTileRegionIds.isEmpty()) s.t("missing", "falta") else s.t("saved", "guardado")),
              color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp),
            )
            if (area.lightTileRegionIds.isEmpty() || area.darkTileRegionIds.isEmpty()) {
              SecondaryAction(s.t("Finish offline map tiles", "Terminar mosaicos del mapa"), false) { downloadMissingStyles() }
            }
            if (area.partialRoads || area.partialDestinations) {
              Text(s.t("Partial download: some sections are missing.", "Descarga parcial: faltan algunas secciones."), color = WarningInk, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
              SecondaryAction(s.t("Replace area", "Reemplazar área"), false) {
                scope.launch {
                  area.lightTileRegionIds.forEach { runCatching { OfflineTileRepository.delete(context, it) } }
                  area.darkTileRegionIds.forEach { runCatching { OfflineTileRepository.delete(context, it) } }
                  OfflineStore.delete(context, area.roadsPath); OfflineStore.delete(context, area.destinationsPath)
                  model.saveMapArea(null); model.setDestination("", ""); roads = null; destinationIndex = null; route = null; guidance = false; status = ""
                }
              }
              SecondaryAction(s.t("Remove downloaded files", "Borrar archivos descargados"), false) {
                scope.launch {
                  area.lightTileRegionIds.forEach { runCatching { OfflineTileRepository.delete(context, it) } }
                  area.darkTileRegionIds.forEach { runCatching { OfflineTileRepository.delete(context, it) } }
                  OfflineStore.delete(context, area.roadsPath)
                  OfflineStore.delete(context, area.destinationsPath)
                  model.saveMapArea(null)
                  roads = null; destinationIndex = null; route = null; guidance = false
                }
              }
            }
          }
        }
      }
      item {
        AppCard {
          Eyebrow(s.t("DESTINATION & ROUTE", "DESTINO Y RUTA"))
          val pinned = plan.destinationLabel.ifBlank { plan.destinationAddress }
          if (pinned.isNotBlank()) {
            Text(s.t("Pinned: {0}", "Destino: {0}", pinned), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
          OutlinedTextField(destQuery, { destQuery = it.take(200) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            label = { Text(s.t("Search saved addresses & places", "Buscar direcciones y lugares guardados")) }, singleLine = true)
          if (destinationIndex == null) {
            Text(s.t("Save an offline area first to search destinations offline.", "Guarda un área sin conexión para buscar destinos sin internet."), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
          } else if (destResults.isNotEmpty()) {
            destResults.take(6).forEach { place ->
              Column(Modifier.fillMaxWidth().clickable {
                model.setDestination(place.address.ifBlank { place.name }, place.name, place.latitude, place.longitude)
                destQuery = place.name
                destResults = emptyList()
                calculateRoute(RoutePoint(place.latitude, place.longitude))
              }.padding(vertical = 7.dp)) {
                Text(place.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(place.address, place.city, place.region).filter(String::isNotBlank).joinToString(", "), color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                HorizontalDivider(color = Line)
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            SecondaryAction(s.t("Geocode address", "Buscar dirección"), false) {
              val query = destQuery.trim()
              if (query.isEmpty()) return@SecondaryAction
              scope.launch {
                val place = withContext(Dispatchers.IO) { Geocoding.search(query) }
                if (place == null) error = s.t("No destination was found.", "No se encontró el destino.")
                else {
                  val point = RoutePoint(place.latitude, place.longitude)
                  model.setDestination(query, query.take(80), place.latitude, place.longitude)
                  calculateRoute(point)
                }
              }
            }
            if (destination != null) SecondaryAction(s.t("Route to pinned", "Trazar ruta"), false) { calculateRoute(destination) }
          }
        }
      }
      if (route != null) {
        item {
          AppCard {
            Eyebrow(s.t("TURN-BY-TURN GUIDANCE", "GUÍA PASO A PASO"))
            val step = route!!.steps[activeStep.coerceIn(0, route!!.steps.size - 1)]
            Text(step.instruction, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            val nextDistance = distanceAlongRouteMeters(route!!.geometry, route!!.steps[activeStep.coerceIn(0, route!!.steps.size - 1)].coordinateIndex,
              route!!.steps.getOrNull(activeStep + 1)?.coordinateIndex ?: (route!!.geometry.size - 1))
            Text(s.t("{0} to next maneuver · {1} remaining", "{0} hasta la próxima maniobra · {1} restantes",
              s.t("{0} mi", "{0} mi", "%.2f".format(java.util.Locale.US, nextDistance / 1609.34)),
              s.t("{0} mi", "{0} mi", "%.1f".format(java.util.Locale.US, remainingMeters / 1609.34))), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            if (offRoute) Text(s.t("You appear to be off route. Recalculate or check your surroundings.", "Parece que estás fuera de la ruta. Recalcula o revisa tu entorno."), color = Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
              SecondaryAction(s.t("Stop guidance", "Detener guía"), false) { guidance = false; route = null; offRoute = false }
              SecondaryAction(if (showUrl) s.t("Hide steps", "Ocultar pasos") else s.t("All steps", "Ver pasos"), false) { showUrl = !showUrl }
            }
            if (showUrl) route!!.steps.forEachIndexed { index, item ->
              Text("${index + 1}. ${item.instruction}", color = if (index == activeStep) Ink else Muted,
                fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
            }
          }
        }
      }
      item { ZoneAndShelterTools(plan, model, area, currentLocation, s) }
    }
  }
}

@Composable
private fun LinearProgress(done: Int, total: Int) {
  val fraction = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
  Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
    Box(Modifier.fillMaxWidth().height(5.dp).background(Line, RoundedCornerShape(3.dp))) {
      Box(Modifier.fillMaxWidth(fraction).height(5.dp).background(Ink, RoundedCornerShape(3.dp)))
    }
    Text("$done / $total", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
  }
}

@Composable
private fun MapButton(label: String, description: String, onClick: () -> Unit) {
  Box(
    Modifier.size(48.dp).background(CardWhite, RoundedCornerShape(12.dp))
      .clickable(role = Role.Button, onClick = onClick)
      .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) { Text(label, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
}

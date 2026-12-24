package com.stormready.android.ui

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import com.stormready.android.data.Shelter
import com.stormready.android.data.offline.OfflineRoute
import com.stormready.android.data.offline.RoutePoint
import kotlin.math.abs

/** Styled vector basemap with the app's offline-calculated route overlays. */
@Composable
internal fun OfflineBasemap(
  modifier: Modifier,
  center: RoutePoint,
  zoom: Double,
  dark: Boolean,
  route: OfflineRoute?,
  currentLocation: RoutePoint?,
  destination: RoutePoint?,
  area: RoutePoint?,
  shelters: List<Shelter>,
  onUserMove: () -> Unit,
  onCameraIdle: (RoutePoint, Double) -> Unit,
) {
  val context = LocalContext.current
  val latestOnUserMove by rememberUpdatedState(onUserMove)
  val latestOnCameraIdle by rememberUpdatedState(onCameraIdle)
  var map by remember { mutableStateOf<MapLibreMap?>(null) }
  var styleLoaded by remember { mutableStateOf(false) }
  var cameraInitialized by remember { mutableStateOf(false) }
  val mapView = remember(context) {
    MapLibre.getInstance(context.applicationContext)
    MapView(context).also { it.onCreate(Bundle()) }
  }

  DisposableEffect(mapView) {
    mapView.onStart()
    mapView.onResume()
    onDispose {
      mapView.onPause()
      mapView.onStop()
      mapView.onDestroy()
    }
  }

  LaunchedEffect(mapView) {
    mapView.getMapAsync { readyMap ->
      map = readyMap
      readyMap.uiSettings.isAttributionEnabled = true
      readyMap.uiSettings.isLogoEnabled = true
      readyMap.uiSettings.isCompassEnabled = true
      val moveListener = MapLibreMap.OnCameraMoveStartedListener { reason ->
        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) latestOnUserMove()
      }
      val idleListener = MapLibreMap.OnCameraIdleListener {
        // MapLibre emits an initial idle event at its world-view default. Wait
        // until the requested camera position has been applied before feeding
        // camera state back into Compose, or that default can overwrite it.
        if (!cameraInitialized) return@OnCameraIdleListener
        val position = readyMap.cameraPosition
        val target = position.target ?: return@OnCameraIdleListener
        latestOnCameraIdle(RoutePoint(target.latitude, target.longitude), position.zoom)
      }
      readyMap.addOnCameraMoveStartedListener(moveListener)
      readyMap.addOnCameraIdleListener(idleListener)
    }
  }

  LaunchedEffect(map, dark) {
    val readyMap = map ?: return@LaunchedEffect
    styleLoaded = false
    readyMap.setStyle(if (dark) "https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/liberty") {
      styleLoaded = true
    }
  }

  LaunchedEffect(map, styleLoaded, center, zoom) {
    val readyMap = map ?: return@LaunchedEffect
    if (!styleLoaded) return@LaunchedEffect
    val current = readyMap.cameraPosition
    val target = current.target ?: return@LaunchedEffect
    if (abs(target.latitude - center.latitude) > 0.00002 ||
      abs(target.longitude - center.longitude) > 0.00002 || abs(current.zoom - zoom) > 0.05
    ) {
      readyMap.easeCamera(
        CameraUpdateFactory.newLatLngZoom(LatLng(center.latitude, center.longitude), zoom.coerceIn(5.0, 15.0)),
        220,
        object : MapLibreMap.CancelableCallback {
          override fun onCancel() = Unit
          override fun onFinish() { cameraInitialized = true }
        },
      )
    } else cameraInitialized = true
  }

  LaunchedEffect(map, styleLoaded, route, currentLocation, destination, area, shelters) {
    val readyMap = map ?: return@LaunchedEffect
    if (!styleLoaded) return@LaunchedEffect
    readyMap.clear()
    route?.geometry?.takeIf { it.size >= 2 }?.let { points ->
      readyMap.addPolyline(PolylineOptions()
        .addAll(points.map { LatLng(it[1], it[0]) })
        .color(if (dark) android.graphics.Color.rgb(245, 245, 245) else android.graphics.Color.rgb(33, 94, 57))
        .width(5f))
    }
    area?.let { readyMap.addMarker(MarkerOptions().position(LatLng(it.latitude, it.longitude)).title("Saved map area")) }
    shelters.take(40).forEach { shelter ->
      readyMap.addMarker(MarkerOptions().position(LatLng(shelter.latitude, shelter.longitude)).title(shelter.name))
    }
    destination?.let { readyMap.addMarker(MarkerOptions().position(LatLng(it.latitude, it.longitude)).title("Destination")) }
    currentLocation?.let { readyMap.addMarker(MarkerOptions().position(LatLng(it.latitude, it.longitude)).title("Your location")) }
  }

  AndroidView(factory = { mapView }, modifier = modifier)
}

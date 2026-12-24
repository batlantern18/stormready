package com.stormready.android.data.offline

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Device location using the platform LocationManager (no Play Services). Call
 * on an IO dispatcher; permission is requested by the Compose screen before use. */
object LocationHelper {
  fun hasPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun currentLocation(context: Context): RoutePoint? {
    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!hasFine && !hasCoarse) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOfNotNull(
      LocationManager.GPS_PROVIDER.takeIf { hasFine && manager.isProviderEnabled(it) },
      LocationManager.NETWORK_PROVIDER.takeIf { manager.isProviderEnabled(it) },
    )
    if (providers.isEmpty()) return null
    var best: Location? = null
    for (provider in providers) {
      val last = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
      if (last != null && (best == null || last.accuracy < best!!.accuracy)) best = last
    }
    if (best != null && best!!.time > System.currentTimeMillis() - 120_000) return best!!.toRoutePoint()
    val latch = CountDownLatch(1)
    val listener = object : LocationListener {
      var fix: Location? = null
      override fun onLocationChanged(location: Location) {
        fix = location
        latch.countDown()
      }
      @Deprecated("Deprecated in Java")
      override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
      override fun onProviderEnabled(provider: String) = Unit
      override fun onProviderDisabled(provider: String) { latch.countDown() }
    }
    try {
      for (provider in providers) manager.requestLocationUpdates(provider, 1000L, 10f, listener, Looper.getMainLooper())
      latch.await(8, TimeUnit.SECONDS)
      val fix = listener.fix ?: best
      return fix?.toRoutePoint()
    } catch (_: SecurityException) {
      return best?.toRoutePoint()
    } finally {
      manager.removeUpdates(listener)
    }
  }

  /** Continuous foreground location updates for route guidance. */
  fun locationFlow(context: Context): Flow<RoutePoint> = callbackFlow {
    if (!hasPermission(context)) { close(); return@callbackFlow }
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: run { close(); return@callbackFlow }
    val providers = listOfNotNull(
      LocationManager.GPS_PROVIDER.takeIf { manager.isProviderEnabled(it) },
      LocationManager.NETWORK_PROVIDER.takeIf { manager.isProviderEnabled(it) },
    )
    if (providers.isEmpty()) { close(); return@callbackFlow }
    val listener = object : LocationListener {
      override fun onLocationChanged(location: Location) { trySend(location.toRoutePoint()) }
      @Deprecated("Deprecated in Java")
      override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
      override fun onProviderEnabled(provider: String) = Unit
      override fun onProviderDisabled(provider: String) = Unit
    }
    try {
      for (provider in providers) manager.requestLocationUpdates(provider, 2000L, 5f, listener, Looper.getMainLooper())
      awaitClose { manager.removeUpdates(listener) }
    } catch (_: SecurityException) { close() }
  }

  private fun Location.toRoutePoint() = RoutePoint(latitude, longitude)
}

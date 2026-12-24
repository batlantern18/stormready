package com.stormready.android.data.offline

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object OfflineTileRepository {
  const val LIGHT_STYLE = "https://tiles.openfreemap.org/styles/liberty"
  const val DARK_STYLE = "https://tiles.openfreemap.org/styles/dark"
  private const val MIN_ZOOM = 6.0
  private const val MAX_ZOOM = 15.0
  private const val MAX_PACK_BYTES = 45L * 1024L * 1024L
  private const val MAX_TILES = 3_000L

  /** Saves the style, vector tiles, glyphs, and sprites for a bounded area. */
  suspend fun download(
    context: Context,
    bounds: RouteBounds,
    styleUrl: String,
    token: DownloadToken,
    onProgress: (completedResources: Long, requiredResources: Long, bytes: Long) -> Unit,
  ): Long = withTimeout(10 * 60_000L) {
    suspendCancellableCoroutine { continuation ->
      val manager = OfflineManager.getInstance(context.applicationContext)
      manager.setOfflineMapboxTileCountLimit(MAX_TILES)
      val regionBounds = LatLngBounds.from(bounds[3], bounds[2], bounds[1], bounds[0])
      val definition = OfflineTilePyramidRegionDefinition(styleUrl, regionBounds, MIN_ZOOM, MAX_ZOOM, 1f)
      var region: OfflineRegion? = null
      var cancellationWatcher: Job? = null

      fun finishWithError(error: Throwable) {
        if (continuation.isActive) continuation.resumeWithException(error)
      }

      manager.createOfflineRegion(definition, "stormready-basemap-v1".toByteArray(Charsets.UTF_8),
        object : OfflineManager.CreateOfflineRegionCallback {
          override fun onCreate(created: OfflineRegion) {
            region = created
            if (!continuation.isActive) {
              created.setDownloadState(OfflineRegion.STATE_INACTIVE)
              created.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                override fun onDelete() = Unit
                override fun onError(error: String) = Unit
              })
              return
            }
            val observer = object : OfflineRegion.OfflineRegionObserver {
              override fun onStatusChanged(status: OfflineRegionStatus) {
                onProgress(status.completedResourceCount, status.requiredResourceCount, status.completedResourceSize)
                if (status.completedResourceSize > MAX_PACK_BYTES) {
                  created.setDownloadState(OfflineRegion.STATE_INACTIVE)
                  discard(created)
                  finishWithError(IllegalStateException("The offline basemap is larger than the 45 MB area limit. Save a smaller area."))
                } else if (status.isComplete && continuation.isActive) {
                  cancellationWatcher?.cancel()
                  continuation.resume(created.id)
                }
              }

              override fun onError(error: OfflineRegionError) {
                created.setDownloadState(OfflineRegion.STATE_INACTIVE)
                discard(created)
                finishWithError(IllegalStateException(error.message.ifBlank { "The offline basemap could not be downloaded." }))
              }

              override fun mapboxTileCountLimitExceeded(limit: Long) {
                created.setDownloadState(OfflineRegion.STATE_INACTIVE)
                discard(created)
                finishWithError(IllegalStateException("The offline map reached the $limit tile limit. Save a smaller area."))
              }
            }
            created.setObserver(observer)
            created.setDownloadState(OfflineRegion.STATE_ACTIVE)
            cancellationWatcher = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
              while (continuation.isActive) {
                if (token.cancelled) {
                  created.setDownloadState(OfflineRegion.STATE_INACTIVE)
                  created.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                    override fun onDelete() = Unit
                    override fun onError(error: String) = Unit
                  })
                  finishWithError(RoadDownloadCancelledError("The map download was cancelled."))
                  break
                }
                delay(200)
              }
            }
          }

          override fun onError(error: String) {
            finishWithError(IllegalStateException("Could not start offline map download: $error"))
          }
        })

      continuation.invokeOnCancellation {
        cancellationWatcher?.cancel()
        region?.let { active ->
          active.setDownloadState(OfflineRegion.STATE_INACTIVE)
          active.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
            override fun onDelete() = Unit
            override fun onError(error: String) = Unit
          })
        }
      }
    }
  }

  suspend fun delete(context: Context, regionId: Long?) {
    if (regionId == null) return
    withContext(Dispatchers.Main.immediate) {
      suspendCancellableCoroutine { continuation ->
        val manager = OfflineManager.getInstance(context.applicationContext)
        manager.getOfflineRegion(regionId, object : OfflineManager.GetOfflineRegionCallback {
          override fun onRegion(region: OfflineRegion) {
            region.setDownloadState(OfflineRegion.STATE_INACTIVE)
            region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
              override fun onDelete() { if (continuation.isActive) continuation.resume(Unit) }
              override fun onError(error: String) {
                if (continuation.isActive) continuation.resumeWithException(IllegalStateException(error))
              }
            })
          }

          override fun onRegionNotFound() { if (continuation.isActive) continuation.resume(Unit) }
          override fun onError(error: String) {
            if (continuation.isActive) continuation.resumeWithException(IllegalStateException(error))
          }
        })
      }
    }
  }

  private fun discard(region: OfflineRegion) {
    region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
      override fun onDelete() = Unit
      override fun onError(error: String) = Unit
    })
  }
}

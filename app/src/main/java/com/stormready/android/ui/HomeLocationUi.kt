package com.stormready.android.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormready.android.data.LocalStrings
import com.stormready.android.data.Plan
import com.stormready.android.data.offline.Geocoding
import com.stormready.android.data.offline.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * One editor for the single saved home location. Used by onboarding, Home, and
 * anywhere that needs the shared address or coordinates.
 */
@Composable
internal fun HomeLocationEditor(plan: Plan, model: StormReadyViewModel) {
  val context = LocalContext.current
  val s = LocalStrings.current
  val scope = rememberCoroutineScope()
  var busy by remember { mutableStateOf(false) }
  var message by remember { mutableStateOf("") }
  var error by remember { mutableStateOf("") }

  suspend fun fetchDeviceLocation() {
    busy = true
    error = ""
    message = ""
    val result = withContext(Dispatchers.IO) {
      val point = LocationHelper.currentLocation(context)
      if (point == null) null else {
        val place = Geocoding.reverse(point.latitude, point.longitude)
        Triple(point, place?.label.orEmpty(), place)
      }
    }
    busy = false
    if (result == null) {
      error = s.t("Could not get a location fix. Check that location is on and try again.", "No se pudo obtener la ubicación. Verifica que la ubicación esté activa e intenta de nuevo.")
      return
    }
    val (point, label, place) = result
    val coords = "${"%.4f".format(Locale.US, point.latitude)}, ${"%.4f".format(Locale.US, point.longitude)}"
    model.saveHomeLocation(label.ifBlank { plan.homeAddress.ifBlank { coords } }, point.latitude, point.longitude, "device")
    if (place?.county?.isNotBlank() == true && plan.county.isBlank()) model.setHousehold(county = place.county)
    if (place?.state?.isNotBlank() == true && plan.state.isBlank()) model.setHousehold(state = place.state)
    if (place?.countryCode?.isNotBlank() == true) model.setCountry(place.countryCode)
    message = s.t("Location saved from this device.", "Ubicación guardada desde este dispositivo.")
  }

  val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
    if (granted.values.any { it }) scope.launch { fetchDeviceLocation() }
    else error = s.t("Location permission was not granted. You can still type an address.", "No se concedió permiso de ubicación. Aún puedes escribir una dirección.")
  }

  fun useMyLocation() {
    if (busy) return
    if (LocationHelper.hasPermission(context)) scope.launch { fetchDeviceLocation() }
    else locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
  }

  fun checkAddress() {
    if (busy) return
    val query = plan.homeAddress.trim()
    if (query.isEmpty()) {
      error = s.t("Enter an address first.", "Ingresa una dirección primero.")
      return
    }
    busy = true
    error = ""
    message = ""
    scope.launch {
      val place = withContext(Dispatchers.IO) { Geocoding.search(query) }
      busy = false
      if (place == null) {
        error = s.t("No location was found. Try a fuller address.", "No se encontró la ubicación. Prueba con una dirección más completa.")
        return@launch
      }
      model.saveHomeLocation(query, place.latitude, place.longitude, "manual")
      if (place.county.isNotBlank() && plan.county.isBlank()) model.setHousehold(county = place.county)
      if (place.state.isNotBlank() && plan.state.isBlank()) model.setHousehold(state = place.state)
      if (place.countryCode.isNotBlank()) model.setCountry(place.countryCode)
      message = s.t("Address checked and saved.", "Dirección verificada y guardada.")
    }
  }

  val checked = plan.homeLatitude != null && plan.homeLongitude != null
  OutlinedTextField(
    value = plan.homeAddress,
    onValueChange = { model.setHomeAddress(it) },
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    label = { Text(s.t("Home address or place", "Dirección o lugar de casa")) },
    placeholder = { Text(s.t("Street, city, state, or postal code", "Calle, ciudad, estado o código postal")) },
    singleLine = true,
  )
  Row(
    Modifier.fillMaxWidth().padding(top = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SecondaryAction(if (busy) s.t("Checking…", "Comprobando…") else s.t("Check address", "Verificar dirección"), selected = false) { checkAddress() }
    SecondaryAction(s.t("Use my location", "Usar mi ubicación"), selected = false) { useMyLocation() }
  }
  val coords = if (checked) {
    "${"%.4f".format(Locale.US, plan.homeLatitude!!)}, ${"%.4f".format(Locale.US, plan.homeLongitude!!)}"
  } else ""
  val status = when {
    checked && plan.homeLocationSource == "device" -> s.t("Using device location · {0}", "Usando ubicación del dispositivo · {0}", coords)
    checked -> s.t("Address checked · {0}", "Dirección verificada · {0}", coords)
    plan.homeAddress.isNotBlank() -> s.t("Address saved. Check it to add coordinates.", "Dirección guardada. Verifícala para añadir coordenadas.")
    else -> s.t("No home location saved yet.", "Aún no hay ubicación de casa guardada.")
  }
  Text(status, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
  if (message.isNotBlank()) Text(message, color = Ink, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
  if (error.isNotBlank()) Text(error, color = Danger, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
}

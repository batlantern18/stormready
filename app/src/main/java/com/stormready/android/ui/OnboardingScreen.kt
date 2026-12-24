package com.stormready.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.stormready.android.data.FloridaZoneRepository
import com.stormready.android.data.FloridaZoneResult
import com.stormready.android.data.LocalStrings
import com.stormready.android.data.Plan
import com.stormready.android.data.Strings
import com.stormready.android.data.ZONE_PROVIDERS
import com.stormready.android.data.ZoneLookupService
import com.stormready.android.data.hasHomeCoordinates
import com.stormready.android.data.hasHomeLocation
import com.stormready.android.data.offline.Geocoding
import com.stormready.android.data.offline.RoutePoint
import com.stormready.android.data.onboardingKitLineCount
import com.stormready.android.data.onboardingVisibleTasks
import com.stormready.android.data.onboardingWaterGallons
import com.stormready.android.data.onboardingZoneSummary
import com.stormready.android.data.validateManualZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Five-step first-run flow: language -> household -> home location -> evacuation zone -> ready summary.
 * The home location step comes before the zone so the zone lookup can use it. Every field writes
 * to the plan as the user changes it, and Home prompts for the location when the step is skipped.
 */
@Composable
internal fun Onboarding(plan: Plan, model: StormReadyViewModel, onFinish: (Destination) -> Unit) {
  val s = LocalStrings.current
  var step by rememberSaveable { mutableIntStateOf(1) }
  BackHandler(enabled = step > 1) { step -= 1 }
  Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding()) {
    Row(
      Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (index in 1..5) {
          Box(
            Modifier.size(width = 14.dp, height = 3.dp)
              .background(if (index <= step) MaterialTheme.colorScheme.primary else Line, RoundedCornerShape(2.dp)),
          )
        }
        Text(
          s.t("STEP $step OF 5", "PASO $step DE 5"),
          color = Muted,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.8.sp,
          modifier = Modifier.padding(start = 5.dp),
        )
      }
      Spacer(Modifier.weight(1f))
      TextButton(onClick = { onFinish(Destination.Home) }) {
        Text(s.t("Skip for now", "Omitir por ahora"), color = LinkInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      }
    }
    HorizontalDivider(color = Line)
    Box(Modifier.weight(1f)) {
      when (step) {
        1 -> LanguageStep(plan, model) { step = 2 }
        2 -> HouseholdStep(plan, model, back = { step = 1 }, next = { step = 3 })
        3 -> LocationStep(plan, model, back = { step = 2 }, next = { step = 4 })
        4 -> ZoneStep(plan, model, back = { step = 3 }, next = { step = 5 })
        else -> DoneStep(plan, onFinish)
      }
    }
  }
}

@Composable
private fun StepPage(
  eyebrow: String,
  title: String,
  subtitle: String?,
  footer: @Composable ColumnScope.() -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 18.dp)) {
      Text(eyebrow.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
      Text(title, color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold, lineHeight = 33.sp, modifier = Modifier.padding(top = 4.dp))
      if (!subtitle.isNullOrBlank()) Text(subtitle, color = Muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
      Spacer(Modifier.height(12.dp))
      content()
    }
    Column(
      Modifier.fillMaxWidth().background(Paper).padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      HorizontalDivider(color = Line)
      footer()
    }
  }
}

@Composable
private fun LanguageStep(plan: Plan, model: StormReadyViewModel, next: () -> Unit) {
  val s = LocalStrings.current
  StepPage(
    eyebrow = s.t("WELCOME", "BIENVENIDA"),
    title = s.t("Your household decides the language", "Su familia decide el idioma"),
    subtitle = s.t("One tap now; change it later in Settings → Language.", "Toca una vez ahora; cámbialo después en Ajustes → Idioma."),
    footer = {
      Text(
        s.t("You can always switch in Settings → Language.", "Siempre puedes cambiarlo en Ajustes → Idioma."),
        color = Muted,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
    },
  ) {
    AppCard {
      Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
          Text(s.t("StormReady speaks Spanish", "StormReady habla español"), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
          Text("Prepárate con la misma aplicación, sin cuenta y sin nube.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Text(s.t("SAVED ON DEVICE", "GUARDADO EN EL DISPOSITIVO"), color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
      }
      Text(
        s.t("This one appears once because the phone is set to Spanish. Everything else keeps working the same way.", "Esta pantalla aparece una vez porque el teléfono está en español. Todo lo demás sigue funcionando igual."),
        color = Muted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
    LanguageChoice(
      title = "English",
      note = s.t("Keep the app in English", "Dejar la app en inglés"),
      action = s.t("Choose English", "Elegir inglés"),
      enabled = true,
    ) {
      model.setLocale("en")
      next()
    }
    LanguageChoice(
      title = "Español",
      note = s.t("Usar la app en español", "Usar la app en español"),
      action = s.t("Choose Spanish", "Elegir español"),
      enabled = true,
    ) {
      model.setLocale("es")
      next()
    }
  }
}

@Composable
private fun LanguageChoice(title: String, note: String, action: String, enabled: Boolean, onClick: () -> Unit) {
  AppCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Column(Modifier.weight(1f)) {
        Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(note, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
      }
      TextButton(onClick = onClick, enabled = enabled) {
        Text(action, color = if (enabled) LinkInk else Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun HouseholdStep(plan: Plan, model: StormReadyViewModel, back: () -> Unit, next: () -> Unit) {
  val s = LocalStrings.current
  StepPage(
    eyebrow = s.t("Your household", "Tu hogar"),
    title = s.t("Who are you planning for?", "¿Para quién planeas?"),
    subtitle = s.t("These answers size your kit. They stay on this device and can be changed at any time.", "Estas respuestas ajustan tu kit. Se guardan en este dispositivo y puedes cambiarlas cuando quieras."),
    footer = {
      PrimaryAction(s.t("Continue to location", "Continuar a la ubicación"), onClick = next)
      TextButton(onClick = back, modifier = Modifier.fillMaxWidth()) {
        Text(s.t("Back", "Atrás"), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      }
    },
  ) {
    AppCard {
      CounterRow(s.t("People in your household", "Personas en tu hogar"), plan.people, 1, 20) { model.setHousehold(people = it) }
      Text(
        s.t("Include everyone who would evacuate together.", "Incluye a todos los que evacuarían juntos."),
        color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(bottom = 4.dp),
      )
      CounterRow(s.t("Infants", "Bebés"), plan.infants, 0, 20) { model.setHousehold(infants = it) }
      Text(
        s.t("Under 2 years old. Formula and feeding supplies are added to your kit.", "Menores de 2 años. Se añaden fórmula y suministros de alimentación a tu kit."),
        color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(bottom = 4.dp),
      )
      CounterRow(s.t("Days of supplies", "Días de suministros"), plan.days, 7, 30) { model.setHousehold(days = it) }
      Text(
        s.t("Seven days is the shortest planning horizon in StormReady.", "Siete días es el horizonte de planificación mínimo en StormReady."),
        color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(bottom = 8.dp),
      )
      OnboardingField(
        label = s.t("County or local area (optional)", "Condado o área local (opcional)"),
        value = plan.county,
        placeholder = s.t("e.g. Hillsborough County", "p. ej. Condado de Hillsborough"),
      ) { model.setHousehold(county = it) }
      OnboardingField(
        label = s.t("State (optional)", "Estado (opcional)"),
        value = plan.state,
        placeholder = s.t("e.g. Florida", "p. ej. Florida"),
      ) { model.setHousehold(state = it.take(40)) }
    }
    AppCard {
      Text(s.t("Needs to plan around", "Necesidades a considerar"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
      ToggleRow(
        title = s.t("We have pets or service animals", "Tenemos mascotas o animales de servicio"),
        detail = s.t("Adds pet supplies to your kit.", "Añade suministros para mascotas a tu kit."),
        checked = plan.pets,
      ) { model.setHousehold(pets = it) }
      if (plan.pets) CounterRow(s.t("Number of pets", "Número de mascotas"), plan.petCount, 1, 20) { model.setHousehold(petCount = it) }
      ToggleRow(
        title = s.t("We have access to a vehicle", "Tenemos acceso a un vehículo"),
        detail = s.t("Used to personalize your checklist.", "Se usa para personalizar tu lista."),
        checked = plan.hasVehicle,
      ) { model.setHousehold(hasVehicle = it) }
      ToggleRow(
        title = s.t("Someone has medical needs", "Alguien tiene necesidades médicas"),
        detail = s.t("Adds a prescription and medical-supply line to your kit.", "Añade una línea de medicamentos y suministros médicos a tu kit."),
        checked = plan.medicalNeeds,
      ) { model.setHousehold(medicalNeeds = it) }
      ToggleRow(
        title = s.t("Someone has accessibility needs", "Alguien tiene necesidades de accesibilidad"),
        detail = s.t("Adds backup accessibility supplies to your kit.", "Añade suministros de accesibilidad de respaldo a tu kit."),
        checked = plan.accessibilityNeeds,
      ) { model.setHousehold(accessibilityNeeds = it) }
    }
    Text(
      s.t("StormReady only asks for location permission when you tap Use my location on the next step. You can skip the location and add it later from Home.", "StormReady solo pide permiso de ubicación cuando tocas Usar mi ubicación en el siguiente paso. Puedes omitir la ubicación y añadirla después desde Inicio."),
      color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
    )
    Text(
      s.t("Water guidance uses a planning baseline of one gallon per person per day.", "La guía de agua usa una base de planificación de un galón por persona por día."),
      color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp),
    )
  }
}

@Composable
private fun LocationStep(plan: Plan, model: StormReadyViewModel, back: () -> Unit, next: () -> Unit) {
  val s = LocalStrings.current
  val hasLocation = plan.hasHomeLocation()
  StepPage(
    eyebrow = s.t("Home location", "Ubicación de casa"),
    title = s.t("Where are you planning from?", "¿Desde dónde planeas?"),
    subtitle = s.t("Save one home address or device location. StormReady uses it for evacuation-zone checks, alerts, shelters, and maps.", "Guarda una dirección de casa o la ubicación del dispositivo. StormReady la usa para revisar tu zona de evacuación, alertas, refugios y mapas."),
    footer = {
      PrimaryAction(
        label = if (hasLocation) s.t("Continue to zone", "Continuar a la zona") else s.t("Continue without a location", "Continuar sin ubicación"),
        onClick = next,
      )
      TextButton(onClick = back, modifier = Modifier.fillMaxWidth()) {
        Text(s.t("Back", "Atrás"), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      }
    },
  ) {
    AppCard {
      HomeLocationEditor(plan, model)
    }
    Text(
      s.t("You can add or change this location later on Home. If you use my location, Android asks for location permission now.", "Puedes añadir o cambiar esta ubicación después en Inicio. Si usas mi ubicación, Android pide permiso de ubicación ahora."),
      color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp),
    )
  }
}

@Composable
private fun ZoneStep(plan: Plan, model: StormReadyViewModel, back: () -> Unit, next: () -> Unit) {
  val s = LocalStrings.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var value by rememberSaveable { mutableStateOf(plan.zone) }
  var county by rememberSaveable { mutableStateOf(plan.zoneCounty.ifBlank { plan.county }) }
  var notes by rememberSaveable { mutableStateOf(plan.zoneNotes) }
  var sourceUrl by rememberSaveable { mutableStateOf(plan.zoneSourceUrl) }
  var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var locationMessage by remember { mutableStateOf("") }
  var locationChecking by remember { mutableStateOf(false) }

  fun applyZone(zone: String, zoneCounty: String, zoneStatus: String, zoneSource: String, zoneUrl: String) {
    value = zone
    county = zoneCounty
    sourceUrl = zoneUrl
    errors = emptyMap()
    model.setZoneVerification(zone, zoneCounty, zoneStatus, zoneSource, zoneUrl)
  }

  fun checkZoneFromHome() {
    if (locationChecking) return
    locationChecking = true
    locationMessage = ""
    scope.launch {
      val homePoint = if (plan.hasHomeCoordinates()) RoutePoint(plan.homeLatitude!!, plan.homeLongitude!!) else null
      val point = withContext(Dispatchers.IO) {
        homePoint ?: plan.homeAddress.trim().takeIf { it.isNotEmpty() }?.let { query ->
          Geocoding.search(query)?.let { RoutePoint(it.latitude, it.longitude) }
        }
      }
      if (point == null) {
        locationChecking = false
        locationMessage = s.t("Add and check a home address or use your location on the previous step.", "Añade y verifica una dirección de casa o usa tu ubicación en el paso anterior.")
        return@launch
      }
      val lookup = withContext(Dispatchers.IO) { ZoneLookupService.lookup(plan.country, plan.state, point) }
      if (lookup != null) {
        val source = if (lookup.provider.id == "florida-dem") "florida" else lookup.provider.id
        applyZone(lookup.zone, lookup.county, lookup.status, source, lookup.provider.authorityUrl)
        locationMessage = s.t("Official zone lookup complete. Verify current directions locally.", "Consulta oficial completa. Verifica las indicaciones locales.")
        locationChecking = false
        return@launch
      }
      val fallback = withContext(Dispatchers.IO) { FloridaZoneRepository.lookup(point.latitude, point.longitude) }
      locationChecking = false
      when (fallback) {
        is FloridaZoneResult.Found -> {
          applyZone(fallback.zone, fallback.county, fallback.status, "florida", "https://www.floridadisaster.org/knowyourzone/")
          locationMessage = s.t("Florida zone found. Verify current directions locally.", "Se encontró la zona de Florida. Verifica las indicaciones locales.")
        }
        FloridaZoneResult.NotFound -> locationMessage = s.t("No official automated zone lookup covers this location. Enter the zone published by local emergency management.", "No hay consulta oficial automatizada para esta ubicación. Ingresa la zona publicada por protección civil local.")
        FloridaZoneResult.Unavailable -> locationMessage = s.t("Zone lookup is unavailable right now. Enter the zone published by local emergency management.", "La consulta de zona no está disponible ahora. Ingresa la zona publicada por protección civil local.")
      }
    }
  }

  fun submit() {
    if (value.trim().isEmpty()) {
      errors = emptyMap()
      next()
      return
    }
    val result = validateManualZone(value, county, notes, sourceUrl, s)
    if (!result.valid) {
      errors = result.errors
      return
    }
    model.setZoneVerification(result.value, result.county, "", "manual", result.sourceUrl, result.notes)
    errors = emptyMap()
    next()
  }

  StepPage(
    eyebrow = s.t("Evacuation zone", "Zona de evacuación"),
    title = s.t("Know your zone before you need it.", "Conoce tu zona antes de necesitarla."),
    subtitle = s.t("Florida addresses can be checked automatically. Everywhere else, enter what your local emergency authority publishes.", "Las direcciones de Florida se pueden verificar automáticamente. En otros lugares, ingresa lo que publique tu autoridad de emergencias local."),
    footer = {
      PrimaryAction(
        label = if (value.trim().isNotEmpty()) s.t("Save zone and continue", "Guardar zona y continuar") else s.t("Continue without a zone", "Continuar sin zona"),
        onClick = { submit() },
      )
      TextButton(onClick = back, modifier = Modifier.fillMaxWidth()) {
        Text(s.t("Back", "Atrás"), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      }
    },
  ) {
    AppCard {
      Eyebrow(s.t("HOME LOCATION", "UBICACIÓN DE CASA"))
      if (plan.hasHomeLocation()) {
        Text(
          plan.homeAddress.ifBlank { s.t("Saved device location", "Ubicación del dispositivo guardada") },
          color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp,
        )
        if (plan.hasHomeCoordinates()) {
          Text(
            "${String.format(java.util.Locale.US, "%.4f", plan.homeLatitude)}, ${String.format(java.util.Locale.US, "%.4f", plan.homeLongitude)}",
            color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp),
          )
        }
        Text(
          s.t("Use your saved home location to check the evacuation zone automatically where an official lookup exists.", "Usa tu ubicación de casa guardada para revisar la zona de evacuación automáticamente donde exista una consulta oficial."),
          color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp),
        )
        SecondaryAction(
          if (locationChecking) s.t("Looking up zone…", "Consultando zona…") else s.t("Check zone from home location", "Consultar zona desde mi ubicación"),
          selected = false,
        ) { checkZoneFromHome() }
        if (locationMessage.isNotBlank()) Text(locationMessage, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
      } else {
        Text(
          s.t("No home location saved. You skipped the location step. You can enter your zone below now and add the location later from Home.", "No hay ubicación de casa guardada. Omitiste el paso de ubicación. Puedes ingresar tu zona abajo ahora y añadir la ubicación después desde Inicio."),
          color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
        )
      }
    }
    AppCard {
      Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
          Text(s.t("Your zone or evacuation area", "Tu zona o área de evacuación"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
          Text(
            s.t("Use the letter, number, or name printed by your county or city. This is not a flood-risk map.", "Usa la letra, el número o el nombre impreso por tu condado o ciudad. Este no es un mapa de riesgo de inundación."),
            color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 3.dp),
          )
        }
        Text(s.t("OPTIONAL", "OPCIONAL"), color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
      }
      OnboardingField(
        label = s.t("Zone (for example A, B, or Zone 3)", "Zona (por ejemplo A, B o Zona 3)"),
        value = value,
        placeholder = s.t("Enter the zone shown by your local authority", "Ingresa la zona que indica tu autoridad local"),
        error = errors["value"],
      ) { value = it }
      OnboardingField(
        label = s.t("County or local area", "Condado o área local"),
        value = county,
        placeholder = s.t("e.g. Harris County", "p. ej. Condado de Harris"),
        error = errors["county"],
      ) { county = it }
      OnboardingField(
        label = s.t("Notes (optional)", "Notas (opcional)"),
        value = notes,
        placeholder = s.t("Where you found it, or what to check next", "Dónde lo encontraste o qué revisar después"),
        multiline = true,
        error = errors["notes"],
      ) { notes = it }
      OnboardingField(
        label = s.t("Source web address (optional)", "Dirección web de la fuente (opcional)"),
        value = sourceUrl,
        placeholder = "https://…",
        error = errors["sourceUrl"],
      ) { sourceUrl = it }
      Text(
        s.t("Saving records today as the verification date. StormReady will remind you when the zone is more than 90 days old.", "Al guardar se registra hoy como fecha de verificación. StormReady te recordará cuando la zona tenga más de 90 días."),
        color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp),
      )
    }
    AppCard {
      Text(s.t("Check an official source", "Consulta una fuente oficial"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
      Text(
        s.t("Open your local emergency-management page, confirm the zone, then come back and save it. Links need a connection.", "Abre la página de gestión de emergencias local, confirma la zona y vuelve para guardarla. Los enlaces necesitan conexión."),
        color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 3.dp),
      )
      ZONE_PROVIDERS.forEach { provider ->
        HorizontalDivider(color = Line, modifier = Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(provider.label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("${provider.authority} · ${s.confidence(provider.confidence)}", color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
          }
          TextButton(onClick = {
            runCatching {
              context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, provider.authorityUrl.toUri()),
              )
            }
          }) {
            Text(s.t("Open ↗", "Abrir ↗"), color = LinkInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@Composable
private fun DoneStep(plan: Plan, onFinish: (Destination) -> Unit) {
  val s = LocalStrings.current
  val tasks = onboardingVisibleTasks(plan)
  val done = tasks.count { it.done }
  val water = onboardingWaterGallons(plan)
  val zone = onboardingZoneSummary(plan, s)
  StepPage(
    eyebrow = s.t("Your starting point", "Tu punto de partida"),
    title = s.t("Your plan is ready to keep.", "Tu plan está listo para guardar."),
    subtitle = s.t("Nothing here is final. Update the household, kit, and zone whenever your situation changes.", "Nada aquí es definitivo. Actualiza el hogar, el kit y la zona cuando cambie tu situación."),
    footer = {
      PrimaryAction(s.t("Open my plan", "Abrir mi plan")) { onFinish(Destination.Prepare) }
      TextButton(onClick = { onFinish(Destination.Home) }, modifier = Modifier.fillMaxWidth()) {
        Text(s.t("Go to Home", "Ir a Inicio"), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      }
    },
  ) {
    AppCard {
      Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
          Eyebrow(s.t("HOUSEHOLD", "HOGAR"))
          Text(householdSummary(plan, s), color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp)
        }
        Text(s.t("SAVED LOCALLY", "GUARDADO LOCALMENTE"), color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
      }
      Text(
        s.t("Your details are stored on this device. There is no account, cloud sync, or analytics.", "Tus datos se guardan en este dispositivo. No hay cuenta, sincronización en la nube ni analítica."),
        color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp),
      )
    }
    AppCard {
      SummaryRow(
        label = s.t("Home location", "Ubicación de casa"),
        detail = plan.homeAddress.ifBlank { s.t("Not added yet. You can add it from Home.", "Sin añadir. Puedes añadirla desde Inicio.") },
        value = when {
          plan.hasHomeCoordinates() -> s.t("Checked", "Verificada")
          plan.hasHomeLocation() -> s.t("Saved", "Guardada")
          else -> s.t("Not set", "Sin configurar")
        },
      )
      HorizontalDivider(color = Line)
      SummaryRow(
        label = s.t("Emergency kit", "Kit de emergencia"),
        detail = s.t("${onboardingKitLineCount(plan)} lines sized for your household", "${onboardingKitLineCount(plan)} líneas ajustadas a tu hogar"),
        value = s.t("$water gal", "$water gal"),
      )
      HorizontalDivider(color = Line)
      SummaryRow(
        label = s.t("Evacuation zone", "Zona de evacuación"),
        detail = zone.provenance,
        value = zone.label,
      )
      if (zone.warning != null) {
        Text(zone.warning, color = WarningInk, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
      }
      HorizontalDivider(color = Line)
      SummaryRow(
        label = s.t("Preparedness checklist", "Lista de preparación"),
        detail = s.t("Small steps, saved automatically", "Pasos pequeños, guardados automáticamente"),
        value = "$done / ${tasks.size}",
      )
    }
    AppCard {
      Text(s.t("What happens next", "Qué sigue"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
      Text(
        s.t("Open Prepare to review your kit and checklist. Use Prepare to check your evacuation zone and nearby shelters. Settings has optional, off-by-default reminders.", "Abre Preparar para revisar tu kit y tu lista. Usa Preparar para consultar tu zona de evacuación y refugios cercanos. Ajustes tiene recordatorios opcionales, desactivados por defecto."),
        color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 5.dp),
      )
      Text(
        s.t("StormReady is a planning tool, not an official alert authority. Follow instructions from local emergency management and call 911 for immediate danger.", "StormReady es una herramienta de planificación, no una autoridad oficial de alertas. Sigue las instrucciones de gestión de emergencias local y llama al 911 si hay peligro inmediato."),
        color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 5.dp),
      )
    }
  }
}

@Composable
private fun SummaryRow(label: String, detail: String, value: String) {
  Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Column(Modifier.weight(1f)) {
      Text(label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
      Text(detail, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
    }
    Text(value, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
  }
}

private fun householdSummary(plan: Plan, s: Strings): String {
  val parts = mutableListOf(if (plan.people == 1) s.t("1 person", "1 persona") else s.t("${plan.people} people", "${plan.people} personas"))
  if (plan.infants > 0) parts += if (plan.infants == 1) s.t("1 infant", "1 bebé") else s.t("${plan.infants} infants", "${plan.infants} bebés")
  if (plan.pets) parts += if (plan.petCount == 1) s.t("1 pet", "1 mascota") else s.t("${plan.petCount} pets", "${plan.petCount} mascotas")
  parts += s.t("${plan.days} days", "${plan.days} días")
  return parts.joinToString(" · ")
}

@Composable
private fun ToggleRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(checked = checked, onCheckedChange = onChange)
    Column(Modifier.padding(start = 4.dp)) {
      Text(title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      Text(detail, color = Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 1.dp))
    }
  }
}

@Composable
private fun OnboardingField(
  label: String,
  value: String,
  placeholder: String = "",
  multiline: Boolean = false,
  error: String? = null,
  onChange: (String) -> Unit,
) {
  val placeholderContent: @Composable (() -> Unit)? = if (placeholder.isNotEmpty()) {
    { Text(placeholder) }
  } else null
  OutlinedTextField(
    value = value,
    onValueChange = onChange,
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    label = { Text(label) },
    placeholder = placeholderContent,
    singleLine = !multiline,
    isError = error != null,
    shape = RoundedCornerShape(12.dp),
  )
  if (error != null) {
    Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
  }
}

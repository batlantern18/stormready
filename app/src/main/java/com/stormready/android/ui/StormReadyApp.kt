package com.stormready.android.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.net.toUri
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stormready.android.R
import com.stormready.android.data.Plan
import com.stormready.android.data.PlanTask
import com.stormready.android.data.MedicalPlan
import com.stormready.android.data.AlertCheck
import com.stormready.android.data.AlertsRepository
import com.stormready.android.data.ShelterRepository
import com.stormready.android.data.ShelterSearchResult
import com.stormready.android.data.FloridaZoneRepository
import com.stormready.android.data.FloridaZoneResult
import com.stormready.android.data.LocalStrings
import com.stormready.android.data.Strings
import com.stormready.android.data.PlanTransferEnvelope
import com.stormready.android.data.QrTransfer
import com.stormready.android.data.OfflineStore
import com.stormready.android.data.hasHomeCoordinates
import com.stormready.android.data.hasHomeLocation
import com.stormready.android.data.offline.Geocoding
import com.stormready.android.data.offline.LocationHelper
import com.stormready.android.data.offline.OfflineTileRepository
import com.stormready.android.reminders.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val Ink: Color @Composable get() = MaterialTheme.colorScheme.onBackground
internal val Paper: Color @Composable get() = MaterialTheme.colorScheme.background
internal val CardWhite: Color @Composable get() = MaterialTheme.colorScheme.surface
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val Line: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
internal val Lime: Color @Composable get() = MaterialTheme.colorScheme.secondary
internal val Danger: Color @Composable get() = MaterialTheme.colorScheme.error
internal val WarningInk: Color @Composable get() = if (MaterialTheme.colorScheme.background.red < 0.2f) Color(0xFFFFD180) else Color(0xFF8A5A00)
internal val LinkInk: Color @Composable get() = if (MaterialTheme.colorScheme.background.red < 0.2f) Color(0xFF9CCAFF) else Color(0xFF2E7CF6)

internal enum class Destination(val label: String, val mark: String, val main: Boolean = true) {
  Home("Home", "⌂"), Prepare("Prepare", "✓"), Map("Map", "⌖"), Updates("Updates", "◷"), Power("Power", "ϟ"),
  Settings("Settings", "⚙", false), Kit("Kit", "□", false), GoBags("Go-bags", "▣", false), Medical("Medical", "+", false), Communication("Contacts", "◎", false), Drills("Drills", "↻", false), Readiness("Readiness", "◉", false), Qr("QR transfer", "▤", false),
}

private fun Destination.localizedLabel(s: Strings): String = when (this) {
  Destination.Home -> s.t("Home", "Inicio")
  Destination.Prepare -> s.t("Prepare", "Preparar")
  Destination.Map -> s.t("Map", "Mapa")
  Destination.Updates -> s.t("Updates", "Alertas")
  Destination.Power -> s.t("Power", "Energía")
  Destination.Settings -> s.t("Settings", "Ajustes")
  Destination.Kit -> s.t("Kit", "Botiquín")
  Destination.GoBags -> s.t("Go-bags", "Bolsas")
  Destination.Medical -> s.t("Medical", "Médico")
  Destination.Communication -> s.t("Contacts", "Contactos")
  Destination.Drills -> s.t("Drills", "Simulacros")
  Destination.Readiness -> s.t("Readiness", "Preparación")
  Destination.Qr -> s.t("QR transfer", "Transferir QR")
}

@Composable
fun StormReadyApp(model: StormReadyViewModel, onFirstUsableFrame: () -> Unit) {
  val ui by model.state.collectAsStateWithLifecycle()
  val appContext = androidx.compose.ui.platform.LocalContext.current
  var selected by rememberSaveable { mutableStateOf(Destination.Home) }
  var onboardingDestination by rememberSaveable { mutableStateOf(Destination.Home) }
  BackHandler(enabled = !selected.main && !ui.loading && ui.plan.onboarded) { selected = if (selected == Destination.Settings) Destination.Home else Destination.Prepare }
  LaunchedEffect(ui.loading, ui.plan.refillRemindersEnabled, ui.plan.medical.medications) {
    if (!ui.loading) {
      val earliest = if (ui.plan.refillRemindersEnabled) {
        ui.plan.medical.medications.mapNotNull { it.refillDate.takeIf(String::isNotBlank) }.minOrNull()
      } else null
      ReminderScheduler.setRefillReminder(appContext, earliest)
    }
  }
  LaunchedEffect(ui.plan.onboarded) { if (ui.plan.onboarded) selected = onboardingDestination }
  LaunchedEffect(ui.loading) {
    if (!ui.loading) {
      withFrameNanos { }
      onFirstUsableFrame()
    }
  }
  MaterialTheme(colorScheme = if (ui.plan.darkTheme) darkColorScheme(
    primary = Color(0xFFF5F5F5),
    onPrimary = Color(0xFF101010),
    primaryContainer = Color(0xFF303030),
    onPrimaryContainer = Color(0xFFF5F5F5),
    secondary = Color(0xFFF5F5F5),
    onSecondary = Color(0xFF101010),
    secondaryContainer = Color(0xFF303030),
    onSecondaryContainer = Color(0xFFF5F5F5),
    background = Color(0xFF0A0A0A),
    surface = Color(0xFF171717),
    surfaceDim = Color(0xFF0A0A0A),
    surfaceBright = Color(0xFF303030),
    surfaceContainerLowest = Color(0xFF050505),
    surfaceContainerLow = Color(0xFF101010),
    surfaceContainer = Color(0xFF171717),
    surfaceContainerHigh = Color(0xFF202020),
    surfaceContainerHighest = Color(0xFF292929),
    surfaceTint = Color(0xFFF5F5F5),
    onSurface = Color(0xFFF5F5F5),
    onBackground = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFF252525),
    onSurfaceVariant = Color(0xFFB8B8B8),
    outline = Color(0xFF929292),
    outlineVariant = Color(0xFF3D3D3D),
  ) else lightColorScheme(
    primary = Color(0xFF101010),
    onPrimary = Color.White,
    secondary = Color(0xFF303030),
    secondaryContainer = Color(0xFFE5E5E5),
    onSecondaryContainer = Color(0xFF101010),
    background = Color(0xFFF5F5F2),
    surface = Color.White,
    onSurface = Color(0xFF101010),
    onBackground = Color(0xFF101010),
    onSurfaceVariant = Color(0xFF686868),
    outlineVariant = Color(0xFFDEDED8),
  )) {
    val view = LocalView.current
    SideEffect {
      val activity = view.context as? Activity
      if (activity != null) {
        val bars = WindowInsetsControllerCompat(activity.window, view)
        bars.isAppearanceLightStatusBars = !ui.plan.darkTheme
        bars.isAppearanceLightNavigationBars = !ui.plan.darkTheme
      }
    }
    CompositionLocalProvider(LocalStrings provides Strings(ui.plan.locale)) {
      val s = LocalStrings.current
      Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
          ui.loading -> StartupShell()
          !ui.plan.onboarded -> Onboarding(ui.plan, model) { destination ->
            onboardingDestination = destination
            model.completeOnboarding()
          }
          else -> Scaffold(
            containerColor = Paper,
            bottomBar = { if (selected.main) BottomTabs(selected, ui.plan.darkTheme) { selected = it } },
          ) { insets ->
            val pageInsets = Modifier.padding(
              start = insets.calculateStartPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
              top = insets.calculateTopPadding(),
              end = insets.calculateEndPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
            )
            when (selected) {
              Destination.Home -> HomeScreen(ui.plan, model, pageInsets) { selected = it }
              Destination.Prepare -> PrepareScreen(ui.plan, model, pageInsets) { selected = it }
              Destination.Map -> MapScreen(ui.plan, model, pageInsets)
              Destination.Updates -> UpdatesScreen(ui.plan, model, pageInsets)
              Destination.Power -> PowerScreen(ui.plan, model, pageInsets)
              Destination.Settings -> SettingsScreen(ui.plan, model, pageInsets) { selected = it }
              Destination.Kit -> KitInventoryScreen(ui.plan, model, pageInsets) { selected = Destination.Prepare }
              Destination.GoBags -> GoBagsScreen(ui.plan, model, pageInsets) { selected = Destination.Prepare }
              Destination.Medical -> MedicalScreen(ui.plan, model, pageInsets) { selected = Destination.Prepare }
              Destination.Communication -> CommunicationScreen(ui.plan, model, pageInsets) { selected = Destination.Prepare }
              Destination.Drills -> DrillsScreen(ui.plan, model, pageInsets) { selected = Destination.Prepare }
              Destination.Readiness -> ReadinessScreen(ui.plan, pageInsets) { selected = Destination.Prepare }
              Destination.Qr -> QrTransferScreen(ui.plan, model, pageInsets)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StartupShell() {
  val s = LocalStrings.current
  Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding().padding(22.dp)) {
    Text("STORMREADY", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
    Spacer(Modifier.height(22.dp))
    Text(s.t("Your household plan", "El plan de tu hogar"), fontSize = 29.sp, fontWeight = FontWeight.Bold, color = Ink)
    Spacer(Modifier.height(12.dp))
    Box(Modifier.fillMaxWidth().height(110.dp).background(Color(0xFFEAEAE5), RoundedCornerShape(16.dp)))
    Spacer(Modifier.height(12.dp))
    Box(Modifier.fillMaxWidth().height(58.dp).background(Color(0xFFEAEAE5), RoundedCornerShape(14.dp)))
  }
}

@Composable
private fun BottomTabs(selected: Destination, darkTheme: Boolean, onSelected: (Destination) -> Unit) {
  val strings = LocalStrings.current
  val density = LocalDensity.current
  val destinations = remember { Destination.entries.filter(Destination::main) }
  var scrubIndex by remember { mutableIntStateOf(-1) }
  var isScrubbing by remember { mutableStateOf(false) }
  LaunchedEffect(scrubIndex, isScrubbing) {
    if (scrubIndex >= 0 && !isScrubbing) {
      delay(700)
      scrubIndex = -1
    }
  }
  BoxWithConstraints(
    modifier = Modifier.fillMaxWidth()
      .navigationBarsPadding()
      .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
      .height(86.dp),
  ) {
    val itemWidth = maxWidth / destinations.size
    val selectedIndex = destinations.indexOf(selected).coerceAtLeast(0)
    val activeIndex = scrubIndex.takeIf { it >= 0 } ?: selectedIndex
    val tooltipWidth = 84.dp
    val tooltipX = (itemWidth * activeIndex + (itemWidth - tooltipWidth) / 2)
      .coerceIn(4.dp, maxWidth - tooltipWidth - 4.dp)

    Surface(
      modifier = Modifier.fillMaxWidth().height(48.dp).align(Alignment.BottomCenter),
      shape = RoundedCornerShape(28.dp),
      color = CardWhite,
      tonalElevation = 0.dp,
      shadowElevation = 8.dp,
    ) {
      val itemWidthPx = with(density) { itemWidth.toPx() }.coerceAtLeast(1f)
      fun indexAt(x: Float) = (x / itemWidthPx).toInt().coerceIn(destinations.indices)

      Box(
        modifier = Modifier.fillMaxWidth().height(48.dp)
          .pointerInput(itemWidthPx, destinations.size) {
            detectHorizontalDragGestures(
              onDragStart = { position ->
                isScrubbing = true
                scrubIndex = indexAt(position.x)
              },
              onDragEnd = {
                destinations.getOrNull(scrubIndex)?.let(onSelected)
                isScrubbing = false
              },
              onDragCancel = { isScrubbing = false },
              onHorizontalDrag = { change, _ ->
                change.consume()
                scrubIndex = indexAt(change.position.x)
              },
            )
          },
        ) {
          val activePillX by animateDpAsState(
            targetValue = itemWidth * activeIndex + (itemWidth - 56.dp) / 2,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
            label = "bottom navigation active pill",
          )
          Box(
            modifier = Modifier.offset(x = activePillX, y = 8.dp)
              .size(width = 56.dp, height = 32.dp)
              .clip(RoundedCornerShape(20.dp))
              .background(MaterialTheme.colorScheme.secondaryContainer),
          )
          Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            destinations.forEachIndexed { index, destination ->
              val isVisuallyActive = activeIndex == index
              val isSelected = selected == destination
              Column(
                modifier = Modifier.width(itemWidth).fillMaxHeight()
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false),
                    role = Role.Tab,
                  ) {
                    scrubIndex = -1
                    isScrubbing = false
                    onSelected(destination)
                  }
                  .semantics {
                    contentDescription = destination.localizedLabel(strings)
                    stateDescription = if (isSelected) strings.t("Selected", "Seleccionado") else strings.t("Not selected", "No seleccionado")
                  },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Box(
                  modifier = Modifier.size(width = 56.dp, height = 32.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  val iconResource = when (destination) {
                    Destination.Prepare -> R.drawable.ic_plan_check
                    Destination.Map -> R.drawable.ic_map_marker
                    Destination.Updates -> R.drawable.ic_updates_alert
                    else -> null
                  }
                  if (iconResource != null) {
                    Icon(
                      painter = painterResource(iconResource),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                      tint = if (isVisuallyActive) Ink else Muted,
                    )
                  } else {
                    Text(destination.mark, color = if (isVisuallyActive) Ink else Muted, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }
          }
        }
    }
      ScrubTooltip(
        visible = scrubIndex >= 0,
        label = destinations.getOrNull(activeIndex)?.localizedLabel(strings).orEmpty(),
        width = tooltipWidth,
        x = tooltipX,
        darkTheme = darkTheme,
      )
  }
}

@Composable
private fun ScrubTooltip(visible: Boolean, label: String, width: androidx.compose.ui.unit.Dp, x: androidx.compose.ui.unit.Dp, darkTheme: Boolean) {
  Box(Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier.offset(x = x, y = 0.dp).size(width = width, height = 26.dp),
      contentAlignment = Alignment.Center,
    ) {
      AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(tween(100)) + scaleIn(initialScale = 0.92f, animationSpec = tween(100)),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.88f, animationSpec = tween(180)),
      ) {
        Box(
          modifier = Modifier.fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(if (darkTheme) Color(0xFF242424) else Color.Black),
          contentAlignment = Alignment.Center,
        ) {
          Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun HomeScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, open: (Destination) -> Unit) {
  val s = LocalStrings.current
  var editingLocation by rememberSaveable { mutableStateOf(false) }
  val hasLocation = plan.hasHomeLocation()
  val done = plan.tasks.count(PlanTask::done)
  val percent = (done * 100 / plan.tasks.size.coerceAtLeast(1))
  LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 112.dp)) {
    item {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
          Eyebrow(s.t("STORMREADY · HOUSEHOLD PLAN", "STORMREADY · PLAN FAMILIAR"))
          Text(s.t("Protect your household", "Protege a tu hogar"), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ink, lineHeight = 35.sp)
          Text(s.t("A practical plan for your household. It stays private on this device.", "Un plan práctico para tu hogar. Se queda en este dispositivo."), color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 7.dp))
        }
        IconButton(onClick = { open(Destination.Settings) }, modifier = Modifier.padding(start = 4.dp)) {
          Icon(
            painter = painterResource(R.drawable.ic_settings),
            contentDescription = s.t("Settings", "Ajustes"),
            tint = LinkInk,
            modifier = Modifier.size(24.dp),
          )
        }
      }
      Spacer(Modifier.height(12.dp))
      AppCard {
        Eyebrow(s.t("CHECKLIST PROGRESS", "AVANCE DE LA LISTA"))
        Row(verticalAlignment = Alignment.Bottom) {
          Text("$percent%", color = Ink, fontSize = 38.sp, fontWeight = FontWeight.Bold)
          Text(s.t(" complete", " completado"), color = Muted, modifier = Modifier.padding(start = 6.dp, bottom = 7.dp), fontSize = 14.sp)
        }
        Text(s.t("$done of ${plan.tasks.size} preparation steps complete", "$done de ${plan.tasks.size} pasos completados"), color = Muted, fontSize = 13.sp)
        Box(
          Modifier.fillMaxWidth().padding(top = 7.dp).height(8.dp)
            .background(Line, RoundedCornerShape(50)).progressSemantics(percent / 100f),
        ) {
          Box(Modifier.fillMaxWidth(percent / 100f).height(8.dp).background(Lime, RoundedCornerShape(50)))
        }
      }
      PrimaryAction(s.t("Continue your plan", "Continuar tu plan"), Modifier.padding(top = 8.dp)) { open(Destination.Prepare) }
      AppCard {
        Eyebrow(s.t("YOUR HOUSEHOLD", "TU HOGAR"))
        Text(s.t("${plan.people} people · ${plan.days} days of supplies", "${plan.people} personas · ${plan.days} días de suministros"), color = Ink, fontWeight = FontWeight.SemiBold)
        Text(if (plan.zone.isBlank()) s.t("Add a local evacuation zone to your plan", "Añade la zona de evacuación local a tu plan") else s.t("Evacuation zone ${plan.zone}", "Zona de evacuación ${plan.zone}"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
      }
      AppCard {
        Eyebrow(s.t("HOME LOCATION", "UBICACIÓN DE CASA"))
        if (hasLocation) {
          Text(
            plan.homeAddress.ifBlank { s.t("Saved device location", "Ubicación del dispositivo guardada") },
            color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp,
          )
          if (plan.hasHomeCoordinates()) {
            Text(
              "${String.format(java.util.Locale.US, "%.4f", plan.homeLatitude)}, ${String.format(java.util.Locale.US, "%.4f", plan.homeLongitude)}",
              color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp),
            )
          }
          Text(
            if (plan.homeLocationSource == "device") s.t("From your device location. Used for alerts, zone checks, shelters, and maps.", "De tu ubicación del dispositivo. Se usa para alertas, zonas, refugios y mapas.")
            else s.t("Checked address. Used for alerts, zone checks, shelters, and maps.", "Dirección verificada. Se usa para alertas, zonas, refugios y mapas."),
            color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp),
          )
          SecondaryAction(if (editingLocation) s.t("Done", "Listo") else s.t("Change location", "Cambiar ubicación"), selected = false) {
            editingLocation = !editingLocation
          }
        } else {
          Text(
            s.t("Add your home address or use your device location so StormReady can check alerts, evacuation zones, shelters, and maps from one place.", "Añade tu dirección de casa o usa la ubicación del dispositivo para que StormReady revise alertas, zonas de evacuación, refugios y mapas desde un solo lugar."),
            color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
          )
        }
        if (!hasLocation || editingLocation) {
          HomeLocationEditor(plan, model)
        }
      }
      AppCard {
        Eyebrow(s.t("UPKEEP", "SIGUIENTE PASO"))
        val next = plan.tasks.firstOrNull { !it.done }
        Text(next?.let { localizedTaskTitle(it, s) } ?: s.t("Your checklist is complete", "Completaste la lista"), color = Ink, fontWeight = FontWeight.SemiBold)
        Text(if (next == null) s.t("Keep the plan current as your household changes.", "Actualiza el plan cuando cambie tu hogar.") else localizedTaskDetail(next, s), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
      }
    }
  }
}

@Composable
private fun PrepareScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, open: (Destination) -> Unit) {
  val s = LocalStrings.current
  LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 112.dp)) {
    item {
      Eyebrow(s.t("PREPARE", "PREPARACIÓN"))
      Text(s.t("The household plan", "El plan del hogar"), color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
      Text(s.t("Set up your household details and work through the checklist.", "Completa los datos de tu hogar y avanza en la lista."), color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 5.dp, bottom = 12.dp))
      AppCard {
        Eyebrow(s.t("HOUSEHOLD", "HOGAR"))
        CounterRow(s.t("People", "Personas"), plan.people, 1, 20) { model.setHousehold(people = it) }
        HorizontalDivider(color = Line)
        CounterRow(s.t("Supply days", "Días de suministros"), plan.days, 1, 30) { model.setHousehold(days = it) }
      }
      AppCard {
        Eyebrow(s.t("EVACUATION ZONE", "ZONA DE EVACUACIÓN"))
        OutlinedTextField(
          value = plan.zone,
          onValueChange = model::setZone,
          modifier = Modifier.fillMaxWidth(),
          label = { Text(s.t("Zone from your local authority", "Zona indicada por la autoridad local")) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
        )
        Text(s.t("Use the zone published by local emergency management. StormReady does not make evacuation decisions.", "Usa la zona publicada por gestión de emergencias local. StormReady no decide evacuaciones."), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
      }
      AppCard {
        Eyebrow(s.t("PLAN DETAILS", "DETALLES DEL PLAN"))
        FeatureLink(s.t("Emergency kit & inventory", "Kit de emergencia e inventario"), s.t("Track supplies and expiry dates", "Controla suministros y vencimientos")) { open(Destination.Kit) }
        FeatureLink(s.t("Go-bags", "Bolsas de emergencia"), s.t("Build and pack grab-and-go bags", "Prepara bolsas para salir rápido")) { open(Destination.GoBags) }
        FeatureLink(s.t("Medical plan", "Plan médico"), s.t("Medications, devices, allergies", "Medicamentos, equipos y alergias")) { open(Destination.Medical) }
        FeatureLink(s.t("Communication plan", "Plan de comunicación"), s.t("Contacts, meeting point, check-ins", "Contactos, punto de encuentro y avisos")) { open(Destination.Communication) }
        FeatureLink(s.t("Preparedness drills", "Prácticas de preparación"), s.t("Practise your household response", "Practica la respuesta de tu hogar")) { open(Destination.Drills) }
        FeatureLink(s.t("Readiness summary", "Resumen de preparación"), s.t("See the plan’s strengths and gaps", "Revisa avances y aspectos pendientes")) { open(Destination.Readiness) }
      }
    }
    item { Spacer(Modifier.height(8.dp)) }
    items(plan.tasks, key = PlanTask::id) { task -> TaskRow(task, s) { model.toggleTask(task.id) } }
  }
}

@Composable
private fun FeatureLink(title: String, detail: String, onClick: () -> Unit) {
  Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
      Text(detail, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
    }
    Text("›", color = Muted, fontSize = 22.sp)
  }
}

@Composable
private fun TaskRow(task: PlanTask, s: Strings, onToggle: () -> Unit) {
  val dark = MaterialTheme.colorScheme.background.red < 0.2f
  Row(
    Modifier.fillMaxWidth().padding(bottom = 8.dp).background(CardWhite, RoundedCornerShape(12.dp))
      .clickable(role = Role.Checkbox, onClick = onToggle)
      .semantics { stateDescription = if (task.done) s.t("Complete", "Completado") else s.t("Not complete", "Pendiente") }
      .padding(horizontal = 14.dp, vertical = 13.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Box(
      Modifier.padding(top = 1.dp).size(22.dp)
        .background(if (task.done) { if (dark) Lime else Ink } else MaterialTheme.colorScheme.surfaceVariant, CircleShape)
        .border(if (task.done) 0.dp else 1.dp, if (task.done) Color.Transparent else MaterialTheme.colorScheme.outline, CircleShape),
      contentAlignment = Alignment.Center,
    ) { if (task.done) Text("✓", color = if (dark) MaterialTheme.colorScheme.onSecondary else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
    Column(Modifier.padding(start = 11.dp)) {
      Text(localizedTaskTitle(task, s), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
      Text(localizedTaskDetail(task, s), color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
    }
  }
}

private fun localizedTaskTitle(task: PlanTask, s: Strings): String = when (task.id) {
  "water" -> s.t("Set aside drinking water", "Almacena agua potable")
  "food" -> s.t("Build a shelf-stable food supply", "Prepara alimentos no perecederos")
  "meds" -> s.t("Gather prescriptions and essentials", "Reúne medicamentos y artículos esenciales")
  "documents" -> s.t("Protect important documents", "Protege los documentos importantes")
  "contacts" -> s.t("Choose an out-of-area contact", "Elige un contacto fuera de tu zona")
  "pet" -> s.t("Prepare your pet’s go-bag", "Prepara la bolsa de tu mascota")
  "ride" -> s.t("Confirm a backup ride", "Confirma un transporte alternativo")
  else -> task.title
}

private fun localizedTaskDetail(task: PlanTask, s: Strings): String = when (task.id) {
  "water" -> s.t("Use local emergency guidance to decide how much water to store.", "Consulta las indicaciones locales para saber cuánta agua almacenar.")
  "food" -> s.t("Include a manual can opener and food your household can eat.", "Incluye un abrelatas manual y alimentos que tu hogar pueda consumir.")
  "meds" -> s.t("Follow your clinician’s instructions for medicines and equipment.", "Sigue las indicaciones de tu profesional de salud sobre medicamentos y equipos.")
  "documents" -> s.t("Keep copies in a waterproof pouch or secure digital location.", "Guarda copias en una bolsa impermeable o ubicación digital segura.")
  "contacts" -> s.t("Share the contact and meeting place with everyone.", "Comparte el contacto y el punto de encuentro con todos.")
  "pet" -> s.t("Food, leash, carrier, identification and records.", "Alimento, correa, transportadora, identificación y registros.")
  "ride" -> s.t("Agree on who can help and how you will reach them.", "Acuerden quién puede ayudar y cómo se comunicarán.")
  else -> task.detail
}

@Composable
private fun LegacyMapScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  var address by rememberSaveable { mutableStateOf("") }
  var checking by remember { mutableStateOf(false) }
  var message by remember { mutableStateOf("") }
  var zoneMessage by remember { mutableStateOf("") }
  var zoneChecking by remember { mutableStateOf(false) }
  var found by remember { mutableStateOf<ShelterSearchResult.Success?>(null) }
  InformationScreen(modifier, "LOCAL GUIDANCE", "Map & shelters") {
    AppCard {
      Text("Find nearby shelter listings", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
      Text("Enter a U.S. or Mexico address. The address is used for lookup and is not stored. U.S. listings come from FEMA; Mexico listings come from OpenStreetMap community data. Call ahead to confirm availability and access.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
      OutlinedTextField(address, { address = it.take(300) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Address, city, or postal code") }, singleLine = true)
      PrimaryAction(if (checking) "Searching…" else "Search shelters", Modifier.fillMaxWidth().padding(top = 8.dp)) {
        if (!checking) {
          checking = true
          found = null
          message = ""
          val query = address
          scope.launch {
            val result = withContext(Dispatchers.IO) { ShelterRepository.search(query) }
            checking = false
            when (result) {
              is ShelterSearchResult.Success -> { found = result; message = if (result.shelters.isEmpty()) "No shelter listings were returned within about 31 miles. Contact local emergency management." else "${result.shelters.size} listing(s) found. Verify that each location is open and suitable for your household." }
              is ShelterSearchResult.Failure -> message = result.message
            }
          }
        }
      }
      if (message.isNotBlank()) Text(message, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 7.dp))
    }
    AppCard {
      Eyebrow("YOUR EVACUATION ZONE")
      Text(if (plan.zone.isBlank()) "No zone recorded" else if (plan.zoneSource == "florida") "Florida Zone ${plan.zone}${plan.zoneCounty.takeIf(String::isNotBlank)?.let { " · $it County" }.orEmpty()}" else "Zone ${plan.zone}", color = Ink, fontWeight = FontWeight.SemiBold)
      if (plan.zoneCheckedAt > 0L) {
        val checked = java.time.Instant.ofEpochMilli(plan.zoneCheckedAt).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy"))
        Text("${if (plan.zoneSource == "florida") "Lookup" else "Entered"} · $checked${if (plan.zoneSource == "florida") " · ${plan.zoneStatus}" else ""}", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
      }
      Text("Always follow current directions from your local emergency authority. Automated zone lookup is available for Florida addresses.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp))
      if (zoneMessage.isNotBlank()) Text(zoneMessage, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
    found?.let { result ->
      AppCard {
        Eyebrow(if (result.countryCode == "US") "FEMA SHELTER DIRECTORY" else "COMMUNITY SHELTER LISTINGS")
        if (result.countryCode == "US") {
          SecondaryAction(if (zoneChecking) "Looking up Florida zone…" else "Look up Florida evacuation zone", selected = false) {
            if (!zoneChecking) {
              zoneChecking = true
              zoneMessage = ""
              scope.launch {
                val zone = withContext(Dispatchers.IO) { FloridaZoneRepository.lookup(result.latitude, result.longitude) }
                zoneChecking = false
                when (zone) {
                  is FloridaZoneResult.Found -> { model.setFloridaZone(zone.zone, zone.county, zone.status); zoneMessage = "Zone lookup complete. Verify current directions with local emergency management." }
                  FloridaZoneResult.NotFound -> zoneMessage = "No Florida evacuation zone matched this address. Use the zone published by local emergency management."
                  FloridaZoneResult.Unavailable -> zoneMessage = "Florida zone lookup is unavailable. Try again later or enter the zone from local emergency management."
                }
              }
            }
          }
        }
        result.shelters.take(25).forEach { shelter ->
          Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(shelter.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("${"%.1f".format(java.util.Locale.US, shelter.distanceMiles)} miles · ${listOf(shelter.address, shelter.city).filter(String::isNotBlank).joinToString(", ").ifBlank { "Address not listed" }}", color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
            if (shelter.phone.isNotBlank()) Text("Phone: ${shelter.phone}", color = Ink, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            if (shelter.pets.isNotBlank()) Text("Pets: ${shelter.pets}", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
            if (shelter.wheelchair.isNotBlank()) Text("Wheelchair access: ${shelter.wheelchair}", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
            SecondaryAction("Open directions", selected = false) {
              val label = android.net.Uri.encode(shelter.name)
              val uri = "geo:${shelter.latitude},${shelter.longitude}?q=${shelter.latitude},${shelter.longitude}($label)".toUri()
              runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }
            }
            HorizontalDivider(color = Line)
          }
        }
        if (result.shelters.size > 25) Text("Showing the 25 closest of ${result.shelters.size} listings.", color = Muted, fontSize = 11.sp)
      }
    }
    AppCard {
      Text("Map services still being ported", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
      Text("Offline map downloads and on-device route guidance are not available yet.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
  }
}

@Composable
private fun UpdatesScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val s = LocalStrings.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  var checking by remember { mutableStateOf(false) }
  var message by remember { mutableStateOf("") }
  var showingSavedCopy by remember { mutableStateOf(false) }
  val checkLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
    if (granted.values.any { it }) {
      checking = true
      message = ""
      showingSavedCopy = false
      scope.launch {
        val result = withContext(Dispatchers.IO) {
          val point = LocationHelper.currentLocation(context)
          if (point == null) null else AlertsRepository.checkCoordinates(point.latitude, point.longitude, s)
        }
        checking = false
        when (result) {
          is AlertCheck.Success -> {
            model.saveAlertSnapshot(result.snapshot)
            val label = withContext(Dispatchers.IO) { Geocoding.reverse(result.snapshot.latitude, result.snapshot.longitude)?.label }.orEmpty()
            model.saveHomeLocation(label.ifBlank { plan.homeAddress }, result.snapshot.latitude, result.snapshot.longitude, "device")
            message = s.t("Location alert check complete.", "Consulta de alertas por ubicación completa.")
          }
          is AlertCheck.Failure -> message = result.message
          null -> message = s.t("Could not get a location fix. Try again or search by address.", "No se pudo obtener la ubicación. Intenta de nuevo o busca una dirección.")
        }
      }
    }
  }
  val snapshot = plan.alertSnapshot
  LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 112.dp)) {
    item {
      Eyebrow(s.t("WEATHER & SAFETY", "CLIMA Y SEGURIDAD"))
      Text(s.t("Check local alerts", "Consulta alertas locales"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink)
      Text(s.t("Check U.S. National Weather Service alerts from your saved home address or current location, or open official Mexico sources.", "Consulta alertas del Servicio Meteorológico Nacional de EE. UU. desde tu dirección de casa guardada o ubicación actual, o abre fuentes oficiales de México."), color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 5.dp, bottom = 10.dp))
      AppCard {
        Eyebrow(s.t("LIVE ALERT CHECK", "CONSULTA DE ALERTAS EN VIVO"))
        Text(s.t("StormReady sends your saved home address to OpenStreetMap’s Nominatim service to find coordinates, then asks the U.S. National Weather Service for active alerts. The alert snapshot and coordinates stay on this device.", "StormReady envía tu dirección de casa guardada a OpenStreetMap Nominatim para encontrar coordenadas y luego consulta al Servicio Meteorológico Nacional de EE. UU. las alertas activas. La instantánea y las coordenadas quedan en este dispositivo."), color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        OutlinedTextField(plan.homeAddress, { model.setHomeAddress(it) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(s.t("Home address, city, or postal code", "Dirección de casa, ciudad o código postal")) }, singleLine = true)
        PrimaryAction(if (checking) s.t("Checking…", "Revisando…") else s.t("Check this area", "Revisar esta zona"), Modifier.fillMaxWidth().padding(top = 8.dp)) {
          if (!checking) {
            checking = true
            message = ""
            showingSavedCopy = false
            val query = plan.homeAddress.trim()
            scope.launch {
              val result = withContext(Dispatchers.IO) { AlertsRepository.checkAddress(query, s) }
              checking = false
              when (result) {
                is AlertCheck.Success -> {
                  model.saveAlertSnapshot(result.snapshot)
                  model.saveHomeLocation(query, result.snapshot.latitude, result.snapshot.longitude, "manual")
                  message = if (result.snapshot.countryCode == "MX") s.t("Mexico alert sources are listed below. Current in-app weather alerts are available for U.S. locations.", "Las fuentes de alertas de México están abajo. Las alertas del clima en la app están disponibles para ubicaciones de EE. UU.") else s.t("Alert check complete.", "Consulta de alertas completa.")
                }
                is AlertCheck.Failure -> { message = result.message; showingSavedCopy = snapshot != null }
              }
            }
          }
        }
        Spacer(Modifier.height(8.dp))
        SecondaryAction(s.t("Check near my location", "Consultar cerca de mí"), selected = false) {
          if (!checking) {
            if (LocationHelper.hasPermission(context)) {
              checking = true
              scope.launch {
                val result = withContext(Dispatchers.IO) {
                  val point = LocationHelper.currentLocation(context)
                  if (point == null) null else AlertsRepository.checkCoordinates(point.latitude, point.longitude, s)
                }
                checking = false
                when (result) {
                  is AlertCheck.Success -> {
                    model.saveAlertSnapshot(result.snapshot)
                    val label = withContext(Dispatchers.IO) { Geocoding.reverse(result.snapshot.latitude, result.snapshot.longitude)?.label }.orEmpty()
                    model.saveHomeLocation(label.ifBlank { plan.homeAddress }, result.snapshot.latitude, result.snapshot.longitude, "device")
                    message = s.t("Location alert check complete.", "Consulta de alertas por ubicación completa.")
                  }
                  is AlertCheck.Failure -> message = result.message
                  null -> message = s.t("Could not get a location fix. Try again or search by address.", "No se pudo obtener la ubicación. Intenta de nuevo o busca una dirección.")
                }
              }
            } else checkLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
          }
        }
        if (message.isNotBlank()) Text(message, color = if (message.contains("unavailable", true) || message.contains("not found", true)) Danger else Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 7.dp))
        if (snapshot != null) {
          val checked = s.dateTime(snapshot.checkedAt)
          Text("${if (showingSavedCopy) s.t("Saved offline check", "Consulta guardada sin conexión") else s.t("Last checked", "Última consulta")} · $checked", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
          if (showingSavedCopy) Text(s.t("The saved copy may be outdated. Recheck when connected.", "La copia guardada puede estar desactualizada. Vuelve a consultar cuando tengas conexión."), color = WarningInk, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
        }
      }
      if (snapshot?.countryCode == "US") AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(s.t("Nearby alerts", "Alertas cercanas"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
          Text(if (snapshot.alerts.isEmpty()) s.t("NONE FOUND", "NINGUNA") else s.t("${snapshot.alerts.size} ACTIVE", "${snapshot.alerts.size} ACTIVAS"), color = if (snapshot.alerts.isEmpty()) Muted else Danger, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (snapshot.alerts.isEmpty()) Text(s.t("This location had no active alerts at the last check. Check again later and follow local emergency management for current orders.", "Esta ubicación no tenía alertas activas en la última consulta. Vuelve a revisar más tarde y sigue a gestión de emergencias local para las órdenes vigentes."), color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
        snapshot.alerts.forEach { alert ->
          Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            HorizontalDivider(color = Line)
            Text(alert.event, color = Danger, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            if (alert.headline.isNotBlank()) Text(alert.headline, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
            val meta = listOf(alert.severity, alert.urgency, alert.area, alert.sender).filter(String::isNotBlank).joinToString(" · ")
            if (meta.isNotBlank()) Text(meta, color = Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp))
            if (alert.ends.isNotBlank()) Text(s.t("Ends ${alert.ends}", "Termina ${alert.ends}"), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
            if (alert.description.isNotBlank()) Text(alert.description, color = Ink, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp))
            if (alert.instruction.isNotBlank()) Text(alert.instruction, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp))
            SecondaryAction(s.t("Open Weather.gov map", "Abrir mapa de Weather.gov"), selected = false) {
              val uri = "https://forecast.weather.gov/MapClick.php?lat=${snapshot.latitude}&lon=${snapshot.longitude}".toUri()
              runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }
            }
          }
        }
      }
      AppCard {
        Eyebrow(s.t("OFFICIAL SOURCES", "FUENTES OFICIALES"))
        Text(s.t("StormReady is not an alert authority. Follow current instructions from local emergency management.", "StormReady no es una autoridad de alertas. Sigue las instrucciones vigentes de gestión de emergencias local."), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        listOf(
          s.t("Mexico Protección Civil", "Protección Civil México") to "https://www.gob.mx/proteccioncivil",
          s.t("Mexico weather service (SMN)", "Servicio meteorológico de México (SMN)") to "https://smn.conagua.gob.mx/es/",
          s.t("Mexico risk atlas (CENAPRED)", "Atlas de riesgos de México (CENAPRED)") to "https://www.atlasnacionalderiesgos.gob.mx/",
          s.t("U.S. National Weather Service", "Servicio Meteorológico Nacional de EE. UU.") to "https://www.weather.gov/",
          "Ready.gov" to "https://www.ready.gov/",
        ).forEach { (label, url) ->
          SecondaryAction("$label ↗", selected = false) { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, url.toUri())) } }
        }
      }
      AppCard { Text(s.t("An empty result is not a guarantee of safety. This app is not emergency dispatch. Call 911 for immediate danger and follow local instructions.", "Un resultado vacío no garantiza seguridad. Esta app no es una central de emergencias. Llama al 911 si hay peligro inmediato y sigue las indicaciones locales."), color = Muted, fontSize = 11.sp, lineHeight = 16.sp) }
    }
  }
}

@Composable
private fun SettingsScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, open: (Destination) -> Unit) {
  val context = LocalContext.current
  val s = LocalStrings.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  suspend fun deleteSavedMapFiles() {
    plan.mapArea?.let { area ->
      OfflineStore.delete(context, area.roadsPath)
      OfflineStore.delete(context, area.destinationsPath)
      area.lightTileRegionIds.forEach { runCatching { OfflineTileRepository.delete(context, it) } }
      area.darkTileRegionIds.forEach { runCatching { OfflineTileRepository.delete(context, it) } }
    }
  }
  val json = remember { Json { prettyPrint = true; ignoreUnknownKeys = true } }
  var includeZone by rememberSaveable { mutableStateOf(false) }
  var includeMedical by rememberSaveable { mutableStateOf(false) }
  var includeInventory by rememberSaveable { mutableStateOf(false) }
  var pendingImport by remember { mutableStateOf<Plan?>(null) }
  var confirmClear by rememberSaveable { mutableStateOf(false) }

  val writePlan = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    if (uri != null) {
      val exportPlan = plan.copy(
        zone = if (includeZone) plan.zone else "",
        zoneCounty = if (includeZone) plan.zoneCounty else "",
        zoneStatus = if (includeZone) plan.zoneStatus else "",
        zoneSource = if (includeZone) plan.zoneSource else "none",
        zoneCheckedAt = if (includeZone) plan.zoneCheckedAt else 0L,
        medical = if (includeMedical) plan.medical else MedicalPlan(),
        inventory = if (includeInventory) plan.inventory else emptyMap(),
        alertSnapshot = null,
        mapArea = null,
        darkTheme = false,
        remindersEnabled = false,
        refillRemindersEnabled = false,
      )
      val envelope = PlanTransferEnvelope(format = "stormready-android-plan", version = 1, exportedAt = java.time.Instant.now().toString(), plan = exportPlan)
      scope.launch {
        val saved = withContext(Dispatchers.IO) {
          runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json.encodeToString(envelope)) } ?: error("Could not open file") }.isSuccess
        }
        Toast.makeText(context, if (saved) s.t("Plan exported", "Plan exportado") else s.t("Could not save plan", "No se pudo guardar el plan"), Toast.LENGTH_SHORT).show()
      }
    }
  }
  val readPlan = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) scope.launch {
      val imported = withContext(Dispatchers.IO) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { json.decodeFromString<PlanTransferEnvelope>(it.readText()) }
            ?: error("Could not open file")
        }.getOrNull()
      }
      if (imported == null || imported.format != "stormready-android-plan" || imported.version != 1) {
        Toast.makeText(context, s.t("That file is not a supported Android StormReady plan", "Ese archivo no es un plan StormReady de Android compatible"), Toast.LENGTH_LONG).show()
      } else pendingImport = imported.plan
    }
  }
  var pendingReminderKind by remember { mutableStateOf("plan") }
  val enableAfterPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted && pendingReminderKind == "refill") {
      model.setRefillRemindersEnabled(true)
    } else if (granted) {
      ReminderScheduler.enable(context)
      model.setRemindersEnabled(true)
    } else Toast.makeText(context, s.t("StormReady does not have notification permission", "StormReady no tiene permiso de notificaciones"), Toast.LENGTH_SHORT).show()
  }

  InformationScreen(
    modifier,
    s.t("SETTINGS", "AJUSTES"),
    s.t("Your app", "Tu app"),
    headerAction = {
      IconButton(onClick = { open(Destination.Home) }) {
        Icon(
          painter = painterResource(R.drawable.ic_home),
          contentDescription = s.t("Home", "Inicio"),
          tint = LinkInk,
          modifier = Modifier.size(24.dp),
        )
      }
    },
  ) {
    AppCard {
      Eyebrow(s.t("APPEARANCE", "APARIENCIA"))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryAction(s.t("Light", "Claro"), selected = !plan.darkTheme) { model.setDarkTheme(false) }
        SecondaryAction(s.t("Dark", "Oscuro"), selected = plan.darkTheme) { model.setDarkTheme(true) }
      }
    }
    AppCard {
      Eyebrow(s.t("LANGUAGE", "IDIOMA"))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryAction("English", selected = plan.locale == "en") { model.setLocale("en") }
        SecondaryAction("Español", selected = plan.locale == "es") { model.setLocale("es") }
      }
      Text(s.t("Plan saved locally on this device.", "Plan guardado localmente en este dispositivo."), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 9.dp))
    }
    AppCard {
      Eyebrow(s.t("REMINDERS", "RECORDATORIOS"))
      Text(s.t("Optional reminders: one checklist step each week and one evacuation zone review each month.", "Recordatorios opcionales: un paso de la lista cada semana y una revisión de la zona de evacuación cada mes."), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Checkbox(checked = plan.remindersEnabled, onCheckedChange = { enabled ->
          if (!enabled) {
            ReminderScheduler.disable(context)
            model.setRemindersEnabled(false)
          } else if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            enableAfterPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
          } else {
            ReminderScheduler.enable(context)
            model.setRemindersEnabled(true)
          }
        })
        Text(s.t("Enable plan reminders", "Activar recordatorios del plan"), color = Ink, fontSize = 13.sp)
      }
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked = plan.refillRemindersEnabled, onCheckedChange = { enabled ->
          if (!enabled) model.setRefillRemindersEnabled(false)
          else if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingReminderKind = "refill"
            enableAfterPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
          } else model.setRefillRemindersEnabled(true)
        })
        Text(s.t("Remind me about medication refills", "Recordarme recargas de medicamentos"), color = Ink, fontSize = 13.sp)
      }
    }
    AppCard {
      Eyebrow(s.t("PLAN TRANSFER", "TRANSFERIR PLAN"))
      Text(s.t("StormReady shares files through Android’s document provider. Medical and inventory details are left out unless you include them.", "StormReady comparte archivos con el selector de documentos de Android. Los datos médicos y el inventario se omiten salvo que los incluyas."), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(includeZone, { includeZone = it }); Text(s.t("Include evacuation zone", "Incluir zona de evacuación"), color = Ink, fontSize = 12.sp)
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(includeMedical, { includeMedical = it }); Text(s.t("Include medical details", "Incluir datos médicos"), color = Ink, fontSize = 12.sp)
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(includeInventory, { includeInventory = it }); Text(s.t("Include inventory", "Incluir inventario"), color = Ink, fontSize = 12.sp)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryAction(s.t("Export plan", "Exportar plan"), selected = false) { writePlan.launch("stormready-plan-${System.currentTimeMillis()}.stormready-plan") }
        SecondaryAction(s.t("Import plan", "Importar plan"), selected = false) { readPlan.launch(arrayOf("application/json", "application/*")) }
      }
      SecondaryAction(s.t("Transfer by QR", "Transferir por QR"), selected = false) { open(Destination.Qr) }
    }
    AppCard {
      Eyebrow(s.t("PRIVACY", "PRIVACIDAD"))
      Text(s.t("StormReady has no account. Your plan data stays on this device unless you export or share it.", "StormReady no tiene cuenta. Tus datos del plan se quedan en este dispositivo salvo que los exportes o compartas."), color = Ink, fontSize = 14.sp, lineHeight = 20.sp)
      TextButton(onClick = { confirmClear = true }) { Text(s.t("Clear saved plan", "Borrar plan guardado"), color = Danger) }
    }
  }

  pendingImport?.let { imported ->
    AlertDialog(
      onDismissRequest = { pendingImport = null },
      title = { Text(s.t("Replace this plan?", "¿Reemplazar este plan?")) },
      text = { Text(s.t("This file contains ${imported.people} household members, ${imported.tasks.size} checklist steps, and ${imported.goBags.size} go-bags. Medical details ${if (imported.medical == MedicalPlan()) "are not included" else "are included"}; inventory ${if (imported.inventory.isEmpty()) "is not included" else "is included"}. Importing replaces the plan currently saved on this device.", "Este archivo contiene ${imported.people} personas del hogar, ${imported.tasks.size} pasos de la lista y ${imported.goBags.size} bolsas. Los datos médicos ${if (imported.medical == MedicalPlan()) "no están incluidos" else "están incluidos"}; el inventario ${if (imported.inventory.isEmpty()) "no está incluido" else "está incluido"}. Importar reemplaza el plan guardado actualmente en este dispositivo.")) },
      confirmButton = { TextButton(onClick = {
        scope.launch {
          deleteSavedMapFiles()
          model.replacePlan(imported)
          pendingImport = null
          Toast.makeText(context, s.t("Plan imported", "Plan importado"), Toast.LENGTH_SHORT).show()
        }
      }) { Text(s.t("Replace plan", "Reemplazar plan")) } },
      dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(s.t("Cancel", "Cancelar")) } },
    )
  }
  if (confirmClear) AlertDialog(
    onDismissRequest = { confirmClear = false },
    title = { Text(s.t("Clear saved plan?", "¿Borrar el plan guardado?")) },
    text = { Text(s.t("This removes the plan stored on this device and returns StormReady to setup.", "Esto borra el plan guardado en este dispositivo y devuelve StormReady a la configuración inicial.")) },
    confirmButton = { TextButton(onClick = {
      scope.launch {
        deleteSavedMapFiles()
        ReminderScheduler.disable(context)
        ReminderScheduler.setRefillReminder(context, null)
        model.clearPlan()
        confirmClear = false
      }
    }) { Text(s.t("Clear plan", "Borrar plan")) } },
    dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(s.t("Cancel", "Cancelar")) } },
  )
}

@Composable
internal fun CounterRow(label: String, value: Int, minimum: Int, maximum: Int, update: (Int) -> Unit) {
  Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
    SmallCounterButton("−", enabled = value > minimum) { update(value - 1) }
    Text(value.toString(), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    SmallCounterButton("+", enabled = value < maximum) { update(value + 1) }
  }
}

@Composable
private fun SmallCounterButton(label: String, enabled: Boolean, onClick: () -> Unit) {
  TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(38.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
    Text(label, color = if (enabled) Ink else Muted, fontSize = 20.sp, fontWeight = FontWeight.Medium)
  }
}

@Composable
internal fun InformationScreen(
  modifier: Modifier,
  eyebrow: String,
  title: String,
  headerAction: @Composable (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 112.dp)) {
    item {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
          Eyebrow(eyebrow)
          Text(title, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        if (headerAction != null) headerAction()
      }
      Column(content = content)
    }
  }
}

@Composable
internal fun AppCard(content: @Composable ColumnScope.() -> Unit) {
  Card(
    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = CardWhite),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(Modifier.padding(15.dp), content = content)
  }
}

@Composable
internal fun Eyebrow(text: String) {
  Text(text, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, modifier = Modifier.padding(bottom = 5.dp))
}

@Composable
internal fun PrimaryAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
  val dark = MaterialTheme.colorScheme.background.red < 0.2f
  Button(
    onClick = onClick,
    modifier = modifier.fillMaxWidth().height(48.dp),
    shape = RoundedCornerShape(12.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = if (dark) MaterialTheme.colorScheme.primary else Ink,
      contentColor = if (dark) MaterialTheme.colorScheme.onPrimary else Color.White,
    ),
  ) { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}

@Composable
internal fun SecondaryAction(label: String, selected: Boolean, onClick: () -> Unit) {
  val dark = MaterialTheme.colorScheme.background.red < 0.2f
  val background = when {
    selected && dark -> MaterialTheme.colorScheme.primary
    selected -> Ink
    dark -> MaterialTheme.colorScheme.surfaceVariant
    else -> Paper
  }
  val foreground = when {
    selected && dark -> MaterialTheme.colorScheme.onPrimary
    selected -> Color.White
    else -> Ink
  }
  TextButton(
    onClick = onClick,
    modifier = Modifier.padding(vertical = 3.dp).background(background, RoundedCornerShape(10.dp)),
  ) { Text(label, color = foreground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

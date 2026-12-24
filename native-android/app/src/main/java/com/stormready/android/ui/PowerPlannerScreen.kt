package com.stormready.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormready.android.data.BackupPowerPlan
import com.stormready.android.data.LocalStrings
import com.stormready.android.data.Plan
import com.stormready.android.data.PowerCalculator
import com.stormready.android.data.PowerDevice
import com.stormready.android.data.PowerSource
import com.stormready.android.data.Strings
import kotlinx.coroutines.delay
import java.util.UUID

/** Native backup-power planner: multiple battery/generator plans, a device
 * catalog with custom devices, runtime ranges, priority scenarios, surge
 * warning, and an outage clock. All estimates stay on this device. */
@Composable
fun PowerScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier) {
  val s = LocalStrings.current
  val plans = plan.powerPlanner.plans
  var selectedId by remember { mutableStateOf<String?>(null) }
  var newPlanDialog by remember { mutableStateOf(false) }
  var deviceEditId by remember { mutableStateOf<String?>(null) }
  var sourceEditId by remember { mutableStateOf<String?>(null) }
  var renameId by remember { mutableStateOf<String?>(null) }
  var now by remember { mutableStateOf(System.currentTimeMillis()) }
  val selected = plans.firstOrNull { it.id == selectedId }

  LaunchedEffect(selected?.outageStartedAt) {
    if (selected?.outageStartedAt != null) {
      while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
  }

  Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    Eyebrow(s.t("BACKUP POWER PLANNER", "PLANIFICADOR DE ENERGÍA DE RESPALDO"))
    Text(s.t("Plan for the power you have", "Planifica con la energía que tienes"), color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
    Text(s.t("Estimate how long a battery or generator may run your essential devices, and decide what to run first.", "Estima cuánto tiempo una batería o generador puede alimentar tus equipos esenciales y decide qué encender primero."),
      color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp, bottom = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
      SecondaryAction(s.t("New plan", "Nuevo plan"), false) { newPlanDialog = true }
      SecondaryAction(s.t("Load demo", "Cargar ejemplo"), false) {
        val demo = PowerCalculator.demoPlan()
        model.savePowerPlan(demo)
        selectedId = demo.id
      }
      if (selected != null) SecondaryAction(s.t("All plans", "Todos los planes"), false) { selectedId = null }
    }
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 112.dp)) {
      if (selected == null) {
        item {
          AppCard {
            Eyebrow(s.t("A PLANNING AID, NOT MEDICAL ADVICE", "UNA AYUDA DE PLANIFICACIÓN, NO CONSEJO MÉDICO"))
            Text(s.t("Check your device needs with your doctor and equipment supplier. Real runtime depends on battery age, temperature, and use.", "Consulta las necesidades de tus equipos con tu médico y proveedor. La autonomía real depende de la edad de la batería, la temperatura y el uso."),
              color = Ink, fontSize = 12.sp, lineHeight = 17.sp)
            Text(s.t("Your plans stay on this device. StormReady sends no data anywhere.", "Tus planes permanecen en este dispositivo. StormReady no envía datos a ningún lugar."),
              color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
          }
        }
        if (plans.isEmpty()) item {
          AppCard {
            Text(s.t("No saved power plans yet.", "Aún no hay planes de energía guardados."), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(s.t("Create a plan or load the demo to see how runtime estimates work.", "Crea un plan o carga el ejemplo para ver cómo funcionan los estimados."), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
          }
        }
        items(plans, key = { it.id }) { item -> PlanListCard(item, s, { selectedId = item.id }, { model.removePowerPlan(item.id) }) }
        item {
          AppCard {
            Eyebrow(s.t("GENERATOR SAFETY", "SEGURIDAD CON GENERADOR"))
            Text(s.t("Never run a generator indoors, in a garage, or near windows or doors. Follow carbon monoxide guidance from your local authority.", "Nunca uses un generador dentro de casa, en un garaje ni cerca de ventanas o puertas. Sigue las indicaciones sobre monóxido de carbono de tu autoridad local."),
              color = Danger, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      } else {
        item { PlanDetail(selected, now, s, model, { deviceEditId = it }, { sourceEditId = it }, { renameId = it }, { selectedId = null }) }
      }
    }
  }

  if (newPlanDialog) NewPlanDialog(s, { newPlanDialog = false }, onSave = { name ->
    val created = BackupPowerPlan(id = "plan-${UUID.randomUUID()}", name = name, createdAt = System.currentTimeMillis())
    model.savePowerPlan(created)
    selectedId = created.id
    newPlanDialog = false
  })
  if (renameId != null) plans.firstOrNull { it.id == renameId }?.let { target ->
    NewPlanDialog(s, { renameId = null }, { name ->
      model.savePowerPlan(target.copy(name = name))
      renameId = null
    }, initial = target.name, title = s.t("Rename plan", "Renombrar plan"))
  }
  if (deviceEditId != null) plans.firstOrNull { it.id == deviceEditId }?.let { target ->
    DeviceEditorDialog(target, s, { deviceEditId = null }) { devices -> model.savePowerPlan(target.copy(devices = devices)) }
  }
  if (sourceEditId != null) plans.firstOrNull { it.id == sourceEditId }?.let { target ->
    SourceEditorDialog(target.source, s, { sourceEditId = null }) { source -> model.savePowerPlan(target.copy(source = source)) }
  }
}

@Composable
private fun PlanListCard(plan: BackupPowerPlan, s: Strings, open: () -> Unit, remove: () -> Unit) {
  AppCard {
    Row(Modifier.fillMaxWidth().clickable(onClick = open), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(plan.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(s.t("{0} devices · {1}", "{0} equipos · {1}", plan.devices.size, if (plan.source.kind == "battery") s.t("Battery", "Batería") else s.t("Generator", "Generador")),
          color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
      }
      Text("›", color = Muted, fontSize = 22.sp)
    }
    SecondaryAction(s.t("Delete plan", "Eliminar plan"), false) { remove() }
  }
}

@Composable
private fun PlanDetail(
  plan: BackupPowerPlan,
  now: Long,
  s: Strings,
  model: StormReadyViewModel,
  editDevices: (String) -> Unit,
  editSource: (String) -> Unit,
  rename: (String) -> Unit,
  back: () -> Unit,
) {
  val load = PowerCalculator.totalLoad(plan.devices)
  val range = load?.let { PowerCalculator.runtimeRange(plan.source, it) }
  val scenarios = PowerCalculator.scenarios(plan.devices, plan.source)
  val surge = PowerCalculator.surgeWarning(plan.source, plan.devices)
  val outageStart = plan.outageStartedAt
  val elapsed = if (outageStart != null) (now - outageStart) / 3_600_000.0 else 0.0
  val remaining = range?.let { PowerCalculator.remainingRange(it, elapsed) }

  AppCard {
    Eyebrow(s.t("RUNTIME ESTIMATE", "ESTIMADO DE AUTONOMÍA"))
    Text(plan.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Text(if (range != null) PowerCalculator.formatRange(range) else s.t("Estimate unavailable", "Estimado no disponible"),
      color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
    Text(s.t("This is an estimate. Real runtime depends on battery age, temperature, and how the device is used.", "Es un estimado. La autonomía real depende de la edad de la batería, la temperatura y el uso de los equipos."),
      color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 5.dp))
    if (surge != null) Text(surge, color = Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 7.dp))
  }

  AppCard {
    Eyebrow(s.t("OUTAGE MODE", "MODO DE APAGÓN"))
    if (outageStart != null) {
      Text(s.t("Outage clock running", "Cronómetro de apagón activo"), color = Danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
      Text(s.t("{0} hours elapsed", "{0} horas transcurridas", "%.1f".format(java.util.Locale.US, elapsed)), color = Ink, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
      Text(s.t("Estimated time remaining", "Tiempo estimado restante"), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
      Text(if (remaining != null) PowerCalculator.formatRange(remaining) else s.t("Range unavailable", "Autonomía no disponible"),
        color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
      Text(s.t("Started {0}", "Iniciado {0}", s.timeOfDay(outageStart)), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
    } else {
      Text(s.t("Outage clock stopped", "Cronómetro detenido"), color = Ink, fontWeight = FontWeight.SemiBold)
      Text(s.t("Estimated runtime", "Autonomía estimada"), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
      Text(if (range != null) PowerCalculator.formatRange(range) else s.t("Unavailable", "No disponible"), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
      SecondaryAction(if (outageStart != null) s.t("Stop outage clock", "Detener cronómetro") else s.t("Start outage clock", "Iniciar cronómetro"), false) {
        model.setOutageStartedAt(plan.id, if (outageStart != null) null else System.currentTimeMillis())
      }
    }
    Text(s.t("If your power will not last long enough, contact your doctor, equipment supplier, or emergency services.", "Si la energía no durará lo suficiente, contacta a tu médico, proveedor de equipos o servicios de emergencia."),
      color = Muted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
  }

  AppCard {
    Eyebrow(s.t("DEVICES & LOAD", "EQUIPOS Y CONSUMO"))
    if (plan.devices.isEmpty()) Text(s.t("Add at least one device.", "Agrega al menos un equipo."), color = Muted, fontSize = 12.sp)
    plan.devices.forEach { device ->
      val effective = PowerCalculator.effectiveWatts(device)
      Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row {
          Text(device.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
          Text(if (effective != null) PowerCalculator.formatWatts(effective) else s.t("Invalid", "Inválido"), color = Muted, fontSize = 12.sp)
        }
        Text(s.t("Priority {0} · duty cycle {1}", "Prioridad {0} · ciclo de uso {1}", device.priority, "%.2f".format(java.util.Locale.US, device.dutyCycle)),
          color = Muted, fontSize = 10.sp)
        HorizontalDivider(color = Line)
      }
    }
    if (load != null) Text(s.t("Total effective load: {0}", "Carga efectiva total: {0}", PowerCalculator.formatWatts(load)),
      color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
    PrimaryAction(s.t("Edit devices", "Editar equipos")) { editDevices(plan.id) }
  }

  AppCard {
    Eyebrow(s.t("POWER SOURCE", "FUENTE DE ENERGÍA"))
    if (plan.source.kind == "battery") {
      Text(s.t("Battery: {0} Wh · usable {1}–{2} · efficiency {3}–{4}", "Batería: {0} Wh · utilizable {1}–{2} · eficiencia {3}–{4}",
        "%.0f".format(java.util.Locale.US, plan.source.capacityWh), plan.source.usableFractionLow, plan.source.usableFractionHigh,
        plan.source.efficiencyLow, plan.source.efficiencyHigh), color = Ink, fontSize = 12.sp)
      plan.source.inverterRatedWatts?.let {
        Text(s.t("Inverter rating: {0}", "Potencia del inversor: {0}", PowerCalculator.formatWatts(it)), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
      }
    } else {
      Text(s.t("Generator: {0} L fuel · {1} L/h at expected load · uncertainty ±{2}%", "Generador: {0} L de combustible · {1} L/h · incertidumbre ±{2}%",
        "%.1f".format(java.util.Locale.US, plan.source.fuelLiters),
        "%.2f".format(java.util.Locale.US, plan.source.burnLitersPerHour),
        (plan.source.uncertainty * 100).toInt()), color = Ink, fontSize = 12.sp)
      Text(s.t("Never run a generator indoors or near openings.", "Nunca uses un generador dentro de casa ni cerca de aberturas."),
        color = Danger, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    PrimaryAction(s.t("Edit power source", "Editar fuente de energía")) { editSource(plan.id) }
  }

  if (scenarios.isNotEmpty()) AppCard {
    Eyebrow(s.t("PRIORITY SCENARIOS", "ESCENARIOS POR PRIORIDAD"))
    Text(s.t("Each row includes devices at this priority and every higher priority (lower number).", "Cada fila incluye los equipos de esta prioridad y de todas las prioritarias superiores (número más bajo)."),
      color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    scenarios.forEach { scenario ->
      Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row {
          Text(s.t("Priority through {0}", "Prioridad hasta {0}", scenario.priority), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
          Text(PowerCalculator.formatRange(scenario.range), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Text("${PowerCalculator.formatWatts(scenario.loadWatts)} · ${scenario.deviceNames.joinToString(", ")}",
          color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
        HorizontalDivider(color = Line, modifier = Modifier.padding(top = 5.dp))
      }
    }
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    SecondaryAction(s.t("Rename", "Renombrar"), false) { rename(plan.id) }
    SecondaryAction(s.t("Duplicate", "Duplicar"), false) {
      model.savePowerPlan(plan.copy(id = "plan-${UUID.randomUUID()}", name = "${plan.name} (copy)", createdAt = 0L, outageStartedAt = null))
    }
    SecondaryAction(s.t("Delete", "Eliminar"), false) { model.removePowerPlan(plan.id); back() }
  }
}

@Composable
private fun NewPlanDialog(s: Strings, onCancel: () -> Unit, onSave: (String) -> Unit, initial: String = "", title: String? = null) {
  var name by remember { mutableStateOf(initial) }
  AlertDialog(onDismissRequest = onCancel, title = { Text(title ?: s.t("New power plan", "Nuevo plan de energía")) }, text = {
    OutlinedTextField(name, { name = it.take(80) }, modifier = Modifier.fillMaxWidth(), label = { Text(s.t("Plan name", "Nombre del plan")) }, singleLine = true)
  }, confirmButton = {
    TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }) { Text(s.t("Save", "Guardar")) }
  }, dismissButton = { TextButton(onClick = onCancel) { Text(s.t("Cancel", "Cancelar")) } })
}

@Composable
private fun DeviceEditorDialog(plan: BackupPowerPlan, s: Strings, onCancel: () -> Unit, onSave: (List<PowerDevice>) -> Unit) {
  var devices by remember { mutableStateOf(plan.devices) }
  var catalogQuery by remember { mutableStateOf("") }
  var customName by remember { mutableStateOf("") }
  var customWatts by remember { mutableStateOf("") }
  var customSurge by remember { mutableStateOf("") }
  var customDuty by remember { mutableStateOf("1") }
  var customPriority by remember { mutableStateOf("3") }
  var error by remember { mutableStateOf("") }
  val filtered = PowerCalculator.CATALOG.filter { catalogQuery.isBlank() || it.name.contains(catalogQuery.trim(), ignoreCase = true) }

  AlertDialog(onDismissRequest = onCancel, title = { Text(s.t("Devices in this plan", "Equipos en este plan")) }, text = {
    LazyColumn(Modifier.heightIn(max = 420.dp)) {
      item {
        Eyebrow(s.t("COMMON DEVICE ESTIMATES", "ESTIMADOS DE EQUIPOS COMUNES"))
        OutlinedTextField(catalogQuery, { catalogQuery = it.take(100) }, modifier = Modifier.fillMaxWidth(), label = { Text(s.t("Search devices", "Buscar equipos")) }, singleLine = true)
        filtered.forEach { item ->
          val selected = devices.any { it.catalogId == item.id }
          Row(Modifier.fillMaxWidth().clickable {
            devices = if (selected) devices.filterNot { it.catalogId == item.id } else devices + PowerCalculator.fromCatalog(item)
          }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(selected, { _ ->
              devices = if (selected) devices.filterNot { it.catalogId == item.id } else devices + PowerCalculator.fromCatalog(item)
            })
            Column(Modifier.weight(1f)) {
              Text(item.name, color = Ink, fontSize = 13.sp)
              Text("${PowerCalculator.formatWatts(item.watts)} · ${s.t("priority", "prioridad")} ${item.priority} · ${s.t("Typical value — check your device label.", "Valor típico — revisa la etiqueta del equipo.")}", color = Muted, fontSize = 10.sp)
            }
          }
        }
        HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 6.dp))
        Eyebrow(s.t("DEVICES IN THIS PLAN", "EQUIPOS EN ESTE PLAN"))
      }
      items(devices, key = { it.id }) { device ->
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
          Row {
            Text(device.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = { devices = devices.filterNot { it.id == device.id } }) { Text(s.t("Remove", "Quitar"), color = Danger, fontSize = 11.sp) }
          }
          NumField(s.t("Running watts", "Vatios en funcionamiento"), device.watts.toString()) { value ->
            devices = devices.map { if (it.id == device.id) it.copy(watts = value.toDoubleOrNull() ?: 0.0) else it }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f)) {
              NumField(s.t("Duty cycle 0–1", "Ciclo 0–1"), device.dutyCycle.toString()) { value ->
                devices = devices.map { if (it.id == device.id) it.copy(dutyCycle = value.toDoubleOrNull() ?: 1.0) else it }
              }
            }
            Box(Modifier.weight(1f)) {
              NumField(s.t("Priority 1–5", "Prioridad 1–5"), device.priority.toString()) { value ->
                devices = devices.map { if (it.id == device.id) it.copy(priority = (value.toIntOrNull() ?: 3).coerceIn(1, 5)) else it }
              }
            }
          }
          NumField(s.t("Startup surge watts (optional)", "Vatios de arranque (opcional)"), device.surgeWatts?.toString().orEmpty()) { value ->
            devices = devices.map { if (it.id == device.id) it.copy(surgeWatts = value.toDoubleOrNull()) else it }
          }
          HorizontalDivider(color = Line)
        }
      }
      item {
        Eyebrow(s.t("ADD A CUSTOM DEVICE", "AGREGAR EQUIPO PERSONALIZADO"))
        OutlinedTextField(customName, { customName = it.take(80) }, modifier = Modifier.fillMaxWidth(), label = { Text(s.t("Device name", "Nombre del equipo")) }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Box(Modifier.weight(1f)) { NumField(s.t("Running watts", "Vatios"), customWatts) { customWatts = it } }
          Box(Modifier.weight(1f)) { NumField(s.t("Surge (optional)", "Arranque (opcional)"), customSurge) { customSurge = it } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Box(Modifier.weight(1f)) { NumField(s.t("Duty cycle", "Ciclo"), customDuty) { customDuty = it } }
          Box(Modifier.weight(1f)) { NumField(s.t("Priority", "Prioridad"), customPriority) { customPriority = it } }
        }
        if (error.isNotBlank()) Text(error, color = Danger, fontSize = 11.sp)
        SecondaryAction(s.t("Add device", "Agregar equipo"), false) {
          val watts = customWatts.toDoubleOrNull()
          if (customName.isBlank() || watts == null || watts <= 0) error = s.t("Enter a name and running watts greater than zero.", "Ingresa un nombre y vatios mayores que cero.")
          else {
            devices = devices + PowerDevice(
              id = "device-${UUID.randomUUID()}", name = customName.trim(), watts = watts,
              dutyCycle = (customDuty.toDoubleOrNull() ?: 1.0).coerceIn(0.01, 1.0),
              surgeWatts = customSurge.toDoubleOrNull(), priority = (customPriority.toIntOrNull() ?: 3).coerceIn(1, 5),
              userEntered = true,
            )
            customName = ""; customWatts = ""; customSurge = ""; customDuty = "1"; customPriority = "3"; error = ""
          }
        }
      }
    }
  }, confirmButton = {
    TextButton(enabled = devices.isNotEmpty(), onClick = { onSave(devices); onCancel() }) { Text(s.t("Save devices", "Guardar equipos")) }
  }, dismissButton = { TextButton(onClick = onCancel) { Text(s.t("Cancel", "Cancelar")) } })
}

@Composable
private fun SourceEditorDialog(source: PowerSource, s: Strings, onCancel: () -> Unit, onSave: (PowerSource) -> Unit) {
  var kind by remember { mutableStateOf(source.kind) }
  var capacityWh by remember { mutableStateOf(source.capacityWh.toString()) }
  var inverter by remember { mutableStateOf(source.inverterRatedWatts?.toString().orEmpty()) }
  var fuelLiters by remember { mutableStateOf(source.fuelLiters.toString()) }
  var burnRate by remember { mutableStateOf(source.burnLitersPerHour.toString()) }
  var uncertainty by remember { mutableStateOf((source.uncertainty * 100).toString()) }
  var error by remember { mutableStateOf("") }

  AlertDialog(onDismissRequest = onCancel, title = { Text(s.t("Power source", "Fuente de energía")) }, text = {
    Column {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryAction(s.t("Battery", "Batería"), kind == "battery") { kind = "battery" }
        SecondaryAction(s.t("Generator", "Generador"), kind == "generator") { kind = "generator" }
      }
      if (kind == "battery") {
        NumField(s.t("Battery capacity (Wh)", "Capacidad de batería (Wh)"), capacityWh) { capacityWh = it }
        NumField(s.t("Inverter continuous rating (W, optional)", "Potencia continua del inversor (W, opcional)"), inverter) { inverter = it }
        Text(s.t("Assumes 80–90% usable capacity and 85–92% efficiency.", "Supone 80–90 % de capacidad utilizable y 85–92 % de eficiencia."), color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
      } else {
        NumField(s.t("Fuel on hand (liters)", "Combustible disponible (litros)"), fuelLiters) { fuelLiters = it }
        NumField(s.t("Fuel use at expected load (L/h)", "Consumo a carga esperada (L/h)"), burnRate) { burnRate = it }
        NumField(s.t("Uncertainty (±%)", "Incertidumbre (±%)"), uncertainty) { uncertainty = it }
        Text(s.t("Never run a generator indoors, in a garage, or near windows or doors.", "Nunca uses un generador dentro de casa, en un garaje ni cerca de ventanas o puertas."), color = Danger, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
      }
      if (error.isNotBlank()) Text(error, color = Danger, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
  }, confirmButton = {
    TextButton(onClick = {
      val updated = if (kind == "battery") {
        val wh = capacityWh.toDoubleOrNull()
        if (wh == null || wh <= 0) { error = s.t("Enter a battery capacity greater than zero.", "Ingresa una capacidad mayor que cero."); return@TextButton }
        source.copy(kind = "battery", capacityWh = wh, inverterRatedWatts = inverter.toDoubleOrNull())
      } else {
        val fuel = fuelLiters.toDoubleOrNull(); val burn = burnRate.toDoubleOrNull()
        val pct = uncertainty.toDoubleOrNull()
        if (fuel == null || fuel < 0 || burn == null || burn <= 0 || pct == null || pct < 0 || pct >= 100) {
          error = s.t("Enter valid fuel, burn rate, and uncertainty.", "Ingresa combustible, consumo e incertidumbre válidos.")
          return@TextButton
        }
        source.copy(kind = "generator", fuelLiters = fuel, burnLitersPerHour = burn, uncertainty = pct / 100.0)
      }
      onSave(updated); onCancel()
    }) { Text(s.t("Save", "Guardar")) }
  }, dismissButton = { TextButton(onClick = onCancel) { Text(s.t("Cancel", "Cancelar")) } })
}

@Composable
private fun NumField(label: String, value: String, update: (String) -> Unit) {
  OutlinedTextField(value, { update(it.filter { c -> c.isDigit() || c == '.' || c == '-' }.take(12)) },
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp), label = { Text(label) }, singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    shape = RoundedCornerShape(10.dp))
}

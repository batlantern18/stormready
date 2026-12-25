package com.stormready.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.painterResource
import com.stormready.android.R
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormready.android.data.CommunicationPlan
import com.stormready.android.data.EmergencyContact
import com.stormready.android.data.GoBag
import com.stormready.android.data.LocalStrings
import com.stormready.android.data.MedicalContact
import com.stormready.android.data.MedicalDevice
import com.stormready.android.data.Medication
import com.stormready.android.data.Plan
import com.stormready.android.data.PlanTask
import com.stormready.android.data.Strings
import com.stormready.android.data.readinessSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

private data class KitItem(val id: String, val nameEn: String, val nameEs: String, val unitEn: String, val unitEs: String, val perPersonDay: Double, val category: String)
private val kitItems = listOf(
  KitItem("water", "Drinking water", "Agua potable", "gallons", "galones", 1.0, "Water & food"),
  KitItem("food", "Shelf-stable food", "Alimentos no perecederos", "person-days", "días-persona", 1.0, "Water & food"),
  KitItem("first-aid", "First-aid kit", "Botiquín de primeros auxilios", "kit", "kit", 0.0, "Health"),
  KitItem("flashlights", "Flashlights", "Linternas", "light", "linterna", 0.5, "Power & light"),
  KitItem("batteries", "Battery supply", "Suministro de baterías", "pack", "paquete", 0.25, "Power & light"),
  KitItem("radio", "Battery or hand-crank radio", "Radio de baterías o de manivela", "radio", "radio", 0.0, "Power & light"),
  KitItem("power-banks", "Phone power bank", "Batería portátil para teléfono", "bank", "batería", 0.5, "Power & light"),
  KitItem("documents", "Waterproof document pouch", "Bolsa impermeable para documentos", "pouch", "bolsa", 0.0, "Documents"),
  KitItem("cash", "Small bills and coins", "Billetes pequeños y monedas", "set", "juego", 0.0, "Documents"),
  KitItem("medication", "Personal medications", "Medicamentos personales", "supply", "suministro", 0.0, "Health"),
  KitItem("masks", "Masks", "Mascarillas", "mask", "mascarilla", 1.0, "Health"),
  KitItem("blankets", "Warm blankets", "Cobijas térmicas", "blanket", "cobija", 0.5, "Comfort"),
  KitItem("hygiene", "Hygiene supplies", "Artículos de higiene", "supply", "suministro", 1.0, "Comfort"),
  KitItem("contacts", "Printed contact card", "Tarjeta de contactos impresa", "card", "tarjeta", 0.0, "People"),
)

private fun KitItem.name(s: Strings): String = s.t(nameEn, nameEs)
private fun KitItem.unit(s: Strings): String = s.t(unitEn, unitEs)

private fun categoryLabel(key: String, s: Strings): String = when (key) {
  "All" -> s.t("All", "Todo")
  "Water & food" -> s.t("Water & food", "Agua y comida")
  "Health" -> s.t("Health", "Salud")
  "Power & light" -> s.t("Power & light", "Energía y luz")
  "Documents" -> s.t("Documents", "Documentos")
  "People" -> s.t("People", "Personas")
  "Comfort" -> s.t("Comfort", "Confort")
  else -> key
}

private fun powerLabel(power: String, s: Strings): String = when (power) {
  "battery" -> s.t("Battery", "Batería")
  "mains" -> s.t("Mains", "Corriente")
  "both" -> s.t("Both", "Ambos")
  else -> power
}

private fun suggested(item: KitItem, plan: Plan): Int = when {
  item.id == "water" -> plan.people * plan.days
  item.id == "food" -> plan.people * plan.days
  item.perPersonDay > 0 -> kotlin.math.ceil(item.perPersonDay * plan.people * plan.days).toInt().coerceAtLeast(1)
  else -> 1
}

@Composable
fun KitInventoryScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  val s = LocalStrings.current
  var filter by rememberSaveable { mutableStateOf("All") }
  var filterExpanded by rememberSaveable { mutableStateOf(false) }
  val groups = listOf("All", "Water & food", "Health", "Power & light", "Documents", "People", "Comfort")
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader(
        s.t("EMERGENCY KIT", "KIT DE EMERGENCIA"),
        s.t("What you own", "Lo que tienes"),
        s.t("Suggested amounts use your household size and supply days.", "Las cantidades sugeridas usan el tamaño de tu hogar y los días de suministros."),
      )
      PlanCard {
        Eyebrow(s.t("WATER & FOOD COVERAGE", "COBERTURA DE AGUA Y COMIDA"))
        val waterNeeded = suggested(kitItems.first(), plan)
        val waterHave = plan.inventory["water"]?.takeIf { it.owned }?.quantity ?: 0
        val foodNeeded = suggested(kitItems[1], plan)
        val foodHave = plan.inventory["food"]?.takeIf { it.owned }?.quantity ?: 0
        CoverageLine(s.t("Drinking water", "Agua potable"), waterHave, waterNeeded, kitItems.first().unit(s), s)
        CoverageLine(s.t("Shelf-stable food", "Alimentos no perecederos"), foodHave, foodNeeded, kitItems[1].unit(s), s)
      }
      Eyebrow(s.t("SUPPLIES", "SUMINISTROS"))
      Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        OutlinedButton(
          onClick = { filterExpanded = true },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
          Text(categoryLabel(filter, s), modifier = Modifier.weight(1f), color = Ink, fontSize = 13.sp)
          Text("▾", color = Muted, fontSize = 16.sp)
        }
        DropdownMenu(
          expanded = filterExpanded,
          onDismissRequest = { filterExpanded = false },
        ) {
          groups.forEach { category ->
            DropdownMenuItem(
              text = { Text(categoryLabel(category, s)) },
              onClick = { filter = category; filterExpanded = false },
            )
          }
        }
      }
    }
    items(kitItems.filter { filter == "All" || filter == it.category }, key = KitItem::id) { item ->
      val entry = plan.inventory[item.id]
      val needed = suggested(item, plan)
      PlanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = entry?.owned == true, onCheckedChange = { model.setInventory(item.id, owned = it) }, modifier = Modifier.size(38.dp))
          Column(Modifier.weight(1f).padding(start = 5.dp)) {
            Text(item.name(s), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(s.t("Suggested: $needed ${item.unit(s)}", "Sugerido: $needed ${item.unit(s)}"), color = Muted, fontSize = 12.sp)
          }
        }
        if (entry?.owned == true) {
          Row(Modifier.fillMaxWidth().padding(start = 39.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(s.t("You have", "Tienes"), fontSize = 12.sp, color = Muted, modifier = Modifier.weight(1f))
            CountButton("−", entry.quantity > 0) { model.setInventory(item.id, quantity = entry.quantity - 1) }
            Text(entry.quantity.toString(), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
            CountButton("+", true) { model.setInventory(item.id, quantity = entry.quantity + 1) }
          }
          DateInput(s.t("Purchase date YYYY-MM-DD", "Fecha de compra AAAA-MM-DD"), entry.purchasedDate) { model.setInventory(item.id, purchased = it) }
          DateInput(s.t("Expiry YYYY-MM-DD", "Vencimiento AAAA-MM-DD"), entry.expiryDate) { model.setInventory(item.id, expiry = it) }
          OutlinedTextField(
            value = entry.note,
            onValueChange = { model.setInventory(item.id, note = it) },
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
            label = { Text(s.t("Supply notes", "Notas del suministro")) },
            singleLine = true,
          )
          if (entry.expiryDate.isNotBlank()) {
            val expired = runCatching { LocalDate.parse(entry.expiryDate).isBefore(LocalDate.now()) }.getOrDefault(false)
            Text(
              if (expired) s.t("Expired · review and replace", "Vencido · revísalo y reemplázalo") else s.t("Expiry date recorded", "Fecha de vencimiento registrada"),
              color = if (expired) Danger else Muted,
              fontSize = 11.sp,
              modifier = Modifier.padding(start = 44.dp, top = 2.dp),
            )
          }
        }
      }
    }
    item { CompactButton(s.t("Back to plan", "Volver al plan"), back) }
  }
}

@Composable
fun GoBagsScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  val s = LocalStrings.current
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader(
        s.t("GO-BAGS", "BOLSAS DE EMERGENCIA"),
        s.t("Grab-and-go bags", "Bolsas para salir rápido"),
        s.t("One bag per person is a good start. Items come from your emergency kit list.", "Una bolsa por persona es un buen comienzo. Los artículos salen de tu lista del kit de emergencia."),
      )
      PlanCard {
        Eyebrow(s.t("ADD A BAG", "AÑADIR UNA BOLSA"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TemplateButton(s.t("Personal", "Personal"), Modifier.weight(1f)) { model.addBag("personal") }
          TemplateButton(s.t("Vehicle", "Vehículo"), Modifier.weight(1f)) { model.addBag("vehicle") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TemplateButton(s.t("Work", "Trabajo"), Modifier.weight(1f)) { model.addBag("work") }
          TemplateButton(s.t("Kids", "Niños"), Modifier.weight(1f)) { model.addBag("kids") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TemplateButton(s.t("Home", "Casa"), Modifier.weight(1f)) { model.addBag("home") }
          TemplateButton(s.t("Custom", "Personalizada"), Modifier.weight(1f)) { model.addBag("custom") }
        }
      }
      if (plan.goBags.isEmpty()) PlanCard {
        Text(s.t("No go-bags yet", "Aún no hay bolsas"), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(s.t("Pick a template above. StormReady saves your packing progress on this device.", "Elige una plantilla arriba. StormReady guarda tu avance en este dispositivo."), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
      }
    }
    items(plan.goBags, key = GoBag::id) { bag ->
      PlanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = bag.name,
            onValueChange = { model.renameBag(bag.id, it) },
            modifier = Modifier.weight(1f),
            label = { Text(s.t("Bag name", "Nombre de la bolsa")) },
            singleLine = true,
          )
          TextButton(onClick = { model.removeBag(bag.id) }) { Text(s.t("Remove", "Quitar"), color = Muted, fontSize = 12.sp) }
        }
        Text(s.t("${bag.packed.size} of ${bag.itemIds.size} packed", "${bag.packed.size} de ${bag.itemIds.size} preparados"), color = Muted, fontSize = 12.sp)
        SimpleBoundField(s.t("Owner", "Responsable"), bag.owner) { model.updateBag(bag.id, owner = it) }
        SimpleBoundField(s.t("Stored at", "Guardada en"), bag.location) { model.updateBag(bag.id, location = it) }
        val itemsForBag = bag.itemIds.mapNotNull { id -> kitItems.find { it.id == id } }
        itemsForBag.forEach { item ->
          Row(Modifier.fillMaxWidth().clickable { model.setBagPacked(bag.id, item.id, item.id !in bag.packed) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = item.id in bag.packed, onCheckedChange = { model.setBagPacked(bag.id, item.id, it) })
            Text(item.name(s), color = Ink, fontSize = 13.sp)
          }
        }
        if (bag.template == "custom") {
          Eyebrow(s.t("CHOOSE KIT ITEMS", "ELIGE ARTÍCULOS DEL KIT"))
          kitItems.forEach { item ->
            val included = item.id in bag.itemIds
            Row(Modifier.fillMaxWidth().clickable { model.setBagItem(bag.id, item.id, !included) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = included, onCheckedChange = { model.setBagItem(bag.id, item.id, it) })
              Text(item.name(s), color = Ink, fontSize = 13.sp)
            }
          }
        }
      }
    }
    item { CompactButton(s.t("Back to plan", "Volver al plan"), back) }
  }
}

@Composable
fun MedicalScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  val s = LocalStrings.current
  var showMedication by rememberSaveable { mutableStateOf(false) }
  var showDevice by rememberSaveable { mutableStateOf(false) }
  var showContact by rememberSaveable { mutableStateOf(false) }
  var allergies by rememberSaveable(plan.medical.allergies) { mutableStateOf(plan.medical.allergies) }
  var notes by rememberSaveable(plan.medical.notes) { mutableStateOf(plan.medical.notes) }
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader(
        s.t("MEDICAL", "MÉDICO"),
        s.t("Medical needs", "Necesidades médicas"),
        s.t("Record household details to share with a substitute caregiver or clinician.", "Anota los datos del hogar para compartirlos con un cuidador o profesional de salud."),
      )
      PlanCard {
        Eyebrow(s.t("MEDICATIONS", "MEDICAMENTOS"))
        if (plan.medical.medications.isEmpty()) Text(s.t("No medications recorded", "No hay medicamentos registrados"), color = Muted, fontSize = 13.sp)
        plan.medical.medications.forEach { med ->
          Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(med.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(listOf(med.dose, med.schedule, if (med.refrigerated) s.t("needs cold storage", "requiere refrigeración") else "").filter(String::isNotBlank).joinToString(" · "), color = Muted, fontSize = 12.sp)
              if (med.refillDate.isNotBlank()) Text(s.t("Refill: ${med.refillDate}", "Recarga: ${med.refillDate}"), color = Muted, fontSize = 11.sp)
            }
            TextButton(onClick = { model.removeMedication(med.id) }) { Text(s.t("Remove", "Quitar"), color = Muted, fontSize = 11.sp) }
          }
          HorizontalDivider(color = Line)
        }
        CompactButton(s.t("Add medication", "Añadir medicamento")) { showMedication = true }
      }
      PlanCard {
        Eyebrow(s.t("DEVICES", "EQUIPOS"))
        if (plan.medical.devices.isEmpty()) Text(s.t("No powered medical devices recorded", "No hay equipos médicos registrados"), color = Muted, fontSize = 13.sp)
        plan.medical.devices.forEach { device ->
          Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(device.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(
                "${powerLabel(device.power, s)} · " + s.t("${device.backupHours} backup hours", "${device.backupHours} horas de respaldo") +
                  (if (device.refrigerated) " · " + s.t("refrigerated", "refrigerado") else ""),
                color = Muted, fontSize = 12.sp,
              )
            }
            TextButton(onClick = { model.removeDevice(device.id) }) { Text(s.t("Remove", "Quitar"), color = Muted, fontSize = 11.sp) }
          }
        }
        CompactButton(s.t("Add device", "Añadir equipo")) { showDevice = true }
      }
      PlanCard {
        Eyebrow(s.t("CLINICIANS & CONTACTS", "PROFESIONALES Y CONTACTOS"))
        plan.medical.contacts.forEach { c ->
          Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(listOf(c.name, c.role, c.phone).filter(String::isNotBlank).joinToString(" · "), color = Ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { model.removeMedicalContact(c.id) }) { Text(s.t("Remove", "Quitar"), color = Muted, fontSize = 11.sp) }
          }
        }
        CompactButton(s.t("Add medical contact", "Añadir contacto médico")) { showContact = true }
      }
      PlanCard {
        Eyebrow(s.t("ALLERGIES & NOTES", "ALERGIAS Y NOTAS"))
        OutlinedTextField(allergies, { allergies = it; model.updateMedical { medical -> medical.copy(allergies = it.take(1000)) } }, modifier = Modifier.fillMaxWidth(), label = { Text(s.t("Allergies", "Alergias")) }, minLines = 2)
        OutlinedTextField(notes, { notes = it; model.updateMedical { medical -> medical.copy(notes = it.take(3000)) } }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text(s.t("Care notes", "Notas de cuidado")) }, minLines = 3)
      }
      CompactButton(s.t("Back to plan", "Volver al plan"), back)
    }
  }
  if (showMedication) AddMedicationDialog({ showMedication = false }) { model.saveMedication(it); showMedication = false }
  if (showDevice) AddDeviceDialog({ showDevice = false }) { model.saveDevice(it); showDevice = false }
  if (showContact) AddMedicalContactDialog({ showContact = false }) { model.saveMedicalContact(it); showContact = false }
}

@Composable
fun CommunicationScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  val s = LocalStrings.current
  val comm = plan.communication
  var showContact by rememberSaveable { mutableStateOf(false) }
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader(
        s.t("PEOPLE & CONTACTS", "PERSONAS Y CONTACTOS"),
        s.t("Communication plan", "Plan de comunicación"),
        s.t("Choose contacts and a check-in routine before networks get busy.", "Elige contactos y una rutina de aviso antes de que las redes se saturen."),
      )
      PlanCard {
        Eyebrow(s.t("OUT-OF-AREA CONTACTS", "CONTACTOS FUERA DE LA ZONA"))
        Text(s.t("A person outside your local area can relay messages if nearby networks are busy.", "Una persona fuera de tu zona puede transmitir mensajes si las redes cercanas están ocupadas."), color = Muted, fontSize = 12.sp)
        comm.contacts.forEach { contact ->
          Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(contact.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(listOf(contact.relationship, contact.phone, contact.distance).filter(String::isNotBlank).joinToString(" · "), color = Muted, fontSize = 12.sp)
            }
            TextButton(onClick = { model.removeEmergencyContact(contact.id) }) { Text(s.t("Remove", "Quitar"), color = Muted, fontSize = 11.sp) }
          }
        }
        CompactButton(s.t("Add contact", "Añadir contacto")) { showContact = true }
      }
      PlanCard {
        Eyebrow(s.t("MEETING PLACE", "PUNTO DE ENCUENTRO"))
        SimpleBoundField(s.t("Label", "Etiqueta"), comm.meetingLabel) { value -> model.updateCommunication { it.copy(meetingLabel = value) } }
        SimpleBoundField(s.t("Address or instructions", "Dirección o indicaciones"), comm.meetingAddress) { value -> model.updateCommunication { it.copy(meetingAddress = value) } }
        SimpleBoundField(s.t("Notes", "Notas"), comm.meetingNote, multiline = true) { value -> model.updateCommunication { it.copy(meetingNote = value) } }
      }
      PlanCard {
        Eyebrow(s.t("CHECK-IN ROUTINE", "RUTINA DE AVISOS"))
        SimpleBoundField(s.t("Who checks in", "Quién avisa"), comm.checkInWho) { value -> model.updateCommunication { it.copy(checkInWho = value) } }
        SimpleBoundField(s.t("Method", "Método"), comm.checkInMethod) { value -> model.updateCommunication { it.copy(checkInMethod = value) } }
        SimpleBoundField(s.t("Fallback", "Alternativa"), comm.checkInFallback) { value -> model.updateCommunication { it.copy(checkInFallback = value) } }
        NumberEdit(s.t("Check in every (hours)", "Avisar cada (horas)"), comm.checkInHours) { value -> model.updateCommunication { it.copy(checkInHours = value.coerceIn(1, 168)) } }
      }
      PlanCard {
        Eyebrow(s.t("BACKUP CONTACT", "CONTACTO DE RESPALDO"))
        SimpleBoundField(s.t("Contact", "Contacto"), comm.backupContact) { value -> model.updateCommunication { it.copy(backupContact = value) } }
        SimpleBoundField(s.t("Method", "Método"), comm.backupMethod) { value -> model.updateCommunication { it.copy(backupMethod = value) } }
        SimpleBoundField(s.t("Notes", "Notas"), comm.backupNote, multiline = true) { value -> model.updateCommunication { it.copy(backupNote = value) } }
      }
      CompactButton(s.t("Back to plan", "Volver al plan"), back)
    }
  }
  if (showContact) AddEmergencyContactDialog({ showContact = false }) { model.saveEmergencyContact(it); showContact = false }
}

@Composable
private fun SimpleBoundField(label: String, value: String, multiline: Boolean = false, update: (String) -> Unit) {
  var current by rememberSaveable(label) { mutableStateOf(value) }
  OutlinedTextField(current, { current = it; update(it.take(500)) }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp), label = { Text(label) }, singleLine = !multiline)
}

@Composable
private fun NumberEdit(label: String, value: Int, update: (Int) -> Unit) {
  var current by rememberSaveable(label) { mutableStateOf(value.toString()) }
  OutlinedTextField(current, { current = it.filter(Char::isDigit).take(3); current.toIntOrNull()?.let(update) }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp), label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
}

private data class DrillScenario(val id: String, val titleEn: String, val titleEs: String, val questionsEn: List<String>, val questionsEs: List<String>) {
  fun title(s: Strings) = s.t(titleEn, titleEs)
  fun questions(s: Strings): List<String> = if (s.isEs) questionsEs else questionsEn
}

private val drillScenarios = listOf(
  DrillScenario(
    "power", "Power outage", "Apagón",
    listOf("Do you know where flashlights and batteries are?", "Can essential medical devices keep running?", "Who will check on household members?"),
    listOf("¿Sabes dónde están las linternas y las baterías?", "¿Los equipos médicos esenciales pueden seguir funcionando?", "¿Quién revisará a los miembros del hogar?"),
  ),
  DrillScenario(
    "shelter", "Shelter in place", "Refugio en casa",
    listOf("Which interior room is your safest?", "Do you have water and medication nearby?", "How will you receive official updates?"),
    listOf("¿Cuál es la habitación interior más segura?", "¿Tienes agua y medicamentos cerca?", "¿Cómo recibirás avisos oficiales?"),
  ),
  DrillScenario(
    "evacuate", "Evacuation practice", "Práctica de evacuación",
    listOf("What is your primary route?", "Where will household members meet?", "Can everyone leave with their go-bag?"),
    listOf("¿Cuál es tu ruta principal?", "¿Dónde se reunirá tu hogar?", "¿Todos pueden salir con su bolsa?"),
  ),
  DrillScenario(
    "phones", "Phones unavailable", "Sin teléfonos",
    listOf("Who is your out-of-area contact?", "Where is the meeting place?", "What fallback check-in method will you use?"),
    listOf("¿Quién es tu contacto fuera de la zona?", "¿Dónde es el punto de encuentro?", "¿Qué método alternativo de aviso usarás?"),
  ),
  DrillScenario(
    "medical", "Medical needs at home", "Necesidades médicas en casa",
    listOf("Which medication or device is essential?", "What backup power or cold storage is needed?", "Who is the substitute caregiver contact?"),
    listOf("¿Qué medicamento o equipo es esencial?", "¿Qué energía de respaldo o refrigeración se necesita?", "¿Quién es el contacto del cuidador sustituto?"),
  ),
)

private fun localizedDrillType(type: String, s: Strings): String =
  drillScenarios.firstOrNull { it.titleEn == type }?.title(s) ?: type

@Composable
fun DrillsScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  val s = LocalStrings.current
  var selected by rememberSaveable { mutableStateOf<String?>(null) }
  if (selected == null) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
      item {
        FeatureHeader(
          s.t("PRACTICE", "PRÁCTICA"),
          s.t("Preparedness drills", "Simulacros de preparación"),
          s.t("Walk through a short scenario together. There is no score and you can skip any question.", "Recorre un caso breve en familia. No hay puntaje y puedes saltar cualquier pregunta."),
        )
      }
      items(drillScenarios, key = DrillScenario::id) { scenario ->
        PlanCard {
          Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(scenario.title(s), modifier = Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Button(
              onClick = { selected = scenario.id },
              modifier = Modifier.size(48.dp).semantics { contentDescription = s.t("Play: ${scenario.title(s)}", "Reproducir: ${scenario.title(s)}") },
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(0.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.primary else Ink,
                contentColor = if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.onPrimary else Color.White,
              ),
            ) {
              Icon(
                painter = painterResource(R.drawable.ic_play_button),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
              )
            }
          }
        }
      }
      item {
        PlanCard {
          Eyebrow(s.t("RECENT PRACTICE", "PRÁCTICA RECIENTE"))
          if (plan.drills.isEmpty()) Text(s.t("No drills recorded yet", "Aún no hay simulacros registrados"), color = Muted, fontSize = 13.sp)
          plan.drills.take(5).forEach { result -> Text("${localizedDrillType(result.type, s)} · ${relativeDate(result.completedAt, s)}", color = Ink, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
        }
        CompactButton(s.t("Back to plan", "Volver al plan"), back)
      }
    }
  } else {
    val scenario = drillScenarios.first { it.id == selected }
    val answers = remember(selected) { mutableStateMapOf<String, String>() }
    Column(Modifier.fillMaxSize().padding(18.dp)) {
      Eyebrow(s.t("PRACTICE · ${scenario.title(s).uppercase()}", "PRÁCTICA · ${scenario.title(s).uppercase()}"))
      Text(s.t("Talk through each question", "Hablen de cada pregunta"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 27.sp)
      Text(s.t("Answer honestly. ‘Not yet’ is useful information.", "Responde con sinceridad. Un “Aún no” es información útil."), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
      scenario.questions(s).forEachIndexed { index, question ->
        PlanCard {
          Text("${index + 1}. $question", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
              "ready" to s.t("Ready", "Listo"),
              "notYet" to s.t("Not yet", "Aún no"),
              "skip" to s.t("Skip", "Saltar"),
            ).forEach { (key, label) ->
              val current = answers[index.toString()] == key
              TextButton(onClick = { answers[index.toString()] = key }) { Text(label, color = if (current) Ink else Muted, fontSize = 11.sp, fontWeight = if (current) FontWeight.Bold else FontWeight.Normal) }
            }
          }
        }
      }
      Spacer(Modifier.weight(1f))
      Button(
        onClick = {
          model.completeDrill(scenario.titleEn, answers.toMap())
          answers.forEach { (index, answer) -> if (answer == "notYet") {
            val i = index.toIntOrNull() ?: 0
            model.addSuggestedTask(com.stormready.android.data.PlanTask(
              "drill-${selected}-$i",
              scenario.questions(s).getOrElse(i) { s.t("Review drill follow-up", "Revisar seguimiento del simulacro") },
              s.t("Discuss this step and agree on what to do next.", "Hablen de este paso y acuerden qué hacer después."),
            ))
          } }
          selected = null
        },
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.primary else Ink,
          contentColor = if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.onPrimary else Color.White,
        ),
      ) { Text(s.t("Save practice notes", "Guardar notas de la práctica")) }
    }
  }
}

@Composable
fun ReadinessScreen(plan: Plan, modifier: Modifier = Modifier, back: () -> Unit) {
  val s = LocalStrings.current
  val summary = readinessSummary(plan, strings = s)
  val bandLabel = when (summary.band) {
    "ready" -> s.t("READY", "LISTA")
    "almost" -> s.t("ALMOST", "CASI LISTA")
    "attention" -> s.t("ATTENTION", "ATENCIÓN")
    else -> s.t("STARTING", "INICIAL")
  }
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader(
        s.t("READINESS", "PREPARACIÓN"),
        s.t("Where you stand", "Tu avance"),
        s.t("A summary of the information and practice in your plan. It is not a risk prediction.", "Un resumen de la información y la práctica de tu plan. No es una predicción de riesgo."),
      )
      PlanCard {
        Eyebrow(s.t("PLAN COMPLETENESS · $bandLabel", "AVANCE DEL PLAN · $bandLabel"))
        Row(verticalAlignment = Alignment.Bottom) {
          Text(summary.total.toString(), color = Ink, fontSize = 44.sp, fontWeight = FontWeight.Bold)
          Text(" / 100", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 5.dp, bottom = 8.dp))
        }
        Text(summary.copy, color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
      }
      PlanCard {
        Eyebrow(s.t("TOP GAPS", "PENDIENTES PRINCIPALES"))
        if (summary.topGaps.isEmpty()) Text(s.t("Every readiness factor in your plan is complete. Keep the plan current and follow official local guidance.", "Todos los factores de preparación de tu plan están completos. Mantén el plan actualizado y sigue las indicaciones oficiales locales."), color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        summary.topGaps.forEach { factor ->
          Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(factor.label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(factor.reason, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
          }
        }
      }
      PlanCard {
        Eyebrow(s.t("BREAKDOWN", "DETALLE"))
        summary.factors.forEach { factor ->
          Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(factor.label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
              Text(factor.reason, color = Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Text("${(factor.earned * 100).toInt()}%", color = if (factor.earned >= 0.75) Ink else Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
          }
          HorizontalDivider(color = Line)
        }
      }
      CompactButton(s.t("Back to plan", "Volver al plan"), back)
    }
  }
}

@Composable
private fun LegacyPowerScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier) {
  var showDevice by rememberSaveable { mutableStateOf(false) }
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader("POWER & MEDICAL", "Plan for outages", "Record backup runtime for essential equipment and keep the plan with your household.")
      PlanCard {
        Eyebrow("POWERED MEDICAL DEVICES")
        Text("Backup hours are the runtime you record for each device. StormReady does not estimate battery or generator capacity.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        if (plan.medical.devices.isEmpty()) {
          Text("No powered devices recorded yet.", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        }
        plan.medical.devices.forEach { device ->
          Column(Modifier.fillMaxWidth().padding(top = 11.dp)) {
            Text(device.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Power: ${device.power}${if (device.refrigerated) " · needs refrigeration" else ""}", color = Muted, fontSize = 12.sp)
            NumberEdit("Backup runtime hours · ${device.id}", device.backupHours) { hours ->
              model.saveDevice(device.copy(backupHours = hours.coerceIn(0, 1000)))
            }
          }
        }
        CompactButton("Add powered device") { showDevice = true }
      }
      PlanCard {
        Eyebrow("BEFORE AN OUTAGE")
        Text("Follow the device manufacturer and care team’s instructions. Confirm charging options, cold storage needs, and who to contact if power is unavailable.", color = Ink, fontSize = 13.sp, lineHeight = 19.sp)
      }
    }
  }
  if (showDevice) AddDeviceDialog({ showDevice = false }) { model.saveDevice(it); showDevice = false }
}

@Composable
private fun AddMedicationDialog(onCancel: () -> Unit, onSave: (Medication) -> Unit) {
  val s = LocalStrings.current
  var name by remember { mutableStateOf("") }; var dose by remember { mutableStateOf("") }; var schedule by remember { mutableStateOf("") }
  var days by remember { mutableStateOf("7") }; var refill by remember { mutableStateOf("") }; var pharmacy by remember { mutableStateOf("") }; var notes by remember { mutableStateOf("") }; var cold by remember { mutableStateOf(false) }
  AlertDialog(onDismissRequest = onCancel, title = { Text(s.t("Add medication", "Añadir medicamento")) }, text = {
    Column {
      DialogField(s.t("Name", "Nombre"), name) { name = it }; DialogField(s.t("Dose", "Dosis"), dose) { dose = it }; DialogField(s.t("Schedule", "Horario"), schedule) { schedule = it }
      DialogField(s.t("Days on hand", "Días disponibles"), days, true) { days = it.filter(Char::isDigit).take(3) }
      DialogField(s.t("Refill date YYYY-MM-DD", "Fecha de recarga AAAA-MM-DD"), refill) { refill = it }; DialogField(s.t("Pharmacy", "Farmacia"), pharmacy) { pharmacy = it }; DialogField(s.t("Notes", "Notas"), notes) { notes = it }
      Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(cold, { cold = it }); Text(s.t("Needs cold storage", "Requiere refrigeración"), color = Ink, fontSize = 13.sp) }
    }
  }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(Medication("med-${UUID.randomUUID()}", name.trim(), dose, schedule, days = days.toIntOrNull()?.coerceIn(0, 3650) ?: 7, refrigerated = cold, refillDate = refill, pharmacy = pharmacy, notes = notes)) }) { Text(s.t("Save", "Guardar")) } }, dismissButton = { TextButton(onClick = onCancel) { Text(s.t("Cancel", "Cancelar")) } })
}

@Composable
private fun AddDeviceDialog(onCancel: () -> Unit, onSave: (MedicalDevice) -> Unit) {
  val s = LocalStrings.current
  var name by remember { mutableStateOf("") }; var power by remember { mutableStateOf("battery") }; var hours by remember { mutableStateOf("0") }; var cold by remember { mutableStateOf(false) }
  AlertDialog(onDismissRequest = onCancel, title = { Text(s.t("Add medical device", "Añadir equipo médico")) }, text = {
    Column {
      DialogField(s.t("Device", "Equipo"), name) { name = it }
      Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { listOf("battery", "mains", "both").forEach { value -> TextButton(onClick = { power = value }) { Text(powerLabel(value, s), color = if (power == value) Ink else Muted, fontSize = 11.sp) } } }
      DialogField(s.t("Backup power hours", "Horas de energía de respaldo"), hours, true) { hours = it.filter(Char::isDigit).take(3) }
      Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(cold, { cold = it }); Text(s.t("Needs refrigeration", "Requiere refrigeración"), color = Ink, fontSize = 13.sp) }
    }
  }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(MedicalDevice("device-${UUID.randomUUID()}", name.trim(), power, hours.toIntOrNull() ?: 0, cold)) }) { Text(s.t("Save", "Guardar")) } }, dismissButton = { TextButton(onClick = onCancel) { Text(s.t("Cancel", "Cancelar")) } })
}

@Composable
private fun AddMedicalContactDialog(onCancel: () -> Unit, onSave: (MedicalContact) -> Unit) {
  val s = LocalStrings.current
  var name by remember { mutableStateOf("") }; var role by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }
  AlertDialog(onDismissRequest = onCancel, title = { Text(s.t("Add medical contact", "Añadir contacto médico")) }, text = { Column { DialogField(s.t("Name", "Nombre"), name) { name = it }; DialogField(s.t("Role", "Rol"), role) { role = it }; DialogField(s.t("Phone", "Teléfono"), phone) { phone = it } } }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(MedicalContact("med-contact-${UUID.randomUUID()}", name.trim(), role, phone)) }) { Text(s.t("Save", "Guardar")) } }, dismissButton = { TextButton(onClick = onCancel) { Text(s.t("Cancel", "Cancelar")) } })
}

@Composable
private fun AddEmergencyContactDialog(onCancel: () -> Unit, onSave: (EmergencyContact) -> Unit) {
  val s = LocalStrings.current
  var name by remember { mutableStateOf("") }; var relationship by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }; var distance by remember { mutableStateOf("") }
  AlertDialog(onDismissRequest = onCancel, title = { Text(s.t("Add contact", "Añadir contacto")) }, text = { Column { DialogField(s.t("Name", "Nombre"), name) { name = it }; DialogField(s.t("Relationship", "Relación"), relationship) { relationship = it }; DialogField(s.t("Phone", "Teléfono"), phone) { phone = it }; DialogField(s.t("Distance from home", "Distancia de casa"), distance) { distance = it } } }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(EmergencyContact("contact-${UUID.randomUUID()}", name.trim(), phone, relationship, distance)) }) { Text(s.t("Save", "Guardar")) } }, dismissButton = { TextButton(onClick = onCancel) { Text(s.t("Cancel", "Cancelar")) } })
}

@Composable
private fun DialogField(label: String, value: String, number: Boolean = false, onValueChange: (String) -> Unit) {
  OutlinedTextField(value, { onValueChange(it.take(300)) }, modifier = Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default)
}

@Composable
private fun DateInput(label: String, value: String, update: (String) -> Unit) {
  OutlinedTextField(value, { update(it.filter { c -> c.isDigit() || c == '-' }.take(10)) }, modifier = Modifier.fillMaxWidth().padding(top = 5.dp), label = { Text(label) }, singleLine = true)
}

@Composable
private fun CoverageLine(name: String, owned: Int, required: Int, unit: String, s: Strings) {
  val percent = if (required <= 0) 0 else (owned * 100 / required).coerceAtMost(100)
  Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(name, color = Ink, fontSize = 13.sp); Text(s.t("$owned of $required $unit", "$owned de $required $unit"), color = Muted, fontSize = 11.sp) }
    Text("$percent%", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
private fun FeatureHeader(eyebrow: String, title: String, description: String) {
  Eyebrow(eyebrow)
  Text(title, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
  Text(description, color = Muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 5.dp, bottom = 8.dp))
}

@Composable
private fun PlanCard(content: @Composable ColumnScope.() -> Unit) {
  Card(Modifier.fillMaxWidth().padding(bottom = 9.dp), shape = RoundedCornerShape(13.dp), colors = CardDefaults.cardColors(containerColor = CardWhite), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
    Column(Modifier.padding(13.dp), content = content)
  }
}

@Composable
private fun CompactButton(label: String, onClick: () -> Unit) {
  val dark = MaterialTheme.colorScheme.background.red < 0.2f
  Button(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = 5.dp).height(42.dp), shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(
    containerColor = if (dark) MaterialTheme.colorScheme.primary else Ink,
    contentColor = if (dark) MaterialTheme.colorScheme.onPrimary else Color.White,
  )) {
    Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
  }
}

@Composable
private fun TemplateButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
  Button(
    onClick = onClick,
    modifier = modifier.fillMaxWidth().height(52.dp),
    shape = RoundedCornerShape(12.dp),
    contentPadding = PaddingValues(horizontal = 12.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = MaterialTheme.colorScheme.surfaceVariant,
      contentColor = Ink,
    ),
  ) {
    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
private fun CountButton(label: String, enabled: Boolean, onClick: () -> Unit) {
  TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(34.dp), contentPadding = PaddingValues(0.dp)) {
    Text(label, color = if (enabled) Ink else Muted, fontSize = 18.sp, fontWeight = FontWeight.Bold)
  }
}

private fun relativeDate(epochMs: Long, s: Strings): String {
  val date = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
  val days = ChronoUnit.DAYS.between(date, LocalDate.now())
  return when (days) {
    0L -> s.t("today", "hoy")
    1L -> s.t("yesterday", "ayer")
    else -> s.t("$days days ago", "hace $days días")
  }
}

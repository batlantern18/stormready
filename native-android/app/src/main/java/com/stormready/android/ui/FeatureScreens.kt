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
import com.stormready.android.data.MedicalContact
import com.stormready.android.data.MedicalDevice
import com.stormready.android.data.Medication
import com.stormready.android.data.Plan
import com.stormready.android.data.PlanTask
import com.stormready.android.data.readinessSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

private data class KitItem(val id: String, val name: String, val unit: String, val perPersonDay: Double, val category: String)
private val kitItems = listOf(
  KitItem("water", "Drinking water", "gallons", 1.0, "Water & food"),
  KitItem("food", "Shelf-stable food", "person-days", 1.0, "Water & food"),
  KitItem("first-aid", "First-aid kit", "kit", 0.0, "Health"),
  KitItem("flashlights", "Flashlights", "light", 0.5, "Power & light"),
  KitItem("batteries", "Battery supply", "pack", 0.25, "Power & light"),
  KitItem("radio", "Battery or hand-crank radio", "radio", 0.0, "Power & light"),
  KitItem("power-banks", "Phone power bank", "bank", 0.5, "Power & light"),
  KitItem("documents", "Waterproof document pouch", "pouch", 0.0, "Documents"),
  KitItem("cash", "Small bills and coins", "set", 0.0, "Documents"),
  KitItem("medication", "Personal medications", "supply", 0.0, "Health"),
  KitItem("masks", "Masks", "mask", 1.0, "Health"),
  KitItem("blankets", "Warm blankets", "blanket", 0.5, "Comfort"),
  KitItem("hygiene", "Hygiene supplies", "supply", 1.0, "Comfort"),
  KitItem("contacts", "Printed contact card", "card", 0.0, "People"),
)

private fun suggested(item: KitItem, plan: Plan): Int = when {
  item.id == "water" -> plan.people * plan.days
  item.id == "food" -> plan.people * plan.days
  item.perPersonDay > 0 -> kotlin.math.ceil(item.perPersonDay * plan.people * plan.days).toInt().coerceAtLeast(1)
  else -> 1
}

@Composable
fun KitInventoryScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  var filter by rememberSaveable { mutableStateOf("All") }
  var filterExpanded by rememberSaveable { mutableStateOf(false) }
  val groups = listOf("All", "Water & food", "Health", "Power & light", "Documents", "People", "Comfort")
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader("EMERGENCY KIT", "What you own", "Personal quantities are estimates based on your household size and supply days.")
      PlanCard {
        Eyebrow("WATER & FOOD COVERAGE")
        val waterNeeded = suggested(kitItems.first(), plan)
        val waterHave = plan.inventory["water"]?.takeIf { it.owned }?.quantity ?: 0
        val foodNeeded = suggested(kitItems[1], plan)
        val foodHave = plan.inventory["food"]?.takeIf { it.owned }?.quantity ?: 0
        CoverageLine("Drinking water", waterHave, waterNeeded, "gal")
        CoverageLine("Shelf-stable food", foodHave, foodNeeded, "person-days")
      }
      Eyebrow("SUPPLIES")
      Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        OutlinedButton(
          onClick = { filterExpanded = true },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
          Text(filter, modifier = Modifier.weight(1f), color = Ink, fontSize = 13.sp)
          Text("▾", color = Muted, fontSize = 16.sp)
        }
        DropdownMenu(
          expanded = filterExpanded,
          onDismissRequest = { filterExpanded = false },
        ) {
          groups.forEach { category ->
            DropdownMenuItem(
              text = { Text(category) },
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
            Text(item.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("Suggested: $needed ${item.unit}", color = Muted, fontSize = 12.sp)
          }
        }
        if (entry?.owned == true) {
          Row(Modifier.fillMaxWidth().padding(start = 39.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("You have", fontSize = 12.sp, color = Muted, modifier = Modifier.weight(1f))
            CountButton("−", entry.quantity > 0) { model.setInventory(item.id, quantity = entry.quantity - 1) }
            Text(entry.quantity.toString(), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
            CountButton("+", true) { model.setInventory(item.id, quantity = entry.quantity + 1) }
          }
          DateInput("Purchase date YYYY-MM-DD", entry.purchasedDate) { model.setInventory(item.id, purchased = it) }
          DateInput("Expiry YYYY-MM-DD", entry.expiryDate) { model.setInventory(item.id, expiry = it) }
          OutlinedTextField(
            value = entry.note,
            onValueChange = { model.setInventory(item.id, note = it) },
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
            label = { Text("Supply notes") },
            singleLine = true,
          )
          if (entry.expiryDate.isNotBlank()) {
            val expired = runCatching { LocalDate.parse(entry.expiryDate).isBefore(LocalDate.now()) }.getOrDefault(false)
            Text(if (expired) "Expired · review and replace" else "Expiry date recorded", color = if (expired) Danger else Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 44.dp, top = 2.dp))
          }
        }
      }
    }
    item { CompactButton("Back to plan", back) }
  }
}

@Composable
fun GoBagsScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader("GO-BAGS", "Grab-and-go bags", "One bag per person is a useful start. Items reference your emergency kit list.")
      PlanCard {
        Eyebrow("ADD A BAG")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TemplateButton("Personal", Modifier.weight(1f)) { model.addBag("personal") }
          TemplateButton("Vehicle", Modifier.weight(1f)) { model.addBag("vehicle") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TemplateButton("Work", Modifier.weight(1f)) { model.addBag("work") }
          TemplateButton("Kids", Modifier.weight(1f)) { model.addBag("kids") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TemplateButton("Home", Modifier.weight(1f)) { model.addBag("home") }
          TemplateButton("Custom", Modifier.weight(1f)) { model.addBag("custom") }
        }
      }
      if (plan.goBags.isEmpty()) PlanCard {
        Text("No go-bags yet", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text("Start with a template above. Packing progress is saved on this device.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
      }
    }
    items(plan.goBags, key = GoBag::id) { bag ->
      PlanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = bag.name,
            onValueChange = { model.renameBag(bag.id, it) },
            modifier = Modifier.weight(1f),
            label = { Text("Bag name") },
            singleLine = true,
          )
          TextButton(onClick = { model.removeBag(bag.id) }) { Text("Remove", color = Muted, fontSize = 12.sp) }
        }
        Text("${bag.packed.size} of ${bag.itemIds.size} packed", color = Muted, fontSize = 12.sp)
        SimpleBoundField("Owner", bag.owner) { model.updateBag(bag.id, owner = it) }
        SimpleBoundField("Stored at", bag.location) { model.updateBag(bag.id, location = it) }
        val itemsForBag = bag.itemIds.mapNotNull { id -> kitItems.find { it.id == id } }
        itemsForBag.forEach { item ->
          Row(Modifier.fillMaxWidth().clickable { model.setBagPacked(bag.id, item.id, item.id !in bag.packed) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = item.id in bag.packed, onCheckedChange = { model.setBagPacked(bag.id, item.id, it) })
            Text(item.name, color = Ink, fontSize = 13.sp)
          }
        }
        if (bag.template == "custom") {
          Eyebrow("CHOOSE KIT ITEMS")
          kitItems.forEach { item ->
            val included = item.id in bag.itemIds
            Row(Modifier.fillMaxWidth().clickable { model.setBagItem(bag.id, item.id, !included) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = included, onCheckedChange = { model.setBagItem(bag.id, item.id, it) })
              Text(item.name, color = Ink, fontSize = 13.sp)
            }
          }
        }
      }
    }
    item { CompactButton("Back to plan", back) }
  }
}

@Composable
fun MedicalScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  var showMedication by rememberSaveable { mutableStateOf(false) }
  var showDevice by rememberSaveable { mutableStateOf(false) }
  var showContact by rememberSaveable { mutableStateOf(false) }
  var allergies by rememberSaveable(plan.medical.allergies) { mutableStateOf(plan.medical.allergies) }
  var notes by rememberSaveable(plan.medical.notes) { mutableStateOf(plan.medical.notes) }
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader("MEDICAL", "Medical needs", "Record household details to share with a substitute caregiver or clinician.")
      PlanCard {
        Eyebrow("MEDICATIONS")
        if (plan.medical.medications.isEmpty()) Text("No medications recorded", color = Muted, fontSize = 13.sp)
        plan.medical.medications.forEach { med ->
          Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(med.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(listOf(med.dose, med.schedule, if (med.refrigerated) "needs cold storage" else "").filter(String::isNotBlank).joinToString(" · "), color = Muted, fontSize = 12.sp)
              if (med.refillDate.isNotBlank()) Text("Refill: ${med.refillDate}", color = Muted, fontSize = 11.sp)
            }
            TextButton(onClick = { model.removeMedication(med.id) }) { Text("Remove", color = Muted, fontSize = 11.sp) }
          }
          HorizontalDivider(color = Line)
        }
        CompactButton("Add medication") { showMedication = true }
      }
      PlanCard {
        Eyebrow("DEVICES")
        if (plan.medical.devices.isEmpty()) Text("No powered medical devices recorded", color = Muted, fontSize = 13.sp)
        plan.medical.devices.forEach { device ->
          Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(device.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text("${device.power} · ${device.backupHours} backup hours${if (device.refrigerated) " · refrigerated" else ""}", color = Muted, fontSize = 12.sp)
            }
            TextButton(onClick = { model.removeDevice(device.id) }) { Text("Remove", color = Muted, fontSize = 11.sp) }
          }
        }
        CompactButton("Add device") { showDevice = true }
      }
      PlanCard {
        Eyebrow("CLINICIANS & CONTACTS")
        plan.medical.contacts.forEach { c ->
          Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(listOf(c.name, c.role, c.phone).filter(String::isNotBlank).joinToString(" · "), color = Ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { model.removeMedicalContact(c.id) }) { Text("Remove", color = Muted, fontSize = 11.sp) }
          }
        }
        CompactButton("Add medical contact") { showContact = true }
      }
      PlanCard {
        Eyebrow("ALLERGIES & NOTES")
        OutlinedTextField(allergies, { allergies = it; model.updateMedical { medical -> medical.copy(allergies = it.take(1000)) } }, modifier = Modifier.fillMaxWidth(), label = { Text("Allergies") }, minLines = 2)
        OutlinedTextField(notes, { notes = it; model.updateMedical { medical -> medical.copy(notes = it.take(3000)) } }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("Care notes") }, minLines = 3)
      }
      CompactButton("Back to plan", back)
    }
  }
  if (showMedication) AddMedicationDialog({ showMedication = false }) { model.saveMedication(it); showMedication = false }
  if (showDevice) AddDeviceDialog({ showDevice = false }) { model.saveDevice(it); showDevice = false }
  if (showContact) AddMedicalContactDialog({ showContact = false }) { model.saveMedicalContact(it); showContact = false }
}

@Composable
fun CommunicationScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  val comm = plan.communication
  var showContact by rememberSaveable { mutableStateOf(false) }
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader("PEOPLE & CONTACTS", "Communication plan", "Agree on contacts and a routine before networks become unreliable.")
      PlanCard {
        Eyebrow("OUT-OF-AREA CONTACTS")
        Text("A person outside your local area can relay messages if nearby networks are busy.", color = Muted, fontSize = 12.sp)
        comm.contacts.forEach { contact ->
          Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(contact.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
              Text(listOf(contact.relationship, contact.phone, contact.distance).filter(String::isNotBlank).joinToString(" · "), color = Muted, fontSize = 12.sp)
            }
            TextButton(onClick = { model.removeEmergencyContact(contact.id) }) { Text("Remove", color = Muted, fontSize = 11.sp) }
          }
        }
        CompactButton("Add contact") { showContact = true }
      }
      PlanCard {
        Eyebrow("MEETING PLACE")
        SimpleBoundField("Label", comm.meetingLabel) { value -> model.updateCommunication { it.copy(meetingLabel = value) } }
        SimpleBoundField("Address or instructions", comm.meetingAddress) { value -> model.updateCommunication { it.copy(meetingAddress = value) } }
        SimpleBoundField("Notes", comm.meetingNote) { value -> model.updateCommunication { it.copy(meetingNote = value) } }
      }
      PlanCard {
        Eyebrow("CHECK-IN ROUTINE")
        SimpleBoundField("Who checks in", comm.checkInWho) { value -> model.updateCommunication { it.copy(checkInWho = value) } }
        SimpleBoundField("Method", comm.checkInMethod) { value -> model.updateCommunication { it.copy(checkInMethod = value) } }
        SimpleBoundField("Fallback", comm.checkInFallback) { value -> model.updateCommunication { it.copy(checkInFallback = value) } }
        NumberEdit("Check in every (hours)", comm.checkInHours) { value -> model.updateCommunication { it.copy(checkInHours = value.coerceIn(1, 168)) } }
      }
      PlanCard {
        Eyebrow("BACKUP CONTACT")
        SimpleBoundField("Contact", comm.backupContact) { value -> model.updateCommunication { it.copy(backupContact = value) } }
        SimpleBoundField("Method", comm.backupMethod) { value -> model.updateCommunication { it.copy(backupMethod = value) } }
        SimpleBoundField("Notes", comm.backupNote) { value -> model.updateCommunication { it.copy(backupNote = value) } }
      }
      CompactButton("Back to plan", back)
    }
  }
  if (showContact) AddEmergencyContactDialog({ showContact = false }) { model.saveEmergencyContact(it); showContact = false }
}

@Composable
private fun SimpleBoundField(label: String, value: String, update: (String) -> Unit) {
  var current by rememberSaveable(label) { mutableStateOf(value) }
  OutlinedTextField(current, { current = it; update(it.take(500)) }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp), label = { Text(label) }, singleLine = label != "Notes")
}

@Composable
private fun NumberEdit(label: String, value: Int, update: (Int) -> Unit) {
  var current by rememberSaveable(label) { mutableStateOf(value.toString()) }
  OutlinedTextField(current, { current = it.filter(Char::isDigit).take(3); current.toIntOrNull()?.let(update) }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp), label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
}

@Composable
fun DrillsScreen(plan: Plan, model: StormReadyViewModel, modifier: Modifier = Modifier, back: () -> Unit) {
  var selected by rememberSaveable { mutableStateOf<String?>(null) }
  val scenarios = listOf(
    "power" to ("Power outage" to listOf("Do you know where flashlights and batteries are?", "Can essential medical devices keep running?", "Who will check on household members?")),
    "shelter" to ("Shelter in place" to listOf("Which interior room is your safest?", "Do you have water and medication nearby?", "How will you receive official updates?")),
    "evacuate" to ("Evacuation practice" to listOf("What is your primary route?", "Where will household members meet?", "Can everyone leave with their go-bag?")),
    "phones" to ("Phones unavailable" to listOf("Who is your out-of-area contact?", "Where is the meeting place?", "What fallback check-in method will you use?")),
    "medical" to ("Medical needs at home" to listOf("Which medication or device is essential?", "What backup power or cold storage is needed?", "Who is the substitute caregiver contact?")),
  )
  if (selected == null) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
      item { FeatureHeader("PRACTICE", "Preparedness drills", "Walk through a short scenario together. There is no score and you can skip any question.") }
      items(scenarios, key = { it.first }) { scenario ->
        PlanCard {
          Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(scenario.second.first, modifier = Modifier.weight(1f), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Button(
              onClick = { selected = scenario.first },
              modifier = Modifier.size(48.dp).semantics { contentDescription = "Play: ${scenario.second.first}" },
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
          Eyebrow("RECENT PRACTICE")
          if (plan.drills.isEmpty()) Text("No drills recorded yet", color = Muted, fontSize = 13.sp)
          plan.drills.take(5).forEach { result -> Text("${result.type} · ${relativeDate(result.completedAt)}", color = Ink, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
        }
        CompactButton("Back to plan", back)
      }
    }
  } else {
    val scenario = scenarios.first { it.first == selected }
    val answers = remember(selected) { mutableStateMapOf<String, String>() }
    Column(Modifier.fillMaxSize().padding(18.dp)) {
      Eyebrow("PRACTICE · ${scenario.second.first.uppercase()}")
      Text("Talk it through together.", color = Ink, fontWeight = FontWeight.Bold, fontSize = 27.sp)
      Text("Answer honestly. ‘Not yet’ is useful information, not a failure.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
      scenario.second.second.forEachIndexed { index, question ->
        PlanCard {
          Text("${index + 1}. $question", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Ready", "Not yet", "Skip").forEach { answer ->
              val current = answers[index.toString()] == answer
              TextButton(onClick = { answers[index.toString()] = answer }) { Text(answer, color = if (current) Ink else Muted, fontSize = 11.sp, fontWeight = if (current) FontWeight.Bold else FontWeight.Normal) }
            }
          }
        }
      }
      Spacer(Modifier.weight(1f))
      Button(
        onClick = {
          model.completeDrill(scenario.second.first, answers.toMap())
          answers.forEach { (index, answer) -> if (answer == "Not yet") {
            val i = index.toIntOrNull() ?: 0
            model.addSuggestedTask(com.stormready.android.data.PlanTask("drill-${selected}-$i", scenario.second.second.getOrElse(i) { "Review drill follow-up" }, "Discuss this step and agree on what to do next."))
          } }
          selected = null
        },
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.primary else Ink,
          contentColor = if (MaterialTheme.colorScheme.background.red < 0.2f) MaterialTheme.colorScheme.onPrimary else Color.White,
        ),
      ) { Text("Save practice notes") }
    }
  }
}

@Composable
fun ReadinessScreen(plan: Plan, modifier: Modifier = Modifier, back: () -> Unit) {
  val summary = readinessSummary(plan)
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)) {
    item {
      FeatureHeader("READINESS", "Where you stand", "A planning summary of information and practice recorded in your plan. It is not a risk prediction.")
      PlanCard {
        Eyebrow("PLAN COMPLETENESS · ${summary.band.uppercase()}")
        Row(verticalAlignment = Alignment.Bottom) {
          Text(summary.total.toString(), color = Ink, fontSize = 44.sp, fontWeight = FontWeight.Bold)
          Text(" / 100", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 5.dp, bottom = 8.dp))
        }
        Text(summary.copy, color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
      }
      PlanCard {
        Eyebrow("TOP GAPS")
        if (summary.topGaps.isEmpty()) Text("Your recorded plan has no incomplete readiness factors. Keep it current and follow official local guidance.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        summary.topGaps.forEach { factor ->
          Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(factor.label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(factor.reason, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
          }
        }
      }
      PlanCard {
        Eyebrow("BREAKDOWN")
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
      CompactButton("Back to plan", back)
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
  var name by remember { mutableStateOf("") }; var dose by remember { mutableStateOf("") }; var schedule by remember { mutableStateOf("") }
  var days by remember { mutableStateOf("7") }; var refill by remember { mutableStateOf("") }; var pharmacy by remember { mutableStateOf("") }; var notes by remember { mutableStateOf("") }; var cold by remember { mutableStateOf(false) }
  AlertDialog(onDismissRequest = onCancel, title = { Text("Add medication") }, text = {
    Column {
      DialogField("Name", name) { name = it }; DialogField("Dose", dose) { dose = it }; DialogField("Schedule", schedule) { schedule = it }
      DialogField("Days on hand", days, true) { days = it.filter(Char::isDigit).take(3) }
      DialogField("Refill date YYYY-MM-DD", refill) { refill = it }; DialogField("Pharmacy", pharmacy) { pharmacy = it }; DialogField("Notes", notes) { notes = it }
      Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(cold, { cold = it }); Text("Needs cold storage", color = Ink, fontSize = 13.sp) }
    }
  }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(Medication("med-${UUID.randomUUID()}", name.trim(), dose, schedule, days = days.toIntOrNull()?.coerceIn(0, 3650) ?: 7, refrigerated = cold, refillDate = refill, pharmacy = pharmacy, notes = notes)) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } })
}

@Composable
private fun AddDeviceDialog(onCancel: () -> Unit, onSave: (MedicalDevice) -> Unit) {
  var name by remember { mutableStateOf("") }; var power by remember { mutableStateOf("battery") }; var hours by remember { mutableStateOf("0") }; var cold by remember { mutableStateOf(false) }
  AlertDialog(onDismissRequest = onCancel, title = { Text("Add medical device") }, text = {
    Column {
      DialogField("Device", name) { name = it }
      Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { listOf("battery", "mains", "both").forEach { value -> TextButton(onClick = { power = value }) { Text(value.replaceFirstChar(Char::uppercase), color = if (power == value) Ink else Muted, fontSize = 11.sp) } } }
      DialogField("Backup power hours", hours, true) { hours = it.filter(Char::isDigit).take(3) }
      Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(cold, { cold = it }); Text("Needs refrigeration", color = Ink, fontSize = 13.sp) }
    }
  }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(MedicalDevice("device-${UUID.randomUUID()}", name.trim(), power, hours.toIntOrNull() ?: 0, cold)) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } })
}

@Composable
private fun AddMedicalContactDialog(onCancel: () -> Unit, onSave: (MedicalContact) -> Unit) {
  var name by remember { mutableStateOf("") }; var role by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }
  AlertDialog(onDismissRequest = onCancel, title = { Text("Add medical contact") }, text = { Column { DialogField("Name", name) { name = it }; DialogField("Role", role) { role = it }; DialogField("Phone", phone) { phone = it } } }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(MedicalContact("med-contact-${UUID.randomUUID()}", name.trim(), role, phone)) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } })
}

@Composable
private fun AddEmergencyContactDialog(onCancel: () -> Unit, onSave: (EmergencyContact) -> Unit) {
  var name by remember { mutableStateOf("") }; var relationship by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }; var distance by remember { mutableStateOf("") }
  AlertDialog(onDismissRequest = onCancel, title = { Text("Add contact") }, text = { Column { DialogField("Name", name) { name = it }; DialogField("Relationship", relationship) { relationship = it }; DialogField("Phone", phone) { phone = it }; DialogField("Distance from home", distance) { distance = it } } }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(EmergencyContact("contact-${UUID.randomUUID()}", name.trim(), phone, relationship, distance)) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } })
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
private fun CoverageLine(name: String, owned: Int, required: Int, unit: String) {
  val percent = if (required <= 0) 0 else (owned * 100 / required).coerceAtMost(100)
  Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(name, color = Ink, fontSize = 13.sp); Text("$owned of $required $unit", color = Muted, fontSize = 11.sp) }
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

private fun relativeDate(epochMs: Long): String {
  val date = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
  val days = ChronoUnit.DAYS.between(date, LocalDate.now())
  return when (days) { 0L -> "today"; 1L -> "yesterday"; else -> "$days days ago" }
}

package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.data.DiagnosticSessionEntity
import com.example.data.ServiceRecordEntity
import com.example.data.ServiceReminderEntity
import com.example.data.VehicleEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WorkshopRecordsScreen(
    sessions: List<DiagnosticSessionEntity>,
    serviceRecords: List<ServiceRecordEntity>,
    reminders: List<ServiceReminderEntity>,
    selectedVehicle: VehicleEntity?,
    defaultTechnician: String,
    onSaveSession: (job: String, tech: String, phase: String, complaint: String, findings: String, repairs: String, parts: String) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onGeneratePdf: (DiagnosticSessionEntity, DiagnosticSessionEntity?, String?, Boolean) -> Unit,
    onSaveServiceRecord: (ServiceRecordEntity) -> Unit,
    onDeleteServiceRecord: (Long) -> Unit,
    onSaveReminder: (ServiceReminderEntity) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var showCreateSession by remember { mutableStateOf(false) }
    var showCreateService by remember { mutableStateOf(false) }
    var showCreateReminder by remember { mutableStateOf(false) }
    var compareSessionA by remember { mutableStateOf<DiagnosticSessionEntity?>(null) }
    var compareSessionB by remember { mutableStateOf<DiagnosticSessionEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Reports & History (${sessions.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Service Jobs (${serviceRecords.size})") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Reminders (${reminders.size})") })
        }

        when (tab) {
            0 -> {
                val filtered = remember(search, sessions) {
                    val q = search.trim()
                    if (q.isEmpty()) sessions
                    else sessions.filter {
                        it.jobNumber.contains(q, true) ||
                            it.vehicleDisplayTitle.contains(q, true) ||
                            it.registrationNumber.contains(q, true) ||
                            it.vin.contains(q, true) ||
                            it.dtcSummaryText.contains(q, true)
                    }
                }
                val dateFmt = remember { SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US) }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                placeholder = { Text("Search job #, reg, VIN, DTC…") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { showCreateSession = true },
                                modifier = Modifier.testTag("create_session_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("New")
                            }
                        }
                    }

                    // Before & After Comparison Panel
                    if (compareSessionA != null || compareSessionB != null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Before / After Scan Comparison", style = MaterialTheme.typography.titleSmall)
                                        }
                                        TextButton(onClick = { compareSessionA = null; compareSessionB = null }) { Text("Clear") }
                                    }
                                    Text("Before: ${compareSessionA?.let { "${it.jobNumber} (${it.dtcCount} DTCs)" } ?: "Tap 'Compare' on a session"}", style = MaterialTheme.typography.bodySmall)
                                    Text("After:  ${compareSessionB?.let { "${it.jobNumber} (${it.dtcCount} DTCs)" } ?: "Tap 'Compare' on a second session"}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Filled.History,
                                title = "No Diagnostic Sessions Saved",
                                description = "Create an offline workshop job or save a live OBD-II scan to generate PDF diagnostic reports."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { s ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${s.jobNumber} · ${s.vehicleDisplayTitle}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${dateFmt.format(Date(s.createdAt))} · Tech: ${s.technicianName} · Reg: ${s.registrationNumber.ifBlank { "N/A" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            label = "${s.dtcCount} DTC",
                                            tone = if (s.dtcCount == 0) StatusTone.GREEN else StatusTone.RED
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("Phase: ${s.sessionPhase} · Scanner: ${s.scannerModel}", style = MaterialTheme.typography.bodySmall)
                                    if (s.customerComplaint.isNotBlank()) {
                                        Text("Complaint: ${s.customerComplaint}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = { onGeneratePdf(s, compareSessionA.takeIf { it?.id != s.id }, null, false) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("pdf_share_${s.id}")
                                        ) {
                                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("PDF / Share")
                                        }
                                        OutlinedButton(
                                            onClick = { onGeneratePdf(s, compareSessionA.takeIf { it?.id != s.id }, "com.whatsapp", false) }
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = strings.shareWhatsapp)
                                            Spacer(Modifier.width(4.dp))
                                            Text("WhatsApp")
                                        }
                                        IconButton(
                                            onClick = { onGeneratePdf(s, compareSessionA.takeIf { it?.id != s.id }, null, true) }
                                        ) {
                                            Icon(Icons.Filled.Print, contentDescription = strings.printReport)
                                        }
                                        IconButton(
                                            onClick = {
                                                if (compareSessionA == null) compareSessionA = s
                                                else compareSessionB = s
                                            }
                                        ) {
                                            Icon(Icons.Filled.CompareArrows, contentDescription = "Compare before and after")
                                        }
                                        IconButton(onClick = { onDeleteSession(s.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete session")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Button(
                        onClick = { showCreateService = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_service_record_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Log Service Record")
                    }
                }
                if (serviceRecords.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Build,
                            title = "No Service Records",
                            description = "Track job numbers, complaints, findings, recommended repairs, parts, and labour notes."
                        )
                    }
                } else {
                    items(serviceRecords, key = { it.id }) { rec ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rec.jobNumber} · ${rec.serviceTitle}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${rec.vehicleDisplayTitle} · ${rec.odometerKm} km · Tech: ${rec.technicianName}", style = MaterialTheme.typography.labelSmall)
                                    if (rec.customerComplaint.isNotBlank()) Text("Complaint: ${rec.customerComplaint}", style = MaterialTheme.typography.bodySmall)
                                    if (rec.partsAndLabourNotes.isNotBlank()) Text("Parts/Labour: ${rec.partsAndLabourNotes}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { onDeleteServiceRecord(rec.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete service record")
                                }
                            }
                        }
                    }
                }
            }

            2 -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Button(
                        onClick = { showCreateReminder = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_reminder_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Service Reminder")
                    }
                }
                if (reminders.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.NotificationsActive,
                            title = "No Service Reminders",
                            description = "Schedule upcoming oil service, brake inspection, or emission check reminders by date or mileage."
                        )
                    }
                } else {
                    items(reminders, key = { it.id }) { rem ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = rem.isCompleted,
                                    onCheckedChange = { onToggleReminder(rem.id, it) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rem.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${rem.vehicleDisplayTitle} · Due: ${rem.dueDateText} / ${rem.dueOdometerKm} km", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { onDeleteReminder(rem.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete reminder")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSession) {
        SaveSessionDialog(
            defaultTechnician = defaultTechnician,
            onDismiss = { showCreateSession = false },
            onConfirm = { job, tech, phase, complaint, findings, repairs, parts ->
                showCreateSession = false
                onSaveSession(job, tech, phase, complaint, findings, repairs, parts)
            }
        )
    }

    if (showCreateService) {
        AddServiceRecordDialog(
            selectedVehicle = selectedVehicle,
            defaultTechnician = defaultTechnician,
            onDismiss = { showCreateService = false },
            onSave = {
                onSaveServiceRecord(it)
                showCreateService = false
            }
        )
    }

    if (showCreateReminder) {
        AddReminderDialog(
            selectedVehicle = selectedVehicle,
            onDismiss = { showCreateReminder = false },
            onSave = {
                onSaveReminder(it)
                showCreateReminder = false
            }
        )
    }
}

@Composable
private fun AddServiceRecordDialog(
    selectedVehicle: VehicleEntity?,
    defaultTechnician: String,
    onDismiss: () -> Unit,
    onSave: (ServiceRecordEntity) -> Unit
) {
    var job by remember { mutableStateOf("SRV-${(1000..9999).random()}") }
    var title by remember { mutableStateOf("") }
    var tech by remember { mutableStateOf(defaultTechnician) }
    var odo by remember { mutableStateOf((selectedVehicle?.odometerKm ?: 0).toString()) }
    var complaint by remember { mutableStateOf("") }
    var parts by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Service Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = job, onValueChange = { job = it }, label = { Text("Job #") }, singleLine = true)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Service Title*") }, singleLine = true)
                OutlinedTextField(value = tech, onValueChange = { tech = it }, label = { Text("Technician") }, singleLine = true)
                OutlinedTextField(value = odo, onValueChange = { odo = it }, label = { Text("Odometer km") }, singleLine = true)
                OutlinedTextField(value = complaint, onValueChange = { complaint = it }, label = { Text("Complaint / Findings") })
                OutlinedTextField(value = parts, onValueChange = { parts = it }, label = { Text("Parts & Labour Notes") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ServiceRecordEntity(
                            vehicleId = selectedVehicle?.id,
                            vehicleDisplayTitle = selectedVehicle?.let { "${it.modelYear} ${it.manufacturer} ${it.model}" } ?: "General Workshop Vehicle",
                            jobNumber = job,
                            serviceTitle = title.trim(),
                            odometerKm = odo.toIntOrNull() ?: 0,
                            technicianName = tech,
                            customerComplaint = complaint,
                            partsAndLabourNotes = parts
                        )
                    )
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddReminderDialog(
    selectedVehicle: VehicleEntity?,
    onDismiss: () -> Unit,
    onSave: (ServiceReminderEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("2027-03-01") }
    var dueOdo by remember { mutableStateOf(((selectedVehicle?.odometerKm ?: 0) + 10000).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Service Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Reminder Title*") }, singleLine = true)
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date") }, singleLine = true)
                OutlinedTextField(value = dueOdo, onValueChange = { dueOdo = it }, label = { Text("Due Odometer (km)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ServiceReminderEntity(
                            vehicleId = selectedVehicle?.id,
                            vehicleDisplayTitle = selectedVehicle?.let { "${it.modelYear} ${it.manufacturer} ${it.model}" } ?: "Unassigned Vehicle",
                            title = title.trim(),
                            dueDateText = dueDate,
                            dueOdometerKm = dueOdo.toIntOrNull() ?: 0
                        )
                    )
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

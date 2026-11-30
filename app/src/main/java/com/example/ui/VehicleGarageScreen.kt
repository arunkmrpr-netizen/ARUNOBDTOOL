package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.CustomerEntity
import com.example.data.VehicleEntity
import com.example.plugins.FuelType
import com.example.plugins.MarketRegion
import com.example.plugins.TransmissionType
import com.example.plugins.VehicleCompatibilityCatalog

@Composable
fun VehicleGarageScreen(
    customers: List<CustomerEntity>,
    vehicles: List<VehicleEntity>,
    selectedVehicle: VehicleEntity?,
    onSelectVehicle: (VehicleEntity) -> Unit,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onSaveVehicle: (VehicleEntity) -> Unit,
    onDeleteVehicle: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var tab by remember { mutableIntStateOf(0) }
    var showAddVehicle by remember { mutableStateOf(false) }
    var showAddCustomer by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Vehicles (${vehicles.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Customers (${customers.size})") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("OEM Database") })
        }

        when (tab) {
            0 -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Button(
                        onClick = { showAddVehicle = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_vehicle_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Vehicle to Garage")
                    }
                }
                if (vehicles.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.DirectionsCar,
                            title = "Garage Is Empty",
                            description = "Add customer vehicles with registration number, VIN, engine, fuel, transmission, and odometer."
                        )
                    }
                } else {
                    items(vehicles, key = { it.id }) { v ->
                        val isActive = selectedVehicle?.id == v.id
                        val owner = customers.firstOrNull { it.id == v.customerId }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(
                                if (isActive) 2.dp else 1.dp,
                                if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectVehicle(v) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("${v.modelYear} ${v.manufacturer} ${v.model}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (isActive) StatusPill("ACTIVE", StatusTone.GREEN)
                                    }
                                    Text("Reg: ${v.registrationNumber} · Odo: ${v.odometerKm} km", style = MaterialTheme.typography.bodySmall)
                                    Text("VIN: ${v.vin.ifBlank { "N/A" }} · ${v.fuelType} · ${v.transmission}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    owner?.let { Text("Owner: ${it.name} (${it.phone})", style = MaterialTheme.typography.labelSmall) }
                                }
                                IconButton(onClick = { onDeleteVehicle(v.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete vehicle")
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
                        onClick = { showAddCustomer = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_customer_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Customer")
                    }
                }
                if (customers.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Person,
                            title = "No Customers Recorded",
                            description = "Add customers to link multiple vehicles, diagnostic jobs, and service histories."
                        )
                    }
                } else {
                    items(customers, key = { it.id }) { c ->
                        val count = vehicles.count { it.customerId == c.id }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${c.phone} · ${c.email.ifBlank { "No email" }}", style = MaterialTheme.typography.bodySmall)
                                    Text("Vehicles linked: $count", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteCustomer(c.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete customer")
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val oems = remember { VehicleCompatibilityCatalog.allManufacturers() }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(oems, key = { it.manufacturer }) { spec ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(spec.manufacturer, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                Text("Models: ${spec.popularModels.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(4.dp))
                                Text("Protocol: ${spec.defaultProtocolNote}", style = MaterialTheme.typography.labelSmall)
                                Text("OEM Auth Note: ${spec.oemSecurityNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCustomer) {
        AddCustomerDialog(
            onDismiss = { showAddCustomer = false },
            onSave = {
                onSaveCustomer(it)
                showAddCustomer = false
            }
        )
    }

    if (showAddVehicle) {
        AddVehicleDialog(
            customers = customers,
            onDismiss = { showAddVehicle = false },
            onSave = {
                onSaveVehicle(it)
                showAddVehicle = false
            }
        )
    }
}

@Composable
private fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name*") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(CustomerEntity(name = name.trim(), phone = phone.trim(), email = email.trim(), address = address.trim())) },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddVehicleDialog(
    customers: List<CustomerEntity>,
    onDismiss: () -> Unit,
    onSave: (VehicleEntity) -> Unit
) {
    val manufacturers = remember { VehicleCompatibilityCatalog.allManufacturers().map { it.manufacturer } }
    var selectedMfg by remember { mutableStateOf(manufacturers.first()) }
    var model by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("2022") }
    var regNo by remember { mutableStateOf("") }
    var vin by remember { mutableStateOf("") }
    var engine by remember { mutableStateOf("") }
    var fuel by remember { mutableStateOf(FuelType.PETROL.label) }
    var trans by remember { mutableStateOf(TransmissionType.MANUAL.label) }
    var market by remember { mutableStateOf(MarketRegion.INDIA.label) }
    var odoText by remember { mutableStateOf("0") }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    var mfgExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Vehicle") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    ExposedDropdownMenuBox(expanded = mfgExpanded, onExpandedChange = { mfgExpanded = it }) {
                        OutlinedTextField(
                            value = selectedMfg,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Manufacturer") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = mfgExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = mfgExpanded, onDismissRequest = { mfgExpanded = false }) {
                            manufacturers.forEach { m ->
                                DropdownMenuItem(text = { Text(m) }, onClick = { selectedMfg = m; mfgExpanded = false })
                            }
                        }
                    }
                }
                item { OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model*") }, singleLine = true) }
                item { OutlinedTextField(value = regNo, onValueChange = { regNo = it }, label = { Text("Registration Number*") }, singleLine = true) }
                item {
                    OutlinedTextField(
                        value = vin,
                        onValueChange = {
                            vin = it.uppercase()
                            val (decodedMfg, decodedYr) = VehicleCompatibilityCatalog.decodeVinInfo(it)
                            if (decodedMfg != null) selectedMfg = decodedMfg
                            if (decodedYr != null) yearText = decodedYr.toString()
                        },
                        label = { Text("VIN (17 chars, auto-decodes WMI)") },
                        singleLine = true
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = yearText, onValueChange = { yearText = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = odoText, onValueChange = { odoText = it }, label = { Text("Odometer km") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item { OutlinedTextField(value = engine, onValueChange = { engine = it }, label = { Text("Engine Code / Displacement") }, singleLine = true) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FuelType.entries.take(3).forEach { f ->
                            TextButton(onClick = { fuel = f.label }) {
                                Text(if (fuel == f.label) "✓ ${f.name}" else f.name, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransmissionType.entries.take(3).forEach { t ->
                            TextButton(onClick = { trans = t.label }) {
                                Text(if (trans == t.label) "✓ ${t.name}" else t.name, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (customers.isNotEmpty()) {
                    item {
                        Text("Assign Customer:", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            customers.take(4).forEach { c ->
                                TextButton(onClick = { selectedCustomer = c }) {
                                    Text(if (selectedCustomer?.id == c.id) "✓ ${c.name}" else c.name, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        VehicleEntity(
                            customerId = selectedCustomer?.id,
                            registrationNumber = regNo.trim().uppercase(),
                            vin = vin.trim().uppercase(),
                            manufacturer = selectedMfg,
                            model = model.trim(),
                            modelYear = yearText.toIntOrNull() ?: 2022,
                            engineType = engine.trim(),
                            fuelType = fuel,
                            transmission = trans,
                            marketRegion = market,
                            odometerKm = odoText.toIntOrNull() ?: 0
                        )
                    )
                },
                enabled = model.isNotBlank() && regNo.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

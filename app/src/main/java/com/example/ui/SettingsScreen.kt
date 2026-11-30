package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.AppLanguage
import com.example.core.AppPreferences
import com.example.data.WorkshopSettingsEntity
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    workshopSettings: WorkshopSettingsEntity,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetProtocolCode: (String) -> Unit,
    onSaveWorkshopSettings: (WorkshopSettingsEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var name by remember(workshopSettings) { mutableStateOf(workshopSettings.workshopName) }
    var address by remember(workshopSettings) { mutableStateOf(workshopSettings.address) }
    var phone by remember(workshopSettings) { mutableStateOf(workshopSettings.phone) }
    var email by remember(workshopSettings) { mutableStateOf(workshopSettings.email) }
    var vat by remember(workshopSettings) { mutableStateOf(workshopSettings.vatNumber) }
    var format by remember(workshopSettings) { mutableStateOf(workshopSettings.reportFormat) }
    var tech by remember(workshopSettings) { mutableStateOf(workshopSettings.defaultTechnician) }
    var logoUri by remember(workshopSettings) { mutableStateOf(workshopSettings.logoUri) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            logoUri = uri.toString()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Theme & Language (English / Malayalam)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Appearance & Language", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Theme Mode", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Language (English / മലയാളം)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = preferences.language == lang,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang.displayName) },
                                modifier = Modifier.testTag("lang_chip_${lang.code}")
                            )
                        }
                    }
                }
            }
        }

        // OBD Protocol Selection
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("OBD-II Protocol Preference", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val protocols = listOf(
                        "0" to "Auto (ATSP0)",
                        "6" to "ISO 15765-4 CAN 11/500",
                        "7" to "ISO 15765-4 CAN 29/500",
                        "3" to "ISO 9141-2",
                        "5" to "ISO 14230-4 KWP Fast"
                    )
                    protocols.forEach { (code, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = preferences.preferredProtocolCode == code,
                                onClick = { onSetProtocolCode(code) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Editable Workshop Report Profile (Section 9)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Workshop Profile & PDF Header", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!logoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = logoUri,
                                contentDescription = "Workshop logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Select Workshop Logo")
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Workshop Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Telephone Number") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vat, onValueChange = { vat = it }, label = { Text("VAT / GST Number") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tech, onValueChange = { tech = it }, label = { Text("Default Technician Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = format, onValueChange = { format = it }, label = { Text("PDF Report Format Label") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onSaveWorkshopSettings(
                                WorkshopSettingsEntity(
                                    id = 1,
                                    workshopName = name.trim().ifBlank { "ARUN AUTO DIAGNOSTICS" },
                                    address = address.trim(),
                                    phone = phone.trim(),
                                    email = email.trim(),
                                    vatNumber = vat.trim(),
                                    reportFormat = format.trim(),
                                    defaultTechnician = tech.trim().ifBlank { "Technician" },
                                    logoUri = logoUri
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_workshop_profile_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save Workshop Settings")
                    }
                }
            }
        }

        // Offline, Privacy & Subscription Disclosure (Section 11 & 13)
        item {
            SafetyNoticeCard(
                text = "ARUN OBD PRO operates offline without subscriptions or forced cloud uploads. Customer, vehicle, and diagnostic records stay locally in encrypted/private Room storage unless you explicitly export or share PDF/CSV files. Proprietary THINKCAR/OEM security features remain subject to third-party hardware/OEM authorization.",
                tone = StatusTone.NEUTRAL
            )
        }
    }
}

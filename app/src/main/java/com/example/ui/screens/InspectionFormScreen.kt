package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.local.DtrStatus
import com.example.data.local.MobileStatus
import com.example.data.local.TdcReason
import com.example.data.location.LocationCaptureHelper
import com.example.data.location.LocationResult
import com.example.ui.components.InspectionSectionCard
import com.example.ui.components.PhotoCaptureCard
import com.example.ui.components.SelectableCheckboxOption
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFieldStatusColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectionFormScreen(
  consumer: ConsumerEntity?,
  appSettings: AppSettings,
  knownVillages: List<String>,
  knownDtrs: List<String>,
  allConsumers: List<ConsumerEntity>,
  onBack: () -> Unit,
  onSave: (ConsumerEntity, moveToNext: Boolean) -> Unit
) {
  if (consumer == null) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Consumer Not Found") },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          }
        )
      }
    ) { padding ->
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().padding(padding)
      ) {
        Text("Record no longer exists.")
      }
    }
    return
  }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var mrName by remember(consumer.id) { mutableStateOf(consumer.mrName) }
  var editingMrName by remember(consumer.id) { mutableStateOf(false) }
  var villageName by remember(consumer.id) {
    mutableStateOf(consumer.visitedVillage.ifBlank { consumer.masterVillage })
  }
  var mobileStatus by remember(consumer.id) {
    mutableStateOf(MobileStatus.fromCode(consumer.mobileStatus))
  }
  var correctedMobile by remember(consumer.id) { mutableStateOf(consumer.correctedMobileNo) }
  var dtrStatus by remember(consumer.id) {
    mutableStateOf(DtrStatus.fromCode(consumer.dtrStatus))
  }
  var correctedDtr by remember(consumer.id) { mutableStateOf(consumer.correctedDtrNo) }
  var connectionStatus by remember(consumer.id) {
    mutableStateOf(ConnectionStatus.fromCode(consumer.connectionStatus))
  }
  var meterReading by remember(consumer.id) { mutableStateOf(consumer.meterReading) }
  var meterPhotoUri by remember(consumer.id) { mutableStateOf(consumer.meterPhotoUri) }
  var tdcReason by remember(consumer.id) {
    mutableStateOf(TdcReason.fromCode(consumer.tdcReason))
  }
  var smartMeterNo by remember(consumer.id) { mutableStateOf(consumer.smartMeterNo) }
  var masterConsumerNo by remember(consumer.id) { mutableStateOf(consumer.masterConsumerNo) }
  var latitude by remember(consumer.id) { mutableStateOf(consumer.latitude) }
  var longitude by remember(consumer.id) { mutableStateOf(consumer.longitude) }
  var locationAccuracy by remember(consumer.id) { mutableStateOf(consumer.locationAccuracyMeters) }
  var locationCapturedAt by remember(consumer.id) { mutableLongStateOf(consumer.locationCapturedAt) }
  var isFetchingLocation by remember(consumer.id) { mutableStateOf(false) }
  var locationStatusError by remember(consumer.id) { mutableStateOf<String?>(null) }
  var locationServicesOff by remember(consumer.id) { mutableStateOf(false) }

  var remarks by remember(consumer.id) { mutableStateOf(consumer.remarks) }
  var validationError by remember(consumer.id) { mutableStateOf<String?>(null) }
  var isSubmitting by remember(consumer.id) { mutableStateOf(false) }

  fun triggerLocationFetch() {
    if (isFetchingLocation) return
    scope.launch {
      isFetchingLocation = true
      locationStatusError = null
      locationServicesOff = false
      when (val res = LocationCaptureHelper.fetchCurrentCoordinates(context)) {
        is LocationResult.Success -> {
          latitude = res.latitude
          longitude = res.longitude
          locationAccuracy = res.accuracyMeters
          locationCapturedAt = res.capturedAt
          if (validationError?.contains("Location", ignoreCase = true) == true) {
            validationError = null
          }
        }
        LocationResult.PermissionDenied -> {
          locationStatusError = "Location permission is required to capture field coordinates."
        }
        LocationResult.LocationServicesDisabled -> {
          locationServicesOff = true
          locationStatusError = "GPS / Location Services are turned off. Please enable Location."
        }
        is LocationResult.Error -> {
          locationStatusError = res.message
        }
      }
      isFetchingLocation = false
    }
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { grants ->
    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (granted) {
      triggerLocationFetch()
    } else {
      locationStatusError = "Location permission denied. Grant GPS permission to save field records."
    }
  }

  LaunchedEffect(consumer.id) {
    validationError = null
    if (appSettings.autoCaptureLocation && (latitude.isBlank() || longitude.isBlank())) {
      if (LocationCaptureHelper.hasLocationPermission(context)) {
        triggerLocationFetch()
      }
    }
  }

  val statusColors = LocalFieldStatusColors.current

  fun buildUpdatedAndValidate(): ConsumerEntity? {
    if (villageName.isBlank()) {
      validationError = "Please enter Village Name under 1. Address."
      return null
    }
    if (mobileStatus == MobileStatus.NONE) {
      validationError = "Please mark Mobile No as Correct or Wrong."
      return null
    }
    if (mobileStatus == MobileStatus.WRONG && correctedMobile.trim().length < 10) {
      validationError = "Please enter valid 10-digit Mobile No."
      return null
    }
    if (dtrStatus == DtrStatus.NONE) {
      validationError = "Please mark DTR No as Ok or Not Ok."
      return null
    }
    if (dtrStatus == DtrStatus.NOT_OK && correctedDtr.isBlank()) {
      validationError = "Please enter correct DTR No."
      return null
    }
    if (connectionStatus == ConnectionStatus.NONE) {
      validationError = "Please select Connection Status (Running or TDC)."
      return null
    }
    if (connectionStatus == ConnectionStatus.RUNNING) {
      if (meterReading.isBlank()) {
        validationError = "Please enter Billed Meter Reading for Running connection."
        return null
      }
      if (appSettings.requirePhotoForRunning && meterPhotoUri.isBlank()) {
        validationError = "Meter reading photo is required for Running connections (see Settings)."
        return null
      }
    }
    if (connectionStatus == ConnectionStatus.TDC) {
      if (tdcReason == TdcReason.NONE) {
        validationError = "Please select one TDC checkbox option (1 to 4)."
        return null
      }
      if (tdcReason == TdcReason.SMART_METER_NOT_ENTRY && smartMeterNo.isBlank()) {
        validationError = "Please enter Smart Meter No."
        return null
      }
      if (tdcReason == TdcReason.RUNNING_FROM_ANOTHER && masterConsumerNo.isBlank()) {
        validationError = "Please enter Master Consumer No."
        return null
      }
    }
    if (appSettings.requireLocationBeforeSave && (latitude.isBlank() || longitude.isBlank())) {
      validationError = "Location coordinates are mandatory. Capture GPS coordinates before saving."
      return null
    }
    validationError = null
    return consumer.copy(
      mrName = mrName.trim().ifBlank { consumer.mrName },
      visitedVillage = villageName.trim(),
      mobileStatus = mobileStatus.code,
      correctedMobileNo = if (mobileStatus == MobileStatus.WRONG) correctedMobile.trim() else "",
      dtrStatus = dtrStatus.code,
      correctedDtrNo = if (dtrStatus == DtrStatus.NOT_OK) correctedDtr.trim() else "",
      connectionStatus = connectionStatus.code,
      meterReading = if (connectionStatus == ConnectionStatus.RUNNING) meterReading.trim() else "",
      meterPhotoUri = if (
        connectionStatus == ConnectionStatus.RUNNING ||
        (connectionStatus == ConnectionStatus.TDC && tdcReason == TdcReason.SMART_METER_NOT_ENTRY)
      ) meterPhotoUri else "",
      tdcReason = if (connectionStatus == ConnectionStatus.TDC) tdcReason.code else TdcReason.NONE.code,
      smartMeterNo = if (connectionStatus == ConnectionStatus.TDC && tdcReason == TdcReason.SMART_METER_NOT_ENTRY) smartMeterNo.trim() else "",
      masterConsumerNo = if (connectionStatus == ConnectionStatus.TDC && tdcReason == TdcReason.RUNNING_FROM_ANOTHER) masterConsumerNo.trim() else "",
      latitude = latitude.trim(),
      longitude = longitude.trim(),
      locationAccuracyMeters = locationAccuracy.trim(),
      locationCapturedAt = locationCapturedAt,
      remarks = remarks.trim()
    )
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = "Field Visit Entry",
              style = MaterialTheme.typography.titleLarge
            )
            Text(
              text = "Consumer #${consumer.consumerNo}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("inspection_back_btn")
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to queue")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface
        )
      )
    },
    bottomBar = {
      Surface(
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .imePadding()
      ) {
        Column(
          modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 760.dp)
        ) {
          if (!validationError.isNullOrBlank()) {
            Surface(
              color = statusColors.alertBg,
              shape = MaterialTheme.shapes.small,
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
            ) {
              Text(
                text = validationError!!,
                style = MaterialTheme.typography.bodySmall,
                color = statusColors.alert,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
              )
            }
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            OutlinedButton(
              enabled = !isSubmitting,
              onClick = {
                if (isSubmitting) return@OutlinedButton
                val validated = buildUpdatedAndValidate() ?: return@OutlinedButton
                isSubmitting = true
                onSave(validated, false)
              },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("save_inspection_button")
            ) {
              Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save")
            }
            Button(
              enabled = !isSubmitting,
              onClick = {
                if (isSubmitting) return@Button
                val validated = buildUpdatedAndValidate() ?: return@Button
                isSubmitting = true
                onSave(validated, true)
              },
              modifier = Modifier
                .weight(1.3f)
                .height(48.dp)
                .testTag("save_next_button")
            ) {
              Text("Save & Next")
              Spacer(Modifier.width(6.dp))
              Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }
      }
    }
  ) { innerPadding ->
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp)
      ) {
        // DISPLAY HEADER: MR Name, Consumer No, Consumer Name
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
          ) {
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "MR NAME",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary
                )
                if (editingMrName) {
                  OutlinedTextField(
                    value = mrName,
                    onValueChange = { mrName = it },
                    singleLine = true,
                    trailingIcon = {
                      IconButton(onClick = { editingMrName = false }) {
                        Icon(Icons.Default.Check, contentDescription = "Done editing MR Name")
                      }
                    },
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(end = 8.dp)
                      .testTag("inspection_mr_name_input")
                  )
                } else {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .clickable { editingMrName = true }
                  ) {
                    Text(
                      text = mrName.ifBlank { "Unassigned" },
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                      imageVector = Icons.Default.Edit,
                      contentDescription = "Edit MR Name",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp)
                    )
                  }
                }
              }
              Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp)
              ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                  Text(
                    text = "CONSUMER NO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                  Text(
                    text = consumer.consumerNo,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.primary
                  )
                }
              }
            }

            Column {
              Text(
                text = "CONSUMER NAME",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Text(
                text = consumer.consumerName,
                style = MaterialTheme.typography.headlineSmall
              )
            }

            if (consumer.masterMeterNo.isNotBlank() ||
              consumer.masterCategory.isNotBlank() ||
              consumer.masterLoad.isNotBlank() ||
              consumer.masterConnectionStatus.isNotBlank()
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
              ) {
                if (consumer.masterCategory.isNotBlank()) {
                  Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(6.dp)
                  ) {
                    Text(
                      text = "Category: ${consumer.masterCategory}",
                      style = MaterialTheme.typography.labelMedium,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }
                if (consumer.masterLoad.isNotBlank()) {
                  Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(6.dp)
                  ) {
                    Text(
                      text = "Load: ${consumer.masterLoad}",
                      style = MaterialTheme.typography.labelMedium,
                      fontFamily = JetBrainsMonoFamily,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }
                if (consumer.masterConnectionStatus.isNotBlank()) {
                  Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(6.dp)
                  ) {
                    Text(
                      text = "Master Status: ${consumer.masterConnectionStatus}",
                      style = MaterialTheme.typography.labelMedium,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }
                if (consumer.masterMeterNo.isNotBlank()) {
                  Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(6.dp)
                  ) {
                    Text(
                      text = "Meter: ${consumer.masterMeterNo}",
                      style = MaterialTheme.typography.labelMedium,
                      fontFamily = JetBrainsMonoFamily,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }
              }
            }
          }
        }

        // 1. Address (Village name to be entered)
        InspectionSectionCard(
          title = "1. Address (Village Name)",
          subtitle = if (consumer.masterAddress.isNotBlank()) {
            "Master Address: ${consumer.masterAddress}"
          } else {
            "Enter the village or habitation name visited"
          }
        ) {
          OutlinedTextField(
            value = villageName,
            onValueChange = { villageName = it },
            label = { Text("Village Name *") },
            placeholder = { Text("Enter Village Name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("village_input")
          )
          if (knownVillages.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
              knownVillages.take(8).forEach { v ->
                AssistChip(
                  onClick = { villageName = v },
                  label = { Text(v) }
                )
              }
            }
          }
        }

        // 2. Mobile No (Checkbox Correct / Wrong, if Wrong enter mobile no)
        InspectionSectionCard(
          title = "2. Mobile No",
          subtitle = "Master Mobile: ${consumer.masterMobileNo.ifBlank { "Not in master sheet" }}"
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            SelectableCheckboxOption(
              label = "Correct",
              checked = mobileStatus == MobileStatus.CORRECT,
              onCheckedChange = { checked ->
                mobileStatus = if (checked) MobileStatus.CORRECT else MobileStatus.NONE
              },
              accentColor = statusColors.verified,
              testTagName = "mobile_correct_checkbox",
              modifier = Modifier.weight(1f)
            )
            SelectableCheckboxOption(
              label = "Wrong",
              checked = mobileStatus == MobileStatus.WRONG,
              onCheckedChange = { checked ->
                mobileStatus = if (checked) MobileStatus.WRONG else MobileStatus.NONE
              },
              accentColor = statusColors.alert,
              testTagName = "mobile_wrong_checkbox",
              modifier = Modifier.weight(1f)
            )
          }
          AnimatedVisibility(visible = mobileStatus == MobileStatus.WRONG) {
            Column {
              Spacer(Modifier.height(10.dp))
              OutlinedTextField(
                value = correctedMobile,
                onValueChange = { input ->
                  if (input.length <= 12) correctedMobile = input.filter { it.isDigit() }
                },
                label = { Text("Enter Correct Mobile No *") },
                placeholder = { Text("10-digit mobile number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                supportingText = { Text("${correctedMobile.length} / 10 digits") },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("mobile_new_input")
              )
            }
          }
        }

        // 3. DTR No (Checkbox Ok / Not Ok, if Not Ok enter DTR no)
        InspectionSectionCard(
          title = "3. DTR No",
          subtitle = "Master DTR: ${consumer.masterDtrNo.ifBlank { "Not in master sheet" }}"
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            SelectableCheckboxOption(
              label = "Ok",
              checked = dtrStatus == DtrStatus.OK,
              onCheckedChange = { checked ->
                dtrStatus = if (checked) DtrStatus.OK else DtrStatus.NONE
              },
              accentColor = statusColors.verified,
              testTagName = "dtr_ok_checkbox",
              modifier = Modifier.weight(1f)
            )
            SelectableCheckboxOption(
              label = "Not Ok",
              checked = dtrStatus == DtrStatus.NOT_OK,
              onCheckedChange = { checked ->
                dtrStatus = if (checked) DtrStatus.NOT_OK else DtrStatus.NONE
              },
              accentColor = statusColors.alert,
              testTagName = "dtr_not_ok_checkbox",
              modifier = Modifier.weight(1f)
            )
          }
          AnimatedVisibility(visible = dtrStatus == DtrStatus.NOT_OK) {
            Column {
              Spacer(Modifier.height(10.dp))
              OutlinedTextField(
                value = correctedDtr,
                onValueChange = { correctedDtr = it.uppercase() },
                label = { Text("Enter Correct DTR No *") },
                placeholder = { Text("e.g. DTR-RMP-05") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("dtr_new_input")
              )
              if (knownDtrs.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                  knownDtrs.take(8).forEach { dtr ->
                    AssistChip(
                      onClick = { correctedDtr = dtr },
                      label = { Text(dtr, fontFamily = JetBrainsMonoFamily) }
                    )
                  }
                }
              }
            }
          }
        }

        // 4. Connection Status (a. Running / b. TDC)
        InspectionSectionCard(
          title = "4. Connection Status",
          subtitle = "Select current supply & meter condition"
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            val runningSelected = connectionStatus == ConnectionStatus.RUNNING
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = if (runningSelected) statusColors.verifiedBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              border = BorderStroke(
                width = if (runningSelected) 2.dp else 1.dp,
                color = if (runningSelected) statusColors.verified else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
              ),
              modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable { connectionStatus = ConnectionStatus.RUNNING }
                .testTag("status_running_card")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.ElectricBolt,
                  contentDescription = null,
                  tint = if (runningSelected) statusColors.verified else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = "a. Running",
                  style = MaterialTheme.typography.titleSmall,
                  color = if (runningSelected) statusColors.verified else MaterialTheme.colorScheme.onSurface
                )
              }
            }

            val tdcSelected = connectionStatus == ConnectionStatus.TDC
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = if (tdcSelected) statusColors.tdcBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              border = BorderStroke(
                width = if (tdcSelected) 2.dp else 1.dp,
                color = if (tdcSelected) statusColors.tdc else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
              ),
              modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable { connectionStatus = ConnectionStatus.TDC }
                .testTag("status_tdc_card")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.PowerOff,
                  contentDescription = null,
                  tint = if (tdcSelected) statusColors.tdc else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = "b. TDC",
                  style = MaterialTheme.typography.titleSmall,
                  color = if (tdcSelected) statusColors.tdc else MaterialTheme.colorScheme.onSurface
                )
              }
            }
          }

          // a. Running -> Billed Meter Reading + Photo
          AnimatedVisibility(visible = connectionStatus == ConnectionStatus.RUNNING) {
            Column(
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.padding(top = 14.dp)
            ) {
              OutlinedTextField(
                value = meterReading,
                onValueChange = { meterReading = it },
                label = { Text("Billed Meter Reading (kWh) *") },
                placeholder = { Text("Enter current kWh reading") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("meter_reading_input")
              )

              PhotoCaptureCard(
                title = "Meter Reading Photo",
                photoUriString = meterPhotoUri,
                onPhotoUpdated = { meterPhotoUri = it },
                testTagPrefix = "running_meter"
              )
            }
          }

          // b. TDC -> 4 Checkboxes
          AnimatedVisibility(visible = connectionStatus == ConnectionStatus.TDC) {
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(top = 14.dp)
            ) {
              Text(
                text = "Select TDC Condition:",
                style = MaterialTheme.typography.labelLarge,
                color = statusColors.tdc
              )

              SelectableCheckboxOption(
                label = "1. Not use",
                checked = tdcReason == TdcReason.NOT_USE,
                onCheckedChange = { checked ->
                  tdcReason = if (checked) TdcReason.NOT_USE else TdcReason.NONE
                },
                accentColor = statusColors.tdc,
                testTagName = "tdc_not_use_checkbox"
              )

              SelectableCheckboxOption(
                label = "2. Not found / Not exist / Duplicate",
                checked = tdcReason == TdcReason.NOT_FOUND_OR_DUPLICATE,
                onCheckedChange = { checked ->
                  tdcReason = if (checked) TdcReason.NOT_FOUND_OR_DUPLICATE else TdcReason.NONE
                },
                accentColor = statusColors.tdc,
                testTagName = "tdc_not_found_checkbox"
              )

              SelectableCheckboxOption(
                label = "3. Smart meter no not entry",
                checked = tdcReason == TdcReason.SMART_METER_NOT_ENTRY,
                onCheckedChange = { checked ->
                  tdcReason = if (checked) TdcReason.SMART_METER_NOT_ENTRY else TdcReason.NONE
                },
                accentColor = statusColors.tdc,
                testTagName = "tdc_smart_meter_checkbox"
              )

              AnimatedVisibility(visible = tdcReason == TdcReason.SMART_METER_NOT_ENTRY) {
                Surface(
                  shape = MaterialTheme.shapes.medium,
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp)
                ) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                  ) {
                    OutlinedTextField(
                      value = smartMeterNo,
                      onValueChange = { smartMeterNo = it.uppercase() },
                      label = { Text("Enter Smart Meter No *") },
                      placeholder = { Text("e.g. SM992014") },
                      singleLine = true,
                      keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                      modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_meter_no_input")
                    )
                    PhotoCaptureCard(
                      title = "Smart Meter Photo",
                      photoUriString = meterPhotoUri,
                      onPhotoUpdated = { meterPhotoUri = it },
                      testTagPrefix = "smart_meter"
                    )
                  }
                }
              }

              SelectableCheckboxOption(
                label = "4. TDC but running from another consumer",
                checked = tdcReason == TdcReason.RUNNING_FROM_ANOTHER,
                onCheckedChange = { checked ->
                  tdcReason = if (checked) TdcReason.RUNNING_FROM_ANOTHER else TdcReason.NONE
                },
                accentColor = statusColors.tdc,
                testTagName = "tdc_running_other_checkbox"
              )

              AnimatedVisibility(visible = tdcReason == TdcReason.RUNNING_FROM_ANOTHER) {
                Surface(
                  shape = MaterialTheme.shapes.medium,
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp)
                ) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(12.dp)
                  ) {
                    OutlinedTextField(
                      value = masterConsumerNo,
                      onValueChange = { masterConsumerNo = it },
                      label = { Text("Enter Master Consumer No. *") },
                      placeholder = { Text("Consumer No providing supply") },
                      singleLine = true,
                      modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_consumer_no_input")
                    )
                    val matchedMaster = remember(masterConsumerNo, allConsumers) {
                      if (masterConsumerNo.isBlank()) null
                      else allConsumers.firstOrNull {
                        it.consumerNo.equals(masterConsumerNo.trim(), ignoreCase = true)
                      }
                    }
                    if (matchedMaster != null) {
                      Text(
                        text = "Matched Master: ${matchedMaster.consumerName} (${matchedMaster.visitedVillage.ifBlank { matchedMaster.masterVillage }})",
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.verified,
                        fontWeight = FontWeight.Medium
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // 5. Location Coordinates
        val hasCoordinates = latitude.isNotBlank() && longitude.isNotBlank()
        val locLabel = if (appSettings.requireLocationBeforeSave) {
          "5. Location Coordinates (Mandatory)"
        } else {
          "5. Location Coordinates (Optional)"
        }
        val locSub = if (appSettings.requireLocationBeforeSave) {
          "GPS coordinates are required before saving this inspection record"
        } else {
          "Capture site GPS coordinates if available"
        }
        InspectionSectionCard(
          title = locLabel,
          subtitle = locSub
        ) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (hasCoordinates) statusColors.verifiedBg else statusColors.alertBg.copy(alpha = 0.65f),
            border = BorderStroke(
              1.dp,
              if (hasCoordinates) statusColors.verified.copy(alpha = 0.45f)
              else statusColors.alert.copy(alpha = 0.4f)
            ),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(12.dp)
            ) {
              Icon(
                imageVector = if (hasCoordinates) Icons.Default.GpsFixed else Icons.Default.LocationOff,
                contentDescription = null,
                tint = if (hasCoordinates) statusColors.verified else statusColors.alert,
                modifier = Modifier.size(22.dp)
              )
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                if (hasCoordinates) {
                  Text(
                    text = "$latitude, $longitude",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = statusColors.verified
                  )
                  val timeStr = if (locationCapturedAt > 0L) {
                    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(locationCapturedAt))
                  } else "Saved"
                  Text(
                    text = "Accuracy: ±${locationAccuracy.ifBlank { "—" }} m • Captured $timeStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                } else {
                  Text(
                    text = "GPS Coordinates Not Captured",
                    style = MaterialTheme.typography.titleSmall,
                    color = statusColors.alert
                  )
                  Text(
                    text = "Tap Capture GPS below to record site latitude & longitude",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          }

          if (!locationStatusError.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
              text = locationStatusError!!,
              style = MaterialTheme.typography.bodySmall,
              color = statusColors.alert
            )
          }

          Spacer(Modifier.height(10.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Button(
              onClick = {
                if (LocationCaptureHelper.hasLocationPermission(context)) {
                  triggerLocationFetch()
                } else {
                  locationPermissionLauncher.launch(
                    arrayOf(
                      Manifest.permission.ACCESS_FINE_LOCATION,
                      Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                  )
                }
              },
              enabled = !isFetchingLocation,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("capture_location_button")
            ) {
              if (isFetchingLocation) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Acquiring GPS...")
              } else {
                Icon(
                  imageVector = if (hasCoordinates) Icons.Default.Refresh else Icons.Default.MyLocation,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (hasCoordinates) "Refresh GPS Coordinates" else "Capture GPS Coordinates")
              }
            }

            if (locationServicesOff) {
              TextButton(
                onClick = {
                  context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                },
                modifier = Modifier.height(48.dp)
              ) {
                Text("Enable GPS")
              }
            }
          }
        }

        // Optional Field Remarks
        InspectionSectionCard(
          title = "Field Remarks (Optional)"
        ) {
          OutlinedTextField(
            value = remarks,
            onValueChange = { remarks = it },
            placeholder = { Text("Pole distance, lock status, or extra site notes...") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
          )
        }

        Spacer(Modifier.height(12.dp))
      }
    }
  }
}

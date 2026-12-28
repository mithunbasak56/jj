package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MobileStatus(val code: String, val label: String) {
  NONE("", "Not Checked"),
  CORRECT("CORRECT", "Correct"),
  WRONG("WRONG", "Wrong");

  companion object {
    fun fromCode(code: String): MobileStatus =
      entries.firstOrNull { it.code == code } ?: NONE
  }
}

enum class DtrStatus(val code: String, val label: String) {
  NONE("", "Not Checked"),
  OK("OK", "Ok"),
  NOT_OK("NOT_OK", "Not Ok");

  companion object {
    fun fromCode(code: String): DtrStatus =
      entries.firstOrNull { it.code == code } ?: NONE
  }
}

enum class ConnectionStatus(val code: String, val label: String) {
  NONE("", "Pending"),
  RUNNING("RUNNING", "Running"),
  TDC("TDC", "TDC");

  companion object {
    fun fromCode(code: String): ConnectionStatus =
      entries.firstOrNull { it.code == code } ?: NONE
  }
}

enum class TdcReason(val code: String, val label: String, val shortLabel: String) {
  NONE("", "None", "None"),
  NOT_USE("NOT_USE", "1. Not use", "Not use"),
  NOT_FOUND_OR_DUPLICATE(
    "NOT_FOUND_OR_DUPLICATE",
    "2. Not found / Not exist / Duplicate",
    "Not found / Duplicate"
  ),
  SMART_METER_NOT_ENTRY(
    "SMART_METER_NOT_ENTRY",
    "3. Smart meter no not entry",
    "Smart meter missing"
  ),
  RUNNING_FROM_ANOTHER(
    "RUNNING_FROM_ANOTHER",
    "4. TDC but running from another consumer",
    "Running from other"
  );

  companion object {
    fun fromCode(code: String): TdcReason =
      entries.firstOrNull { it.code == code } ?: NONE
  }
}

@Entity(
  tableName = "consumers",
  indices = [Index(value = ["consumerNo"], unique = true)]
)
data class ConsumerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val mrName: String,
  val assignedMrLoginId: String = "",
  val consumerNo: String,
  val consumerName: String,
  val masterAddress: String = "",
  val masterVillage: String = "",
  val masterMobileNo: String = "",
  val masterDtrNo: String = "",
  val masterMeterNo: String = "",
  val masterCategory: String = "",
  val masterLoad: String = "",
  val masterConnectionStatus: String = "",
  // Field Visit Inspection Data
  val isVisited: Boolean = false,
  val visitedVillage: String = "",
  val mobileStatus: String = MobileStatus.NONE.code,
  val correctedMobileNo: String = "",
  val dtrStatus: String = DtrStatus.NONE.code,
  val correctedDtrNo: String = "",
  val connectionStatus: String = ConnectionStatus.NONE.code,
  val meterReading: String = "",
  val meterPhotoUri: String = "",
  val tdcReason: String = TdcReason.NONE.code,
  val smartMeterNo: String = "",
  val masterConsumerNo: String = "",
  val latitude: String = "",
  val longitude: String = "",
  val locationAccuracyMeters: String = "",
  val locationCapturedAt: Long = 0L,
  val remarks: String = "",
  val inspectedAt: Long = 0L,
  val importedAt: Long = System.currentTimeMillis()
)

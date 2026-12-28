package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.annotation.Keep
import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.local.DtrStatus
import com.example.data.local.MobileStatus
import com.example.data.local.TdcReason
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

const val MASTER_ADMIN_EMAIL = "mithunbasak56@gmail.com"
private val MASTER_EMAIL_REGEX = Regex("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

fun normalizeMasterEmail(raw: String): String =
  raw.trim().lowercase(java.util.Locale.ROOT)

fun isValidMasterEmail(email: String): Boolean =
  email.length in 5..160 && MASTER_EMAIL_REGEX.matches(email)

fun isMasterAdminAccount(email: String?, emailVerified: Boolean): Boolean {
  return emailVerified && !email.isNullOrBlank() && email.trim().equals(MASTER_ADMIN_EMAIL, ignoreCase = true)
}

enum class ReviewStatus(val code: String, val label: String) {
  PENDING_REVIEW("PENDING_REVIEW", "Pending Review"),
  VERIFIED("VERIFIED", "Verified"),
  RECHECK("RECHECK", "Recheck");

  companion object {
    fun fromCode(code: String?): ReviewStatus =
      entries.firstOrNull { it.code == code } ?: PENDING_REVIEW
  }
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val mrName: String = "",
  val role: String = "MR",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMasterAdmin(
  @DocumentId val id: String = "",
  val email: String = "",
  val displayName: String = "",
  val active: Boolean = true,
  val isPrimary: Boolean = false,
  val addedByEmail: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMrAccount(
  @DocumentId val id: String = "",
  val mrLoginId: String = "",
  val mrName: String = "",
  val passwordSalt: String = "",
  val passwordVerifier: String = "",
  val encryptedBucketKey: String = "",
  val active: Boolean = true,
  val createdByEmail: String = "",
  val ownerUid: String = "",
  val credentialSource: String = "MASTER",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMrRosterEntry(
  @DocumentId val id: String = "",
  val rosterId: String = "",
  val mrName: String = "",
  val linkedMrLoginId: String = "",
  val consumerCount: Int = 0,
  val updatedByEmail: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAllocatedConsumer(
  @DocumentId val id: String = "",
  val bucketKey: String = "",
  val assignedMrLoginId: String = "",
  val assignedMrName: String = "",
  val consumerNo: String = "",
  val consumerName: String = "",
  val masterAddress: String = "",
  val masterVillage: String = "",
  val masterMobileNo: String = "",
  val masterDtrNo: String = "",
  val masterMeterNo: String = "",
  val masterCategory: String = "",
  val masterLoad: String = "",
  val masterConnectionStatus: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null
) {
  fun toConsumerEntity(mrLoginId: String = assignedMrLoginId): ConsumerEntity {
    return ConsumerEntity(
      mrName = assignedMrName.ifBlank { mrLoginId },
      assignedMrLoginId = mrLoginId.ifBlank { assignedMrLoginId },
      consumerNo = consumerNo,
      consumerName = consumerName,
      masterAddress = masterAddress,
      masterVillage = masterVillage,
      masterMobileNo = masterMobileNo,
      masterDtrNo = masterDtrNo,
      masterMeterNo = masterMeterNo,
      masterCategory = masterCategory,
      masterLoad = masterLoad,
      masterConnectionStatus = masterConnectionStatus,
      visitedVillage = masterVillage,
      importedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
  }
}

private val MR_LOGIN_ID_REGEX = Regex("^[a-z0-9_\\-]{3,40}$")

fun normalizeMrLoginId(raw: String): String =
  raw.trim().lowercase().replace(Regex("\\s+"), "_")

fun isValidMrLoginId(id: String): Boolean =
  MR_LOGIN_ID_REGEX.matches(id)

fun buildMrRosterId(mrName: String): String {
  val clean = mrName.trim().lowercase().replace(Regex("\\s+"), " ")
  val slug = clean
    .replace(Regex("[^a-z0-9_\\-]"), "_")
    .replace(Regex("_+"), "_")
    .trim('_')
    .take(30)
  val digest = MessageDigest.getInstance("SHA-256")
    .digest(clean.toByteArray(Charsets.UTF_8))
    .take(3)
    .joinToString("") { "%02x".format(it) }
  val prefix = slug.ifBlank { "mr" }
  return "${prefix}_$digest".take(40)
}

fun buildAllocationDocId(consumerNo: String): String {
  val clean = consumerNo.trim()
  val safePrefix = clean.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80).ifBlank { "consumer" }
  val digest = MessageDigest.getInstance("SHA-256")
    .digest(clean.toByteArray(Charsets.UTF_8))
    .take(6)
    .joinToString("") { "%02x".format(it) }
  return "${safePrefix}_$digest".take(128)
}

@Keep
@IgnoreExtraProperties
data class CloudFieldResponse(
  @DocumentId val id: String = "",
  val userId: String = "",
  val submittedByEmail: String = "",
  val submittedByName: String = "",
  val mrLoginId: String = "",
  val mrName: String = "",
  val consumerNo: String = "",
  val consumerName: String = "",
  val masterCategory: String = "",
  val masterLoad: String = "",
  val masterConnectionStatus: String = "",
  val masterAddress: String = "",
  val masterVillage: String = "",
  val visitedVillage: String = "",
  val masterMobileNo: String = "",
  val mobileStatus: String = "",
  val correctedMobileNo: String = "",
  val masterDtrNo: String = "",
  val dtrStatus: String = "",
  val correctedDtrNo: String = "",
  val masterMeterNo: String = "",
  val connectionStatus: String = ConnectionStatus.RUNNING.code,
  val meterReading: String = "",
  val tdcReason: String = "",
  val smartMeterNo: String = "",
  val masterConsumerNo: String = "",
  val latitude: String = "",
  val longitude: String = "",
  val locationAccuracyMeters: String = "",
  val photoThumbnailBase64: String = "",
  val hasPhoto: Boolean = false,
  val remarks: String = "",
  val reviewStatus: String = ReviewStatus.PENDING_REVIEW.code,
  val reviewNote: String = "",
  val reviewedByEmail: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
  val reviewedAt: Timestamp? = null
)

fun buildResponseDocId(uid: String, consumerNo: String): String {
  val safeUid = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(36).ifBlank { "user" }
  val safeNo = consumerNo.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50).ifBlank { "consumer" }
  val digest = MessageDigest.getInstance("SHA-256")
    .digest("${uid}:${consumerNo.trim()}".toByteArray(Charsets.UTF_8))
    .take(6)
    .joinToString("") { "%02x".format(it) }
  return "${safeUid}_${safeNo}_$digest".take(128)
}

fun ConsumerEntity.toCloudCreateMap(
  uid: String,
  submittedByEmail: String,
  submittedByName: String,
  photoThumbnailBase64: String,
  mrLoginId: String = ""
): Map<String, Any> {
  val normalizedConn = when (connectionStatus) {
    ConnectionStatus.RUNNING.code, ConnectionStatus.TDC.code -> connectionStatus
    else -> ConnectionStatus.RUNNING.code
  }
  val normalizedMobile = when (mobileStatus) {
    MobileStatus.CORRECT.code, MobileStatus.WRONG.code -> mobileStatus
    else -> ""
  }
  val normalizedDtr = when (dtrStatus) {
    DtrStatus.OK.code, DtrStatus.NOT_OK.code -> dtrStatus
    else -> ""
  }
  val normalizedTdc = if (normalizedConn == ConnectionStatus.TDC.code && TdcReason.entries.any { it.code == tdcReason && it != TdcReason.NONE }) {
    tdcReason
  } else {
    ""
  }
  val safeBase64 = if (photoThumbnailBase64.length <= 155000) photoThumbnailBase64 else ""
  val photoSaved = meterPhotoUri.isNotBlank() || safeBase64.isNotBlank()
  val effectiveMrLoginId = mrLoginId.ifBlank { assignedMrLoginId }.trim().take(40)

  return mapOf(
    "userId" to uid.take(128),
    "submittedByEmail" to submittedByEmail.trim().take(160),
    "submittedByName" to submittedByName.trim().take(120),
    "mrLoginId" to effectiveMrLoginId,
    "mrName" to mrName.trim().ifBlank { submittedByName.trim().ifBlank { "Field MR" } }.take(120),
    "consumerNo" to consumerNo.trim().ifBlank { "UNKNOWN" }.take(80),
    "consumerName" to consumerName.trim().ifBlank { "Consumer" }.take(160),
    "masterCategory" to masterCategory.trim().take(60),
    "masterLoad" to masterLoad.trim().take(40),
    "masterConnectionStatus" to masterConnectionStatus.trim().take(60),
    "masterAddress" to masterAddress.trim().take(240),
    "masterVillage" to masterVillage.trim().take(120),
    "visitedVillage" to visitedVillage.trim().ifBlank { masterVillage.trim().ifBlank { "Unknown Village" } }.take(120),
    "masterMobileNo" to masterMobileNo.trim().take(30),
    "mobileStatus" to normalizedMobile,
    "correctedMobileNo" to correctedMobileNo.trim().take(30),
    "masterDtrNo" to masterDtrNo.trim().take(80),
    "dtrStatus" to normalizedDtr,
    "correctedDtrNo" to correctedDtrNo.trim().take(80),
    "masterMeterNo" to masterMeterNo.trim().take(80),
    "connectionStatus" to normalizedConn,
    "meterReading" to meterReading.trim().take(40),
    "tdcReason" to normalizedTdc,
    "smartMeterNo" to smartMeterNo.trim().take(80),
    "masterConsumerNo" to masterConsumerNo.trim().take(80),
    "latitude" to latitude.trim().take(40),
    "longitude" to longitude.trim().take(40),
    "locationAccuracyMeters" to locationAccuracyMeters.trim().take(30),
    "photoThumbnailBase64" to safeBase64,
    "hasPhoto" to photoSaved,
    "remarks" to remarks.trim().take(500),
    "reviewStatus" to ReviewStatus.PENDING_REVIEW.code,
    "reviewNote" to "",
    "reviewedByEmail" to "",
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
  )
}

fun ConsumerEntity.toCloudUpdateMap(
  submittedByEmail: String,
  submittedByName: String,
  photoThumbnailBase64: String,
  mrLoginId: String = ""
): Map<String, Any> {
  val normalizedConn = when (connectionStatus) {
    ConnectionStatus.RUNNING.code, ConnectionStatus.TDC.code -> connectionStatus
    else -> ConnectionStatus.RUNNING.code
  }
  val normalizedMobile = when (mobileStatus) {
    MobileStatus.CORRECT.code, MobileStatus.WRONG.code -> mobileStatus
    else -> ""
  }
  val normalizedDtr = when (dtrStatus) {
    DtrStatus.OK.code, DtrStatus.NOT_OK.code -> dtrStatus
    else -> ""
  }
  val normalizedTdc = if (normalizedConn == ConnectionStatus.TDC.code && TdcReason.entries.any { it.code == tdcReason && it != TdcReason.NONE }) {
    tdcReason
  } else {
    ""
  }
  val safeBase64 = if (photoThumbnailBase64.length <= 155000) photoThumbnailBase64 else ""
  val photoSaved = meterPhotoUri.isNotBlank() || safeBase64.isNotBlank()
  val effectiveMrLoginId = mrLoginId.ifBlank { assignedMrLoginId }.trim().take(40)

  return mapOf(
    "submittedByEmail" to submittedByEmail.trim().take(160),
    "submittedByName" to submittedByName.trim().take(120),
    "mrLoginId" to effectiveMrLoginId,
    "mrName" to mrName.trim().ifBlank { submittedByName.trim().ifBlank { "Field MR" } }.take(120),
    "consumerName" to consumerName.trim().ifBlank { "Consumer" }.take(160),
    "masterCategory" to masterCategory.trim().take(60),
    "masterLoad" to masterLoad.trim().take(40),
    "masterConnectionStatus" to masterConnectionStatus.trim().take(60),
    "masterAddress" to masterAddress.trim().take(240),
    "masterVillage" to masterVillage.trim().take(120),
    "visitedVillage" to visitedVillage.trim().ifBlank { masterVillage.trim().ifBlank { "Unknown Village" } }.take(120),
    "masterMobileNo" to masterMobileNo.trim().take(30),
    "mobileStatus" to normalizedMobile,
    "correctedMobileNo" to correctedMobileNo.trim().take(30),
    "masterDtrNo" to masterDtrNo.trim().take(80),
    "dtrStatus" to normalizedDtr,
    "correctedDtrNo" to correctedDtrNo.trim().take(80),
    "masterMeterNo" to masterMeterNo.trim().take(80),
    "connectionStatus" to normalizedConn,
    "meterReading" to meterReading.trim().take(40),
    "tdcReason" to normalizedTdc,
    "smartMeterNo" to smartMeterNo.trim().take(80),
    "masterConsumerNo" to masterConsumerNo.trim().take(80),
    "latitude" to latitude.trim().take(40),
    "longitude" to longitude.trim().take(40),
    "locationAccuracyMeters" to locationAccuracyMeters.trim().take(30),
    "photoThumbnailBase64" to safeBase64,
    "hasPhoto" to photoSaved,
    "remarks" to remarks.trim().take(500),
    "reviewStatus" to ReviewStatus.PENDING_REVIEW.code,
    "updatedAt" to FieldValue.serverTimestamp()
  )
}

suspend fun compressMeterPhotoToBase64(context: Context, uriString: String): String {
  if (uriString.isBlank()) return ""
  return withContext(Dispatchers.IO) {
    try {
      val uri = Uri.parse(uriString)
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext ""

      val maxSide = 480
      var sampleSize = 1
      while ((bounds.outWidth / sampleSize) > maxSide * 2 || (bounds.outHeight / sampleSize) > maxSide * 2) {
        sampleSize *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      } ?: return@withContext ""

      val ratio = minOf(maxSide.toFloat() / decoded.width, maxSide.toFloat() / decoded.height, 1f)
      val scaled = if (ratio < 1f) {
        val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
          if (it != decoded) decoded.recycle()
        }
      } else {
        decoded
      }

      val out = ByteArrayOutputStream()
      var quality = 72
      var encoded = ""
      while (quality >= 35) {
        out.reset()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        val candidate = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        if (candidate.length <= 145000) {
          encoded = candidate
          break
        }
        quality -= 12
      }
      scaled.recycle()
      encoded
    } catch (_: Exception) {
      ""
    }
  }
}

fun decodeBase64Thumbnail(base64: String): Bitmap? {
  if (base64.isBlank()) return null
  return try {
    val bytes = Base64.decode(base64, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
  } catch (_: Exception) {
    null
  }
}

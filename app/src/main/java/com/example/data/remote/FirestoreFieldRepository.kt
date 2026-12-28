package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.ConsumerEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class VerifiedMrSession(
  val mrLoginId: String,
  val mrName: String,
  val bucketKey: String,
  val passwordVerifier: String
)

class FirestoreFieldRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth
) {
  companion object {
    private const val MASTER_SECRET_DOC = "key"

    fun create(context: Context): FirestoreFieldRepository {
      val appCtx = context.applicationContext
      val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
      return FirestoreFieldRepository(db = db, auth = FirebaseAuth.getInstance())
    }
  }

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in with Google before syncing field records.")
  }

  suspend fun isAuthorizedMasterEmail(email: String?, emailVerified: Boolean): Boolean {
    if (!emailVerified || email.isNullOrBlank()) return false
    val cleanEmail = normalizeMasterEmail(email)
    if (!isValidMasterEmail(cleanEmail)) return false
    return try {
      val snap = db.collection("master_admins").document(cleanEmail).get().await()
      if (snap.exists()) {
        snap.getBoolean("active") == true
      } else {
        cleanEmail == MASTER_ADMIN_EMAIL
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      cleanEmail == MASTER_ADMIN_EMAIL
    }
  }

  fun observeIsAuthorizedMasterEmail(email: String?, emailVerified: Boolean): Flow<Boolean> {
    if (!emailVerified || email.isNullOrBlank()) return flowOf(false)
    val cleanEmail = normalizeMasterEmail(email)
    if (!isValidMasterEmail(cleanEmail)) return flowOf(false)
    val uid = auth.currentUser?.uid
    val docRef = db.collection("master_admins").document(cleanEmail)
    return flow {
      emitAll(
        docRef.snapshots()
          .map { snap ->
            if (snap.exists()) {
              snap.getBoolean("active") == true
            } else {
              cleanEmail == MASTER_ADMIN_EMAIL
            }
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
              handleFirestoreError(toLog, OperationType.GET, docRef.path)
            }
            emit(cleanEmail == MASTER_ADMIN_EMAIL)
          }
      )
    }
  }

  private suspend fun verifyMasterUser(): FirebaseUser? {
    val user = auth.currentUser ?: return null
    return if (isAuthorizedMasterEmail(user.email, user.isEmailVerified)) user else null
  }

  fun observeMasterAdmins(): Flow<List<CloudMasterAdmin>> {
    val user = auth.currentUser
    if (user == null || !user.isEmailVerified) return flowOf(emptyList())
    val uid = user.uid
    val path = "master_admins"
    return flow {
      emitAll(
        db.collection(path)
          .snapshots()
          .map { snapshot ->
            snapshot.documents
              .mapNotNull { doc ->
                doc.toObject(CloudMasterAdmin::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              }
              .sortedWith(
                compareByDescending<CloudMasterAdmin> { it.active }
                  .thenByDescending { it.isPrimary }
                  .thenBy { it.email }
              )
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
              handleFirestoreError(toLog, OperationType.LIST, path)
            }
            emit(emptyList())
          }
      )
    }
  }

  suspend fun addOrSwitchMasterAdmin(
    targetRawEmail: String,
    displayName: String,
    deactivateCurrentEmail: Boolean
  ): Result<String> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only an active Master Admin can manage Master Gmail IDs."))
    val currentEmail = normalizeMasterEmail(user.email.orEmpty())
    val cleanTarget = normalizeMasterEmail(targetRawEmail)
    if (!isValidMasterEmail(cleanTarget)) {
      return Result.failure(IllegalArgumentException("Enter a valid Gmail / email address (e.g. name@gmail.com)."))
    }
    if (deactivateCurrentEmail && cleanTarget == currentEmail) {
      return Result.failure(IllegalArgumentException("Enter a different Gmail ID to replace '$currentEmail'."))
    }
    val cleanDisplay = displayName.trim().ifBlank { cleanTarget.substringBefore("@") }.take(120)
    val adminsCol = db.collection("master_admins")
    val targetRef = adminsCol.document(cleanTarget)
    val currentRef = adminsCol.document(currentEmail)

    return try {
      val targetSnap = targetRef.get().await()
      val currentSnap = currentRef.get().await()
      val batch = db.batch()

      if (targetSnap.exists()) {
        batch.update(
          targetRef,
          mapOf(
            "displayName" to cleanDisplay,
            "active" to true,
            "isPrimary" to deactivateCurrentEmail,
            "addedByEmail" to currentEmail.take(160),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      } else {
        batch.set(
          targetRef,
          mapOf(
            "email" to cleanTarget,
            "displayName" to cleanDisplay,
            "active" to true,
            "isPrimary" to deactivateCurrentEmail,
            "addedByEmail" to currentEmail.take(160),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }

      if (deactivateCurrentEmail) {
        val currentDisplay = (user.displayName ?: "").trim()
          .ifBlank { currentEmail.substringBefore("@") }
          .take(120)
        if (currentSnap.exists()) {
          batch.update(
            currentRef,
            mapOf(
              "displayName" to currentSnap.getString("displayName").orEmpty().ifBlank { currentDisplay },
              "active" to false,
              "isPrimary" to false,
              "addedByEmail" to currentEmail.take(160),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        } else {
          batch.set(
            currentRef,
            mapOf(
              "email" to currentEmail,
              "displayName" to currentDisplay,
              "active" to false,
              "isPrimary" to false,
              "addedByEmail" to currentEmail.take(160),
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
      } else if (!currentSnap.exists() && isValidMasterEmail(currentEmail)) {
        val currentDisplay = (user.displayName ?: "").trim()
          .ifBlank { currentEmail.substringBefore("@") }
          .take(120)
        batch.set(
          currentRef,
          mapOf(
            "email" to currentEmail,
            "displayName" to currentDisplay,
            "active" to true,
            "isPrimary" to true,
            "addedByEmail" to currentEmail.take(160),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }

      batch.commit().await()
      Result.success(cleanTarget)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, targetRef.path)
      Result.failure(e)
    }
  }

  suspend fun setMasterAdminActive(rawEmail: String, active: Boolean): Result<Unit> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only an active Master Admin can update Master Gmail status."))
    val currentEmail = normalizeMasterEmail(user.email.orEmpty())
    val cleanTarget = normalizeMasterEmail(rawEmail)
    if (!isValidMasterEmail(cleanTarget)) {
      return Result.failure(IllegalArgumentException("Invalid Gmail address."))
    }
    if (!active && cleanTarget == currentEmail) {
      return Result.failure(
        IllegalArgumentException("Cannot disable your currently signed-in Gmail. Use Change Master Gmail to switch.")
      )
    }
    val adminsCol = db.collection("master_admins")
    val docRef = adminsCol.document(cleanTarget)
    return try {
      val allSnap = adminsCol.get().await()
      val existingTarget = allSnap.documents.firstOrNull { it.id == cleanTarget }
      if (!active) {
        val hasBootstrapFallback = cleanTarget != MASTER_ADMIN_EMAIL &&
          allSnap.documents.none { it.id == MASTER_ADMIN_EMAIL }
        val remainingActiveCount = allSnap.documents.count {
          it.id != cleanTarget && it.getBoolean("active") == true
        } + if (hasBootstrapFallback) 1 else 0
        if (remainingActiveCount <= 0) {
          return Result.failure(IllegalStateException("At least one active Master Admin Gmail must remain."))
        }
      }
      if (existingTarget != null && existingTarget.exists()) {
        docRef.update(
          mapOf(
            "active" to active,
            "addedByEmail" to currentEmail.take(160),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else if (cleanTarget == MASTER_ADMIN_EMAIL) {
        docRef.set(
          mapOf(
            "email" to cleanTarget,
            "displayName" to "Primary Master Admin",
            "active" to active,
            "isPrimary" to active,
            "addedByEmail" to currentEmail.take(160),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        return Result.failure(IllegalStateException("Master Gmail '$cleanTarget' not found."))
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun removeMasterAdmin(rawEmail: String): Result<Unit> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only an active Master Admin can remove Master Gmail IDs."))
    val currentEmail = normalizeMasterEmail(user.email.orEmpty())
    val cleanTarget = normalizeMasterEmail(rawEmail)
    if (!isValidMasterEmail(cleanTarget)) {
      return Result.failure(IllegalArgumentException("Invalid Gmail address."))
    }
    if (cleanTarget == currentEmail) {
      return Result.failure(
        IllegalArgumentException("Cannot remove your currently signed-in Gmail. Use Change Master Gmail to switch.")
      )
    }
    val adminsCol = db.collection("master_admins")
    val docRef = adminsCol.document(cleanTarget)
    return try {
      val allSnap = adminsCol.get().await()
      val hasBootstrapFallback = cleanTarget != MASTER_ADMIN_EMAIL &&
        allSnap.documents.none { it.id == MASTER_ADMIN_EMAIL }
      val remainingActiveCount = allSnap.documents.count {
        it.id != cleanTarget && it.getBoolean("active") == true
      } + if (hasBootstrapFallback) 1 else 0
      if (remainingActiveCount <= 0) {
        return Result.failure(IllegalStateException("At least one active Master Admin Gmail must remain."))
      }
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun upsertUserProfile(mrName: String): Result<Unit> {
    val currentUser = auth.currentUser
    val docPath = "users/${currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val user = auth.currentUser!!
      val ref = db.collection("users").document(uid)
      val snap = ref.get().await()
      val cleanDisplay = (user.displayName ?: "").trim().take(120)
      val cleanEmail = (user.email ?: "").trim().take(160)
      val cleanMr = mrName.trim().ifBlank { cleanDisplay }.take(120)

      if (snap.exists()) {
        ref.update(
          mapOf(
            "displayName" to cleanDisplay,
            "email" to cleanEmail,
            "mrName" to cleanMr,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        ref.set(
          mapOf(
            "userId" to uid.take(128),
            "displayName" to cleanDisplay,
            "email" to cleanEmail,
            "mrName" to cleanMr,
            "role" to "MR",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun syncConsumerInspection(
    consumer: ConsumerEntity,
    photoThumbnailBase64: String,
    mrLoginId: String = "",
    knownCloudResponse: CloudFieldResponse? = null
  ): Result<Unit> {
    val currentUser = auth.currentUser
    val uid = currentUser?.uid
    if (uid.isNullOrBlank()) {
      return Result.failure(IllegalStateException("Please sign in with Google before syncing."))
    }
    val docId = buildResponseDocId(uid, consumer.consumerNo)
    val docRef = db.collection("field_responses").document(docId)
    val docPath = docRef.path

    return try {
      val submittedEmail = (currentUser.email ?: "").trim()
      val submittedName = (currentUser.displayName ?: "").trim()

      if (knownCloudResponse != null) {
        if (knownCloudResponse.reviewStatus == ReviewStatus.VERIFIED.code) {
          return Result.failure(
            IllegalStateException("Record for ${consumer.consumerNo} is already VERIFIED by Master Reviewer.")
          )
        }
        docRef.update(
          consumer.toCloudUpdateMap(
            submittedByEmail = submittedEmail,
            submittedByName = submittedName,
            photoThumbnailBase64 = photoThumbnailBase64,
            mrLoginId = mrLoginId
          )
        ).await()
      } else {
        val existingSnap = docRef.get().await()
        if (existingSnap.exists()) {
          val currentReviewStatus = existingSnap.getString("reviewStatus")
          if (currentReviewStatus == ReviewStatus.VERIFIED.code) {
            return Result.failure(
              IllegalStateException("Record for ${consumer.consumerNo} is already VERIFIED by Master Reviewer.")
            )
          }
          docRef.update(
            consumer.toCloudUpdateMap(
              submittedByEmail = submittedEmail,
              submittedByName = submittedName,
              photoThumbnailBase64 = photoThumbnailBase64,
              mrLoginId = mrLoginId
            )
          ).await()
        } else {
          docRef.set(
            consumer.toCloudCreateMap(
              uid = uid,
              submittedByEmail = submittedEmail,
              submittedByName = submittedName,
              photoThumbnailBase64 = photoThumbnailBase64,
              mrLoginId = mrLoginId
            )
          ).await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  fun observeMyResponses(uid: String): Flow<List<CloudFieldResponse>> {
    if (uid.isBlank()) return flowOf(emptyList())
    val path = "field_responses"
    return flow {
      emitAll(
        db.collection(path)
          .whereEqualTo("userId", uid)
          .snapshots()
          .map { snapshot ->
            snapshot.documents
              .mapNotNull { doc ->
                doc.toObject(CloudFieldResponse::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              }
              .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
              handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
          }
      )
    }
  }

  fun observeAllResponsesForMaster(): Flow<List<CloudFieldResponse>> {
    val user = auth.currentUser
    if (user == null || !user.isEmailVerified) {
      return flowOf(emptyList())
    }
    val uid = user.uid
    val path = "field_responses"
    return flow {
      emitAll(
        db.collection(path)
          .snapshots()
          .map { snapshot ->
            snapshot.documents
              .mapNotNull { doc ->
                doc.toObject(CloudFieldResponse::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              }
              .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
              handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
          }
      )
    }
  }

  suspend fun submitMasterReview(
    responseId: String,
    status: ReviewStatus,
    reviewNote: String
  ): Result<Unit> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only a verified Master Admin can submit reviews."))
    if (!responseId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
      return Result.failure(IllegalArgumentException("Invalid response document ID."))
    }
    val docRef = db.collection("field_responses").document(responseId)
    return try {
      docRef.update(
        mapOf(
          "reviewStatus" to status.code,
          "reviewNote" to reviewNote.trim().take(400),
          "reviewedByEmail" to (user.email ?: MASTER_ADMIN_EMAIL).trim().take(160),
          "reviewedAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  // --- MR Login Accounts & Scoped Consumer Allotment ---

  suspend fun createOrUpdateMrAccount(
    rawMrLoginId: String,
    mrName: String,
    rawPassword: String,
    active: Boolean = true
  ): Result<Unit> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only Master Admin can create or update MR Login IDs."))
    val cleanId = normalizeMrLoginId(rawMrLoginId)
    if (!isValidMrLoginId(cleanId)) {
      return Result.failure(
        IllegalArgumentException("MR Login ID must be 3–40 characters (letters, numbers, _ or -).")
      )
    }
    val cleanName = mrName.trim().take(120)
    if (cleanName.isBlank()) {
      return Result.failure(IllegalArgumentException("MR Name is required."))
    }
    val cleanPassword = rawPassword.trim()
    val accountRef = db.collection("mr_accounts").document(cleanId)
    val secretRef = accountRef.collection("master_secrets").document(MASTER_SECRET_DOC)

    return try {
      val existingAccountSnap = accountRef.get().await()
      val existingSecretSnap = secretRef.get().await()
      val adminEmail = (user.email ?: MASTER_ADMIN_EMAIL).trim().take(160)

      if (!existingAccountSnap.exists() && cleanPassword.length < 4) {
        return Result.failure(IllegalArgumentException("Password must be at least 4 characters."))
      }
      if (existingAccountSnap.exists() && cleanPassword.isNotEmpty() && cleanPassword.length < 4) {
        return Result.failure(IllegalArgumentException("New password must be at least 4 characters."))
      }

      if (existingAccountSnap.exists() && cleanPassword.isEmpty()) {
        accountRef.update(
          mapOf(
            "mrName" to cleanName,
            "active" to active,
            "createdByEmail" to adminEmail,
            "credentialSource" to "MASTER",
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        val existingBucketKey = existingSecretSnap.getString("bucketKey")
        val bundle = withContext(Dispatchers.Default) {
          MrCredentialCrypto.createCredentialBundle(cleanPassword, existingBucketKey)
        }
        val batch = db.batch()
        if (existingAccountSnap.exists()) {
          batch.update(
            accountRef,
            mapOf(
              "mrName" to cleanName,
              "passwordSalt" to bundle.passwordSalt,
              "passwordVerifier" to bundle.passwordVerifier,
              "encryptedBucketKey" to bundle.encryptedBucketKey,
              "active" to active,
              "createdByEmail" to adminEmail,
              "credentialSource" to "MASTER",
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        } else {
          batch.set(
            accountRef,
            mapOf(
              "mrLoginId" to cleanId,
              "mrName" to cleanName,
              "passwordSalt" to bundle.passwordSalt,
              "passwordVerifier" to bundle.passwordVerifier,
              "encryptedBucketKey" to bundle.encryptedBucketKey,
              "active" to active,
              "createdByEmail" to adminEmail,
              "ownerUid" to "",
              "credentialSource" to "MASTER",
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }

        if (existingSecretSnap.exists()) {
          if (existingBucketKey != bundle.bucketKey) {
            batch.update(
              secretRef,
              mapOf(
                "bucketKey" to bundle.bucketKey,
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          }
        } else {
          batch.set(
            secretRef,
            mapOf(
              "bucketKey" to bundle.bucketKey,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
        batch.commit().await()
      }
      upsertMasterRosterLink(mrName = cleanName, linkedMrLoginId = cleanId, updatedByEmail = adminEmail)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, accountRef.path)
      Result.failure(e)
    }
  }

  private suspend fun upsertMasterRosterLink(
    mrName: String,
    linkedMrLoginId: String,
    updatedByEmail: String,
    consumerCount: Int? = null
  ) {
    val cleanName = mrName.trim().take(120)
    if (cleanName.isBlank()) return
    val rosterId = buildMrRosterId(cleanName)
    val rosterRef = db.collection("mr_roster").document(rosterId)
    try {
      val snap = rosterRef.get().await()
      if (!snap.exists()) {
        rosterRef.set(
          mapOf(
            "rosterId" to rosterId,
            "mrName" to cleanName,
            "linkedMrLoginId" to linkedMrLoginId.take(40),
            "consumerCount" to (consumerCount ?: 0).coerceIn(0, 100000),
            "updatedByEmail" to updatedByEmail.take(160),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        val currentCount = snap.getLong("consumerCount")?.toInt() ?: 0
        rosterRef.update(
          mapOf(
            "mrName" to cleanName,
            "linkedMrLoginId" to linkedMrLoginId.take(40),
            "consumerCount" to (consumerCount ?: currentCount).coerceIn(0, 100000),
            "updatedByEmail" to updatedByEmail.take(160),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      // Non-fatal roster sync helper
    }
  }

  suspend fun syncMasterRoster(
    mrConsumerCounts: Map<String, Int>,
    accounts: List<CloudMrAccount>
  ) {
    val user = verifyMasterUser() ?: return
    val adminEmail = (user.email ?: MASTER_ADMIN_EMAIL).trim().take(160)

    val allNames = (mrConsumerCounts.keys + accounts.map { it.mrName })
      .map { it.trim() }
      .filter { it.isNotBlank() && !it.equals("Unassigned MR", ignoreCase = true) }
      .distinctBy { it.lowercase() }
    if (allNames.isEmpty()) return

    try {
      val existingDocs = db.collection("mr_roster").get().await().documents
        .associateBy { it.id }
      val accountsByName = accounts.groupBy { it.mrName.trim().lowercase() }
      val batch = db.batch()
      var writeCount = 0

      for (name in allNames) {
        val rosterId = buildMrRosterId(name)
        val matchingAccount = accountsByName[name.lowercase()]?.let { list ->
          list.firstOrNull { it.credentialSource == "MR_SELF" } ?: list.firstOrNull()
        }
        val targetLoginId = matchingAccount?.mrLoginId.orEmpty()
        val targetCount = mrConsumerCounts.entries
          .firstOrNull { it.key.trim().equals(name, ignoreCase = true) }
          ?.value ?: 0

        val existing = existingDocs[rosterId]
        val rosterRef = db.collection("mr_roster").document(rosterId)
        if (existing == null || !existing.exists()) {
          batch.set(
            rosterRef,
            mapOf(
              "rosterId" to rosterId,
              "mrName" to name.take(120),
              "linkedMrLoginId" to targetLoginId.take(40),
              "consumerCount" to targetCount.coerceIn(0, 100000),
              "updatedByEmail" to adminEmail,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
          writeCount++
        } else {
          val oldName = existing.getString("mrName").orEmpty()
          val oldLinked = existing.getString("linkedMrLoginId").orEmpty()
          val oldCount = existing.getLong("consumerCount")?.toInt() ?: 0
          if (oldName != name.take(120) || oldLinked != targetLoginId.take(40) || oldCount != targetCount) {
            batch.update(
              rosterRef,
              mapOf(
                "mrName" to name.take(120),
                "linkedMrLoginId" to targetLoginId.take(40),
                "consumerCount" to targetCount.coerceIn(0, 100000),
                "updatedByEmail" to adminEmail,
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
            writeCount++
          }
        }
        if (writeCount >= 350) break
      }

      if (writeCount > 0) {
        batch.commit().await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "mr_roster")
    }
  }

  fun observeMrRoster(): Flow<List<CloudMrRosterEntry>> {
    val uid = auth.currentUser?.uid ?: return flowOf(emptyList())
    val path = "mr_roster"
    return flow {
      emitAll(
        db.collection(path)
          .snapshots()
          .map { snapshot ->
            snapshot.documents
              .mapNotNull { doc ->
                doc.toObject(CloudMrRosterEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              }
              .sortedBy { it.mrName.lowercase() }
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
              handleFirestoreError(toLog, OperationType.LIST, path)
            }
            emit(emptyList())
          }
      )
    }
  }

  suspend fun registerOwnMrCredentials(
    rawMrLoginId: String,
    mrName: String,
    rawPassword: String,
    preferredRosterId: String = "",
    reuseBucketKey: String? = null
  ): Result<VerifiedMrSession> {
    val user = auth.currentUser
    val uid = user?.uid
    if (uid.isNullOrBlank()) {
      return Result.failure(IllegalStateException("Please sign in with Google first."))
    }
    val cleanId = normalizeMrLoginId(rawMrLoginId)
    if (!isValidMrLoginId(cleanId)) {
      return Result.failure(
        IllegalArgumentException("MR Login ID must be 3–40 characters (lowercase letters, numbers, _ or -).")
      )
    }
    val cleanName = mrName.trim().take(120)
    if (cleanName.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter or select your MR Name."))
    }
    val cleanPassword = rawPassword.trim()
    if (cleanPassword.length < 4) {
      return Result.failure(IllegalArgumentException("Password must be at least 4 characters."))
    }

    val accountRef = db.collection("mr_accounts").document(cleanId)
    val secretRef = accountRef.collection("master_secrets").document(MASTER_SECRET_DOC)
    val effectiveRosterId = preferredRosterId.trim().takeIf { isValidMrLoginId(it) } ?: buildMrRosterId(cleanName)
    val rosterRef = db.collection("mr_roster").document(effectiveRosterId)

    return try {
      val existingAccountSnap = accountRef.get().await()
      if (existingAccountSnap.exists()) {
        return Result.failure(
          IllegalStateException("MR Login ID '$cleanId' is already taken. Choose another ID or Sign In.")
        )
      }

      val bundle = withContext(Dispatchers.Default) {
        MrCredentialCrypto.createCredentialBundle(cleanPassword, reuseBucketKey)
      }
      val userEmail = (user.email ?: "").trim().take(160)

      val rosterSnap = rosterRef.get().await()
      val canUpdateRoster = if (!rosterSnap.exists()) {
        true
      } else {
        val currentLinked = rosterSnap.getString("linkedMrLoginId").orEmpty()
        if (currentLinked.isBlank()) {
          true
        } else {
          val linkedOwner = runCatching {
            db.collection("mr_accounts").document(currentLinked).get().await().getString("ownerUid").orEmpty()
          }.getOrDefault("")
          linkedOwner == uid
        }
      }

      val batch = db.batch()
      batch.set(
        accountRef,
        mapOf(
          "mrLoginId" to cleanId,
          "mrName" to cleanName,
          "passwordSalt" to bundle.passwordSalt,
          "passwordVerifier" to bundle.passwordVerifier,
          "encryptedBucketKey" to bundle.encryptedBucketKey,
          "active" to true,
          "createdByEmail" to userEmail,
          "ownerUid" to uid,
          "credentialSource" to "MR_SELF",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      )
      batch.set(
        secretRef,
        mapOf(
          "bucketKey" to bundle.bucketKey,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      )
      if (!rosterSnap.exists()) {
        batch.set(
          rosterRef,
          mapOf(
            "rosterId" to effectiveRosterId,
            "mrName" to cleanName,
            "linkedMrLoginId" to cleanId,
            "consumerCount" to 0,
            "updatedByEmail" to userEmail,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      } else if (canUpdateRoster) {
        batch.update(
          rosterRef,
          mapOf(
            "mrName" to cleanName,
            "linkedMrLoginId" to cleanId,
            "updatedByEmail" to userEmail,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }
      batch.commit().await()

      Result.success(
        VerifiedMrSession(
          mrLoginId = cleanId,
          mrName = cleanName,
          bucketKey = bundle.bucketKey,
          passwordVerifier = bundle.passwordVerifier
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, accountRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateOwnMrCredentials(
    currentLoginId: String,
    currentBucketKey: String,
    targetRawLoginId: String,
    mrName: String,
    newRawPassword: String
  ): Result<VerifiedMrSession> {
    val user = auth.currentUser
    val uid = user?.uid
    if (uid.isNullOrBlank()) {
      return Result.failure(IllegalStateException("Please sign in with Google first."))
    }
    val cleanTargetId = normalizeMrLoginId(targetRawLoginId)
    if (!isValidMrLoginId(cleanTargetId)) {
      return Result.failure(
        IllegalArgumentException("MR Login ID must be 3–40 characters (lowercase letters, numbers, _ or -).")
      )
    }
    val cleanName = mrName.trim().take(120)
    if (cleanName.isBlank()) {
      return Result.failure(IllegalArgumentException("MR Name is required."))
    }
    val cleanPassword = newRawPassword.trim()
    if (cleanPassword.length < 4) {
      return Result.failure(IllegalArgumentException("New password must be at least 4 characters."))
    }

    val targetRef = db.collection("mr_accounts").document(cleanTargetId)
    return try {
      val targetSnap = targetRef.get().await()
      val userEmail = (user.email ?: "").trim().take(160)

      if (targetSnap.exists()) {
        val ownerUid = targetSnap.getString("ownerUid").orEmpty()
        if (ownerUid != uid) {
          return Result.failure(
            IllegalStateException(
              "ID '$cleanTargetId' is Admin-managed or owned by another user. Choose a new custom MR Login ID to save your own password."
            )
          )
        }
        val bundle = withContext(Dispatchers.Default) {
          MrCredentialCrypto.createCredentialBundle(cleanPassword, currentBucketKey)
        }
        targetRef.update(
          mapOf(
            "mrName" to cleanName,
            "passwordSalt" to bundle.passwordSalt,
            "passwordVerifier" to bundle.passwordVerifier,
            "encryptedBucketKey" to bundle.encryptedBucketKey,
            "createdByEmail" to userEmail,
            "credentialSource" to "MR_SELF",
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
        Result.success(
          VerifiedMrSession(
            mrLoginId = cleanTargetId,
            mrName = cleanName,
            bucketKey = bundle.bucketKey,
            passwordVerifier = bundle.passwordVerifier
          )
        )
      } else {
        registerOwnMrCredentials(
          rawMrLoginId = cleanTargetId,
          mrName = cleanName,
          rawPassword = cleanPassword,
          reuseBucketKey = currentBucketKey.takeIf { it.length in 32..64 }
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, targetRef.path)
      Result.failure(e)
    }
  }

  suspend fun setMrAccountActive(mrLoginId: String, active: Boolean): Result<Unit> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only Master Admin can update MR account status."))
    val cleanId = normalizeMrLoginId(mrLoginId)
    if (!isValidMrLoginId(cleanId)) {
      return Result.failure(IllegalArgumentException("Invalid MR Login ID."))
    }
    val docRef = db.collection("mr_accounts").document(cleanId)
    return try {
      docRef.update(
        mapOf(
          "active" to active,
          "createdByEmail" to (user.email ?: MASTER_ADMIN_EMAIL).trim().take(160),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun deleteMrAccount(mrLoginId: String): Result<Unit> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only Master Admin can delete MR Login IDs."))
    val cleanId = normalizeMrLoginId(mrLoginId)
    if (!isValidMrLoginId(cleanId)) {
      return Result.failure(IllegalArgumentException("Invalid MR Login ID."))
    }
    val accountRef = db.collection("mr_accounts").document(cleanId)
    val secretRef = accountRef.collection("master_secrets").document(MASTER_SECRET_DOC)
    return try {
      val secretSnap = secretRef.get().await()
      val bucketKey = secretSnap.getString("bucketKey").orEmpty()
      if (bucketKey.isNotBlank()) {
        val consumersSnap = db.collection("mr_buckets").document(bucketKey)
          .collection("consumers").get().await()
        consumersSnap.documents.chunked(400).forEach { chunk ->
          val batch = db.batch()
          chunk.forEach { batch.delete(it.reference) }
          batch.commit().await()
        }
      }
      if (secretSnap.exists()) {
        secretRef.delete().await()
      }
      accountRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, accountRef.path)
      Result.failure(e)
    }
  }

  fun observeAllMrAccountsForMaster(): Flow<List<CloudMrAccount>> {
    val user = auth.currentUser
    if (user == null || !user.isEmailVerified) {
      return flowOf(emptyList())
    }
    val uid = user.uid
    val path = "mr_accounts"
    return flow {
      emitAll(
        db.collection(path)
          .snapshots()
          .map { snapshot ->
            snapshot.documents
              .mapNotNull { doc ->
                doc.toObject(CloudMrAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              }
              .sortedBy { it.mrName.lowercase() }
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
              handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
          }
      )
    }
  }

  fun observeMrAccount(mrLoginId: String): Flow<CloudMrAccount?> {
    val cleanId = normalizeMrLoginId(mrLoginId)
    val uid = auth.currentUser?.uid
    if (uid.isNullOrBlank() || !isValidMrLoginId(cleanId)) return flowOf(null)
    val docRef = db.collection("mr_accounts").document(cleanId)
    return flow {
      emitAll(
        docRef.snapshots()
          .map { snap ->
            if (!snap.exists()) null
            else snap.toObject(CloudMrAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
              handleFirestoreError(toLog, OperationType.GET, docRef.path)
            }
            throw error
          }
      )
    }
  }

  suspend fun authenticateMrLogin(
    rawMrLoginId: String,
    rawPassword: String
  ): Result<VerifiedMrSession> {
    val uid = auth.currentUser?.uid
    if (uid.isNullOrBlank()) {
      return Result.failure(IllegalStateException("Please sign in with Google first."))
    }
    val cleanId = normalizeMrLoginId(rawMrLoginId)
    if (!isValidMrLoginId(cleanId)) {
      return Result.failure(
        IllegalArgumentException("MR Login ID must be 3–40 characters (letters, numbers, _ or -).")
      )
    }
    if (rawPassword.isBlank()) {
      return Result.failure(IllegalArgumentException("Please enter your password."))
    }
    val docRef = db.collection("mr_accounts").document(cleanId)
    return try {
      val snap = docRef.get().await()
      if (!snap.exists()) {
        return Result.failure(IllegalStateException("MR Login ID '$cleanId' was not found."))
      }
      val account = snap.toObject(CloudMrAccount::class.java)
        ?: return Result.failure(IllegalStateException("MR account record is unreadable."))
      if (!account.active) {
        return Result.failure(IllegalStateException("MR Login ID '$cleanId' has been disabled by Master."))
      }
      val bucketKey = withContext(Dispatchers.Default) {
        MrCredentialCrypto.verifyAndDecryptBucketKey(
          rawPassword = rawPassword,
          passwordSalt = account.passwordSalt,
          expectedVerifierHex = account.passwordVerifier,
          encryptedBucketKey = account.encryptedBucketKey
        )
      } ?: return Result.failure(IllegalArgumentException("Incorrect password for MR ID '$cleanId'."))

      Result.success(
        VerifiedMrSession(
          mrLoginId = account.mrLoginId.ifBlank { cleanId },
          mrName = account.mrName.ifBlank { cleanId },
          bucketKey = bucketKey,
          passwordVerifier = account.passwordVerifier
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun allotConsumersToMr(
    mrLoginId: String,
    mrName: String,
    consumers: List<ConsumerEntity>,
    replaceBucket: Boolean = false
  ): Result<Int> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only Master Admin can allot consumers to MRs."))
    val cleanId = normalizeMrLoginId(mrLoginId)
    if (!isValidMrLoginId(cleanId)) {
      return Result.failure(IllegalArgumentException("Invalid MR Login ID."))
    }
    if (consumers.isEmpty() && !replaceBucket) {
      return Result.failure(IllegalArgumentException("Select at least one consumer to allot."))
    }

    val secretRef = db.collection("mr_accounts").document(cleanId)
      .collection("master_secrets").document(MASTER_SECRET_DOC)

    return try {
      val secretSnap = secretRef.get().await()
      val bucketKey = secretSnap.getString("bucketKey").orEmpty()
      if (bucketKey.length !in 32..64) {
        return Result.failure(
          IllegalStateException("Missing allotment bucket key for MR '$cleanId'. Re-save the MR account first.")
        )
      }

      val bucketConsumersRef = db.collection("mr_buckets").document(bucketKey).collection("consumers")
      val existingSnap = bucketConsumersRef.get().await()
      val existingIds = existingSnap.documents.map { it.id }.toSet()

      val dedupedConsumers = consumers
        .filter { it.consumerNo.isNotBlank() }
        .distinctBy { it.consumerNo.trim() }
      val targetDocPairs = dedupedConsumers.map { c ->
        buildAllocationDocId(c.consumerNo) to c
      }
      val targetDocIdSet = targetDocPairs.map { it.first }.toSet()

      val deletes = if (replaceBucket) {
        existingSnap.documents.filter { it.id !in targetDocIdSet }.map { it.reference }
      } else {
        emptyList()
      }

      val cleanMrName = mrName.trim().ifBlank { cleanId }.take(120)

      // Commit updates/creates/deletes in batches <= 400 writes
      val batchOps = mutableListOf<Pair<String, ConsumerEntity>>()
      batchOps.addAll(targetDocPairs)

      batchOps.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { (docId, consumer) ->
          val docRef = bucketConsumersRef.document(docId)
          if (docId in existingIds) {
            batch.update(
              docRef,
              mapOf(
                "assignedMrLoginId" to cleanId,
                "assignedMrName" to cleanMrName,
                "consumerNo" to consumer.consumerNo.trim().take(80),
                "consumerName" to consumer.consumerName.trim().ifBlank { "Consumer" }.take(160),
                "masterAddress" to consumer.masterAddress.trim().take(240),
                "masterVillage" to consumer.masterVillage.trim().take(120),
                "masterMobileNo" to consumer.masterMobileNo.trim().take(30),
                "masterDtrNo" to consumer.masterDtrNo.trim().take(80),
                "masterMeterNo" to consumer.masterMeterNo.trim().take(80),
                "masterCategory" to consumer.masterCategory.trim().take(60),
                "masterLoad" to consumer.masterLoad.trim().take(40),
                "masterConnectionStatus" to consumer.masterConnectionStatus.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          } else {
            batch.set(
              docRef,
              mapOf(
                "bucketKey" to bucketKey,
                "assignedMrLoginId" to cleanId,
                "assignedMrName" to cleanMrName,
                "consumerNo" to consumer.consumerNo.trim().take(80),
                "consumerName" to consumer.consumerName.trim().ifBlank { "Consumer" }.take(160),
                "masterAddress" to consumer.masterAddress.trim().take(240),
                "masterVillage" to consumer.masterVillage.trim().take(120),
                "masterMobileNo" to consumer.masterMobileNo.trim().take(30),
                "masterDtrNo" to consumer.masterDtrNo.trim().take(80),
                "masterMeterNo" to consumer.masterMeterNo.trim().take(80),
                "masterCategory" to consumer.masterCategory.trim().take(60),
                "masterLoad" to consumer.masterLoad.trim().take(40),
                "masterConnectionStatus" to consumer.masterConnectionStatus.trim().take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          }
        }
        batch.commit().await()
      }

      deletes.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { batch.delete(it) }
        batch.commit().await()
      }

      Result.success(dedupedConsumers.size)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, secretRef.path)
      Result.failure(e)
    }
  }

  suspend fun removeConsumerFromMrBucket(mrLoginId: String, consumerNo: String): Result<Unit> {
    val user = verifyMasterUser()
      ?: return Result.failure(IllegalStateException("Only Master Admin can remove allotted consumers."))
    val cleanId = normalizeMrLoginId(mrLoginId)
    val secretRef = db.collection("mr_accounts").document(cleanId)
      .collection("master_secrets").document(MASTER_SECRET_DOC)
    return try {
      val bucketKey = secretRef.get().await().getString("bucketKey").orEmpty()
      if (bucketKey.isBlank()) {
        return Result.failure(IllegalStateException("Bucket key missing for $cleanId."))
      }
      val docId = buildAllocationDocId(consumerNo)
      val docRef = db.collection("mr_buckets").document(bucketKey)
        .collection("consumers").document(docId)
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, secretRef.path)
      Result.failure(e)
    }
  }

  fun observeConsumersInMrBucket(bucketKey: String): Flow<List<CloudAllocatedConsumer>> {
    val uid = auth.currentUser?.uid
    if (uid.isNullOrBlank() || bucketKey.length !in 32..64) return flowOf(emptyList())
    val path = "mr_buckets/$bucketKey/consumers"
    return flow {
      emitAll(
        db.collection("mr_buckets").document(bucketKey)
          .collection("consumers")
          .whereEqualTo("bucketKey", bucketKey)
          .snapshots()
          .map { snapshot ->
            snapshot.documents
              .mapNotNull { doc ->
                doc.toObject(CloudAllocatedConsumer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              }
              .sortedBy { it.consumerNo }
          }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
              handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
          }
      )
    }
  }

  fun observeAllottedConsumersForMrByMaster(mrLoginId: String): Flow<List<CloudAllocatedConsumer>> {
    val user = auth.currentUser
    val cleanId = normalizeMrLoginId(mrLoginId)
    if (user == null || !user.isEmailVerified || !isValidMrLoginId(cleanId)) {
      return flowOf(emptyList())
    }
    return flow {
      val secretRef = db.collection("mr_accounts").document(cleanId)
        .collection("master_secrets").document(MASTER_SECRET_DOC)
      val bucketKey = try {
        secretRef.get().await().getString("bucketKey").orEmpty()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, secretRef.path)
        ""
      }
      if (bucketKey.length in 32..64) {
        emitAll(observeConsumersInMrBucket(bucketKey))
      } else {
        emit(emptyList())
      }
    }
  }

  suspend fun fetchMasterBucketCounts(mrLoginIds: List<String>): Map<String, Int> {
    val user = verifyMasterUser() ?: return emptyMap()
    val counts = mutableMapOf<String, Int>()
    for (rawId in mrLoginIds) {
      val cleanId = normalizeMrLoginId(rawId)
      if (!isValidMrLoginId(cleanId)) continue
      try {
        val bucketKey = db.collection("mr_accounts").document(cleanId)
          .collection("master_secrets").document(MASTER_SECRET_DOC)
          .get().await().getString("bucketKey").orEmpty()
        if (bucketKey.length in 32..64) {
          val snap = db.collection("mr_buckets").document(bucketKey)
            .collection("consumers")
            .get().await()
          counts[cleanId] = snap.size()
        } else {
          counts[cleanId] = 0
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        counts[cleanId] = 0
      }
    }
    return counts
  }
}

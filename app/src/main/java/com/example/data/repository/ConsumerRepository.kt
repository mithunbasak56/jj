package com.example.data.repository

import com.example.data.local.ConsumerDao
import com.example.data.local.ConsumerEntity
import kotlinx.coroutines.flow.Flow

class ConsumerRepository(private val consumerDao: ConsumerDao) {

  val allConsumers: Flow<List<ConsumerEntity>> = consumerDao.observeAllConsumers()

  fun observeConsumer(id: Long): Flow<ConsumerEntity?> = consumerDao.observeConsumerById(id)

  suspend fun getConsumerById(id: Long): ConsumerEntity? = consumerDao.getConsumerById(id)

  suspend fun getConsumerByNo(consumerNo: String): ConsumerEntity? =
    consumerDao.getConsumerByNo(consumerNo)

  suspend fun getAllOnce(): List<ConsumerEntity> = consumerDao.getAllConsumersOnce()

  suspend fun upsertMasterConsumers(consumers: List<ConsumerEntity>, replaceExisting: Boolean) {
    if (replaceExisting) {
      consumerDao.deleteAllConsumers()
      consumerDao.insertConsumers(consumers)
    } else {
      val merged = consumers.map { incoming ->
        val existing = consumerDao.getConsumerByNo(incoming.consumerNo)
        if (existing != null) {
          incoming.copy(
            id = existing.id,
            isVisited = existing.isVisited,
            visitedVillage = existing.visitedVillage.ifBlank { incoming.visitedVillage },
            mobileStatus = existing.mobileStatus,
            correctedMobileNo = existing.correctedMobileNo,
            dtrStatus = existing.dtrStatus,
            correctedDtrNo = existing.correctedDtrNo,
            connectionStatus = existing.connectionStatus,
            meterReading = existing.meterReading,
            meterPhotoUri = existing.meterPhotoUri,
            tdcReason = existing.tdcReason,
            smartMeterNo = existing.smartMeterNo,
            masterConsumerNo = existing.masterConsumerNo,
            latitude = existing.latitude,
            longitude = existing.longitude,
            locationAccuracyMeters = existing.locationAccuracyMeters,
            locationCapturedAt = existing.locationCapturedAt,
            remarks = existing.remarks,
            inspectedAt = existing.inspectedAt
          )
        } else incoming
      }
      consumerDao.insertConsumers(merged)
    }
  }

  suspend fun syncAllottedConsumersForMr(mrLoginId: String, allotted: List<ConsumerEntity>) {
    val cleanId = mrLoginId.trim()
    val existing = consumerDao.getAllConsumersOnce()
    val existingByNo = existing.associateBy { it.consumerNo }
    val allottedNos = allotted.map { it.consumerNo }.toSet()

    val toDelete = existing.filter { item ->
      item.assignedMrLoginId != cleanId || item.consumerNo !in allottedNos
    }
    if (toDelete.isNotEmpty()) {
      consumerDao.deleteConsumers(toDelete)
    }

    if (allotted.isEmpty()) return

    val merged = allotted.map { incoming ->
      val prev = existingByNo[incoming.consumerNo]
      if (prev != null && prev.assignedMrLoginId == cleanId) {
        incoming.copy(
          id = prev.id,
          assignedMrLoginId = cleanId,
          isVisited = prev.isVisited,
          visitedVillage = prev.visitedVillage.ifBlank { incoming.visitedVillage },
          mobileStatus = prev.mobileStatus,
          correctedMobileNo = prev.correctedMobileNo,
          dtrStatus = prev.dtrStatus,
          correctedDtrNo = prev.correctedDtrNo,
          connectionStatus = prev.connectionStatus,
          meterReading = prev.meterReading,
          meterPhotoUri = prev.meterPhotoUri,
          tdcReason = prev.tdcReason,
          smartMeterNo = prev.smartMeterNo,
          masterConsumerNo = prev.masterConsumerNo,
          latitude = prev.latitude,
          longitude = prev.longitude,
          locationAccuracyMeters = prev.locationAccuracyMeters,
          locationCapturedAt = prev.locationCapturedAt,
          remarks = prev.remarks,
          inspectedAt = prev.inspectedAt
        )
      } else {
        incoming.copy(assignedMrLoginId = cleanId)
      }
    }
    consumerDao.insertConsumers(merged)
  }

  suspend fun mergeCloudResponsesForMaster(responses: List<com.example.data.remote.CloudFieldResponse>): Int {
    if (responses.isEmpty()) return 0
    val existing = consumerDao.getAllConsumersOnce()
    val existingByNo = existing.associateBy { it.consumerNo.trim() }

    val latestByConsumer = responses
      .filter { it.consumerNo.isNotBlank() }
      .groupBy { it.consumerNo.trim() }
      .mapValues { (_, list) ->
        list.maxByOrNull { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }!!
      }

    val toUpsert = mutableListOf<ConsumerEntity>()
    for ((consumerNo, resp) in latestByConsumer) {
      val cloudUpdatedMs = resp.updatedAt?.toDate()?.time ?: resp.createdAt?.toDate()?.time ?: System.currentTimeMillis()
      val prev = existingByNo[consumerNo]
      if (prev == null) {
        toUpsert.add(
          ConsumerEntity(
            mrName = resp.mrName.ifBlank { resp.submittedByName.ifBlank { "Field MR" } },
            assignedMrLoginId = resp.mrLoginId,
            consumerNo = consumerNo,
            consumerName = resp.consumerName.ifBlank { "Consumer" },
            masterAddress = resp.masterAddress,
            masterVillage = resp.masterVillage,
            masterMobileNo = resp.masterMobileNo,
            masterDtrNo = resp.masterDtrNo,
            masterMeterNo = resp.masterMeterNo,
            masterCategory = resp.masterCategory,
            masterLoad = resp.masterLoad,
            masterConnectionStatus = resp.masterConnectionStatus,
            isVisited = true,
            visitedVillage = resp.visitedVillage.ifBlank { resp.masterVillage },
            mobileStatus = resp.mobileStatus,
            correctedMobileNo = resp.correctedMobileNo,
            dtrStatus = resp.dtrStatus,
            correctedDtrNo = resp.correctedDtrNo,
            connectionStatus = resp.connectionStatus,
            meterReading = resp.meterReading,
            tdcReason = resp.tdcReason,
            smartMeterNo = resp.smartMeterNo,
            masterConsumerNo = resp.masterConsumerNo,
            latitude = resp.latitude,
            longitude = resp.longitude,
            locationAccuracyMeters = resp.locationAccuracyMeters,
            locationCapturedAt = cloudUpdatedMs,
            remarks = resp.remarks,
            importedAt = cloudUpdatedMs,
            inspectedAt = cloudUpdatedMs
          )
        )
      } else if (!prev.isVisited || cloudUpdatedMs >= prev.inspectedAt) {
        val merged = prev.copy(
          mrName = resp.mrName.ifBlank { prev.mrName },
          assignedMrLoginId = resp.mrLoginId.ifBlank { prev.assignedMrLoginId },
          isVisited = true,
          visitedVillage = resp.visitedVillage.ifBlank { prev.visitedVillage },
          mobileStatus = resp.mobileStatus,
          correctedMobileNo = resp.correctedMobileNo,
          dtrStatus = resp.dtrStatus,
          correctedDtrNo = resp.correctedDtrNo,
          connectionStatus = resp.connectionStatus,
          meterReading = resp.meterReading,
          tdcReason = resp.tdcReason,
          smartMeterNo = resp.smartMeterNo,
          masterConsumerNo = resp.masterConsumerNo,
          latitude = resp.latitude.ifBlank { prev.latitude },
          longitude = resp.longitude.ifBlank { prev.longitude },
          locationAccuracyMeters = resp.locationAccuracyMeters.ifBlank { prev.locationAccuracyMeters },
          locationCapturedAt = if (resp.latitude.isNotBlank()) cloudUpdatedMs else prev.locationCapturedAt,
          remarks = resp.remarks,
          inspectedAt = maxOf(prev.inspectedAt, cloudUpdatedMs)
        )
        val changed = !prev.isVisited ||
          prev.mrName != merged.mrName ||
          prev.assignedMrLoginId != merged.assignedMrLoginId ||
          prev.visitedVillage != merged.visitedVillage ||
          prev.mobileStatus != merged.mobileStatus ||
          prev.correctedMobileNo != merged.correctedMobileNo ||
          prev.dtrStatus != merged.dtrStatus ||
          prev.correctedDtrNo != merged.correctedDtrNo ||
          prev.connectionStatus != merged.connectionStatus ||
          prev.meterReading != merged.meterReading ||
          prev.tdcReason != merged.tdcReason ||
          prev.smartMeterNo != merged.smartMeterNo ||
          prev.masterConsumerNo != merged.masterConsumerNo ||
          prev.latitude != merged.latitude ||
          prev.longitude != merged.longitude ||
          prev.remarks != merged.remarks
        if (changed) {
          toUpsert.add(merged)
        }
      }
    }
    if (toUpsert.isNotEmpty()) {
      consumerDao.insertConsumers(toUpsert)
    }
    return toUpsert.size
  }

  suspend fun insertConsumer(consumer: ConsumerEntity): Long = consumerDao.insertConsumer(consumer)

  suspend fun updateInspection(consumer: ConsumerEntity) = consumerDao.updateConsumer(consumer)

  suspend fun deleteConsumer(id: Long) = consumerDao.deleteConsumerById(id)

  suspend fun updateAllMrName(newMrName: String) = consumerDao.updateAllMrName(newMrName)

  suspend fun clearAll() = consumerDao.deleteAllConsumers()

  companion object {
    fun buildSampleMasterConsumers(): List<ConsumerEntity> {
      val now = System.currentTimeMillis()
      return listOf(
        ConsumerEntity(
          mrName = "Rajesh Kumar",
          consumerNo = "1045001289",
          consumerName = "Suresh Chandra Patel",
          masterAddress = "Ward 4, Near Panchayat Bhawan",
          masterVillage = "Rampur",
          masterMobileNo = "9876543210",
          masterDtrNo = "DTR-RMP-04",
          masterMeterNo = "SM882310",
          masterCategory = "DOM",
          masterLoad = "2.0 kW",
          masterConnectionStatus = "Running",
          visitedVillage = "Rampur",
          importedAt = now
        ),
        ConsumerEntity(
          mrName = "Rajesh Kumar",
          consumerNo = "1045001290",
          consumerName = "Anita Devi Verma",
          masterAddress = "Main Bazar Road, House 18",
          masterVillage = "Rampur",
          masterMobileNo = "9812345678",
          masterDtrNo = "DTR-RMP-04",
          masterMeterNo = "SM882311",
          masterCategory = "DOM",
          masterLoad = "1.0 kW",
          masterConnectionStatus = "TDC",
          visitedVillage = "Rampur",
          importedAt = now
        ),
        ConsumerEntity(
          mrName = "Rajesh Kumar",
          consumerNo = "1045001305",
          consumerName = "Harishankar Yadav",
          masterAddress = "East Canal Colony",
          masterVillage = "Sitapur",
          masterMobileNo = "9755443322",
          masterDtrNo = "DTR-STP-01",
          masterMeterNo = "SM882349",
          masterCategory = "COM",
          masterLoad = "3.0 kW",
          masterConnectionStatus = "Running",
          visitedVillage = "Sitapur",
          importedAt = now
        ),
        ConsumerEntity(
          mrName = "Vikram Singh",
          consumerNo = "1045002104",
          consumerName = "Mohan Lal Sharma",
          masterAddress = "Old Temple Street",
          masterVillage = "Kalyanpur",
          masterMobileNo = "9922334455",
          masterDtrNo = "DTR-KLP-02",
          masterMeterNo = "SM882402",
          masterCategory = "COM",
          masterLoad = "4.0 kW",
          masterConnectionStatus = "Running",
          visitedVillage = "Kalyanpur",
          importedAt = now
        ),
        ConsumerEntity(
          mrName = "Vikram Singh",
          consumerNo = "1045002118",
          consumerName = "Kamleshwari Bai",
          masterAddress = "Primary School Lane",
          masterVillage = "Kalyanpur",
          masterMobileNo = "9632587410",
          masterDtrNo = "DTR-KLP-02",
          masterMeterNo = "",
          masterCategory = "BPL",
          masterLoad = "0.5 kW",
          masterConnectionStatus = "TDC",
          visitedVillage = "Kalyanpur",
          importedAt = now
        ),
        ConsumerEntity(
          mrName = "Vikram Singh",
          consumerNo = "1045002199",
          consumerName = "Dinesh Kumar Gupta",
          masterAddress = "Chaukhandi Road",
          masterVillage = "Bhimpur",
          masterMobileNo = "9425112233",
          masterDtrNo = "DTR-BMP-07",
          masterMeterNo = "SM882510",
          masterCategory = "DOM",
          masterLoad = "2.5 kW",
          masterConnectionStatus = "Running",
          visitedVillage = "Bhimpur",
          importedAt = now
        )
      )
    }
  }
}

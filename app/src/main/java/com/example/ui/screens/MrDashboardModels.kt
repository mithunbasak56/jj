package com.example.ui.screens

import com.example.data.local.ConnectionStatus
import com.example.data.local.ConsumerEntity
import com.example.data.remote.CloudFieldResponse
import com.example.data.remote.ReviewStatus

enum class MrDashboardFilter(val label: String) {
  ALL("All"),
  PENDING("Pending"),
  RECHECK("Recheck"),
  RUNNING("Running"),
  TDC("TDC"),
  VERIFIED("Verified")
}

data class MrDashboardSummary(
  val total: Int = 0,
  val visited: Int = 0,
  val pending: Int = 0,
  val running: Int = 0,
  val tdc: Int = 0,
  val recheckCount: Int = 0,
  val pendingReviewCount: Int = 0,
  val verifiedCount: Int = 0,
  val unsyncedCount: Int = 0
) {
  val completionPercent: Int
    get() = if (total == 0) 0 else ((visited * 100f) / total).toInt().coerceIn(0, 100)
}

fun computeMrDashboardSummary(
  consumers: List<ConsumerEntity>,
  cloudByConsumerNo: Map<String, CloudFieldResponse>
): MrDashboardSummary {
  var visited = 0
  var pending = 0
  var running = 0
  var tdc = 0
  var recheck = 0
  var pendingReview = 0
  var verified = 0
  var unsynced = 0

  consumers.forEach { consumer ->
    if (consumer.isVisited) {
      visited++
      when (consumer.connectionStatus) {
        ConnectionStatus.RUNNING.code -> running++
        ConnectionStatus.TDC.code -> tdc++
      }
    } else {
      pending++
    }
    val cloud = cloudByConsumerNo[consumer.consumerNo.trim()]
    if (cloud == null) {
      if (consumer.isVisited) unsynced++
    } else {
      when (ReviewStatus.fromCode(cloud.reviewStatus)) {
        ReviewStatus.RECHECK -> recheck++
        ReviewStatus.PENDING_REVIEW -> pendingReview++
        ReviewStatus.VERIFIED -> verified++
      }
    }
  }

  return MrDashboardSummary(
    total = consumers.size,
    visited = visited,
    pending = pending,
    running = running,
    tdc = tdc,
    recheckCount = recheck,
    pendingReviewCount = pendingReview,
    verifiedCount = verified,
    unsyncedCount = unsynced
  )
}

fun filterMrDashboardConsumers(
  consumers: List<ConsumerEntity>,
  cloudByConsumerNo: Map<String, CloudFieldResponse>,
  filter: MrDashboardFilter,
  query: String
): List<ConsumerEntity> {
  val cleanQuery = query.trim().lowercase()
  return consumers
    .filter { consumer ->
      val cloud = cloudByConsumerNo[consumer.consumerNo.trim()]
      val review = cloud?.let { ReviewStatus.fromCode(it.reviewStatus) }
      val matchesFilter = when (filter) {
        MrDashboardFilter.ALL -> true
        MrDashboardFilter.PENDING -> !consumer.isVisited
        MrDashboardFilter.RECHECK -> review == ReviewStatus.RECHECK
        MrDashboardFilter.RUNNING -> consumer.isVisited && consumer.connectionStatus == ConnectionStatus.RUNNING.code
        MrDashboardFilter.TDC -> consumer.isVisited && consumer.connectionStatus == ConnectionStatus.TDC.code
        MrDashboardFilter.VERIFIED -> review == ReviewStatus.VERIFIED
      }
      if (!matchesFilter) return@filter false
      if (cleanQuery.isBlank()) return@filter true
      consumer.consumerNo.lowercase().contains(cleanQuery) ||
        consumer.consumerName.lowercase().contains(cleanQuery) ||
        consumer.visitedVillage.lowercase().contains(cleanQuery) ||
        consumer.masterVillage.lowercase().contains(cleanQuery) ||
        consumer.masterAddress.lowercase().contains(cleanQuery) ||
        consumer.masterDtrNo.lowercase().contains(cleanQuery) ||
        consumer.correctedDtrNo.lowercase().contains(cleanQuery)
    }
    .sortedWith(
      compareBy<ConsumerEntity>(
        { consumer ->
          val cloud = cloudByConsumerNo[consumer.consumerNo.trim()]
          when {
            cloud?.reviewStatus == ReviewStatus.RECHECK.code -> 0
            !consumer.isVisited -> 1
            cloud?.reviewStatus == ReviewStatus.PENDING_REVIEW.code || cloud == null -> 2
            else -> 3
          }
        },
        { it.consumerNo }
      )
    )
}

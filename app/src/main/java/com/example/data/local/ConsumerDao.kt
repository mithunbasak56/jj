package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConsumerDao {
  @Query("SELECT * FROM consumers ORDER BY isVisited ASC, consumerNo ASC")
  fun observeAllConsumers(): Flow<List<ConsumerEntity>>

  @Query("SELECT * FROM consumers ORDER BY id ASC")
  suspend fun getAllConsumersOnce(): List<ConsumerEntity>

  @Query("SELECT * FROM consumers WHERE id = :id")
  fun observeConsumerById(id: Long): Flow<ConsumerEntity?>

  @Query("SELECT * FROM consumers WHERE id = :id")
  suspend fun getConsumerById(id: Long): ConsumerEntity?

  @Query("SELECT * FROM consumers WHERE consumerNo = :consumerNo LIMIT 1")
  suspend fun getConsumerByNo(consumerNo: String): ConsumerEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertConsumer(consumer: ConsumerEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertConsumers(consumers: List<ConsumerEntity>)

  @Update
  suspend fun updateConsumer(consumer: ConsumerEntity)

  @Delete
  suspend fun deleteConsumers(consumers: List<ConsumerEntity>)

  @Query("DELETE FROM consumers WHERE id = :id")
  suspend fun deleteConsumerById(id: Long)

  @Query("UPDATE consumers SET mrName = :newMrName")
  suspend fun updateAllMrName(newMrName: String)

  @Query("DELETE FROM consumers")
  suspend fun deleteAllConsumers()
}
